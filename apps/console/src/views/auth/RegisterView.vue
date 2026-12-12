<script setup lang="ts">
/**
 * RegisterView - Console registration page
 *
 * Thin shell over the shared AuthLayout/AuthPatternBackground. The form's
 * submit handler delegates to the local `useAuthStore.register`. The
 * shared `RegisterForm` performs the password-match validation client-side
 * before invoking this callback.
 */
import { useI18n } from "vue-i18n";
import { useAuthStore } from "@/stores/auth";
import type { RegisterRequest } from "@ulticode/auth-core";
import AuthCard from "@ulticode/auth-ui/components/AuthCard.vue";
import AuthLayout from "@ulticode/auth-ui/layouts/AuthLayout.vue";
import AuthPatternBackground from "@ulticode/auth-ui/layouts/AuthPatternBackground.vue";
import RegisterForm from "@ulticode/auth-ui/components/RegisterForm.vue";

const { t } = useI18n();
const authStore = useAuthStore();

async function handleRegister(payload: RegisterRequest) {
  await authStore.register(payload);
}

defineOptions({
  name: "RegisterView",
});
</script>

<template>
  <AuthLayout class="registration" badge="CODE" version="v2.0.0">
    <template #form>
      <AuthCard class="max-w-lg">
        <RegisterForm
          class="registration-form gap-4"
          :aria-label="t('auth.register.title')"
          :on-submit="handleRegister"
        />
      </AuthCard>
    </template>
    <template #pattern>
      <AuthPatternBackground
        :title="t('auth.layout.codingConsole')"
        :subtitle="t('auth.layout.codingConsoleSubtitle')"
      />
    </template>
  </AuthLayout>
</template>

<style scoped>
.registration :deep(main) {
  padding-block: 0;
}

.registration-form :deep([data-slot="field-group"]) {
  gap: 1rem;
}

.registration-form :deep(.register-form__signin a) {
  color: var(--primary);
  font-weight: var(--uc-font-weight-semibold);
  text-decoration: underline;
  text-underline-offset: 0.2em;
}

@media (min-width: 40rem) {
  .registration-form {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
  }

  .registration-form :deep(> *) {
    grid-column: 1 / -1;
  }

  .registration-form :deep(> :first-child) {
    display: contents;
  }

  .registration-form :deep(h1) {
    grid-area: 1 / 1;
  }

  .registration-form :deep(.register-form__signin) {
    grid-area: 1 / 2;
    align-self: center;
    max-width: 12rem;
    text-align: end;
  }

  .registration-form :deep(> :first-child p) {
    grid-column: 1 / -1;
    margin-top: -0.5rem;
  }

  .registration-form :deep([data-slot="field-group"]) {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .registration-form :deep([data-slot="field"]:has(input[type="email"])) {
    grid-column: 1 / -1;
  }
}

@media (max-height: 50rem) {
  .registration :deep(> div:first-child) {
    gap: 0.75rem;
    padding-block: 1rem;
  }

  .registration-form,
  .registration-form :deep([data-slot="field-group"]) {
    row-gap: 0.75rem;
  }
}
</style>
