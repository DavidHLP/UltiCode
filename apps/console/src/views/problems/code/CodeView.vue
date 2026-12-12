<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from "vue";
import { useCodeCache } from "@/composables/useCodeCache";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
  DropdownMenuGroup,
} from "@ulticode/design-system/ui/dropdown-menu";
import { Button } from "@ulticode/design-system/ui/button";
import CodeEditor from "./components/CodeEditor.vue";
import EditorToolbar from "@/components/editor/EditorToolbar.vue";
import type { ProblemLanguageOption } from "@/types/problem-detail";
import {
  AlignLeft,
  RotateCcw,
  Maximize2,
  Scan,
  CheckIcon,
  Wand2,
  Settings2,
  ChevronDown,
} from "@lucide/vue";
import { problemHooks } from "@/hooks/problem-hooks";
import { useProblemEditorStore } from "@/stores/problemEditorStore";
import { useEditorSettingsStore } from "@/stores/editorSettings";
import { syncAppEditorTheme } from "@/composables/useEditorThemes";
import { useColorTheme } from "@ulticode/theme";
import { usePreferredDark } from "@vueuse/core";
import { useI18n } from "vue-i18n";

const props = defineProps<{
  languages: ProblemLanguageOption[];
  starterNotes: string[];
  problemKey: string;
}>();

const { t } = useI18n();
const problemEditorStore = useProblemEditorStore();
const editorSettingsStore = useEditorSettingsStore();
const { theme: appTheme } = useColorTheme();
const prefersDark = usePreferredDark();

const activeLanguageValue = ref(props.languages[0]?.value ?? "");
const code = ref("");
const editorContainer = ref<HTMLElement | null>(null);
const editorRef = ref<InstanceType<typeof CodeEditor> | null>(null);
const isFullscreen = ref(false);
const toolsOpen = ref(false);

const languageMeta = computed(() =>
  props.languages.find((lang) => lang.value === activeLanguageValue.value),
);

const editorLanguage = computed(
  () => languageMeta.value?.value ?? "typescript",
);

watch(
  [appTheme, prefersDark],
  () =>
    syncAppEditorTheme(
      editorSettingsStore.settings,
      appTheme.value,
      prefersDark.value,
      editorSettingsStore.setTheme,
    ),
  { immediate: true },
);

// Use persisted settings from store, synchronized with the app theme above.
const editorTheme = computed(() => editorSettingsStore.settings.theme);
const editorFontSize = computed(() => editorSettingsStore.settings.fontSize);
const editorTabSize = computed(() => editorSettingsStore.settings.tabSize);
const editorWordWrap = computed(() => editorSettingsStore.settings.wordWrap);
const editorMinimap = computed(() => editorSettingsStore.settings.minimap);
const editorLineNumbers = computed(
  () => editorSettingsStore.settings.lineNumbers,
);
const editorFontFamily = computed(
  () => editorSettingsStore.settings.fontFamily,
);

const activeLanguageLabel = computed(() => {
  return languageMeta.value?.label ?? t("problem.editor.language");
});
const starterCode = computed(() => languageMeta.value?.starterCode ?? "");
const canReset = computed(() => code.value !== starterCode.value);

const toggleWordWrap = () => {
  editorSettingsStore.toggleWordWrap();
};

const toggleMinimap = () => {
  editorSettingsStore.toggleMinimap();
};

const handleInsertTemplate = (templateCode: string) => {
  code.value = templateCode;
};

const handleReset = () => {
  code.value = starterCode.value;
};

const handleFormat = async () => {
  await editorRef.value?.formatDocument?.();
};

const handleFullscreenToggle = async () => {
  if (typeof document === "undefined") return;
  if (!document.fullscreenElement) {
    await editorContainer.value?.requestFullscreen?.();
    return;
  }
  await document.exitFullscreen?.();
};

const handleFullscreenChange = () => {
  if (typeof document === "undefined") return;
  isFullscreen.value = Boolean(document.fullscreenElement);
};

onMounted(() => {
  if (typeof document === "undefined") return;
  document.addEventListener("fullscreenchange", handleFullscreenChange);
});

onBeforeUnmount(() => {
  if (typeof document === "undefined") return;
  document.removeEventListener("fullscreenchange", handleFullscreenChange);
});

const codeCache = useCodeCache();

watch(
  () => activeLanguageValue.value,
  (value, previous) => {
    // Save previous language's code (with LRU eviction if at capacity)
    if (previous && code.value) {
      codeCache.set(previous, code.value);
    }

    // Load new language's code
    const target = props.languages.find((lang) => lang.value === value);
    if (target) {
      const cached = codeCache.get(value);
      if (cached) {
        code.value = cached;
      } else {
        code.value = target.starterCode;
      }
    }
    if (value) {
      problemEditorStore.setLanguage(value);
    }
    if (previous !== undefined && value !== previous) {
      void problemHooks.emit("problem:code:language:change", {
        from: previous,
        to: value,
      });
    }
  },
  { immediate: true },
);

watch(
  () => code.value,
  (value) => {
    problemEditorStore.setCode(value);
  },
  { immediate: true },
);
</script>

<template>
  <div ref="editorContainer" class="h-full w-full flex flex-col">
    <main class="flex min-h-0 flex-1 flex-col gap-1 overflow-auto p-1">
      <div
        data-testid="editor-command-bar"
        class="editor-command-bar flex shrink-0 items-center justify-between gap-1 overflow-x-auto border-b border-border/60 bg-card/70 pb-1"
      >
        <div class="flex min-w-20 items-center">
          <DropdownMenu>
            <DropdownMenuTrigger
              class="flex h-7 min-w-0 cursor-pointer items-center gap-1 rounded-md px-2 focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-ring"
              :aria-label="t('problem.layout.selectLanguage')"
            >
              <span class="truncate text-sm font-semibold">{{
                activeLanguageLabel
              }}</span>
              <ChevronDown class="h-3 w-3 opacity-60" />
            </DropdownMenuTrigger>
            <DropdownMenuContent align="start" class="w-[200px]">
              <DropdownMenuGroup
                ><DropdownMenuItem
                  v-for="language in props.languages"
                  :key="language.id"
                  @select="activeLanguageValue = language.value"
                  class="cursor-pointer"
                >
                  <CheckIcon
                    class="mr-2 h-3.5 w-3.5"
                    :class="
                      language.value === activeLanguageValue
                        ? 'opacity-100'
                        : 'opacity-0'
                    "
                  />
                  {{ language.label }}
                </DropdownMenuItem></DropdownMenuGroup
              >
            </DropdownMenuContent>
          </DropdownMenu>
        </div>

        <div
          class="editor-command-actions flex shrink-0 flex-wrap items-center gap-1 text-muted-foreground"
        >
          <Button
            variant="ghost"
            size="icon"
            class="size-7"
            :aria-label="t('problem.layout.formatCode')"
            :title="t('problem.layout.formatCode')"
            @click="handleFormat"
          >
            <Wand2 class="h-3.5 w-3.5" aria-hidden="true" />
          </Button>
          <Button
            variant="ghost"
            size="icon"
            class="size-7"
            :class="{
              'bg-accent text-accent-foreground': editorWordWrap,
            }"
            :aria-pressed="editorWordWrap"
            :aria-label="t('problem.layout.toggleWordWrap')"
            :title="t('problem.layout.toggleWordWrap')"
            @click="toggleWordWrap"
          >
            <AlignLeft class="h-3.5 w-3.5" aria-hidden="true" />
          </Button>
          <Button
            variant="ghost"
            size="icon"
            class="size-7"
            aria-controls="editor-tools"
            :aria-expanded="toolsOpen"
            :aria-label="t('problem.layout.editorTools')"
            :title="t('problem.layout.editorTools')"
            @click="toolsOpen = !toolsOpen"
          >
            <Settings2 aria-hidden="true" />
          </Button>
          <Button
            variant="ghost"
            size="icon"
            class="size-7"
            :class="{
              'bg-accent text-accent-foreground': isFullscreen,
            }"
            :aria-pressed="isFullscreen"
            :aria-label="t('problem.layout.toggleFullscreen')"
            :title="t('problem.layout.toggleFullscreen')"
            @click="handleFullscreenToggle"
          >
            <Maximize2 class="h-3.5 w-3.5" aria-hidden="true" />
          </Button>
        </div>
      </div>

      <div
        v-show="toolsOpen"
        id="editor-tools"
        class="flex shrink-0 items-center justify-end-safe gap-1 overflow-x-auto rounded-md bg-muted/60 p-1"
      >
        <Button
          variant="ghost"
          size="icon"
          class="size-7 disabled:opacity-30"
          :disabled="!canReset"
          :aria-label="t('problem.layout.resetCode')"
          :title="t('problem.layout.resetCode')"
          @click="handleReset"
        >
          <RotateCcw class="h-3.5 w-3.5" aria-hidden="true" />
        </Button>
        <Button
          variant="ghost"
          size="icon"
          class="size-7"
          :class="{
            'bg-accent text-accent-foreground': editorMinimap,
          }"
          :aria-pressed="editorMinimap"
          :aria-label="t('problem.layout.toggleMinimap')"
          :title="t('problem.layout.toggleMinimap')"
          @click="toggleMinimap"
        >
          <Scan class="h-3.5 w-3.5" aria-hidden="true" />
        </Button>
        <EditorToolbar
          :language="editorLanguage"
          @insert-template="handleInsertTemplate"
        />
      </div>

      <CodeEditor
        ref="editorRef"
        v-model="code"
        :language="editorLanguage"
        :theme="editorTheme"
        :font-size="editorFontSize"
        :tab-size="editorTabSize"
        :word-wrap="editorWordWrap"
        :minimap="editorMinimap"
        :line-numbers="editorLineNumbers"
        :font-family="editorFontFamily"
        class="min-h-40 flex-1"
      />
    </main>
  </div>
</template>

<style scoped>
@media (max-height: 400px) {
  .editor-command-bar {
    flex-wrap: nowrap;
    justify-content: flex-start;
    overflow-x: auto;
    overflow-y: hidden;
  }

  .editor-command-actions {
    flex: none;
    flex-wrap: nowrap;
  }
}
</style>
