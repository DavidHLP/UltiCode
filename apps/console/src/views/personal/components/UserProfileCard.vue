<script setup lang="ts">
import {
  Avatar,
  AvatarFallback,
  AvatarImage,
} from "@ulticode/design-system/ui/avatar";
import { Button } from "@ulticode/design-system/ui/button";
import { formatDate } from "@/utils/datetime";
import {
  MapPin,
  Link as LinkIcon,
  Calendar,
  Trophy,
  ChartNoAxesCombined,
  Edit,
} from "@lucide/vue";
import { IconBrandGithub, IconBrandTwitter } from "@tabler/icons-vue";

import { RouterLink } from "vue-router";
import { useI18n } from "vue-i18n";
import { computed } from "vue";
import type { ProfileData } from "@/api/user";
import { useAvatar } from "@/composables/useAvatar";

const props = defineProps<{
  user: ProfileData;
}>();

const { t } = useI18n();
const { normalizedAvatar } = useAvatar(
  computed(() => props.user.username),
  computed(() => props.user.avatar),
);
</script>

<template>
  <section class="flex flex-col gap-4 border-b pb-5 sm:flex-row sm:gap-5">
    <Avatar class="size-20 shrink-0">
      <AvatarImage :src="normalizedAvatar" :alt="user.name" />
      <AvatarFallback>{{
        user.username.substring(0, 2).toUpperCase()
      }}</AvatarFallback>
    </Avatar>
    <div class="min-w-0 flex-1 space-y-3 [overflow-wrap:anywhere]">
      <div class="flex flex-wrap items-start justify-between gap-3">
        <div class="min-w-0">
          <h1 class="text-2xl font-bold tracking-tight">
            {{ user.name || user.username }}
          </h1>
          <div
            class="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-muted-foreground"
          >
            <span>@{{ user.username }}</span>
            <span
              v-if="user.globalRank != null"
              class="inline-flex items-center gap-1 tabular-nums"
            >
              <Trophy class="size-4" aria-hidden="true" />
              {{ t("personal.profile.globalRank") }} #{{
                user.globalRank.toLocaleString()
              }}
            </span>
          </div>
        </div>
        <div class="flex flex-wrap gap-2">
          <Button variant="outline" size="sm" as-child>
            <RouterLink to="/personal/account">
              <Edit class="size-4" />{{ t("personal.profile.editProfile") }}
            </RouterLink>
          </Button>
          <Button size="sm" as-child>
            <RouterLink to="/personal/dashboard">
              <ChartNoAxesCombined class="size-4" />{{
                t("personal.dashboard.title")
              }}
            </RouterLink>
          </Button>
        </div>
      </div>
      <p class="max-w-2xl text-sm leading-relaxed text-muted-foreground">
        {{ user.bio || t("personal.profile.noBio") }}
      </p>

      <div class="flex flex-wrap gap-x-5 gap-y-2 text-sm">
        <div
          class="flex items-center gap-1.5 text-muted-foreground"
          v-if="user.location"
        >
          <MapPin class="h-4 w-4 text-primary/70" />
          <span>{{ user.location }}</span>
        </div>
        <div class="flex items-center gap-1.5" v-if="user.website">
          <LinkIcon class="h-4 w-4 text-primary/70" />
          <a
            :href="user.website"
            class="text-primary hover:underline transition-all underline-offset-4"
            target="_blank"
            rel="noopener noreferrer"
            >{{ user.website.replace(/^https?:\/\//, "") }}</a
          >
        </div>
        <div
          class="flex items-center gap-1.5 text-muted-foreground"
          v-if="user.github"
        >
          <IconBrandGithub class="h-4 w-4 text-primary/70" />
          <span>{{ user.github }}</span>
        </div>
        <div
          class="flex items-center gap-1.5 text-muted-foreground"
          v-if="user.twitter"
        >
          <IconBrandTwitter class="h-4 w-4 text-primary/70" />
          <span>{{ user.twitter }}</span>
        </div>
        <div
          v-if="user.joinedAt"
          class="flex items-center gap-1.5 text-muted-foreground"
        >
          <Calendar class="h-4 w-4 text-primary/70" />
          <span>{{
            t("personal.profile.joinedDate", {
              date: formatDate(user.joinedAt, undefined, {
                month: "long",
                year: "numeric",
              }),
            })
          }}</span>
        </div>
      </div>
    </div>
  </section>
</template>
