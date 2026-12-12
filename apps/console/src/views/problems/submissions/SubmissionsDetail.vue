<script setup lang="ts">
import { ref, computed } from "vue";
import { RouterLink, useRoute, useRouter } from "vue-router";
import { Button } from "@ulticode/design-system/ui/button";
import {
  Avatar,
  AvatarImage,
  AvatarFallback,
} from "@ulticode/design-system/ui/avatar";
import type {
  SubmissionRecord,
  SubmissionStatusMeta,
} from "@/types/submission";
import { ArrowLeft, Code2, Loader2 } from "@lucide/vue";
import { useI18n } from "vue-i18n";
import SubmissionTestResults from "./components/SubmissionTestResults.vue";
import SubmissionCodeBlock from "./components/SubmissionCodeBlock.vue";
import SubmissionPerformancePanel from "./components/SubmissionPerformancePanel.vue";
import AgentReviewPanel from "./components/AgentReviewPanel.vue";
import { useSubmissionDetail } from "./composables/useSubmissionDetail";
import { createSubmission, resolveSubmissionProblemId } from "@/api/submission";
import { toast } from "vue-sonner";
import { useAuthStore } from "@/stores/auth";
import { formatDateTime } from "@/utils/datetime";
const props = defineProps({
  submission: {
    type: Object as () => SubmissionRecord,
  } as const,
  statusMetaByKey: {
    type: Object as () => Record<string, SubmissionStatusMeta>,
    default: () => ({}),
  },
  contestId: {
    type: String,
    default: undefined,
  },
});

const emit = defineEmits<{
  (e: "back"): void;
  (e: "resubmitted"): void;
}>();

const { t } = useI18n();
const router = useRouter();
const route = useRoute();
const problemId = computed(() => resolveSubmissionProblemId(props.submission));
const editorRoute = computed(() => {
  if (route.name === "problem-detail") {
    return {
      name: "problem-detail",
      params: { slug: route.params.slug, tab: "code" },
      query: route.query,
    };
  }
  const slug = props.submission?.problem?.slug || problemId.value;
  return slug
    ? { name: "problem-detail", params: { slug, tab: "code" } }
    : null;
});
const authStore = useAuthStore();
const currentUserId = computed(
  () => authStore.fetchCurrentUserId() ?? "anonymous",
);

const {
  statusLabel,
  statusDescription,
  statusSuggestion,
  statusToneClass,
  isAccepted,
  isCompileError,
  isPending,
  isStuck,
  pendingSeconds,
  showCaseDetails,
  showVerdictMeta,
  verdictDetail,
  codeMarkdown,
  pairedDist,
  totalCount,
  highlightIndex,
  pairedMemoryDist,
  totalMemoryCount,
  memoryHighlightIndex,
} = useSubmissionDetail(
  () => props.submission,
  () => props.statusMetaByKey,
);

const hasCaseDetails = computed(() => {
  const sub = props.submission;
  return sub?.output != null || sub?.expected_output != null || sub?.input != null;
});

const isResubmitting = ref(false);

const handleResubmit = async () => {
  const sub = props.submission;
  if (!sub) return;
  const problemId = resolveSubmissionProblemId(sub);

  if (!problemId) {
    toast.error(t("problem.submissions.error.loadFailed"));
    console.error("Resubmit failed: missing valid problem_id", sub);
    return;
  }
  if (!sub.code || !sub.language) {
    toast.error(t("problem.submissions.error.loadFailed"));
    return;
  }
  isResubmitting.value = true;
  try {
    const result = await createSubmission(problemId, {
      language: sub.language,
      code: sub.code,
    });
    toast.success(`${t("problem.editor.submit")} ${result.status}!`);
    emit("resubmitted");
  } catch (e) {
    toast.error(t("problem.problemList.messages.saveFailed"));
    console.error(e);
  } finally {
    isResubmitting.value = false;
  }
};

const handleWriteSolution = () => {
  if (props.submission?.id) {
    router.push({
      name: "solution-create-from-submission",
      query: { submissionId: props.submission.id },
    });
  }
};
</script>

<template>
  <div
    v-if="props.submission"
    class="@container mx-auto flex w-full max-w-4xl min-w-0 flex-col gap-4 px-2 py-2 [overflow-wrap:anywhere]"
  >
    <header class="flex w-full flex-wrap items-start justify-between gap-3 border-b pb-4">
      <div class="flex min-w-0 flex-1 basis-64 flex-col items-start gap-0.5">
        <div class="mb-1 flex w-full items-center gap-2">
          <Button
            variant="ghost"
            size="icon"
            class="w-8"
            :aria-label="t('common.actions.back')"
            @click="emit('back')"
          >
            <ArrowLeft class="h-4 w-4" />
          </Button>
          <h1 class="min-w-0 text-xl font-semibold tracking-tight">
            <span v-if="problemId" class="mr-1 text-muted-foreground">#{{ problemId }}</span>
            {{ props.submission.problem?.title || t("personal.submissions.problem") }}
          </h1>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <div
            class="flex items-center gap-1.5 font-semibold"
            :class="statusToneClass"
          >
            <Loader2 v-if="isPending" class="h-4 w-4 animate-spin" />
            <span data-e2e-locator="submission-result">{{ statusLabel }}</span>
            <span
              v-if="isPending && pendingSeconds > 30"
              class="text-xs font-mono text-muted-foreground tabular-nums"
            >
              ({{ pendingSeconds }}s)
            </span>
          </div>
          <span class="font-mono text-sm text-muted-foreground">{{ props.submission.language }}</span>
        </div>
        <div
          v-if="!isCompileError && !isPending && (isAccepted || props.submission.tests?.length)"
          class="text-xs font-normal text-muted-foreground"
        >
          <span v-if="isAccepted">{{
            t("problem.submissions.allTestsPassed")
          }}</span>
          <span v-else class="font-mono tabular-nums">
            {{
              t("problem.submissions.testsPassed", {
                count:
                  props.submission?.tests?.filter(
                    (tc) => tc.status === "Accepted",
                  ).length ?? 0,
                total: props.submission?.tests?.length ?? 0,
              })
            }}
          </span>
        </div>
        <div class="flex items-center gap-2 mt-2 text-xs text-muted-foreground">
          <div class="flex min-w-0 flex-wrap items-center gap-1">
            <Avatar class="h-4 w-4 shrink-0">
              <AvatarImage
                :src="
                  props.submission.user?.avatar ||
                  'https://assets.leetcode.cn/aliyun-lc-upload/default_avatar.png'
                "
              />
              <AvatarFallback>U</AvatarFallback>
            </Avatar>
            <span
              class="max-w-full break-all font-mono font-medium text-foreground"
              >{{
                props.submission.user?.name ||
                props.submission.user?.username ||
                "User"
              }}</span
            >
            <span class="shrink-0 whitespace-nowrap text-muted-foreground/60">{{
              t("problem.submissions.submittedAt")
            }}</span>
            <span class="font-mono tabular-nums">{{
              formatDateTime(
                props.submission.submittedAt ?? props.submission.created_at,
              )
            }}</span>
          </div>
        </div>
      </div>
      <div class="flex flex-wrap gap-2">
        <Button
          v-if="editorRoute"
          as-child
          size="sm"
          :class="{ 'md:hidden': route.name === 'problem-detail' }"
        >
          <RouterLink :to="editorRoute">
            <Code2 aria-hidden="true" />
            {{ t("submission.actions.backToEditor") }}
          </RouterLink>
        </Button>
        <Button
          v-if="isAccepted"
          variant="outline"
          size="sm"
          @click="handleWriteSolution"
        >
          {{ t("problem.solutions.writeSolution") }}
        </Button>
        <Button
          v-if="isStuck"
          variant="outline"
          size="sm"
          :disabled="isResubmitting"
          @click="handleResubmit"
        >
          <Loader2 v-if="isResubmitting" class="mr-1 h-3 w-3 animate-spin" />
          {{ t("problem.submissions.resubmit") }}
        </Button>
      </div>
    </header>

    <!-- Stuck pending warning -->
    <div
      v-if="isPending && pendingSeconds > 120"
      class="rounded-lg border border-status-warning-mark/30 bg-status-warning-mark/5 px-4 py-3 text-xs text-foreground"
    >
      {{ t("problem.submissions.stuckWarning") }}
    </div>

    <!-- Failure details -->
    <SubmissionTestResults
      v-if="showCaseDetails && hasCaseDetails"
      :submission="props.submission"
    />

    <!-- Verdict info -->
    <div
      v-if="showVerdictMeta"
      class="rounded-lg border border-border bg-muted/40 px-4 py-3 text-xs"
    >
      <div class="text-xs font-medium text-muted-foreground">
        {{ t("problem.submissions.verdictInfo") }}
      </div>
      <div v-if="statusDescription" class="mt-2 text-sm text-foreground">
        {{ statusDescription }}
      </div>
      <div
        v-if="verdictDetail"
        class="mt-2 rounded-lg bg-muted px-3 py-2 font-mono text-xs text-foreground"
      >
        {{ verdictDetail }}
      </div>
      <div v-if="statusSuggestion" class="mt-2 text-xs text-muted-foreground">
        {{ t("problem.submissions.suggestion") }}: {{ statusSuggestion }}
      </div>
    </div>

    <!-- Compile Error -->
    <div
      v-if="isCompileError"
      class="rounded-lg bg-status-error-mark/10 border border-status-error-mark/30 p-4"
    >
      <h3 class="font-medium text-foreground text-sm mb-2">
        {{ t("problem.submissions.compileError") }}
      </h3>
      <pre
        class="whitespace-pre-wrap text-sm font-mono text-foreground bg-transparent p-0"
        >{{
          props.submission.compiler_error ||
          t("problem.submissions.noErrorMessage")
        }}</pre>
    </div>

    <!-- Accepted (Charts) -->
    <SubmissionPerformancePanel
      v-else-if="isAccepted"
      :runtime-points="pairedDist"
      :total-runtime-count="totalCount"
      :runtime-highlight-index="highlightIndex"
      :memory-points="pairedMemoryDist"
      :total-memory-count="totalMemoryCount"
      :memory-highlight-index="memoryHighlightIndex"
      :runtime="props.submission?.runtime"
      :memory="props.submission?.memory"
      :runtime-percentile="props.submission?.runtimePercentile"
      :memory-percentile="props.submission?.memoryPercentile"
      :avatar-url="
        props.submission?.user?.avatar ||
        'https://assets.leetcode.cn/aliyun-lc-upload/default_avatar.png'
      "
    />

    <div
      v-else-if="!showVerdictMeta && !hasCaseDetails"
      class="rounded-lg border border-dashed border-border bg-muted/30 px-4 py-3 text-xs text-muted-foreground"
    >
      {{ t("problem.submissions.detailsNotAvailable") }}
    </div>

    <AgentReviewPanel
      :key="`${currentUserId}:${props.submission.id}`"
      :submission="props.submission"
      :contest-id="props.contestId"
    />

    <!-- Code Section -->
    <SubmissionCodeBlock v-if="props.submission.code" :code-markdown="codeMarkdown" />
  </div>
</template>
