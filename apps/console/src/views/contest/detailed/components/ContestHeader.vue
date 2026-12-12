<script setup lang="ts">
import { computed } from "vue";
import { Button } from "@ulticode/design-system/ui/button";
import ContestStatusBadge from "../../components/ContestStatusBadge.vue";
import { ArrowLeft } from "@lucide/vue";
import { useI18n } from "vue-i18n";
import type { ContestDetail } from "@/types/contest";

const props = defineProps<{
  contest: ContestDetail;
  start: string;
  end: string;
}>();

const { t } = useI18n();
const details = computed(
  () =>
    [
      [t("contest.detail.startTime"), props.start],
      [t("contest.detail.endsAt"), props.end],
      [
        t("contest.detail.duration"),
        `${props.contest.duration || 0} ${t("contest.time.min_short")}`,
      ],
      [t("contest.detail.participants"), props.contest.participantCount || 0],
      [
        t("contest.types.title"),
        props.contest.isRated
          ? t("contest.types.rated")
          : t("contest.types.unrated"),
      ],
    ] as const,
);
</script>

<template>
  <header class="space-y-2 [overflow-wrap:anywhere]">
    <Button
      variant="ghost"
      size="sm"
      class="-ml-3 gap-2 text-muted-foreground"
      @click="$router.push({ name: 'contest-list' })"
    >
      <ArrowLeft class="size-4" />
      {{ t("contest.detail.backToList") }}
    </Button>
    <div class="flex flex-wrap items-center gap-x-3 gap-y-1">
      <h1 class="text-2xl font-bold tracking-tight">{{ contest.title }}</h1>
      <ContestStatusBadge :status="contest.status" />
    </div>
    <p
      v-if="contest.description"
      class="text-sm leading-relaxed text-muted-foreground"
    >
      {{ contest.description }}
    </p>
    <dl class="flex flex-wrap gap-x-5 gap-y-1 text-sm tabular-nums">
      <div
        v-for="[label, value] in details"
        :key="label"
        class="flex flex-wrap gap-x-2"
      >
        <dt class="text-muted-foreground">{{ label }}</dt>
        <dd class="font-medium">{{ value }}</dd>
      </div>
    </dl>
  </header>
</template>
