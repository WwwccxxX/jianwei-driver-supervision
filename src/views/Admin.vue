<script setup lang="ts">
import { ref, computed, watch } from 'vue';
import { useRoute } from 'vue-router';
import AdminSidebar from '../components/admin/Sidebar.vue';
import AdminHeader from '../components/admin/Header.vue';
import AnnouncementDrawer from '../components/admin/AnnouncementDrawer.vue';
import { useTheme } from '../composables/useTheme';
import { Maximize2, ShieldCheck, Bot } from 'lucide-vue-next';

const route = useRoute();
const { themeClasses } = useTheme();

// Subtabs mapping (Move to a shared config if needed)
const subTabsMap: Record<string, any[]> = {
  monitor: [
    { id: 'overview', label: '总体概览' },
    { id: 'driver-detail', label: '个体监控' },
    { id: 'fleet-view', label: '全局视野' },
  ],
  history: [
    { id: 'playback', label: '回放中心' },
    { id: 'search', label: '参数检索' },
  ],
  drivers: [
    { id: 'all-drivers', label: '全体档案' },
    { id: 'admin-mgmt', label: '驾驶员控制' },
  ],
  violations: [
    { id: 'analysis', label: '违规概览' },
    { id: 'manage', label: '违规记录' },
    { id: 'requests', label: '申诉审核' },
  ],
  reports: [
    { id: 'hub', label: '报告中枢' },
    { id: 'archives', label: '驾驶员安全档案库' },
    { id: 'fleet', label: '车队详细报告' },
  ],
  announcements: [
    { id: 'view', label: '查看公告' },
    { id: 'manage', label: '编辑管理' },
  ],
  news: [
    { id: 'smart-feed', label: 'AI 新闻推送' },
    { id: 'ai-consultant', label: '智能问答助手' },
  ],
  settings: [
    { id: 'thresholds', label: '预警阈值' },
    { id: 'profile', label: '个人中心' },
  ]
};

// Determine current main page and subtabs
const currentMainTab = computed(() => {
  const parts = route.path.split('/');
  return parts[2] || 'monitor';
});

const currentSubTabs = computed(() => subTabsMap[currentMainTab.value] || []);
const activeSubTab = ref(subTabsMap[currentMainTab.value]?.[0]?.id || 'overview');
const globalSelectedDriver = ref<any>(null);
const isAnnouncementsOpen = ref(false);

// Provide navigation helper for children
const changeSubSubTab = (tabId: string, driver?: any) => {
  if (driver) globalSelectedDriver.value = driver;
  activeSubTab.value = tabId;
};
import { provide } from 'vue';
provide('changeSubTab', changeSubSubTab);
provide('globalSelectedDriver', globalSelectedDriver);

const menuItemsLabels: Record<string, string> = {
  monitor: '实时监控',
  history: '历史回放',
  drivers: '驾驶员档案',
  violations: '违规管理',
  announcements: '系统公告',
  reports: '安全报告',
  news: '智能新闻',
  settings: '系统设置'
};

const currentTitle = computed(() => menuItemsLabels[currentMainTab.value] || '控制台');

// Reset subtab when main tab changes
watch(currentMainTab, (newTab) => {
  const tabs = subTabsMap[newTab];
  if (tabs && tabs.length > 0) {
    activeSubTab.value = tabs[0].id;
  }
});
</script>

<template>
  <div :class="['min-h-screen font-sans flex overflow-hidden transition-all duration-700', themeClasses.bg, themeClasses.text]">
    
    <!-- Left Sidebar Component -->
    <AdminSidebar />

    <!-- Main Container -->
    <main class="flex-1 flex flex-col relative overflow-hidden bg-transparent">
      
      <!-- Top Header Component -->
      <AdminHeader 
        :title="currentTitle"
        :subTabs="currentSubTabs"
        v-model:activeSubTab="activeSubTab"
        role-name="系统管理员"
        role-status="安全节点: ADM-X"
        @toggleAnnouncements="isAnnouncementsOpen = true"
      />

      <!-- Dashboard Viewport (Content Area) -->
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
      
      <!-- 系统底部状态栏 -->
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
          <div :class="['h-4 w-[1px] hidden xl:block', themeClasses.border]"></div>
          <span class="font-bold flex items-center gap-2">
            <Maximize2 :size="12" /> 管理员端
          </span>
        </div>
      </footer>
    </main>

    <!-- Global Components -->
    <AnnouncementDrawer 
      :is-open="isAnnouncementsOpen" 
      @close="isAnnouncementsOpen = false" 
    />
  </div>
</template>

<style>
/* Global-ish scrollbar to avoid repeat code */
.custom-scrollbar::-webkit-scrollbar {
  width: 4px;
}
.custom-scrollbar::-webkit-scrollbar-track {
  background: transparent;
}
.custom-scrollbar::-webkit-scrollbar-thumb {
  background: currentColor;
  opacity: 0.1;
  border-radius: 10px;
}
.no-scrollbar::-webkit-scrollbar {
  display: none;
}
.no-scrollbar {
  -ms-overflow-style: none;
  scrollbar-width: none;
}
.font-display { font-family: 'Instrument Serif', serif; }
.font-kaiti { font-family: 'Zhi Mang Xing', cursive; }
</style>
