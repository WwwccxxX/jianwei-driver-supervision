<script setup lang="ts">
import SmartNews from '../shared/SmartNews.vue';
defineProps<{ activeSubTab: string }>();
</script>

<template>
  <SmartNews :active-sub-tab="activeSubTab" />
</template>
