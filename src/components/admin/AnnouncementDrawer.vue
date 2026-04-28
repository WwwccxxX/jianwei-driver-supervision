<script setup lang="ts">
import { ref, computed } from 'vue';
import { 
  Megaphone, Bell, Search, ChevronRight, Pin, ShieldAlert,
  Info, CheckCircle2, AlertTriangle, Send, X, ArrowUpRight
} from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';

import { useAnnouncements } from '../../composables/useAnnouncements';

const props = defineProps<{
  isOpen: boolean;
}>();

const emit = defineEmits(['close']);

const { themeClasses } = useTheme();
const { announcements } = useAnnouncements();

const searchText = ref('');
const quickTags = ['全部', '待处理', '安全提醒', '评分反馈', '设备通知'];
const activeQuickTag = ref('全部');
const filteredAnnouncements = computed(() => {
  return announcements.value.filter(a => {
    const matchesSearch = !searchText.value || a.title.includes(searchText.value) || a.content.includes(searchText.value);
    const matchesTag = activeQuickTag.value === '全部' ||
      (activeQuickTag.value === '待处理' && !a.isRead) ||
      (activeQuickTag.value === '安全提醒' && a.type === 'alert') ||
      (activeQuickTag.value === '评分反馈' && a.type === 'assessment') ||
      (activeQuickTag.value === '设备通知' && a.type === 'internal');
    return matchesSearch && matchesTag;
  }).sort((a, b) => {
    if (a.isPinned !== b.isPinned) return a.isPinned ? -1 : 1;
    return new Date(b.date).getTime() - new Date(a.date).getTime();
  });
});

const getTypeLabel = (type: string) => {
  switch (type) {
    case 'notice': return '待办通知';
    case 'alert': return '风险提醒';
    case 'policy': return '制度要求';
    case 'assessment': return '评分反馈';
    case 'internal': return '设备运维';
    default: return '常规信息';
  }
};

const getTypeColor = (type: string) => {
  switch (type) {
    case 'notice': return 'text-blue-500 bg-blue-500/10 border-blue-500/20';
    case 'alert': return 'text-amber-500 bg-amber-500/10 border-amber-500/20';
    case 'policy': return 'text-emerald-500 bg-emerald-500/10 border-emerald-500/20';
    case 'assessment': return 'text-purple-500 bg-purple-500/10 border-purple-500/20';
    case 'internal': return 'text-slate-500 bg-slate-500/10 border-slate-500/20';
    default: return 'text-blue-500 bg-blue-500/10 border-blue-500/20';
  }
};

const activeAnnouncement = ref<any>(null);

const openDetail = (a: any) => {
  activeAnnouncement.value = a;
};
</script>

<template>
  <div class="fixed inset-0 z-[1000] pointer-events-none overflow-hidden">
    <!-- Backdrop Overlay -->
    <transition name="fade">
      <div v-if="isOpen" 
           class="absolute inset-0 bg-black/60 backdrop-blur-md pointer-events-auto"
           @click="emit('close')"></div>
    </transition>

    <!-- Side Panel -->
    <transition name="slide-right">
      <div v-if="isOpen" 
           :class="['absolute right-0 top-0 bottom-0 w-[500px] border-l shadow-[0_0_100px_rgba(0,0,0,0.5)] pointer-events-auto flex flex-col', themeClasses.surface, themeClasses.border]">
        
        <!-- Header HUD -->
        <header :class="['h-24 px-8 border-b flex items-center justify-between shrink-0', themeClasses.border]">
           <div class="flex items-center gap-4">
              <div class="w-10 h-10 rounded-xl bg-blue-500/10 border border-blue-500/20 flex items-center justify-center text-blue-500">
                 <Megaphone :size="18" />
              </div>
              <div>
                 <h2 class="text-[11px] font-black uppercase tracking-[0.4em] opacity-30 leading-none">消息中心</h2>
                 <p class="text-xl font-black mt-1 uppercase tracking-tighter">系统提示与待办通知</p>
              </div>
           </div>
           <button @click="emit('close')" class="p-3 rounded-xl hover:bg-white/5 transition-all opacity-40 hover:opacity-100">
              <X :size="20" />
           </button>
        </header>

        <!-- Search & Quick Navigation -->
        <div class="p-8 pb-4 space-y-4 shrink-0">
           <div class="flex items-center gap-3 bg-black/20 rounded-2xl px-5 py-3.5 border border-white/5 focus-within:border-blue-500/40 transition-all">
              <Search :size="16" class="opacity-20" />
              <input v-model="searchText" type="text" placeholder="搜索系统提示、待办通知或结果回执..." class="bg-transparent border-none text-[13px] font-bold p-0 focus:ring-0 w-full placeholder:opacity-20" />
           </div>
           <div class="flex items-center gap-2">
              <span class="text-[9px] font-black opacity-30 uppercase tracking-[0.2em] px-2">快捷筛选:</span>
              <div class="flex gap-2 flex-wrap">
                 <span v-for="tag in quickTags" :key="tag" @click="activeQuickTag = tag" :class="['text-[9px] font-black px-3 py-1 rounded-full border cursor-pointer transition-all', activeQuickTag === tag ? 'bg-blue-500/10 text-blue-500 border-blue-500/20' : 'bg-white/5 border-white/5 hover:bg-blue-500/10 hover:text-blue-500']">{{ tag }}</span>
              </div>
           </div>
        </div>

        <!-- Feed Content -->
        <div class="flex-1 overflow-y-auto p-6 md:p-8 custom-scrollbar space-y-4">
           <div v-if="!activeAnnouncement" class="space-y-4">
              <div v-for="a in filteredAnnouncements" 
                   :key="a.id"
                   @click="openDetail(a)"
                   :class="['group p-6 rounded-[2rem] border cursor-pointer transition-all hover:translate-x-1', 
                            a.isPinned ? 'border-amber-500/30 bg-amber-500/[0.03]' : 'border-white/5 hover:border-white/10']">
                 <div class="flex flex-col gap-3">
                    <div class="flex items-center gap-2">
                        <span v-if="a.isPinned" class="flex items-center gap-1 text-[9px] font-black text-amber-500 uppercase tracking-widest bg-amber-500/10 px-2 py-0.5 rounded">
                           <Pin :size="10" /> 优先查看
                        </span>
                        <span :class="['text-[9px] font-black uppercase tracking-widest px-2 py-0.5 rounded-full border', getTypeColor(a.type)]">
                           {{ getTypeLabel(a.type) }}
                        </span>
                        <span class="text-[9px] opacity-20 font-black ml-auto tracking-widest">{{ a.date }}</span>
                    </div>
                    <h3 class="text-[17px] font-black tracking-tight leading-tight group-hover:text-blue-500 transition-colors">{{ a.title }}</h3>
                    <p class="text-[12px] opacity-50 line-clamp-2 leading-relaxed font-medium">{{ a.content }}</p>
                    <div class="flex items-center justify-between pt-2 border-t border-white/5 mt-1">
                        <span class="text-[9px] font-black opacity-30 uppercase tracking-widest">来源: {{ a.author }}</span>
                        <div class="flex items-center gap-3">
                           <span v-if="!a.isRead" class="text-[9px] font-black text-rose-500 uppercase tracking-widest">未读</span>
                           <div class="flex items-center gap-1 text-blue-500 text-[10px] font-black opacity-0 group-hover:opacity-100 transition-all">
                              查看详情 <ArrowUpRight :size="12" />
                           </div>
                        </div>
                    </div>
                 </div>
              </div>
           </div>

           <!-- Detail View Inside Panel -->
           <div v-else class="space-y-8 animate-fade-in">
              <button @click="activeAnnouncement = null" class="flex items-center gap-2 text-[10px] font-black opacity-40 hover:opacity-100 transition-all uppercase tracking-widest">
                 <X :size="14" /> 返回列表
              </button>
              
              <div class="space-y-6">
                 <div class="flex items-center gap-3">
                    <span :class="['px-4 py-1.5 rounded-full border text-[10px] font-black uppercase tracking-widest', getTypeColor(activeAnnouncement.type)]">
                       {{ getTypeLabel(activeAnnouncement.type) }}
                    </span>
                    <span class="text-[11px] font-black opacity-20 tracking-widest">{{ activeAnnouncement.date }}</span>
                 </div>
                 <h2 class="text-3xl font-black tracking-tighter leading-tight">{{ activeAnnouncement.title }}</h2>
                 <div class="flex items-center gap-3 py-4 border-y border-white/5">
                    <div class="w-8 h-8 rounded-xl bg-blue-500/10 border border-blue-500/20 flex items-center justify-center text-[10px] font-black text-blue-500">签</div>
                    <div class="flex flex-col">
                       <span class="text-[10px] font-black uppercase tracking-widest opacity-80">{{ activeAnnouncement.author }}</span>
                       <span class="text-[8px] opacity-40 font-black uppercase tracking-[0.2em]">系统消息分发节点</span>
                    </div>
                 </div>
                 <div class="text-[16px] leading-relaxed opacity-60 font-medium whitespace-pre-wrap py-2">
                    {{ activeAnnouncement.content }}
                 </div>
                 <div class="pt-6 border-t border-white/5">
                    <div class="flex items-center gap-4 p-5 rounded-3xl bg-blue-500/5 border border-blue-500/10 text-blue-500">
                       <div class="w-10 h-10 rounded-xl bg-blue-500/10 flex items-center justify-center shadow-lg shadow-blue-500/5">
                          <Send :size="18" />
                       </div>
                       <div>
                          <p class="text-[12px] font-black">该提示已同步到当前用户终端</p>
                          <p class="text-[9px] opacity-40 font-black uppercase tracking-widest">请根据内容及时处理</p>
                       </div>
                    </div>
                 </div>
              </div>
           </div>
        </div>

        <!-- Panel Footer Footer -->
        <footer :class="['p-8 border-t flex flex-col gap-4', themeClasses.border]">
           <button class="w-full py-4 bg-blue-600 text-white rounded-2xl text-[11px] font-black uppercase tracking-[0.2em] shadow-xl shadow-blue-600/20 hover:bg-blue-500 transition-all flex items-center justify-center gap-3">
              <Megaphone :size="14" /> 查看全部系统提示
           </button>
           <p class="text-[9px] text-center opacity-30 font-black uppercase tracking-[0.3em]">消息状态由系统实时同步</p>
        </footer>
      </div>
    </transition>
  </div>
</template>

<style scoped>
.slide-right-enter-active, .slide-right-leave-active {
  transition: all 0.6s cubic-bezier(0.16, 1, 0.3, 1);
}
.slide-right-enter-from, .slide-right-leave-to {
  transform: translateX(100%);
  opacity: 0.5;
}

.fade-enter-active, .fade-leave-active {
  transition: opacity 0.5s ease;
}
.fade-enter-from, .fade-leave-to {
  opacity: 0;
}

.animate-fade-in {
  animation: fadeIn 0.4s ease-out forwards;
}
@keyframes fadeIn {
  from { opacity: 0; transform: translateY(10px); }
  to { opacity: 1; transform: translateY(0); }
}

.custom-scrollbar::-webkit-scrollbar {
  width: 4px;
}
.custom-scrollbar::-webkit-scrollbar-track {
  background: transparent;
}
.custom-scrollbar::-webkit-scrollbar-thumb {
  background: rgba(255, 255, 255, 0.1);
  border-radius: 10px;
}
</style>
