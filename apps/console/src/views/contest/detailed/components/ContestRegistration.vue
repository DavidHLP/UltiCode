<script setup lang="ts">
import { Button } from "@ulticode/design-system/ui/button";
import { Users, Trophy, PlayCircle } from "@lucide/vue";
import { useI18n } from "vue-i18n";
import type { ContestDetail } from "@/types/contest";

defineProps<{
  contest: ContestDetail;
  statusCardClass: string;
  statusLabel: string;
  statusCountdown: string;
  statusHint: string;
  statusProgress: number;
  isRegistered: boolean;
  registering: boolean;
  startingVirtual: boolean;
  virtualSessionActive: boolean;
}>();

const emit = defineEmits<{
  (e: "register"): void;
  (e: "unregister"): void;
  (e: "startVirtual"): void;
  (e: "scrollToProblems"): void;
  (e: "scrollToRanking"): void;
}>();

const { t } = useI18n();
</script>

<template>
  <section
    class="rounded-lg border bg-card px-4 py-3 text-card-foreground"
    :class="[
      statusCardClass,
      contest.status === 'RUNNING'
        ? 'sticky top-[var(--uc-app-header-height)] z-20'
        : 'relative',
    ]"
    :aria-label="t('contest.detail.contestStatus')"
  >
    <div class="flex flex-wrap items-center justify-between gap-3">
      <div class="flex flex-wrap items-center gap-x-4 gap-y-1">
        <div class="flex flex-wrap items-baseline gap-x-2">
          <span class="text-sm font-medium">{{ statusLabel }}</span>
          <span
            v-if="contest.status !== 'FINISHED'"
            role="timer"
            :aria-label="statusLabel"
            class="font-mono text-2xl font-bold tabular-nums text-primary"
          >
            {{ statusCountdown }}
          </span>
          <span v-else class="text-sm">{{ statusCountdown }}</span>
        </div>
        <span class="text-sm text-muted-foreground">{{ statusHint }}</span>
      </div>
      <div class="flex flex-wrap gap-2">
        <!-- UPCOMING Actions -->
        <template v-if="contest.status === 'UPCOMING'">
          <Button
            v-if="!isRegistered"
            class="gap-2"
            :disabled="registering"
            @click="emit('register')"
          >
            <Users class="h-4 w-4" />
            {{
              registering
                ? t("contest.detail.registering")
                : t("contest.detail.register")
            }}
          </Button>
          <Button
            v-else
            variant="outline"
            class="gap-2"
            :disabled="registering"
            @click="emit('unregister')"
          >
            <Users class="h-4 w-4" />
            {{
              registering
                ? t("contest.detail.unregistering")
                : t("contest.detail.unregister")
            }}
          </Button>
        </template>

        <!-- RUNNING Actions -->
        <template v-else-if="contest.status === 'RUNNING'">
          <Button class="gap-2" @click="emit('scrollToProblems')">
            <PlayCircle class="h-4 w-4" />
            {{ t("contest.detail.enterContest") }}
          </Button>
          <Button
            variant="outline"
            class="gap-2"
            @click="emit('scrollToRanking')"
          >
            <Trophy class="h-4 w-4" />
            {{ t("contest.detail.liveRanking") }}
          </Button>
        </template>

        <!-- FINISHED Actions -->
        <template v-else-if="contest.status === 'FINISHED'">
          <Button
            v-if="!virtualSessionActive"
            class="gap-2"
            :disabled="startingVirtual"
            @click="emit('startVirtual')"
          >
            <PlayCircle class="h-4 w-4" />
            {{
              startingVirtual
                ? t("contest.detail.starting")
                : t("contest.virtual.start")
            }}
          </Button>
          <Button v-else variant="outline" class="gap-2" disabled>
            <PlayCircle class="h-4 w-4" />
            {{ t("contest.virtual.active") }}
          </Button>
        </template>
      </div>
    </div>
    <div
      v-if="contest.status === 'RUNNING'"
      class="absolute inset-x-0 bottom-0 h-1 overflow-hidden rounded-b-lg bg-muted"
    >
      <div
        class="h-full bg-primary"
        :style="{ width: statusProgress + '%' }"
      ></div>
    </div>
  </section>
</template>
