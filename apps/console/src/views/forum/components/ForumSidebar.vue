<script setup lang="ts">
import type {
  ForumCommunity,
  ForumCommunityRule,
  ForumCommunityLink,
} from "@/types/forum";
import { useI18n } from "vue-i18n";

defineProps<{
  community: ForumCommunity;
  rules?: ForumCommunityRule[];
  links?: ForumCommunityLink[];
}>();

const { t } = useI18n();
</script>

<template>
  <aside class="min-w-0 [overflow-wrap:anywhere]">
    <!-- Community Info (when viewing specific community) -->
    <div
      class="rounded-xl border bg-card text-card-foreground overflow-hidden shadow-sm"
    >
      <div
        class="px-4 pt-4 font-semibold"
        :style="{
          borderLeftColor: community.color || 'var(--status-special-mark)',
          borderLeftWidth: '4px',
        }"
      >
        {{ t("forum.sidebar.aboutCommunityPrefix") }} {{ community.name }}
      </div>
      <div class="p-4 text-sm">
        <p class="text-muted-foreground">{{ community.description }}</p>

        <!-- Stats -->
        <div class="mt-4 space-y-2">
          <div class="flex justify-between text-xs font-mono">
            <span class="text-muted-foreground">{{
              t("forum.sidebar.members")
            }}</span>
            <span class="font-bold tabular-nums text-foreground">{{
              community.members?.toLocaleString()
            }}</span>
          </div>
          <div class="flex justify-between text-xs font-mono">
            <span class="text-muted-foreground">{{
              t("forum.sidebar.online")
            }}</span>
            <span class="font-bold tabular-nums text-foreground">{{
              community.online?.toLocaleString()
            }}</span>
          </div>
          <div
            v-if="community.postsToday"
            class="flex justify-between text-xs font-mono"
          >
            <span class="text-muted-foreground">{{
              t("forum.sidebar.postsToday")
            }}</span>
            <span class="font-bold tabular-nums text-foreground">{{
              community.postsToday
            }}</span>
          </div>
          <div
            v-if="community.postsWeek"
            class="flex justify-between text-xs font-mono"
          >
            <span class="text-muted-foreground">{{
              t("forum.sidebar.postsWeek")
            }}</span>
            <span class="font-bold tabular-nums text-foreground">{{
              community.postsWeek
            }}</span>
          </div>
        </div>

        <!-- Rules -->
        <div
          v-if="rules && rules.length > 0"
          class="mt-4 border-t border-input/40 pt-4"
        >
          <h3
            class="mb-2 text-xs font-black uppercase tracking-widest text-foreground font-mono"
          >
            {{ t("forum.sidebar.communityRules") }}
          </h3>
          <ol class="space-y-2 text-xs">
            <li v-for="rule in rules" :key="rule.id">
              <strong class="font-mono font-bold text-foreground"
                >{{ rule.sortOrder }}. {{ rule.title }}</strong
              >
              <p class="text-muted-foreground mt-0.5">{{ rule.body }}</p>
            </li>
          </ol>
        </div>

        <!-- Links -->
        <div
          v-if="links && links.length > 0"
          class="mt-4 border-t border-input/40 pt-4"
        >
          <h3
            class="mb-2 text-xs font-black uppercase tracking-widest text-foreground font-mono"
          >
            {{ t("forum.sidebar.resources") }}
          </h3>
          <ul class="space-y-1 text-xs">
            <li v-for="link in links" :key="link.id">
              <a
                :href="link.url"
                target="_blank"
                rel="noopener noreferrer"
                class="text-primary hover:underline flex items-center gap-1 font-mono"
              >
                <span>{{ link.label }}</span>
              </a>
            </li>
          </ul>
        </div>
      </div>
    </div>
  </aside>
</template>
