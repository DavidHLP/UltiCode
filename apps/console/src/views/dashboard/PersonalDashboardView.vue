<script setup lang="ts">
import { computed, onMounted } from "vue";
import { useI18n } from "vue-i18n";
import { RouterLink } from "vue-router";
import { Button } from "@ulticode/design-system/ui/button";
import { Skeleton } from "@ulticode/design-system/ui/skeleton";
import { Progress } from "@ulticode/design-system/ui/progress";
import RetryButton from "@/components/common/loading/RetryButton.vue";
import { useUserStatsStore } from "@/stores/userStats";
import ActivityHeatmap from "@/views/personal/components/ActivityHeatmap.vue";
import SkillRadarChart from "@/views/personal/components/SkillRadarChart.vue";
import SubmissionHistoryChart from "@/views/personal/components/SubmissionHistoryChart.vue";
import LearningProgressChart from "@/views/personal/components/LearningProgressChart.vue";

const { t } = useI18n();
const store = useUserStatsStore();
const difficulties = computed(() => [
  {
    label: t("personal.stats.easy"),
    progress: store.easyProgress,
    color: "bg-status-success-mark",
  },
  {
    label: t("personal.stats.medium"),
    progress: store.mediumProgress,
    color: "bg-status-warning-mark",
  },
  {
    label: t("personal.stats.hard"),
    progress: store.hardProgress,
    color: "bg-status-error-mark",
  },
]);

onMounted(() => store.initialize());
</script>

<template>
  <div class="mx-auto w-full max-w-7xl space-y-4">
    <header class="flex flex-wrap items-center justify-between gap-2">
      <h1 class="text-2xl font-bold tracking-tight">
        {{ t("personal.dashboard.title") }}
      </h1>
      <Button variant="outline" size="sm" as-child>
        <RouterLink to="/personal">{{
          t("personal.profile.title")
        }}</RouterLink>
      </Button>
    </header>

    <div
      v-if="store.error"
      role="alert"
      class="flex flex-wrap items-center gap-3 rounded-lg border p-3 text-sm"
    >
      {{ t("personal.dashboard.loadError") }}
      <RetryButton
        size="sm"
        :retrying="store.loading"
        @retry="store.initialize()"
      />
    </div>

    <section class="min-w-0 rounded-lg border bg-card px-4 sm:px-5">
      <Skeleton v-if="store.loading && !store.stats" class="my-4 h-16" />
      <dl
        v-else
        class="grid grid-cols-2 gap-4 py-4 text-sm text-muted-foreground sm:grid-cols-4 [&_dd]:mt-1 [&_dd]:text-xl [&_dd]:font-semibold [&_dd]:tabular-nums [&_dd]:text-foreground"
      >
        <div>
          <dt>{{ t("personal.dashboard.stats.problemsSolved") }}</dt>
          <dd>
            {{ store.stats ? store.totalProgress.count : "—" }}
            <span
              v-if="store.stats"
              class="text-sm font-normal text-muted-foreground"
              >/ {{ store.totalProgress.total }}</span
            >
          </dd>
        </div>
        <div>
          <dt>{{ t("personal.profile.streak") }}</dt>
          <dd>
            {{ store.stats?.streak ?? "—" }}
            <span
              v-if="store.stats"
              class="text-sm font-normal text-muted-foreground"
              >{{ t("personal.dashboard.stats.days") }}</span
            >
          </dd>
        </div>
        <div>
          <dt>{{ t("personal.dashboard.stats.completion") }}</dt>
          <dd>
            {{ store.stats ? store.totalProgress.percentage + "%" : "—" }}
          </dd>
        </div>
        <div>
          <dt>{{ t("personal.dashboard.stats.skillsMastered") }}</dt>
          <dd>{{ store.skills?.skills.length ?? "—" }}</dd>
        </div>
      </dl>
      <div v-if="store.stats || store.loading" class="border-t py-4">
        <h2 class="mb-3 text-base font-semibold">
          {{ t("personal.profile.heatmapTitle") }}
        </h2>
        <ActivityHeatmap v-if="store.stats" :data="store.stats.heatmap" />
        <Skeleton v-else-if="store.loading" class="h-36" />
      </div>
    </section>

    <div class="grid gap-4 lg:grid-cols-2">
      <section
        v-if="store.stats || store.loading"
        class="min-w-0 rounded-lg border bg-card p-4 sm:p-5"
      >
        <h2 class="text-base font-semibold">
          {{ t("personal.dashboard.progress.title") }}
        </h2>
        <div v-if="store.stats" class="mt-5 space-y-6">
          <div
            v-for="{ label, progress, color } in difficulties"
            :key="label"
            class="space-y-2"
          >
            <div class="flex justify-between gap-2 text-sm">
              <span>{{ label }}</span>
              <span class="tabular-nums text-muted-foreground"
                >{{ progress.count }} / {{ progress.total }}</span
              >
            </div>
            <Progress
              :aria-label="label"
              :model-value="progress.percentage"
              class="h-2"
              :indicator-class="color"
            />
          </div>
        </div>
        <Skeleton v-else-if="store.loading" class="mt-4 h-44" />
      </section>
      <section
        v-if="store.skills || store.loading"
        class="min-w-0 rounded-lg border bg-card p-4 sm:p-5"
      >
        <h2 class="text-base font-semibold">
          {{ t("personal.skills.title") }}
        </h2>
        <SkillRadarChart v-if="store.skills" :skills="store.skills.skills" />
        <Skeleton v-else-if="store.loading" class="mt-4 h-44" />
      </section>
      <section class="min-w-0 rounded-lg border bg-card p-4 sm:p-5">
        <h2 class="text-base font-semibold">
          {{ t("personal.history.title") }}
        </h2>
        <p class="mb-3 text-sm text-muted-foreground">
          {{ t("personal.history.subtitle") }}
        </p>
        <SubmissionHistoryChart />
      </section>
      <section class="min-w-0 rounded-lg border bg-card p-4 sm:p-5">
        <h2 class="text-base font-semibold">
          {{ t("personal.learning.title") }}
        </h2>
        <p class="mb-3 text-sm text-muted-foreground">
          {{ t("personal.learning.subtitle") }}
        </p>
        <LearningProgressChart />
      </section>
    </div>
  </div>
</template>
