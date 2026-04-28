<script setup lang="ts">
import { ref, computed, watch, provide } from 'vue';
import { useRoute } from 'vue-router';
import DriverSidebar from '../components/driver/Sidebar.vue';
import AdminHeader from '../components/admin/Header.vue';
import AnnouncementDrawer from '../components/admin/AnnouncementDrawer.vue';
import { useTheme } from '../composables/useTheme';
import { Maximize2, ShieldCheck, Bot } from 'lucide-vue-next';

const route = useRoute();
const { themeClasses } = useTheme();

const subTabsMap: Record<string, any[]> = {
  home: [],
  violations: [
    { id: 'overview', label: '违规概览' },
    { id: 'records', label: '违规记录' },
    { id: 'appeal', label: '审核通道' },
  ],
  history: [
    { id: 'playback', label: '回放中心' },
    { id: 'search', label: '参数检索' },
  ],
  reports: [
    { id: 'monthly', label: '月度安全报告' },
    { id: 'archives', label: '个人安全档案' },
  ],
  announcements: [
    { id: 'view', label: '查看公告' },
  ],
  news: [
    { id: 'smart-feed', label: 'AI 新闻推送' },
    { id: 'ai-consultant', label: '智能问答助手' },
  ],
  settings: [
    { id: 'profile', label: '个人信息' },
    { id: 'security', label: '安全设置' },
  ]
};

const currentMainTab = computed(() => {
  const parts = route.path.split('/');
  return parts[2] || 'home';
});

const currentSubTabs = computed(() => subTabsMap[currentMainTab.value] || []);
const activeSubTab = ref(subTabsMap[currentMainTab.value]?.[0]?.id || 'visualizations');
const isAnnouncementsOpen = ref(false);

const menuItemsLabels: Record<string, string> = {
  home: '驾驶员主页',
  violations: '违规管理',
  history: '历史回放',
  announcements: '系统公告',
  reports: '安全报告',
  news: '智能新闻',
  settings: '个人中心'
};

const currentTitle = computed(() => menuItemsLabels[currentMainTab.value] || '驾驶员端');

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
    <DriverSidebar />

    <main class="flex-1 flex flex-col relative overflow-hidden bg-transparent">
      <AdminHeader 
        :title="currentTitle"
        :subTabs="currentSubTabs"
        v-model:activeSubTab="activeSubTab"
        role-name="王建国"
        role-status="驾驶员 ID: DRV-99"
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
            <Maximize2 :size="12" /> 驾驶员端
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
