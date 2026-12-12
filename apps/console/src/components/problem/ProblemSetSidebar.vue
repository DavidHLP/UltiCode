<script setup lang="ts">
import { Button } from "@ulticode/design-system/ui/button";

import { useAuthStore } from "@/stores/auth";
import { Calendar } from "@ulticode/design-system/ui/calendar";
import {
  type DateValue,
  getLocalTimeZone,
  today,
} from "@internationalized/date";
import { type Ref, ref, onMounted, computed } from "vue";
import { Trophy, ChevronDown, ChevronUp } from "@lucide/vue";
import { fetchDailyActivity } from "@/api/submission";
import { useI18n } from "vue-i18n";
import { RouterLink } from "vue-router";
import { fetchRandomProblem } from "@/api/problem";
import type { Problem } from "@/types/problem";

const date = ref(today(getLocalTimeZone())) as Ref<DateValue>;
const completedDates = ref<string[]>([]);
const isCollapsed = ref(true);
const dailyProblem = ref<Problem | null>(null);

const toggleCollapse = () => {
  isCollapsed.value = !isCollapsed.value;
};

const getLocalDateString = (d: Date) => {
  const year = d.getFullYear();
  const month = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
};

const weeklyDays = computed(() => {
  const list: {
    dateStr: string;
    dayName: string;
    dayNum: number;
    isCompleted: boolean;
    isToday: boolean;
  }[] = [];
  const tz = getLocalTimeZone();
  const todayVal = today(tz);

  for (let i = 6; i >= 0; i--) {
    const d = new Date();
    d.setDate(d.getDate() - i);
    const dateStr = getLocalDateString(d);

    const dayName = new Intl.DateTimeFormat(locale.value, {
      weekday: "short",
    }).format(d);

    list.push({
      dateStr,
      dayName,
      dayNum: d.getDate(),
      isCompleted: completedDates.value.includes(dateStr),
      isToday: dateStr === todayVal.toString(),
    });
  }
  return list;
});

const { t, locale } = useI18n();
onMounted(async () => {
  try {
    dailyProblem.value = await fetchRandomProblem();
  } catch {
    dailyProblem.value = null;
  }

  if (useAuthStore().isAuthenticated) {
    try {
      const year = new Date().getFullYear();
      completedDates.value = await fetchDailyActivity(year);
    } catch {
      // Ignore background activity fetch failure on initial load
    }
  }
});
</script>

<template>
  <aside
    class="rounded-xl border bg-card px-3 py-2 text-sm text-card-foreground"
  >
    <div class="flex flex-wrap items-center gap-x-4 gap-y-1">
      <div class="flex items-center gap-2 font-semibold">
        <Trophy class="size-4 text-status-warning-mark" />
        {{ t("problem.sidebar.dailyChallenge") }}
      </div>
      <div
        v-if="dailyProblem"
        class="order-last flex w-full min-w-0 items-center gap-1.5 @xl/problemset:order-none @xl/problemset:w-auto @xl/problemset:flex-1"
      >
        <span class="shrink-0 text-muted-foreground">{{
          t("problem.sidebar.todayProblem", { id: dailyProblem.id })
        }}</span>
        <RouterLink
          :to="`/problems/${dailyProblem.slug || dailyProblem.id}`"
          :title="dailyProblem.title"
          class="truncate font-semibold text-primary hover:underline focus-visible:underline"
        >
          {{ dailyProblem.title }}
        </RouterLink>
        <span class="shrink-0 text-xs text-muted-foreground"
          >({{
            t(`problem.difficulty.${dailyProblem.difficulty.toLowerCase()}`)
          }})</span
        >
      </div>
      <Button
        variant="ghost"
        size="sm"
        class="ml-auto tabular-nums"
        :aria-label="t('problem.sidebar.toggleCalendar')"
        :aria-expanded="!isCollapsed"
        @click="toggleCollapse"
      >
        {{ t("problem.sidebar.completed") }}
        <strong>{{ completedDates.length }}</strong>
        {{ t("problem.sidebar.daysUnit", completedDates.length) }}
        <ChevronDown v-if="isCollapsed" />
        <ChevronUp v-else />
      </Button>
    </div>
    <div v-show="!isCollapsed" class="mt-2 border-t pt-3">
      <!-- Mobile Week View (visible only on mobile/narrow viewports) -->
      <div
        class="@xl/problemset:hidden w-full flex items-center justify-between gap-1.5 py-1"
      >
        <div
          v-for="day in weeklyDays"
          :key="day.dateStr"
          class="flex flex-1 flex-col items-center rounded-md border px-0.5 py-1"
          :class="
            day.isToday
              ? 'border-primary bg-primary/10 text-primary'
              : day.isCompleted
                ? 'border-status-warning-mark/45 bg-status-warning-surface text-foreground'
                : 'border-border/30 bg-muted/10 text-muted-foreground/70'
          "
        >
          <span class="mb-1 rounded-sm text-xs text-foreground font-mono">
            {{ day.dayName }}
          </span>
          <span
            class="flex h-6 w-6 items-center justify-center rounded-md text-xs font-mono font-bold"
            :class="day.isToday ? 'text-primary font-extrabold' : ''"
          >
            {{ day.dayNum }}
          </span>
          <!-- Completed indicator dot -->
          <div
            class="mt-1 h-1.5 w-1.5 rounded-full"
            :class="
              day.isCompleted
                ? 'bg-status-warning-mark shadow-[0_0_4px_var(--status-warning-mark)]'
                : 'bg-transparent'
            "
          ></div>
        </div>
      </div>

      <!-- Desktop Calendar (visible only on desktop/tablets) -->
      <Calendar
        v-model="date"
        :locale="locale"
        class="hidden @xl/problemset:block mx-auto w-full max-w-xs p-0 [&_[data-slot=calendar-grid]]:w-full [&_[data-slot=calendar-grid]]:table-fixed [&_[data-slot=calendar-grid-row]]:w-full [&_[data-slot=calendar-head-cell]]:min-w-0 [&_[data-slot=calendar-head-cell]]:flex-1 [&_[data-slot=calendar-cell]]:min-w-0 [&_[data-slot=calendar-cell]]:flex-1 [&_[data-slot=calendar-cell-trigger]]:!h-auto [&_[data-slot=calendar-cell-trigger]]:!w-full [&_[data-slot=calendar-cell-trigger]]:aspect-square"
        :completed-dates="completedDates"
      />
    </div>
  </aside>
</template>
