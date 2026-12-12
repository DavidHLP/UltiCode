<script setup lang="ts">
import AppSidebar from "@/features/sider/AppSidebar.vue";
import {
  NavigationMenu,
  NavigationMenuItem,
  NavigationMenuLink,
  NavigationMenuList,
} from "@ulticode/design-system/ui/navigation-menu";
import {
  SidebarInset,
  SidebarProvider,
  SidebarTrigger,
} from "@ulticode/design-system/ui/sidebar";
import {
  Tooltip,
  TooltipContent,
  TooltipTrigger,
} from "@ulticode/design-system/ui/tooltip";
import { Separator } from "@ulticode/design-system/ui/separator";
import SearchBar from "@/components/search/SearchBar.vue";
import {
  Bot,
  CircleUserRound,
  LibraryBig,
  MessagesSquare,
  Trophy,
} from "@lucide/vue";
import { useAuthStore } from "@/stores/auth";
import { useRoute } from "vue-router";
import { useI18n } from "vue-i18n";
import { computed } from "vue";

const route = useRoute();
const { t } = useI18n();
const auth = useAuthStore();

const navItems = computed(() =>
  [
    {
      label: t("sidebar.problem.problemSet"),
      to: "problemset",
      activePath: "/problemset",
      icon: LibraryBig,
    },
    {
      label: t("sidebar.forum.platform"),
      to: "forum-home",
      activePath: "/forum",
      icon: MessagesSquare,
    },
    {
      label: t("sidebar.contest.contestSection"),
      to: "contest-home",
      activePath: "/contest",
      icon: Trophy,
    },
    {
      label: t("sidebar.agent"),
      to: "agent-workspace",
      activePath: "/agent",
      icon: Bot,
    },
    {
      label: t("sidebar.personal.center"),
      to: "personal-dashboard",
      activePath: "/personal",
      icon: CircleUserRound,
      requiresAuth: true,
    },
  ].filter((item) => !item.requiresAuth || auth.isAuthenticated),
);

function isActiveNav(item: { activePath: string }) {
  return (
    route.path === item.activePath ||
    route.path.startsWith(`${item.activePath}/`)
  );
}
</script>

<template>
  <SidebarProvider class="uc-app-shell">
    <AppSidebar />
    <SidebarInset>
      <header class="uc-app-header">
        <div class="uc-app-header-context">
          <Tooltip>
            <TooltipTrigger as-child>
              <SidebarTrigger class="uc-header-icon -ml-1" />
            </TooltipTrigger>
            <TooltipContent side="bottom">
              {{ t("shortcuts.toggleSidebar") }}
            </TooltipContent>
          </Tooltip>
          <Separator orientation="vertical" class="mr-2 hidden !h-4 md:block" />
          <NavigationMenu
            :aria-label="t('sidebar.navigation')"
            :viewport="false"
          >
            <NavigationMenuList class="gap-1">
              <NavigationMenuItem v-for="item in navItems" :key="item.to">
                <NavigationMenuLink
                  as-child
                  :active="isActiveNav(item)"
                  class="section-link h-9 flex-row justify-center whitespace-nowrap font-medium"
                >
                  <RouterLink
                    :to="{ name: item.to }"
                    :aria-label="item.label"
                    :title="item.label"
                  >
                    <component :is="item.icon" aria-hidden="true" />
                    <span>{{ item.label }}</span>
                  </RouterLink>
                </NavigationMenuLink>
              </NavigationMenuItem>
            </NavigationMenuList>
          </NavigationMenu>
        </div>
        <div class="uc-app-header-actions">
          <SearchBar />
        </div>
      </header>
      <div class="uc-page-main">
        <div class="uc-page-container">
          <router-view />
        </div>
      </div>
    </SidebarInset>
  </SidebarProvider>
</template>

<style scoped>
[data-slot="sidebar"] {
  --sidebar-width: clamp(13rem, 19vw, 16rem);
}

.uc-app-header-context {
  container-type: inline-size;
  flex: 1;
}

.uc-page-main {
  padding-block: min(1.25rem, var(--uc-layout-page-gutter));
  padding-inline: min(2.25vw + 0.25rem, var(--uc-layout-page-gutter));
}

.section-link[data-active] {
  color: var(--primary);
  background: color-mix(in oklab, var(--primary) 10%, var(--card));
}

@container (width < 30rem) {
  .section-link {
    width: 2.25rem;
  }

  .section-link span {
    display: none;
  }
}

@container (30rem <= width < 38rem) {
  .section-link :deep(svg) {
    display: none;
  }
}

@media (max-width: 359px) {
  .uc-app-header {
    padding-inline: 0.5rem;
    gap: 0.25rem;
  }
}

@media (min-width: 768px) and (max-width: 1023px) {
  .uc-app-header-actions :deep(.uc-header-search) {
    width: auto;
  }
}

.uc-page-main :deep(:where([id], .markdown-view strong, .markdown-view p)) {
  scroll-margin-block-start: var(--uc-app-header-height);
}
</style>
