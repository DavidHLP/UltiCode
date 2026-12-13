<script setup lang="ts">
import { ref, computed, onMounted } from "vue";
import { storeToRefs } from "pinia";
import { useRoute } from "vue-router";
import { useContestDetailStore } from "@/stores/contestDetail";
import { useVirtualContestStore } from "@/stores/virtualContest";
import { fetchContestProblemSubmissions } from "@/api/contest";
import { useAuthStore } from "@/stores/auth";
import type { ContestProblemSummary } from "@/types/contest";
import { Button } from "@ulticode/design-system/ui/button";
import {
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
} from "@ulticode/design-system/ui/tabs";
import {
  Collapsible,
  CollapsibleContent,
  CollapsibleTrigger,
} from "@ulticode/design-system/ui/collapsible";
import { toast } from "vue-sonner";
import { Trophy, ChevronDown } from "@lucide/vue";
import { useI18n } from "vue-i18n";
import VirtualContestTimer from "../components/VirtualContestTimer.vue";
import ContestHeader from "./components/ContestHeader.vue";
import ContestRegistration from "./components/ContestRegistration.vue";
import ContestProblemList from "./components/ContestProblemList.vue";
import ContestRankingTable from "./components/ContestRankingTable.vue";
import { useContestStatus } from "./composables/useContestStatus";
import { useContestRankings } from "./composables/useContestRankings";

const route = useRoute();
const contestStore = useContestDetailStore();
const virtualStore = useVirtualContestStore();
const { t } = useI18n();
const contestId = route.params.slug as string;

const contest = computed(() => contestStore.currentContest);
const loading = computed(() => contestStore.loading);
const registering = ref(false);
const startingVirtual = ref(false);
// `contestProblems` is hoisted into the store (see stores/contestDetail.ts) so
// the problem page can read it without a parallel fetch. We mirror it
// here as a local ref for the existing `ContestProblemList` prop
// contract — reading from the store means the same data is reused
// across the contest detail view and the problem page in one round trip.
//
// The map is keyed by the URL-stable form (`route.params.slug`) which
// matches what `ContestProblemList.problemLink` puts in the `?contestId=`
// query, so the problem page's `useContestProblemContext` can read
// the same entry without re-fetching.
const { contestProblems: contestProblemsMap } = storeToRefs(contestStore);
const contestProblems = computed<ContestProblemSummary[]>(
  () => contestProblemsMap.value.get(contestId) ?? [],
);

const isRegistered = computed(() => contestStore.isRegistered(contestId));
// R10.6 / anti-cheat: 虚拟赛是「对某场赛的个人重放」，存在与否是 contest-scoped
// 的。store 的 virtualSession 是单例 ref（在 store loadVirtualSession(contestId)
// 完成时被覆盖为当前场次的 session），如果不显式校验 contestId，父组件会
// 在切到另一场赛但旧 session 尚未被清掉的窗口期里误报 active，导致
// ContestProblemList 给题目链接挂上 ?contestId=，反之亦然（用户在 A 场 active
// session 时进 B 场赛详情，B 场被误判为 active）。
// store 的 isInVirtualContest 只负责归一化 status 字面量（"started" /
// "IN_PROGRESS" / isActive 布尔），避免在此重复硬编码。
//
// ⚠️ R10.6.1 / H2: 必须用 `contest.value?.id`（数据库主键）而不是 `contestId`
//（URL slug）。两者看起来是同一类东西但语义不同：
//   - route.params.slug       = "linked-list-special"        （URL 路径，路由参数）
//   - contest.value.id        = "contest-upcoming-002"        （数据库主键）
//   - session.contestId       = "contest-upcoming-002"        （后端存的是主键，见
//                                  ContestSchedulerServiceImpl.getVirtualSession）
// 后端 `resolveContestId(slug)` 在 controller 层把 URL 解析成主键再查 DB，
// 但 API 响应里返回的 contestId 已经是主键，不是 slug。前两版 v10.6 / v10.6
// fix 都用 slug 比对，导致 active virtual session 永远被判 false，`?contestId=`
// 永远挂不上，Solutions tab 在虚拟赛进行中全程可见。
const virtualSessionActive = computed(
  () =>
    virtualStore.isInVirtualContest &&
    virtualStore.virtualSession?.contestId === contest.value?.id,
);

const {
  statusCountdown,
  statusLabel,
  statusHint,
  statusProgress,
  statusCardClass,
  contestEndTime,
  formatDateTime,
  getDifficultyColor,
} = useContestStatus(contest, isRegistered);

const contestIdRef = computed(() => contestId);
const {
  rankings,
  page: rankingPage,
  totalPages: rankingTotalPages,
  loading: rankingsLoading,
  error: rankingsError,
  loadRankings,
  getCountryFlag,
} = useContestRankings(contestIdRef, contest);

const problemStatuses = ref<Record<number, "solved" | "attempted" | "todo">>(
  {},
);

async function loadProblemStatuses() {
  const authStore = useAuthStore();
  if (!authStore.isAuthenticated) return;

  const promises = contestProblems.value.map(async (prob) => {
    try {
      const submissions = await fetchContestProblemSubmissions(
        contestId,
        prob.problemId,
      );
      const isSolved = submissions.some((sub) => sub.status === "Accepted");
      const isAttempted = submissions.length > 0;
      problemStatuses.value[prob.problemId] = isSolved
        ? "solved"
        : isAttempted
          ? "attempted"
          : "todo";
    } catch (e) {
      console.error(
        `Failed to load submissions for problem ${prob.problemId}:`,
        e,
      );
      problemStatuses.value[prob.problemId] = "todo";
    }
  });

  await Promise.allSettled(promises);
}

onMounted(async () => {
  try {
    await contestStore.loadContestDetail(contestId);
    const [, problemsResult] = await Promise.allSettled([
      Promise.all([
        contestStore.loadParticipationStatus(contestId),
        virtualStore.loadVirtualSession(contestId),
      ]),
      // loadProblems is cached inside the store (see stores/contest.ts)
      // so the problem page can read the same list without a second
      // round trip. The local `contestProblems` computed mirrors the
      // store's entry by URL slug.
      contestStore.loadProblems(contestId),
    ]);
    if (problemsResult.status === "fulfilled") {
      await loadProblemStatuses();
    }
  } catch (err) {
    // Log error for debugging
    console.error("Failed to load contest details:", err);
    // Error handled by UI state - contest will be null and loading will be false
  }
});

async function handleRegister() {
  registering.value = true;
  try {
    await contestStore.registerForContest(contestId);
  } catch (error: unknown) {
    toast.error(
      getErrorMessage(error, t("contest.messages.registrationFailed")),
    );
  } finally {
    registering.value = false;
  }
}

async function handleUnregister() {
  registering.value = true;
  try {
    await contestStore.unregisterFromContest(contestId);
  } catch (error: unknown) {
    toast.error(
      getErrorMessage(error, t("contest.detail.unregistrationFailed")),
    );
  } finally {
    registering.value = false;
  }
}

async function handleStartVirtual() {
  startingVirtual.value = true;
  try {
    await virtualStore.startVirtualContest(contestId);
    await contestStore.loadParticipationStatus(contestId);
    toast.success(t("contest.virtual.started"));
    openPanel("problems");
  } catch (error: unknown) {
    toast.error(getErrorMessage(error, t("contest.detail.startVirtualFailed")));
  } finally {
    startingVirtual.value = false;
  }
}

const activeTab = ref("problems");
const panels = ref<HTMLElement>();

function openPanel(tab: "problems" | "ranking") {
  activeTab.value = tab;
  // Reka reveals the selected panel after its own nextTick.
  requestAnimationFrame(() => {
    const panel = panels.value?.querySelector<HTMLElement>(
      '[role="tabpanel"][data-state="active"]',
    );
    panel?.focus({ preventScroll: true });
    panels.value?.scrollIntoView({ block: "start" });
  });
}

function getErrorMessage(error: unknown, fallback: string) {
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return fallback;
}
</script>

<template>
  <div class="max-w-7xl mx-auto w-full pb-10">
    <div v-if="loading" class="flex h-[60vh] items-center justify-center">
      <div
        class="h-8 w-8 animate-spin rounded-full border-2 border-primary border-t-transparent"
      ></div>
      <p class="ml-4 text-sm text-muted-foreground">
        {{ t("contest.detail.loading") }}
      </p>
    </div>

    <div v-else-if="contest" class="space-y-4">
      <!-- Contest Header -->
      <ContestHeader
        :contest="contest"
        :start="formatDateTime(contest.startTime)"
        :end="contestEndTime ? formatDateTime(contestEndTime) : '—'"
      />

      <ContestRegistration
        :contest="contest"
        :status-card-class="statusCardClass"
        :status-label="statusLabel"
        :status-countdown="statusCountdown"
        :status-hint="statusHint"
        :status-progress="statusProgress"
        :is-registered="isRegistered"
        :registering="registering"
        :starting-virtual="startingVirtual"
        :virtual-session-active="!!virtualSessionActive"
        @register="handleRegister"
        @unregister="handleUnregister"
        @start-virtual="handleStartVirtual"
        @scroll-to-problems="openPanel('problems')"
        @scroll-to-ranking="openPanel('ranking')"
      />

      <VirtualContestTimer />

      <Collapsible
        v-if="contest.rules"
        :default-open="contest.status !== 'RUNNING' && !virtualSessionActive"
        class="overflow-hidden"
      >
        <CollapsibleTrigger
          class="group flex min-h-9 w-full items-center gap-2 rounded-md text-sm font-medium text-muted-foreground hover:text-foreground focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-ring"
        >
          {{ t("contest.detail.rules") }}
          <ChevronDown class="size-4 group-data-[state=open]:rotate-180" />
        </CollapsibleTrigger>
        <CollapsibleContent>
          <p
            class="py-2 text-sm leading-relaxed whitespace-pre-line [overflow-wrap:anywhere]"
          >
            {{ contest.rules }}
          </p>
        </CollapsibleContent>
      </Collapsible>

      <!-- Main Content Area -->
      <div ref="panels" class="scroll-mt-52 sm:scroll-mt-40">
        <Tabs v-model="activeTab" class="w-full">
          <TabsList class="w-full sm:w-fit">
            <TabsTrigger value="problems" class="px-5 cursor-pointer">
              {{ t("contest.detail.problems") }}
            </TabsTrigger>
            <TabsTrigger value="ranking" class="px-5 cursor-pointer">
              {{ t("contest.detail.ranking") }}
            </TabsTrigger>
          </TabsList>

          <TabsContent
            value="problems"
            class="mt-0 rounded-xl focus-visible:ring-2 focus-visible:ring-ring"
          >
            <ContestProblemList
              :contest="contest"
              :problems="contestProblems"
              :contest-id="contestId"
              :is-registered="isRegistered"
              :registering="registering"
              :get-difficulty-color="getDifficultyColor"
              :problem-statuses="problemStatuses"
              :is-in-virtual-session="virtualSessionActive"
              @register="handleRegister"
            />
          </TabsContent>

          <TabsContent
            value="ranking"
            class="mt-0 rounded-xl focus-visible:ring-2 focus-visible:ring-ring"
          >
            <ContestRankingTable
              :rankings="rankings"
              :get-country-flag="getCountryFlag"
              :page="rankingPage"
              :total-pages="rankingTotalPages"
              :loading="rankingsLoading"
              :error="rankingsError"
              :paginated="contest.status !== 'RUNNING'"
              @page-change="loadRankings"
              @retry="loadRankings()"
            />
          </TabsContent>
        </Tabs>
      </div>
    </div>

    <div
      v-else-if="!loading"
      class="flex flex-col items-center justify-center py-32 border-2 border-dashed rounded-lg bg-muted/5 text-center px-6"
    >
      <Trophy class="h-16 w-16 text-muted-foreground/20 mb-4" />
      <h3 class="text-2xl font-black tracking-tight">
        {{ t("contest.detail.notFound.title") }}
      </h3>
      <p class="text-muted-foreground mt-2 max-w-[300px]">
        {{ t("contest.detail.notFound.description") }}
      </p>
      <Button
        variant="outline"
        class="mt-8 px-8"
        @click="$router.push({ name: 'contest-list' })"
      >
        {{ t("contest.detail.notFound.return") }}
      </Button>
    </div>
  </div>
</template>
