<script setup lang="ts">
import HistoryPlayback from '../shared/HistoryPlayback.vue';
defineProps<{ activeSubTab: string }>();
</script>

<template>
  <HistoryPlayback :active-sub-tab="activeSubTab" />
</template>
