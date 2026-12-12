<script setup lang="ts">
import { Badge } from "@ulticode/design-system/ui/badge";
import { Button } from "@ulticode/design-system/ui/button";
import { ChevronRight } from "@lucide/vue";
import { RouterLink } from "vue-router";
import { useI18n } from "vue-i18n";
import { getStatusLabelI18nKey } from "@ulticode/submission-status";
import { formatDate } from "@/utils/datetime";
import type { SubmissionRecord } from "@/types/submission";

defineProps<{ submissions: SubmissionRecord[] }>();

const { t, locale } = useI18n();

function getSubmissionLabel(status: string) {
  const key = getStatusLabelI18nKey(status);
  return key ? t(key) : status;
}
</script>

<template>
  <section>
    <div class="mb-3 flex flex-wrap items-center justify-between gap-2">
      <h2 class="text-lg font-semibold">
        {{ t("personal.profile.recentActivity") }}
      </h2>
      <Button variant="ghost" size="sm" as-child>
        <RouterLink to="/personal/submissions">
          {{ t("personal.profile.viewAllSubmissions") }}
          <ChevronRight class="size-4" />
        </RouterLink>
      </Button>
    </div>
    <ul v-if="submissions.length" class="divide-y rounded-lg border bg-card">
      <li
        v-for="item in submissions.slice(0, 5)"
        :key="item.id"
        class="flex flex-wrap items-center gap-x-4 gap-y-1 px-4 py-3 text-sm"
      >
        <div class="min-w-0 flex-1 basis-44 [overflow-wrap:anywhere]">
          <RouterLink
            v-if="item.problem?.slug"
            :to="{
              name: 'problem-detail',
              params: { slug: item.problem.slug },
            }"
            class="font-medium hover:underline underline-offset-4"
          >
            {{ item.problem.title }}
          </RouterLink>
          <span v-else>{{
            item.problem?.title || t("personal.submissions.problem")
          }}</span>
        </div>
        <Badge
          variant="outline"
          :class="{
            'border-status-success-mark/50 bg-status-success-surface':
              item.status === 'Accepted',
          }"
        >
          {{ getSubmissionLabel(item.status) }}
        </Badge>
        <time
          class="basis-full text-xs tabular-nums text-muted-foreground sm:basis-auto sm:min-w-28 sm:text-end"
          :datetime="item.created_at"
        >
          {{ formatDate(item.created_at, locale) }}
        </time>
      </li>
    </ul>
    <p
      v-else
      class="rounded-lg border border-dashed py-10 text-center text-sm text-muted-foreground"
    >
      {{ t("personal.submissions.noSubmissions") }}
    </p>
  </section>
</template>
