<script setup lang="ts">
import { ref, computed, watch, provide } from 'vue';
import { useRoute } from 'vue-router';
import SuperAdminSidebar from '../components/super-admin/Sidebar.vue';
import AdminHeader from '../components/admin/Header.vue';
import AnnouncementDrawer from '../components/admin/AnnouncementDrawer.vue';
import { useTheme } from '../composables/useTheme';
import { Maximize2, ShieldCheck, Bot } from 'lucide-vue-next';

const route = useRoute();
const { themeClasses } = useTheme();

const subTabsMap: Record<string, any[]> = {
  home: [
    { id: 'overview', label: '系统全景' },
    { id: 'users', label: '合作企业' },
  ],
  admins: [
    { id: 'list', label: '用户信息' },
    { id: 'requests', label: '管理资格审查' },
  ],
  announcements: [
    { id: 'view', label: '公告中心' },
    { id: 'manage', label: '发布管理' },
  ],
  news: [
    { id: 'smart-feed', label: 'AI 新闻推送' },
    { id: 'ai-consultant', label: '智能问答助手' },
  ]
};

const currentMainTab = computed(() => {
  const parts = route.path.split('/');
  return parts[2] || 'home';
});

const currentSubTabs = computed(() => subTabsMap[currentMainTab.value] || []);
const activeSubTab = ref(subTabsMap[currentMainTab.value]?.[0]?.id || 'overview');
const isAnnouncementsOpen = ref(false);

const menuItemsLabels: Record<string, string> = {
  home: '系统概览',
  admins: '人员管理',
  announcements: '全域公告',
  news: '智能新闻'
};

const currentTitle = computed(() => menuItemsLabels[currentMainTab.value] || '超级管理员端');

watch(currentMainTab, (newTab) => {
  const tabs = subTabsMap[newTab];
  if (tabs && tabs.length > 0) {
    activeSubTab.value = tabs[0].id;
  }
});

provide('changeSubTab', (tabId: string) => {
  activeSubTab.value = tabId;
});
</script>

<template>
  <div :class="['min-h-screen font-sans flex overflow-hidden transition-all duration-700', themeClasses.bg, themeClasses.text]">
    <SuperAdminSidebar />

    <main class="flex-1 flex flex-col relative overflow-hidden bg-transparent">
      <AdminHeader 
        :title="currentTitle"
        :subTabs="currentSubTabs"
        v-model:activeSubTab="activeSubTab"
        role-name="超级管理员"
        role-status="核心最高权限: ROOT"
        @toggleAnnouncements="isAnnouncementsOpen = true"
      />

      <div 
        class="flex-1 overflow-y-auto px-12 pt-3 pb-12 custom-scrollbar relative"
        :style="{ backgroundImage: `radial-gradient(${themeClasses.grid} 1.5px, transparent 1.5px)`, backgroundSize: '48px 48px' }"
      >
        <div class="max-w-[1600px] mx-auto">
          <router-view 
            :active-sub-tab="activeSubTab" 
            @update:activeSubTab="activeSubTab = $event" 
            @open-announcements="isAnnouncementsOpen = true"
          />
        </div>
      </div>
      
      <footer :class="['h-16 border-t px-10 flex items-center justify-between text-[10px] font-mono opacity-40 uppercase tracking-[0.6em] z-50 transition-colors', themeClasses.surface, themeClasses.border]">
        <div class="flex gap-12 items-center">
          <div class="flex items-center gap-3 font-bold">
            <span class="w-2 h-2 bg-emerald-500 rounded-full animate-pulse shadow-[0_0_10px_#10b981]"></span>
            网页环境安全
          </div>
          <div class="hidden sm:block">状态: 在线</div>
          <div class="flex items-center gap-3">
             <ShieldCheck :size="14" /> 数据加密传输中
          </div>
        </div>
        <div class="flex items-center gap-6">
          <span class="hidden xl:block">© [2026] 见微</span>
          <span class="font-bold flex items-center gap-2">
            <Maximize2 :size="12" /> 超级管理员端
          </span>
        </div>
      </footer>
    </main>

    <AnnouncementDrawer 
      :is-open="isAnnouncementsOpen" 
      @close="isAnnouncementsOpen = false" 
    />
  </div>
</template>
