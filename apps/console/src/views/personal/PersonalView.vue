<script setup lang="ts">
import { Card, CardContent } from "@ulticode/design-system/ui/card";
import { Button } from "@ulticode/design-system/ui/button";
import { Activity } from "@lucide/vue";
import { onMounted, ref } from "vue";
import { createValueRequest } from "@ulticode/request-state";
import RetryButton from "@/components/common/loading/RetryButton.vue";
import { RouterLink } from "vue-router";
import PersonalPageShell from "./components/PersonalPageShell.vue";
import UserProfileCard from "./components/UserProfileCard.vue";
import UserStatsPanel from "./components/UserStatsPanel.vue";
import { fetchUserProfile, type ProfileData } from "@/api/user";
import { fetchUserSubmissions } from "@/api/submission";
import type { SubmissionRecord } from "@/types/submission";
import { useAuthStore } from "@/stores/auth";
import { useI18n } from "vue-i18n";

const { t } = useI18n();
const authStore = useAuthStore();
const user = ref<ProfileData | null>(null);
const submissions = ref<SubmissionRecord[]>([]);
const profile = createValueRequest({
  errorMessage: "personal.social.loadError",
});
const activity = createValueRequest({
  errorMessage: "personal.submissions.loadError",
});

async function loadProfile() {
  const id = authStore.userId;
  if (id) user.value = await profile.run(() => fetchUserProfile(id));
}

async function loadActivity() {
  const page = await activity.run(() => fetchUserSubmissions());
  if (page) submissions.value = page.items;
}

onMounted(() => {
  if (!authStore.userId) return;
  void loadProfile();
  void loadActivity();
});
</script>

<template>
  <div
    v-if="!authStore.userId"
    class="flex h-[60vh] items-center justify-center"
  >
    <Card class="w-full max-w-md">
      <CardContent class="flex flex-col items-center py-10 text-center">
        <div class="mb-4 rounded-full bg-muted p-3 text-muted-foreground">
          <Activity class="h-10 w-10" />
        </div>
        <h3 class="text-xl font-semibold">
          {{ t("personal.profile.authenticationRequired") }}
        </h3>
        <p class="mb-6 mt-2 text-sm text-muted-foreground">
          {{ t("personal.profile.loginToView") }}
        </p>
        <Button as-child class="px-6">
          <RouterLink to="/login">{{
            t("personal.profile.signIn")
          }}</RouterLink>
        </Button>
      </CardContent>
    </Card>
  </div>
  <PersonalPageShell v-else>
    <p v-if="profile.loading.value" role="status">
      {{ t("personal.profile.loadingProfile") }}
    </p>
    <div
      v-else-if="profile.error.value"
      role="alert"
      class="flex flex-wrap items-center gap-3"
    >
      {{ t("personal.social.loadError") }}
      <RetryButton size="sm" @retry="loadProfile" />
    </div>
    <UserProfileCard v-else-if="user" :user="user" />
    <p v-if="activity.loading.value" role="status">
      {{ t("personal.submissions.loadingSubmissions") }}
    </p>
    <div
      v-else-if="activity.error.value"
      role="alert"
      class="flex flex-wrap items-center gap-3"
    >
      {{ t("personal.submissions.loadError") }}
      <RetryButton size="sm" @retry="loadActivity" />
    </div>
    <UserStatsPanel v-else :submissions="submissions" />
  </PersonalPageShell>
</template>
