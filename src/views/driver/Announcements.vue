<script setup lang="ts">
import AnnouncementBoard from '../shared/AnnouncementBoard.vue';
defineProps<{ activeSubTab: string }>();
</script>

<template>
  <AnnouncementBoard
    :active-sub-tab="activeSubTab"
    :can-manage="false"
    :can-use-drafts="false"
    page-title="我的公告"
    manage-title="驾驶员公告查看中心"
  />
</template>
