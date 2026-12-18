<script setup lang="ts">
import { ref, onMounted } from 'vue';
import { Box, Wind, Cloud, Bell, UserRound } from 'lucide-vue-next';
import { useTheme, type Theme } from '../../composables/useTheme';
import { useAnnouncements } from '../../composables/useAnnouncements';
import { useAuth } from '../../composables/useAuth';

const props = defineProps<{
  title: string;
  subTabs: { id: string; label: string }[];
  activeSubTab: string;
  roleName?: string;
  roleStatus?: string;
}>();

const emit = defineEmits(['update:activeSubTab', 'toggleAnnouncements']);

const { currentTheme, themes, themeClasses } = useTheme();
const { unreadCount, refreshUnreadCount } = useAnnouncements();
const { currentUser } = useAuth();
const unavailableAvatar = ref<string | null>(null);
const currentTime = ref(new Date().toLocaleTimeString('zh-CN', { hour12: false }));

const themeIcons: Record<string, any> = { Box, Wind, Cloud };

onMounted(() => {
  setInterval(() => {
    currentTime.value = new Date().toLocaleTimeString('zh-CN', { hour12: false });
  }, 1000);
  refreshUnreadCount().catch(() => undefined);
});
</script>

<template>
  <header :class="['h-24 border-b flex flex-col justify-center transition-all px-12 z-40 relative shrink-0', themeClasses.surface, themeClasses.border]">
    <div class="flex items-center justify-between">
      <div class="flex items-center gap-0">
        <div class="flex flex-col shrink-0">
          <h1 class="text-3xl font-display italic tracking-tight leading-none whitespace-nowrap">{{ title }}</h1>
        </div>

        <div v-if="subTabs.length" :class="['h-8 w-[1px] ml-10 mr-6 opacity-20 shrink-0', themeClasses.border]"></div>

        <div class="flex items-center gap-8 overflow-x-auto no-scrollbar py-2">
          <button 
            v-for="sub in subTabs" 
            :key="sub.id"
            @click="emit('update:activeSubTab', sub.id)"
            :class="[
              'text-[13px] font-bold uppercase tracking-[0.2em] transition-all relative py-2 whitespace-nowrap shrink-0',
              activeSubTab === sub.id ? themeClasses.text : themeClasses.muted
            ]"
          >
            {{ sub.label }}
            <transition name="scale">
              <div v-if="activeSubTab === sub.id" class="absolute bottom-[-10px] left-0 right-0 h-[3px] bg-current rounded-full shadow-[0_0_10px_currentColor]"></div>
            </transition>
          </button>
        </div>
      </div>
      <div class="absolute left-1/2 top-1/2 -translate-x-1/2 -translate-y-1/2">
         <span class="text-3xl font-mono tracking-tighter leading-none">{{ currentTime }}</span>
      </div>

      <div class="flex items-center gap-1">
        <div :class="['flex items-center p-1 rounded-full border transition-all', themeClasses.border, themeClasses.item]">
          <button 
            v-for="t in themes" 
            :key="t.id"
            @click="currentTheme = (t.id as Theme)"
            :class="[
              'p-2.5 rounded-full transition-all flex items-center gap-2 group',
              currentTheme === t.id ? themeClasses.accent : 'opacity-40 hover:opacity-100'
            ]"
          >
            <component :is="themeIcons[t.icon]" :size="14" />
            <span v-if="currentTheme === t.id" class="text-[9px] font-bold uppercase tracking-widest px-1">{{ t.label }}</span>
          </button>
        </div>

        <div class="flex items-center gap-6 pl-8 border-l border-white/10 ml-4 h-12">
          <button :class="['p-2.5 border rounded-xl opacity-40 hover:opacity-100 transition-all relative', themeClasses.border, themeClasses.item]" @click="emit('toggleAnnouncements')">
            <Bell :size="18" />
            <div v-if="unreadCount > 0" class="absolute -top-1 -right-1 min-w-5 h-5 px-1 bg-red-500 rounded-full text-[10px] font-bold text-white flex items-center justify-center">{{ unreadCount > 99 ? '99+' : unreadCount }}</div>
          </button>
          <div class="flex items-center gap-4 group cursor-pointer pl-4">
             <div class="flex flex-col items-end hidden lg:flex">
                <span class="text-xs font-bold tracking-widest">{{ currentUser?.realName || roleName || '超级管理员' }}</span>
                <span :class="['text-[9px] font-mono opacity-30 uppercase', themeClasses.text]">{{ roleStatus || `账号: ${currentUser?.username || 'N/A'}` }}</span>
             </div>
             <div :class="['w-10 h-10 border rounded-xl p-0.5 overflow-hidden transition-all group-hover:scale-105', themeClasses.border]">
                <img v-if="currentUser?.avatarUrl && currentUser.avatarUrl !== unavailableAvatar" :src="currentUser.avatarUrl" @error="unavailableAvatar = currentUser?.avatarUrl ?? null" alt="用户头像" class="w-full h-full object-cover rounded-[10px] grayscale group-hover:grayscale-0 transition-all duration-700" />
                <UserRound v-else class="w-full h-full p-1.5 opacity-70" aria-label="默认头像" />
             </div>
          </div>
        </div>
      </div>
    </div>
  </header>
</template>

<style scoped>
.font-display { font-family: 'Instrument Serif', serif; }
.scale-enter-active, .scale-leave-active { transition: transform 0.4s cubic-bezier(0.23, 1, 0.32, 1); }
.scale-enter-from, .scale-leave-to { transform: scaleX(0); }
</style>
