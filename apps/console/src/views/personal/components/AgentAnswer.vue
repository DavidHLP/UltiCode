<script setup lang="ts">
import { renderMarkdown } from "@ulticode/markdown-utils";

defineProps<{ answer: string }>();
</script>

<template>
  <div
    class="typeset typeset-docs max-w-none break-words text-foreground"
    v-html="renderMarkdown(answer)"
  />
</template>
