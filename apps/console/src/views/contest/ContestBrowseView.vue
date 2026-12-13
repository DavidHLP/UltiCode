<script setup lang="ts">
/**
 * ContestBrowseView - Contest browse page with tabbed navigation
 *
 * Features:
 * - Tabbed navigation for ongoing, upcoming, and finished contests
 * - Supports initialTab prop for direct tab selection
 * - Uses contestStore for state management
 * - Integrates ContestCard components
 * - Shows loading skeletons during data fetch
 * - Shows empty state when no contests available
 */
import { ref, computed, onMounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import { storeToRefs } from "pinia";
import { createValueRequest } from "@ulticode/request-state";
import RetryButton from "@/components/common/loading/RetryButton.vue";
import { useI18n } from "vue-i18n";
import {
  Calendar,
  CheckCircle,
  PlayCircle,
  ChevronLeft,
  ChevronRight,
} from "@lucide/vue";
import { useContestBrowseStore } from "@/stores/contestBrowse";
import { Card, CardContent } from "@ulticode/design-system/ui/card";
import {
  Tabs,
  TabsList,
  TabsTrigger,
  TabsContent,
} from "@ulticode/design-system/ui/tabs";
import { Skeleton } from "@ulticode/design-system/ui/skeleton";
import { Button } from "@ulticode/design-system/ui/button";
import ContestCard from "./components/ContestCard.vue";
import { usePastContestsPager } from "@/composables/contest/usePastContestsPager";

const props = defineProps<{
  initialTab?: string;
}>();

const route = useRoute();
const router = useRouter();
const { t } = useI18n();
const contestStore = useContestBrowseStore();
const pastPager = usePastContestsPager();

// Store state
const { upcomingContests, runningContests, pastContests, loadingContests } =
  storeToRefs(contestStore);
const {
  page: currentPage,
  totalPages,
  loading: pastLoading,
  error: pastError,
} = pastPager;

// Local state
const activeTab = computed({
  get() {
    const tab = props.initialTab ?? route.query.tab;
    return tab === "finished" || tab === "upcoming" ? tab : "ongoing";
  },
  set(tab: string) {
    void router.replace({
      name: tab === "finished" ? "contest-browse-past" : "contest-browse",
      query: { ...route.query, tab: tab === "finished" ? undefined : tab },
    });
  },
});
const initialLoading = ref(true);

const listRequest = createValueRequest({
  errorMessage: "Failed to load contests",
});
const listError = listRequest.error;

function loadLists() {
  return listRequest.run(() => contestStore.loadContests());
}

const tabs = computed(() => [
  {
    value: "ongoing",
    contests: runningContests.value,
    label: "contest.list.running",
    icon: PlayCircle,
    hint: "contest.list.noContestsHint",
  },
  {
    value: "upcoming",
    contests: upcomingContests.value,
    label: "contest.list.upcoming",
    icon: Calendar,
    hint: "contest.list.noUpcomingHint",
  },
  {
    value: "finished",
    contests: pastContests.value,
    label: "contest.list.finished",
    icon: CheckCircle,
    hint: "contest.list.noFinishedHint",
  },
]);

function retryPastPage(): void {
  void pastPager.loadPage().catch(() => {
    // The pager owns and exposes the transition error state.
  });
}

async function loadData() {
  try {
    await Promise.allSettled([loadLists(), pastPager.loadInitialPage()]);
  } catch {
    // Error handled by UI state
  } finally {
    initialLoading.value = false;
  }
}

// Initialize on mount
onMounted(loadData);
</script>

<template>
  <div class="@container/browse mx-auto w-full max-w-7xl space-y-4 pb-10">
    <h1 class="text-2xl font-bold tracking-tight">
      {{ t("contest.list.title") }}
    </h1>

    <!-- Loading State -->
    <div
      v-if="initialLoading"
      role="status"
      class="flex flex-col items-center justify-center py-20"
    >
      <div
        class="h-8 w-8 animate-spin rounded-full border-2 border-primary border-t-transparent"
      ></div>
      <p class="mt-4 text-sm text-muted-foreground">
        {{ t("contest.list.loading") }}
      </p>
    </div>

    <Tabs
      v-else
      v-model="activeTab"
      class="w-full gap-4"
      :aria-busy="loadingContests || pastLoading"
    >
      <TabsList
        class="grid w-full grid-cols-3 group-data-horizontal/tabs:h-auto @lg/browse:w-fit"
      >
        <TabsTrigger
          v-for="tab in tabs"
          :key="tab.value"
          :value="tab.value"
          class="h-auto min-w-0 flex-wrap gap-1 px-1 py-2 whitespace-normal @lg/browse:gap-2 @lg/browse:px-5"
        >
          <component :is="tab.icon" class="hidden size-4 @lg/browse:block" />
          {{ t(tab.label) }}
          <span
            v-if="
              tab.value === 'ongoing' &&
              !loadingContests &&
              !listError &&
              runningContests.length
            "
            class="rounded-full bg-status-error-surface px-1.5 text-xs font-semibold text-foreground"
          >
            {{ runningContests.length }}
          </span>
        </TabsTrigger>
      </TabsList>
      <TabsContent
        v-for="tab in tabs"
        :key="tab.value"
        :value="tab.value"
        class="space-y-4"
      >
        <div
          v-if="tab.value === 'finished' ? pastError : listError"
          role="alert"
          class="flex flex-wrap items-center justify-between gap-3 rounded-lg border p-4"
        >
          <p
            class="min-w-0 flex-1 text-sm text-destructive [overflow-wrap:anywhere]"
          >
            {{ t("contest.list.loadError") }}
          </p>
          <RetryButton
            v-if="tab.value === 'finished'"
            @retry="!pastLoading && retryPastPage()"
          />
          <RetryButton v-else @retry="!loadingContests && loadLists()" />
        </div>
        <div
          v-else-if="tab.value === 'finished' ? pastLoading : loadingContests"
          class="grid gap-4 @2xl/browse:grid-cols-2 @5xl/browse:grid-cols-3"
        >
          <Card v-for="i in 3" :key="i">
            <CardContent class="space-y-4">
              <Skeleton class="h-4 w-20" />
              <Skeleton class="h-6 w-3/4" />
              <Skeleton class="h-4 w-full" />
              <Skeleton class="h-4 w-2/3" />
              <Skeleton class="h-9 w-full" />
            </CardContent>
          </Card>
        </div>
        <div
          v-else-if="tab.contests.length"
          class="grid gap-4 @2xl/browse:grid-cols-2 @5xl/browse:grid-cols-3"
        >
          <ContestCard
            v-for="contest in tab.contests"
            :key="contest.id"
            :contest="contest"
          />
        </div>
        <div
          v-else
          class="flex flex-col items-center rounded-lg border border-dashed px-6 py-12 text-center"
        >
          <component :is="tab.icon" class="mb-3 size-8 text-muted-foreground" />
          <h2 class="text-lg font-semibold">
            {{ t("contest.list.noContests") }}
          </h2>
          <p class="mt-1 text-sm text-muted-foreground">{{ t(tab.hint) }}</p>
        </div>
        <div
          v-if="
            tab.value === 'finished' &&
            !pastError &&
            tab.contests.length &&
            totalPages > 1
          "
          class="flex items-center justify-center gap-3"
        >
          <Button
            variant="outline"
            size="icon"
            :disabled="currentPage === 1 || pastLoading"
            @click="currentPage--"
          >
            <span class="sr-only">{{
              t("common.pagination.previousPage")
            }}</span>
            <ChevronLeft />
          </Button>
          <span class="text-sm tabular-nums text-muted-foreground"
            >{{ currentPage }} / {{ totalPages }}</span
          >
          <Button
            variant="outline"
            size="icon"
            :disabled="currentPage === totalPages || pastLoading"
            @click="currentPage++"
          >
            <span class="sr-only">{{ t("common.pagination.nextPage") }}</span>
            <ChevronRight />
          </Button>
        </div>
      </TabsContent>
    </Tabs>
  </div>
</template>
