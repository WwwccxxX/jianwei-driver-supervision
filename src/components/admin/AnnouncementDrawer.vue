<script setup lang="ts">
import { ref, computed, onMounted, watch } from 'vue';
import { Bell, Search, Pin, Send, X, ArrowUpRight, CheckCheck } from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';
import { useAnnouncements } from '../../composables/useAnnouncements';

const props = defineProps<{ isOpen: boolean }>();
const emit = defineEmits(['close']);

const { themeClasses } = useTheme();
const { notifications, unreadNotifications, readNotifications, loadNotifications, openNotification, markAllRead } = useAnnouncements();

const searchText = ref('');
const activePanel = ref<'unread' | 'read'>('unread');
const activeNotification = ref<any>(null);

const sourceNotifications = computed(() => activePanel.value === 'unread' ? unreadNotifications.value : readNotifications.value);
const filteredNotifications = computed(() => {
  return sourceNotifications.value.filter(a => !searchText.value || a.title.includes(searchText.value) || a.content.includes(searchText.value));
});

const getTypeLabel = (type: string) => {
  switch (type) {
    case 'notice': return '个人通知';
    case 'alert': return '风险提醒';
    case 'policy': return '制度要求';
    case 'assessment': return '评分反馈';
    case 'internal': return '设备通知';
    default: return '系统通知';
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

const openDetail = async (item: any) => {
  await openNotification(item.id);
  activeNotification.value = { ...item, isRead: true };
};

const loadData = async () => {
  await loadNotifications({ page: 1, pageSize: 100 });
};

onMounted(loadData);
watch(() => props.isOpen, (value) => {
  if (value) loadData().catch(() => undefined);
});
</script>

<template>
  <div class="fixed inset-0 z-[1000] pointer-events-none overflow-hidden">
    <transition name="fade">
      <div v-if="isOpen" class="absolute inset-0 bg-black/60 backdrop-blur-md pointer-events-auto" @click="emit('close')"></div>
    </transition>

    <transition name="slide-right">
      <div v-if="isOpen" :class="['absolute right-0 top-0 bottom-0 w-[520px] border-l shadow-[0_0_100px_rgba(0,0,0,0.5)] pointer-events-auto flex flex-col', themeClasses.surface, themeClasses.border]">
        <header :class="['h-24 px-8 border-b flex items-center justify-between shrink-0', themeClasses.border]">
          <div class="flex items-center gap-4">
            <div class="w-10 h-10 rounded-xl bg-blue-500/10 border border-blue-500/20 flex items-center justify-center text-blue-500"><Bell :size="18" /></div>
            <div>
              <h2 class="text-[11px] font-black uppercase tracking-[0.4em] opacity-30 leading-none">个人通知</h2>
              <p class="text-xl font-black mt-1 uppercase tracking-tighter">未读与已读分栏</p>
            </div>
          </div>
          <button @click="emit('close')" class="p-3 rounded-xl hover:bg-white/5 transition-all opacity-40 hover:opacity-100"><X :size="20" /></button>
        </header>

        <div class="p-8 pb-4 space-y-4 shrink-0">
          <div class="flex items-center gap-3 bg-black/20 rounded-2xl px-5 py-3.5 border border-white/5 focus-within:border-blue-500/40 transition-all">
            <Search :size="16" class="opacity-20" />
            <input v-model="searchText" type="text" placeholder="搜索个人通知..." class="bg-transparent border-none text-[13px] font-bold p-0 focus:ring-0 w-full placeholder:opacity-20" />
          </div>
          <div class="flex items-center gap-2">
            <button @click="activePanel = 'unread'" :class="['px-4 py-2 rounded-full text-[10px] font-black border transition-all', activePanel === 'unread' ? 'bg-blue-500/10 text-blue-500 border-blue-500/20' : 'border-white/10 opacity-50']">未读 ({{ unreadNotifications.length }})</button>
            <button @click="activePanel = 'read'" :class="['px-4 py-2 rounded-full text-[10px] font-black border transition-all', activePanel === 'read' ? 'bg-emerald-500/10 text-emerald-500 border-emerald-500/20' : 'border-white/10 opacity-50']">已读 ({{ readNotifications.length }})</button>
            <button v-if="unreadNotifications.length" @click="markAllRead" class="ml-auto flex items-center gap-2 px-4 py-2 rounded-full text-[10px] font-black border border-white/10 hover:border-blue-500/20 hover:text-blue-500 transition-all"><CheckCheck :size="12" /> 全部已读</button>
          </div>
        </div>

        <div class="flex-1 overflow-y-auto p-6 md:p-8 custom-scrollbar space-y-4">
          <div v-if="!activeNotification" class="space-y-4">
            <div v-for="a in filteredNotifications" :key="a.id" @click="openDetail(a)" :class="['group p-6 rounded-[2rem] border cursor-pointer transition-all hover:translate-x-1', a.isPinned ? 'border-amber-500/30 bg-amber-500/[0.03]' : 'border-white/5 hover:border-white/10']">
              <div class="flex flex-col gap-3">
                <div class="flex items-center gap-2">
                  <span v-if="a.isPinned" class="flex items-center gap-1 text-[9px] font-black text-amber-500 uppercase tracking-widest bg-amber-500/10 px-2 py-0.5 rounded"><Pin :size="10" /> 优先处理</span>
                  <span :class="['text-[9px] font-black uppercase tracking-widest px-2 py-0.5 rounded-full border', getTypeColor(a.type)]">{{ getTypeLabel(a.type) }}</span>
                  <span class="text-[9px] opacity-20 font-black ml-auto tracking-widest">{{ a.date }}</span>
                </div>
                <h3 class="text-[17px] font-black tracking-tight leading-tight group-hover:text-blue-500 transition-colors">{{ a.title }}</h3>
                <p class="text-[12px] opacity-50 line-clamp-2 leading-relaxed font-medium">{{ a.content }}</p>
                <div class="flex items-center justify-between pt-2 border-t border-white/5 mt-1">
                  <span class="text-[9px] font-black opacity-30 uppercase tracking-widest">来源: {{ a.author }}</span>
                  <div class="flex items-center gap-3">
                    <span v-if="!a.isRead" class="text-[9px] font-black text-rose-500 uppercase tracking-widest">未读</span>
                    <span v-else class="text-[9px] font-black text-emerald-500 uppercase tracking-widest">已读</span>
                    <div class="flex items-center gap-1 text-blue-500 text-[10px] font-black opacity-0 group-hover:opacity-100 transition-all">查看详情 <ArrowUpRight :size="12" /></div>
                  </div>
                </div>
              </div>
            </div>
            <div v-if="filteredNotifications.length === 0" class="text-center text-sm opacity-30 py-16">当前没有{{ activePanel === 'unread' ? '未读通知' : '已读通知' }}</div>
          </div>

          <div v-else class="space-y-8 animate-fade-in">
            <button @click="activeNotification = null" class="flex items-center gap-2 text-[10px] font-black opacity-40 hover:opacity-100 transition-all uppercase tracking-widest"><X :size="14" /> 返回列表</button>
            <div class="space-y-6">
              <div class="flex items-center gap-3">
                <span :class="['px-4 py-1.5 rounded-full border text-[10px] font-black uppercase tracking-widest', getTypeColor(activeNotification.type)]">{{ getTypeLabel(activeNotification.type) }}</span>
                <span class="text-[11px] font-black opacity-20 tracking-widest">{{ activeNotification.date }}</span>
              </div>
              <h2 class="text-3xl font-black tracking-tighter leading-tight">{{ activeNotification.title }}</h2>
              <div class="flex items-center gap-3 py-4 border-y border-white/5">
                <div class="w-8 h-8 rounded-xl bg-blue-500/10 border border-blue-500/20 flex items-center justify-center text-[10px] font-black text-blue-500">通</div>
                <div class="flex flex-col">
                  <span class="text-[10px] font-black uppercase tracking-widest opacity-80">{{ activeNotification.author }}</span>
                  <span class="text-[8px] opacity-40 font-black uppercase tracking-[0.2em]">个人通知分发节点</span>
                </div>
              </div>
              <div class="text-[16px] leading-relaxed opacity-60 font-medium whitespace-pre-wrap py-2">{{ activeNotification.content }}</div>
              <div class="pt-6 border-t border-white/5">
                <div class="flex items-center gap-4 p-5 rounded-3xl bg-blue-500/5 border border-blue-500/10 text-blue-500">
                  <div class="w-10 h-10 rounded-xl bg-blue-500/10 flex items-center justify-center shadow-lg shadow-blue-500/5"><Send :size="18" /></div>
                  <div>
                    <p class="text-[12px] font-black">该通知仅发送给当前用户</p>
                    <p class="text-[9px] opacity-40 font-black uppercase tracking-widest">通知与公告已彻底拆分</p>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<style scoped>
.slide-right-enter-active, .slide-right-leave-active { transition: all 0.6s cubic-bezier(0.16, 1, 0.3, 1); }
.slide-right-enter-from, .slide-right-leave-to { transform: translateX(100%); opacity: 0.5; }
.fade-enter-active, .fade-leave-active { transition: opacity 0.5s ease; }
.fade-enter-from, .fade-leave-to { opacity: 0; }
.animate-fade-in { animation: fadeIn 0.4s ease-out forwards; }
@keyframes fadeIn { from { opacity: 0; transform: translateY(10px); } to { opacity: 1; transform: translateY(0); } }
.custom-scrollbar::-webkit-scrollbar { width: 4px; }
.custom-scrollbar::-webkit-scrollbar-track { background: transparent; }
.custom-scrollbar::-webkit-scrollbar-thumb { background: rgba(255,255,255,0.1); border-radius: 10px; }
</style>
