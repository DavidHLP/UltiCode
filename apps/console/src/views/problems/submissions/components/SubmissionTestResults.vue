<script setup lang="ts">
import { useI18n } from "vue-i18n";
import type { SubmissionRecord } from "@/types/submission";

defineProps<{
  submission: SubmissionRecord;
}>();

const { t } = useI18n();
</script>

<template>
  <dl
    v-if="submission.output != null || submission.expected_output != null || submission.input != null"
    class="grid gap-3 text-xs text-muted-foreground"
    :class="{ '@md:grid-cols-2': submission.output != null && submission.expected_output != null }"
  >
    <div v-if="submission.output != null" class="min-w-0">
      <dt>{{ t("submission.run.actualOutput") }}</dt>
      <dd class="bg-status-error-mark/10">{{ submission.output || t("submission.details.empty") }}</dd>
    </div>
    <div v-if="submission.expected_output != null" class="min-w-0">
      <dt>{{ t("submission.run.expectedOutput") }}</dt>
      <dd class="bg-status-success-mark/10">{{ submission.expected_output || t("submission.details.empty") }}</dd>
    </div>
    <div v-if="submission.input != null" class="col-span-full min-w-0">
      <dt>{{ t("problem.layout.input") }}</dt>
      <dd class="bg-muted">{{ submission.input || t("submission.details.empty") }}</dd>
    </div>
  </dl>
</template>

<style scoped>
dd {
  margin-top: 0.375rem;
  padding: 0.5rem 0.75rem;
  max-height: 10rem;
  overflow: auto;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  border-radius: var(--radius);
  font: 0.875rem/1.5 var(--uc-font-code, monospace);
  color: var(--foreground);
}
</style>
