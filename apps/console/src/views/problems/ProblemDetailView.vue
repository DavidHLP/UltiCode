<script setup lang="ts">
/**
 * Problem solving session view (architecture-review candidate #3, top
 * recommendation).
 *
 * <p>This file is now a thin render adapter. Navigation interpretation,
 * problem load, contest context, layout policy, panel state, and the
 * panel component map all live in
 * {@link ./composables/useProblemSession}. The view only:
 * <ol>
 *   <li>Calls the session once during setup.</li>
 *   <li>Registers the provide() keys (the session also owns the
 *       setup order; this adapter simply forwards).</li>
 *   <li>Renders the template.</li>
 * </ol>
 *
 * <p>Before the deepening this file owned six connector components, two
 * {@code provide} keys, the panel map, and the layout initialiser.
 * Source-string tests pinned the setup order; the order is now
 * internal to the session composable.
 */
import { provide } from "vue";

import { useProblemSession } from "./composables/useProblemSession";

const {
  installProviders,
  isMobile,
  isSidePanelOpen,
  isNotesOpen,
  problem,
  layoutConfig,
  currentLayout,
  handleLayoutChange,
  LayoutHeaderLeft,
  LayoutHeaderCenter,
  LayoutHeaderControls,
  LayoutTree,
  MobileProblemLayout,
  Sheet,
  SheetContent,
  SheetHeader,
  SheetTitle,
  SheetDescription,
  ProblemListDrawer,
  ProblemNotesDrawer,
} = useProblemSession();

installProviders(provide);
</script>

<template>
  <div class="problem-detail-page h-dvh flex flex-col bg-background antialiased">
    <a
      href="#main-content"
      class="sr-only focus:not-sr-only focus:absolute focus:top-4 focus:left-4 focus:z-50 focus:px-4 focus:py-2 focus:bg-primary focus:text-primary-foreground focus:rounded-lg"
    >
      {{ $t("common.skipToContent") }}
    </a>
    <Sheet v-model:open="isSidePanelOpen">
      <SheetContent side="left" class="p-0 w-[400px] sm:w-[540px]">
        <SheetHeader class="sr-only">
          <SheetTitle>{{ $t("problem.drawer.problemList") }}</SheetTitle>
          <SheetDescription>{{
            $t("problem.drawer.noProblemsFound")
          }}</SheetDescription>
        </SheetHeader>
        <ProblemListDrawer
          :current-problem-id="problem?.id"
          @close="isSidePanelOpen = false"
        />
      </SheetContent>
    </Sheet>

    <Sheet :open="isNotesOpen" @update:open="isNotesOpen = $event">
      <SheetContent side="right" class="p-0 w-[400px] sm:w-[500px]">
        <SheetHeader class="sr-only">
          <SheetTitle>{{ $t("problem.notes.title") }}</SheetTitle>
          <SheetDescription>{{
            $t("problem.notes.description")
          }}</SheetDescription>
        </SheetHeader>
        <ProblemNotesDrawer
          v-if="problem"
          :problem-id="Number(problem.id)"
          @close="isNotesOpen = false"
        />
      </SheetContent>
    </Sheet>

    <header
      class="relative flex w-full shrink-0 flex-wrap items-center justify-between gap-1 border-b bg-background px-2 py-1 md:flex-nowrap md:gap-2 xl:h-12 xl:flex-nowrap xl:py-0"
    >
      <div
        class="relative z-10 flex min-w-0 flex-auto items-center md:flex-initial xl:h-full xl:flex-1"
      >
        <LayoutHeaderLeft />
      </div>
      <div
        class="pointer-events-none order-last flex w-full items-center justify-center md:order-none md:w-auto md:shrink-0 xl:absolute xl:inset-0 xl:w-auto"
      >
        <div class="pointer-events-auto">
          <LayoutHeaderCenter />
        </div>
      </div>
      <div
        class="relative z-10 flex ml-auto min-w-0 items-center justify-end gap-2 md:ml-0 xl:h-full xl:flex-1"
      >
        <LayoutHeaderControls
          :current-layout="currentLayout"
          :problem="problem"
          @layout-change="handleLayoutChange"
        />
      </div>
    </header>

    <main
      id="main-content"
      class="problem-detail-main flex-1 min-h-0 overflow-hidden w-full"
      role="main"
    >
      <MobileProblemLayout v-if="isMobile" />
      <LayoutTree
        v-else-if="layoutConfig"
        :layout="layoutConfig"
        class="h-full w-full"
      />
    </main>
  </div>
</template>

<style scoped>
.problem-detail-main :deep(.bg-card > header) {
  padding: 0.25rem 0.5rem;
  overflow-x: auto;
}

.problem-detail-main :deep(.bg-card > header button) {
  padding-inline: 0.5rem;
  gap: 0.25rem;
}

.problem-detail-main :deep(.bg-card > header button svg) {
  margin-right: 0;
}

@media (max-height: 400px) {
  .problem-detail-page {
    height: auto;
    min-height: 100dvh;
  }

  .problem-detail-main {
    flex: none;
    height: 100dvh;
    overflow: visible;
  }
}
</style>
