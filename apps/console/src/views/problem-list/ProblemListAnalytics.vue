<script setup lang="ts">
import { computed, ref } from "vue";
import type { Problem } from "@/types/problem";
import { Button } from "@ulticode/design-system/ui/button";
import { ChevronDown } from "@lucide/vue";
import { Progress } from "@ulticode/design-system/ui/progress";
import { useI18n } from "vue-i18n";

interface Props {
  problems: Problem[];
}

const props = defineProps<Props>();
const { t } = useI18n();

const showDifficulty = ref(false);
const statusDistribution = computed(() => {
  const derived = props.problems.reduce(
    (acc, problem) => {
      const status = problem.status || "todo";
      if (status === "solved") acc.solved += 1;
      else if (status === "attempted") acc.attempted += 1;
      else acc.todo += 1;
      return acc;
    },
    { solved: 0, attempted: 0, todo: 0 },
  );
  return [
    {
      label: t("problem.status.solved"),
      value: derived.solved,
      color: "bg-status-success-mark",
    },
    {
      label: t("problem.status.attempted"),
      value: derived.attempted,
      color: "bg-status-warning-mark",
    },
    {
      label: t("problem.status.todo"),
      value: derived.todo,
      color: "bg-muted-foreground",
    },
  ];
});

const difficultyStats = computed(() => {
  const buckets = ["EASY", "MEDIUM", "HARD"] as const;
  return buckets.map((difficulty) => {
    const total = props.problems.filter(
      (p) => p.difficulty === difficulty,
    ).length;
    const solved = props.problems.filter(
      (p) => p.difficulty === difficulty && p.status === "solved",
    ).length;
    const percentage = total > 0 ? (solved / total) * 100 : 0;

    // Determine color class based on difficulty
    let colorClass = "bg-chart-easy";
    if (difficulty === "MEDIUM") colorClass = "bg-chart-medium";
    if (difficulty === "HARD") colorClass = "bg-chart-hard";

    return {
      difficulty,
      label: t(`problem.difficulty.${difficulty.toLowerCase()}`),
      total,
      solved,
      percentage,
      colorClass,
    };
  });
});

const progressPercentage = computed(() => {
  const total = props.problems.length;
  if (total === 0) return 0;
  const solved = props.problems.filter((p) => p.status === "solved").length;
  return Math.round((solved / total) * 100);
});
</script>

<template>
  <section
    class="rounded-xl border bg-card px-4 py-2 text-sm tabular-nums text-card-foreground"
  >
    <div class="flex flex-wrap items-center gap-x-5 gap-y-2">
      <div class="flex flex-1 items-center gap-3">
        <span class="whitespace-nowrap font-medium">{{
          t("problem.problemList.analytics.progress")
        }}</span>
        <Progress
          :model-value="progressPercentage"
          :aria-label="t('problem.problemList.analytics.overallCompletion')"
          class="h-2 min-w-16"
        />
        <strong>{{ progressPercentage }}%</strong>
      </div>
      <dl
        class="order-last flex w-full flex-wrap justify-between gap-x-4 gap-y-1 @xl/list:order-none @xl/list:w-auto"
      >
        <div
          v-for="item in statusDistribution"
          :key="item.label"
          class="flex items-center gap-1.5"
        >
          <dt class="flex items-center gap-1.5 text-muted-foreground">
            <span class="size-2 rounded-full" :class="item.color" />
            {{ item.label }}
          </dt>
          <dd class="font-semibold">{{ item.value }}</dd>
        </div>
      </dl>
      <Button
        variant="ghost"
        size="sm"
        :aria-expanded="showDifficulty"
        @click="showDifficulty = !showDifficulty"
      >
        {{ t("problem.problemList.analytics.difficulty") }}
        <ChevronDown :class="{ 'rotate-180': showDifficulty }" />
      </Button>
    </div>
    <div
      v-if="showDifficulty"
      class="mt-2 grid gap-4 border-t py-3 @md/list:grid-cols-3"
    >
      <div
        v-for="stat in difficultyStats"
        :key="stat.difficulty"
        class="space-y-1.5"
      >
        <div class="flex justify-between text-sm font-medium">
          <span
            :class="{
              'text-chart-easy': stat.difficulty === 'EASY',
              'text-chart-medium': stat.difficulty === 'MEDIUM',
              'text-chart-hard': stat.difficulty === 'HARD',
            }"
            >{{ stat.label }}</span
          >
          <span class="text-muted-foreground">
            <span class="text-foreground">{{ stat.solved }}</span> /
            {{ stat.total }}
          </span>
        </div>
        <Progress
          :model-value="stat.percentage"
          :aria-label="stat.label"
          class="h-1.5"
          :indicator-class="stat.colorClass"
        />
      </div>
    </div>
  </section>
</template>
