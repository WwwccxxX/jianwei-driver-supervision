<script setup lang="ts">
import { ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { 
  Activity, History, UserCog, ShieldAlert, 
  Megaphone, FileBarChart, Newspaper, Settings,
  LogOut, Menu, ChevronLeft
} from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';
import { useAuth } from '../../composables/useAuth';
import { logout as logoutRequest } from '../../api/auth';

const { themeClasses } = useTheme();
const { clearAuth } = useAuth();
const route = useRoute();
const router = useRouter();
const isSidebarCollapsed = ref(false);

const emit = defineEmits(['toggleAnnouncements']);

const menuItems = [
  { id: 'monitor', icon: Activity, label: '实时监控', path: '/admin/monitor' },
  { id: 'history', icon: History, label: '历史回放', path: '/admin/history' },
  { id: 'drivers', icon: UserCog, label: '驾驶员档案', path: '/admin/drivers' },
  { id: 'violations', icon: ShieldAlert, label: '违规管理', path: '/admin/violations' },
  { id: 'announcements', icon: Megaphone, label: '系统公告', path: '/admin/announcements' },
  { id: 'reports', icon: FileBarChart, label: '安全报告', path: '/admin/reports' },
  { id: 'news', icon: Newspaper, label: '智能新闻', path: '/admin/news' },
  { id: 'settings', icon: Settings, label: '系统设置', path: '/admin/settings' },
];

const isActive = (path: string) => route.path.startsWith(path);

const navigate = (item: any) => {
  router.push(item.path);
};

const logout = async () => {
  try {
    await logoutRequest();
  } catch {
    // ignore logout request failures and clear local auth anyway
  } finally {
    clearAuth();
    router.replace('/login');
  }
};
</script>

<template>
  <aside 
    :class="[
      'border-r flex flex-col z-50 transition-all duration-500 ease-in-out relative shrink-0',
      themeClasses.surface, themeClasses.border,
      isSidebarCollapsed ? 'w-20' : 'w-72'
    ]"
  >
    <!-- Logo Branding -->
    <div class="h-24 px-6 flex items-center gap-4 shrink-0 overflow-hidden">
      <div class="flex items-center gap-3">
         <span class="text-4xl font-kaiti leading-none">见微</span>
      </div>
    </div>

    <!-- Main Navigation -->
    <nav class="flex-1 px-3 py-6 space-y-2 overflow-y-auto custom-scrollbar no-scrollbar">
      <button 
        v-for="item in menuItems" 
        :key="item.id"
        @click="navigate(item)"
        :class="[
          'w-full flex items-center gap-4 px-4 py-3.5 transition-colors duration-200 rounded-xl group relative overflow-hidden shrink-0',
          isActive(item.path)
            ? themeClasses.accent
            : (themeClasses.muted + ' hover:' + themeClasses.item + ' hover:text-current')
        ]"
      >
        <component :is="item.icon" :size="20" :stroke-width="isActive(item.path) ? 2.5 : 1.5" class="shrink-0" />
        <span 
          v-if="!isSidebarCollapsed" 
          class="text-[13px] font-bold tracking-wide flex-1 text-left whitespace-nowrap"
        >
          {{ item.label }}
        </span>
      </button>
    </nav>

    <!-- Sidebar Footer -->
    <div :class="['p-4 mt-auto shrink-0 space-y-2']">
      <button 
        @click="isSidebarCollapsed = !isSidebarCollapsed"
        :class="['w-full flex items-center justify-center lg:justify-start gap-4 px-4 py-3 rounded-xl transition-colors duration-200', themeClasses.muted, 'hover:'+themeClasses.item]"
      >
        <component :is="isSidebarCollapsed ? Menu : ChevronLeft" :size="20" />
        <span v-if="!isSidebarCollapsed" class="text-[12px] font-bold uppercase tracking-widest whitespace-nowrap">收起导航</span>
      </button>
      <button 
        v-if="!isSidebarCollapsed" 
        @click="logout"
        :class="['w-full flex items-center gap-4 px-4 py-3 rounded-xl transition-colors duration-200 text-red-500/60 hover:text-red-500', 'hover:' + themeClasses.item]"
      >
        <component :is="LogOut" :size="20" />
        <span class="text-[12px] font-bold uppercase tracking-widest whitespace-nowrap font-bold">退出登录</span>
      </button>
    </div>
  </aside>
</template>
