<script setup lang="ts">
import Announcements from '../shared/Announcements.vue';
defineProps<{ activeSubTab: string }>();
</script>

<template>
  <Announcements :active-sub-tab="activeSubTab" />
</template>
