<script setup lang="ts">
import { Skeleton } from "@ulticode/design-system/ui/skeleton";
</script>

<template>
  <div class="space-y-2 p-4" aria-hidden="true">
    <div class="flex items-center justify-between">
      <Skeleton class="h-5 w-2/3" />
      <Skeleton class="h-5 w-12" />
    </div>
    <Skeleton class="h-4 w-3/4" />
    <Skeleton class="h-4 w-1/3" />
  </div>
</template>
