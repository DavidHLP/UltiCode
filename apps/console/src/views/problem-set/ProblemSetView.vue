<script setup lang="ts">
import ProblemExplorer from "@/components/problem/ProblemExplorer.vue";
import ProblemSetSidebar from "@/components/problem/ProblemSetSidebar.vue";
import FeaturedBanners from "@/components/problem/FeaturedBanners.vue";
import { useRoute } from "vue-router";
import { computed, onMounted, ref } from "vue";
import { useI18n } from "vue-i18n";
import { Button } from "@ulticode/design-system/ui/button";
import { useSidebar } from "@ulticode/design-system/ui/sidebar";
import { ChevronDown } from "@lucide/vue";

const sidebar = useSidebar(null);
const showCollections = ref(false);
const needsCollections = computed(
  () =>
    !sidebar || sidebar.isMobile.value || sidebar.state.value === "collapsed",
);
const route = useRoute();
const { t } = useI18n();

const category = computed(() => {
  const c = route.params.category;
  return Array.isArray(c) ? c[0] : c;
});

onMounted(() => {
  document.title = `${t("problem.list.title")} - UltiCode`;
});
</script>

<template>
  <section class="@container/problemset mx-auto w-full max-w-7xl space-y-4 pb-10">
    <header class="flex flex-wrap items-center justify-between gap-2">
      <h1 class="text-2xl font-semibold tracking-tight">
        {{ t("problem.list.title") }}
      </h1>
      <Button
        v-if="needsCollections"
        variant="outline"
        size="sm"
        :aria-expanded="showCollections"
        @click="showCollections = !showCollections"
      >
        {{ t("problem.banners.collections") }}
        <ChevronDown :class="{ 'rotate-180': showCollections }" />
      </Button>
    </header>
    <FeaturedBanners v-if="needsCollections && showCollections" />
    <ProblemSetSidebar />
    <ProblemExplorer :initial-category="category" />
  </section>
</template>
