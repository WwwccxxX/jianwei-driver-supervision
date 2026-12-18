<script setup lang="ts">
import AnnouncementBoard from '../shared/AnnouncementBoard.vue';
defineProps<{ activeSubTab: string }>();
</script>

<template>
  <AnnouncementBoard
    :active-sub-tab="activeSubTab"
    :can-manage="true"
    :can-use-drafts="true"
    page-title="全域公告"
    manage-title="超级管理员公告发布与管理控制台"
  />
</template>
