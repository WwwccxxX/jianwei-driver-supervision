<script setup lang="ts">
import SecurityReports from '../shared/SecurityReports.vue';
defineProps<{ activeSubTab: string }>();
</script>

<template>
  <SecurityReports :active-sub-tab="(activeSubTab as any)" />
</template>
