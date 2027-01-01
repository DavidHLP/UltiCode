<script setup lang="ts">
import { computed, shallowRef } from "vue";
import { useI18n } from "vue-i18n";
import {
  Tooltip,
  TooltipContent,
  TooltipProvider,
  TooltipTrigger,
} from "@ulticode/design-system/ui/tooltip";

import type { HeatmapPoint } from "@/types/userStats";

const props = defineProps<{ data: HeatmapPoint[] }>();
const { t, locale } = useI18n();

const weekdays = computed(() => {
  const format = new Intl.DateTimeFormat(locale.value, {
    weekday: "short",
    timeZone: "UTC",
  });
  return [0, 2, 4, 6].map((day) => ({
    label: format.format(Date.UTC(2024, 0, 7 + day)),
    row: day + 2,
  }));
});

const days = computed(() => {
  const levels = new Map(props.data.map(({ date, level }) => [date, level]));
  const labels = [
    t("personal.dashboard.heatmap.noActivity"),
    t("personal.dashboard.heatmap.levelOne"),
    t("personal.dashboard.heatmap.levelTwo"),
    t("personal.dashboard.heatmap.levelThree"),
    t("personal.dashboard.heatmap.levelFour"),
  ];
  const month = new Intl.DateTimeFormat(locale.value, { month: "short" });
  const today = new Date();
  const start = new Date(today);
  start.setDate(start.getDate() - 364);

  return Array.from({ length: 365 }, (_, index) => {
    const day = new Date(start);
    day.setDate(start.getDate() + index);
    const date = [
      day.getFullYear(),
      String(day.getMonth() + 1).padStart(2, "0"),
      String(day.getDate()).padStart(2, "0"),
    ].join("-");
    const level = levels.get(date) ?? 0;
    const week = Math.floor((index + start.getDay()) / 7) + 1;
    return {
      date,
      level,
      week,
      row: day.getDay() + 2,
      month: day.getDate() === 1 && week <= 51 ? month.format(day) : "",
      label: `${date} · ${labels[level] ?? labels[0]}`,
    };
  });
});

const hovered = shallowRef<HTMLTimeElement>();
const tooltipLabel = computed(() => {
  const date = hovered.value?.dateTime;
  return date && days.value.find((day) => day.date === date)?.label;
});

function onPointerOver({ pointerType, target }: PointerEvent) {
  hovered.value =
    pointerType !== "touch" && target instanceof HTMLTimeElement
      ? target
      : undefined;
}

// Activity magnitude uses a single semantic ramp in both color modes.
const getColorClass = (level: number) => {
  switch (level) {
    case 1:
      return "bg-[color-mix(in_oklch,var(--status-success-mark)_20%,transparent)] dark:bg-[color-mix(in_oklch,var(--status-success-mark)_30%,transparent)]";
    case 2:
      return "bg-[color-mix(in_oklch,var(--status-success-mark)_40%,transparent)] dark:bg-[color-mix(in_oklch,var(--status-success-mark)_50%,transparent)]";
    case 3:
      return "bg-[color-mix(in_oklch,var(--status-success-mark)_60%,transparent)] dark:bg-[color-mix(in_oklch,var(--status-success-mark)_60%,transparent)]";
    case 4:
      return "bg-[color-mix(in_oklch,var(--status-success-mark)_80%,transparent)] dark:bg-[color-mix(in_oklch,var(--status-success-mark)_100%,transparent)]";
    default:
      return "bg-[color-mix(in_oklch,var(--card)_85%,var(--foreground))] dark:bg-[color-mix(in_oklch,var(--card)_40%,var(--foreground))]";
  }
};
</script>

<template>
  <div class="space-y-2">
    <!-- Anchor an overflowing year at its recent edge, keeping the calendar chronological. -->
    <div
      dir="rtl"
      role="region"
      tabindex="0"
      :aria-label="t('personal.profile.heatmapTitle')"
      class="overflow-x-auto rounded-sm focus-visible:outline-2 focus-visible:outline-ring"
    >
      <TooltipProvider>
        <Tooltip
          :open="!!tooltipLabel"
          @update:open="!$event && (hovered = undefined)"
        >
          <TooltipTrigger as-child :reference="hovered">
            <div
              dir="ltr"
              @pointerover="onPointerOver"
              class="grid min-w-[36rem] grid-cols-[auto_repeat(53,minmax(0,1fr))] gap-[3px] pb-1"
            >
              <span
                v-for="weekday in weekdays"
                :key="weekday.row"
                class="sticky left-0 z-10 col-start-1 bg-card pr-1 text-xs leading-none text-muted-foreground"
                :style="{ gridRow: weekday.row }"
                >{{ weekday.label }}</span
              >
              <template v-for="day in days" :key="day.date">
                <span
                  v-if="day.month"
                  class="text-xs text-muted-foreground"
                  :style="{
                    gridColumn: day.week + 1 + ' / span 3',
                    gridRow: 1,
                  }"
                  >{{ day.month }}</span
                >
                <time
                  :datetime="day.date"
                  :aria-label="day.label"
                  class="block h-3 rounded-[3px] hover:ring-1 hover:ring-ring"
                  :class="getColorClass(day.level)"
                  :style="{ gridRow: day.row, gridColumn: day.week + 1 }"
                />
              </template>
            </div>
          </TooltipTrigger>
          <!-- Remount on label changes so Reka’s hidden description follows the visible text. -->
          <TooltipContent
            v-if="tooltipLabel"
            :key="tooltipLabel"
            :aria-label="tooltipLabel"
            >{{ tooltipLabel }}</TooltipContent
          >
        </Tooltip>
      </TooltipProvider>
    </div>
    <div
      class="flex flex-wrap items-center justify-between gap-2 text-xs text-muted-foreground"
    >
      <span class="tabular-nums"
        >{{ days[0]?.date }} – {{ days.at(-1)?.date }}</span
      >
      <div class="flex items-center gap-2 text-xs text-muted-foreground">
        <span>{{ t("common.labels.less") }}</span>
        <div class="flex gap-[2px]">
          <div
            class="h-3 w-3 rounded-[3px] bg-[color-mix(in_oklch,var(--card)_85%,var(--foreground))] dark:bg-[color-mix(in_oklch,var(--card)_40%,var(--foreground))]"
          ></div>
          <div
            class="h-3 w-3 rounded-[3px] bg-[color-mix(in_oklch,var(--status-success-mark)_20%,transparent)] dark:bg-[color-mix(in_oklch,var(--status-success-mark)_30%,transparent)]"
          ></div>
          <div
            class="h-3 w-3 rounded-[3px] bg-[color-mix(in_oklch,var(--status-success-mark)_40%,transparent)] dark:bg-[color-mix(in_oklch,var(--status-success-mark)_50%,transparent)]"
          ></div>
          <div
            class="h-3 w-3 rounded-[3px] bg-[color-mix(in_oklch,var(--status-success-mark)_60%,transparent)] dark:bg-[color-mix(in_oklch,var(--status-success-mark)_60%,transparent)]"
          ></div>
          <div
            class="h-3 w-3 rounded-[3px] bg-[color-mix(in_oklch,var(--status-success-mark)_80%,transparent)] dark:bg-[color-mix(in_oklch,var(--status-success-mark)_100%,transparent)]"
          ></div>
        </div>
        <span>{{ t("common.labels.more") }}</span>
      </div>
    </div>
  </div>
</template>
