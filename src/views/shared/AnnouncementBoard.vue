<script setup lang="ts">
import { ref, computed, onMounted, watch } from 'vue';
import {
  Megaphone, Search, Pin, ShieldAlert,
  CheckCircle2, AlertTriangle, Send,
  Calendar, User, ArrowUpRight, Plus,
  Edit3, Trash2, X
} from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';
import { useAuth } from '../../composables/useAuth';
import { useAnnouncements, type Announcement } from '../../composables/useAnnouncements';
import type { LoginUserInfo } from '../../api/types';

const props = withDefaults(defineProps<{
  activeSubTab: string;
  canManage?: boolean;
  canUseDrafts?: boolean;
  pageTitle?: string;
  manageTitle?: string;
}>(), {
  canManage: false,
  canUseDrafts: false,
  pageTitle: '全部公告',
  manageTitle: '监管员公告发布与管理控制台',
});

const { themeClasses, currentTheme } = useTheme();
const { currentUser } = useAuth();
const {
  announcements,
  loadAnnouncements,
  saveAnnouncement: persistAnnouncement,
  removeAnnouncement: performDelete,
  openAnnouncement,
} = useAnnouncements();
const drafts = ref<Announcement[]>([]);
const publishedAnnouncements = ref<Announcement[]>([]);

// Management State
const isEditing = ref(false);
const editingId = ref<string | null>(null);
const activeManageTab = ref<'published' | 'drafts'>('published');

const form = ref({
  title: '',
  content: '',
  type: 'notice' as Announcement['type'],
  isPinned: false,
  author: '监管员',
  publisherId: currentUser.value?.id,
});

// Detail State
const selectedAnnouncement = ref<Announcement | null>(null);

const searchText = ref('');
const searchDate = ref('');
const activeCategory = ref('all');

const isViewMode = computed(() => props.activeSubTab === 'view' || !props.activeSubTab || props.activeSubTab === 'overview');
const isManageMode = computed(() => props.canManage && props.activeSubTab === 'manage');

const categories = computed(() => [
  { id: 'all', label: props.pageTitle },
  { id: 'notice', label: '系统通知' },
  { id: 'alert', label: '安全提醒' },
  { id: 'policy', label: '政策法规' },
  { id: 'assessment', label: '考核通报' },
  { id: 'internal', label: '内部管理' },
]);

const filteredAnnouncements = computed(() => {
  const source = isManageMode.value
    ? (activeManageTab.value === 'drafts' ? drafts.value : publishedAnnouncements.value)
    : announcements.value;

  return source.filter(a => {
    const matchesSearch = !searchText.value || a.title.includes(searchText.value) || a.content.includes(searchText.value);
    const matchesCategory = activeCategory.value === 'all' || a.type === activeCategory.value;
    const matchesDate = !searchDate.value || a.date === searchDate.value;
    return matchesSearch && matchesCategory && matchesDate;
  }).sort((a, b) => {
    if (a.isPinned !== b.isPinned) return a.isPinned ? -1 : 1;
    return new Date(b.date).getTime() - new Date(a.date).getTime();
  });
});

const getTypeStyle = (type: string) => {
  switch (type) {
    case 'notice': return { color: 'text-blue-500', bg: 'bg-blue-500/10', border: 'border-blue-500/20', label: '系统通知' };
    case 'alert': return { color: 'text-amber-500', bg: 'bg-amber-500/10', border: 'border-amber-500/20', label: '安全提醒' };
    case 'policy': return { color: 'text-emerald-500', bg: 'bg-emerald-500/10', border: 'border-emerald-500/20', label: '政策法规' };
    case 'assessment': return { color: 'text-purple-500', bg: 'bg-purple-500/10', border: 'border-purple-500/20', label: '考核通报' };
    case 'internal': return { color: 'text-slate-500', bg: 'bg-slate-500/10', border: 'border-slate-500/20', label: '内部管理' };
    default: return { color: 'text-blue-500', bg: 'bg-blue-500/10', border: 'border-blue-500/20', label: '常规信息' };
  }
};

const viewAnnouncement = async (a: Announcement) => {
  selectedAnnouncement.value = a;
  if (!a.isRead) {
    await openAnnouncement(a.id);
    a.isRead = true;
    a.readCount = (a.readCount ?? 0) + 1;
  }
};

const startCreate = () => {
  isEditing.value = true;
  editingId.value = null;
  form.value = {
    title: '',
    content: '',
    type: 'notice',
    isPinned: false,
    author: currentUser.value?.realName || '系统管理员',
    publisherId: currentUser.value?.id,
  };
};

const startEdit = (a: Announcement) => {
  isEditing.value = true;
  editingId.value = String(a.id);
  form.value = {
    title: a.title,
    content: a.content,
    type: a.type,
    isPinned: a.isPinned,
    author: a.author,
    publisherId: (a as any).publisherId ?? currentUser.value?.id,
  };
};

// Notification & Modal State
const notification = ref<{ message: string; type: 'success' | 'error' | 'info' | null }>({ message: '', type: null });
const confirmModal = ref<{ show: boolean; title: string; content: string; onConfirm: () => void; onCancel: () => void } | null>(null);

const showNotification = (msg: string, type: 'success' | 'error' | 'info' = 'success') => {
  notification.value = { message: msg, type };
  setTimeout(() => {
    notification.value = { message: '', type: null };
  }, 3000);
};

const requestDeleteAnnouncement = (id: string | number, isDraft: boolean = false) => {
  confirmModal.value = {
    show: true,
    title: isDraft ? '确认移除草稿' : '确认移除公告',
    content: `您正在执行永久移除操作。确定要从系统中彻底删除这条${isDraft ? '未发布的草稿' : '已发布的公告数据'}吗？`,
    onCancel: () => { confirmModal.value = null; },
    onConfirm: async () => {
      await performDelete(id);
      publishedAnnouncements.value = publishedAnnouncements.value.filter(item => String(item.id) !== String(id));
      drafts.value = drafts.value.filter(item => String(item.id) !== String(id));
      announcements.value = announcements.value.filter(item => String(item.id) !== String(id));
      await loadPageData();
      showNotification('记录已成功从系统中移除', 'success');
      confirmModal.value = null;
    }
  };
};

const saveAnnouncement = async () => {
  if (!form.value.title || !form.value.content || !form.value.author) {
    showNotification('发布授权失败：公告标题、详细正文及签发部门均不能为空', 'error');
    return;
  }

  try {
    const targetId = editingId.value ? Number(editingId.value) : undefined;
    await persistAnnouncement({
      title: form.value.title,
      content: form.value.content,
      type: form.value.type,
      authorName: form.value.author,
      pinned: form.value.isPinned,
      status: 1,
      publisherId: form.value.publisherId,
    }, targetId);
    activeManageTab.value = 'published';
    isEditing.value = false;
    editingId.value = null;
    await loadPageData();
    showNotification(targetId ? '公告已更新' : '公告已发布', 'success');
  } catch (error: any) {
    showNotification(error?.message || '公告保存失败', 'error');
  }
};

const saveAsDraft = async () => {
  if (!form.value.title || !form.value.content) {
    showNotification('存为草稿失败：请填写标题与详细正文内容', 'error');
    return;
  }

  try {
    const targetId = editingId.value ? Number(editingId.value) : undefined;
    await persistAnnouncement({
      title: form.value.title,
      content: form.value.content,
      type: form.value.type,
      authorName: form.value.author,
      pinned: form.value.isPinned,
      status: 0,
      publisherId: currentUser.value?.id,
    }, targetId);
    activeManageTab.value = 'drafts';
    isEditing.value = false;
    editingId.value = null;
    await loadPageData();
    showNotification(currentUser.value?.role === 1 ? '草稿已保存到当前超管账号下' : '草稿已安全存入本地控制中心', 'info');
  } catch (error: any) {
    showNotification(error?.message || '草稿保存失败', 'error');
  }
};

const loadPageData = async () => {
  if (isManageMode.value) {
    await loadAnnouncements({ page: 1, pageSize: 100, manageMode: true, status: 1 });
    publishedAnnouncements.value = [...announcements.value];
    await loadAnnouncements({ page: 1, pageSize: 100, manageMode: true, status: 0 });
    drafts.value = [...announcements.value];
    announcements.value = [...publishedAnnouncements.value];
  } else {
    await loadAnnouncements({ page: 1, pageSize: 100 });
  }
};

onMounted(() => {
  loadPageData().catch(() => undefined);
});

watch(() => props.activeSubTab, () => {
  if (!isEditing.value) {
    loadPageData().catch(() => undefined);
  }
});

watch(activeManageTab, () => {
  if (isManageMode.value && !isEditing.value) {
    loadPageData().catch(() => undefined);
  }
});
</script>

<template>
  <div class="h-full flex flex-col space-y-8 pb-12 animate-fade-rise">
    
    <!-- Tab Controls & Search Header -->
    <div :class="['p-4 rounded-[2.5rem] border flex items-center justify-between gap-4 transition-all', themeClasses.surface, themeClasses.border, currentTheme === 'snow' ? 'bg-white shadow-sm' : '']">
       <!-- 分类按钮 -->
       <div v-if="isManageMode && isEditing" class="pl-8 flex-1">
          <button @click="isEditing = false" class="flex items-center gap-3 text-xs font-black uppercase tracking-widest opacity-40 hover:opacity-100 transition-all">
             <X :size="16" /> 返回列表
          </button>
       </div>
       <div v-else-if="isViewMode" class="flex items-center gap-2 pl-4 overflow-x-auto no-scrollbar flex-1">
          <div v-for="cat in categories" :key="cat.id" 
               @click="activeCategory = cat.id"
               :class="[
                  'px-6 py-2.5 rounded-full text-[11px] font-black uppercase tracking-widest cursor-pointer transition-all border shrink-0',
                  activeCategory === cat.id 
                    ? 'bg-blue-600 text-white border-blue-600 shadow-lg shadow-blue-600/20' 
                    : (currentTheme === 'snow' ? 'bg-slate-50 border-slate-200 text-slate-400 hover:text-slate-900 hover:border-slate-300' : 'border-white/5 opacity-40 hover:opacity-100 hover:bg-white/5')
               ]">
             {{ cat.label }}
          </div>
       </div>
       <div v-else class="pl-6 flex-1">
          <h2 class="text-xs font-black uppercase tracking-[0.4em] opacity-40">{{ manageTitle }}</h2>
       </div>

       <div class="flex items-center gap-4 shrink-0 pr-2">
          <!-- 日期搜索 -->
          <div v-if="isViewMode" :class="['flex items-center gap-2 rounded-full px-5 py-3 border transition-all group/date', currentTheme === 'snow' ? 'bg-slate-50 border-slate-200 hover:border-blue-500/30' : 'bg-black/10 border-white/5 hover:bg-blue-500/5 hover:border-blue-500/20']">
             <Calendar :size="14" :class="['transition-colors', currentTheme === 'snow' ? 'text-slate-400 group-hover/date:text-blue-500' : 'opacity-30 group-hover/date:text-blue-500']" />
             <div class="relative min-w-[90px] flex items-center">
                <span :class="['text-[12px] font-black w-full text-center', currentTheme === 'snow' ? 'text-slate-600' : '']">{{ searchDate || '按日期检索' }}</span>
                <input v-model="searchDate" type="date" class="absolute inset-0 opacity-0 cursor-pointer outline-none focus:ring-0 z-10" />
             </div>
             <button v-if="searchDate" @click.stop="searchDate = ''" 
                     class="p-1 px-2 -mr-2 rounded-full hover:bg-red-500/10 text-red-500/40 hover:text-red-500 transition-all z-20">
                <X :size="14" />
             </button>
          </div>

          <!-- 搜索框 -->
          <div :class="[
            'flex items-center gap-3 rounded-[2rem] px-5 py-3 border transition-all group focus-within:ring-2 focus-within:ring-blue-500/20 min-w-[300px]',
            currentTheme === 'snow' ? 'bg-slate-50 border-slate-200' : 'bg-black/10 border-white/5 active:border-white/10'
          ]">
             <div class="p-1 px-2 rounded-lg bg-blue-500/10 text-blue-500">
                <Search :size="16" />
             </div>
             <input v-model="searchText" type="text" placeholder="输入关键词检索公告..." :class="['bg-transparent border-none text-[13px] font-bold flex-1 p-0 focus:ring-0 outline-none placeholder:opacity-30', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']" />
          </div>

          <button v-if="isManageMode && !isEditing" @click="startCreate" class="px-8 py-3 bg-blue-600 text-white rounded-full text-xs font-black uppercase tracking-widest shadow-lg shadow-blue-600/20 hover:scale-105 active:scale-95 transition-all flex items-center gap-2">
             <Plus :size="16" /> 新增发布
          </button>
       </div>
    </div>

    <!-- MAIN CONTENT VIEW -->
    <div v-if="isViewMode && !selectedAnnouncement" class="grid grid-cols-1 lg:grid-cols-2 gap-6 overflow-y-auto custom-scrollbar pr-2">
       <div v-for="a in filteredAnnouncements" :key="a.id" 
            @click="viewAnnouncement(a)"
            :class="['group p-10 border rounded-[3rem] transition-all duration-500 relative cursor-pointer', 
                     themeClasses.surface, themeClasses.border, 
                     a.isPinned ? 'ring-1 ring-amber-500/20 border-amber-500/10 shadow-[0_0_20px_rgba(245,158,11,0.05)]' : (currentTheme === 'snow' ? 'border-slate-200 hover:border-slate-300 hover:bg-slate-50/80' : 'border-white/5 hover:border-white/10 hover:bg-white/[0.02]')]">
          
          <div class="flex flex-col h-full space-y-6">
             <div class="flex items-center justify-between">
                <div class="flex items-center gap-3">
                   <div v-if="!a.isRead" class="w-2 h-2 bg-red-500 rounded-full shadow-[0_0_8px_rgba(239,68,68,0.5)]"></div>
                   
                   <div v-if="a.isPinned" class="flex items-center gap-2 px-3 py-1 bg-amber-500/10 text-amber-500 border border-amber-500/20 rounded-full text-[9px] font-black uppercase tracking-widest">
                      <Pin :size="10" /> 置顶公告
                   </div>
                   <div :class="['px-3 py-1 rounded-full text-[9px] font-black uppercase tracking-widest border', getTypeStyle(a.type).bg, getTypeStyle(a.type).color, getTypeStyle(a.type).border]">
                      {{ getTypeStyle(a.type).label }}
                   </div>
                </div>
                <span class="text-[10px] font-mono opacity-20 font-bold uppercase">{{ a.date }}</span>
             </div>

             <div class="flex-1">
                <h3 :class="['text-xl font-black tracking-tight mb-4 group-hover:text-blue-500 transition-colors leading-snug', !a.isRead ? 'opacity-100' : 'opacity-50']">{{ a.title }}</h3>
                <p class="text-[13px] leading-relaxed opacity-30 font-medium line-clamp-2">{{ a.content }}</p>
             </div>

             <div :class="['pt-6 border-t flex items-center justify-between', themeClasses.border]">
                <div class="flex items-center gap-4">
                   <div class="flex items-center gap-2">
                      <div class="w-7 h-7 rounded-xl bg-blue-500/10 flex items-center justify-center text-blue-500 opacity-60">
                         <User :size="12" />
                      </div>
                      <span class="text-[10px] font-black uppercase tracking-widest opacity-30">{{ a.author }}</span>
                   </div>
                   <span class="text-[10px] opacity-20 font-black uppercase flex items-center gap-1.5">
                      <Eye :size="12" /> {{ a.readCount }} 阅读
                   </span>
                </div>
                
                <div class="flex items-center gap-1 text-blue-500 text-[10px] font-black uppercase tracking-widest opacity-0 group-hover:opacity-100 transition-all transform translate-x-2 group-hover:translate-x-0">
                   <ArrowUpRight :size="14" />
                </div>
             </div>
          </div>
       </div>
    </div>

    <!-- MANAGEMENT VIEW -->
    <div v-else-if="isManageMode" class="flex-1 overflow-hidden flex flex-col gap-8">
       
       <div v-if="!isEditing" class="flex items-center justify-between mb-2">
          <div :class="['flex p-1 rounded-2xl border', themeClasses.surface, themeClasses.border]">
             <button @click="activeManageTab = 'published'" 
                     :class="['px-8 py-2.5 rounded-xl text-[11px] font-black uppercase tracking-widest transition-all', activeManageTab === 'published' ? 'bg-blue-600 text-white shadow-lg shadow-blue-600/20' : 'opacity-40 hover:opacity-100']">
                已发布 ({{ announcements.length }})
             </button>
             <button v-if="canUseDrafts" @click="activeManageTab = 'drafts'" 
                     :class="['px-8 py-2.5 rounded-xl text-[11px] font-black uppercase tracking-widest transition-all', activeManageTab === 'drafts' ? 'bg-blue-600 text-white shadow-lg shadow-blue-600/20' : 'opacity-40 hover:opacity-100']">
                草稿箱 ({{ drafts.length }})
             </button>
          </div>
       </div>

       <!-- Redesigned Editing Form -->
       <div v-if="isEditing" :class="['p-12 border-2 rounded-[3.5rem] animate-fade-in relative transition-all duration-700 shadow-2xl flex flex-col gap-10', themeClasses.surface, themeClasses.border]">
          <div class="flex justify-between items-start">
             <div class="flex items-center gap-6">
                <div class="w-16 h-16 rounded-3xl bg-blue-600 text-white flex items-center justify-center shadow-2xl shadow-blue-600/30">
                   <Edit3 v-if="editingId" :size="28" />
                   <Plus v-else :size="28" />
                </div>
                <div>
                   <h2 class="text-3xl font-black uppercase tracking-tight">{{ editingId ? '修改公告' : '发布公告' }}</h2>
                   <p class="text-[11px] font-black opacity-30 mt-1 uppercase tracking-[0.4em]">Integrated Authority Command Console</p>
                </div>
             </div>
             <button @click="isEditing = false" class="w-12 h-12 rounded-2xl bg-white/5 flex items-center justify-center hover:bg-red-500/10 hover:text-red-500 transition-all">
                <X :size="24" />
             </button>
          </div>

          <!-- 左右对齐的网格布局 -->
          <div class="grid grid-cols-1 lg:grid-cols-2 gap-12 flex-1 items-start">
             <!-- 左侧：元数据与配置 -->
             <div class="space-y-8 flex flex-col">
                <div class="space-y-8">
                   <div class="space-y-3">
                      <label :class="['text-[11px] font-black uppercase tracking-[0.2em] ml-1', currentTheme === 'snow' ? 'text-slate-900' : 'opacity-40']">公告主题标题</label>
                      <input v-model="form.title" type="text" placeholder="输入核心标题..." 
                             :class="['w-full px-8 py-6 border-2 rounded-2xl text-[16px] font-bold outline-none focus:border-blue-500 transition-all', 
                                     themeClasses.border,
                                     currentTheme === 'snow' ? 'bg-white text-slate-900' : 'bg-black/20 text-white']" />
                   </div>
                   
                   <div class="grid grid-cols-2 gap-8">
                      <div class="space-y-3">
                         <label :class="['text-[11px] font-black uppercase tracking-[0.2em] ml-1', currentTheme === 'snow' ? 'text-slate-900' : 'opacity-40']">分类属性</label>
                         <div class="relative">
                            <select v-model="form.type" :class="['w-full px-8 py-6 border-2 rounded-2xl text-[14px] font-bold outline-none focus:border-blue-500 appearance-none cursor-pointer', 
                                             themeClasses.border,
                                             currentTheme === 'snow' ? 'bg-white text-slate-900' : 'bg-black/20 text-white']">
                               <option v-for="cat in categories.slice(1)" :key="cat.id" :value="cat.id">{{ cat.label }}</option>
                            </select>
                            <ArrowUpRight :size="16" class="absolute right-6 top-1/2 -translate-y-1/2 rotate-90 opacity-20 pointer-events-none" />
                         </div>
                      </div>
                      <div class="space-y-3">
                         <label :class="['text-[11px] font-black uppercase tracking-[0.2em] ml-1', currentTheme === 'snow' ? 'text-slate-900' : 'opacity-40']">签发部门</label>
                         <input v-model="form.author" type="text" :class="['w-full px-8 py-6 border-2 rounded-2xl text-[14px] font-bold outline-none focus:border-blue-500', 
                                         themeClasses.border,
                                         currentTheme === 'snow' ? 'bg-white text-slate-900' : 'bg-black/20 text-white']" />
                      </div>
                   </div>

                   <div @click="form.isPinned = !form.isPinned" 
                        :class="['flex items-center gap-6 p-8 rounded-3xl border-2 cursor-pointer transition-all shadow-sm', form.isPinned ? 'bg-amber-500/10 border-amber-500/40 shadow-amber-500/5' : 'bg-black/20 border-white/5 opacity-50']">
                      <div :class="['w-8 h-8 rounded-xl flex items-center justify-center transition-all', form.isPinned ? 'bg-amber-500 text-white' : 'bg-white/10']">
                         <Pin :size="18" />
                      </div>
                      <div class="flex flex-col">
                         <span :class="['text-sm font-black uppercase tracking-wider', form.isPinned ? 'text-amber-500' : 'opacity-40']">全局置顶显示</span>
                         <span class="text-[11px] opacity-30 font-medium">该公告将在列表首位锁定，并带有置顶视觉标签</span>
                      </div>
                   </div>
                </div>

                <div class="p-8 rounded-3xl bg-blue-500/5 border-2 border-blue-500/10 flex items-center gap-6">
                   <div class="w-12 h-12 rounded-2xl bg-blue-500/20 text-blue-500 flex items-center justify-center">
                      <ShieldAlert :size="24" />
                   </div>
                   <div class="flex-1">
                      <p class="text-[11px] font-black uppercase tracking-widest text-blue-500 opacity-60 mb-1">发布校验</p>
                      <p class="text-[13px] font-bold opacity-40">所有发布内容均会同步至云控中心大屏实时流</p>
                   </div>
                </div>
             </div>

             <!-- 右侧：正文内容 -->
             <div class="flex flex-col space-y-3 h-full">
                <label :class="['text-[11px] font-black uppercase tracking-[0.2em] ml-1', currentTheme === 'snow' ? 'text-slate-900' : 'opacity-40']">详细正文阐述</label>
                <textarea v-model="form.content" placeholder="在此输入详细的公告说明内容..." 
                          :class="['w-full flex-1 px-10 py-10 border-2 rounded-[3.5rem] text-[18px] font-medium leading-[1.8] outline-none focus:border-blue-500 transition-all no-scrollbar min-h-[450px]', 
                                  themeClasses.border,
                                  currentTheme === 'snow' ? 'bg-white text-slate-900' : 'bg-black/20 text-white']"></textarea>
             </div>
          </div>

          <div class="mt-4 pt-10 border-t border-white/5 flex gap-4 justify-end">
             <button @click="isEditing = false" class="px-10 py-4 rounded-2xl bg-white/5 text-[11px] font-black uppercase tracking-widest hover:bg-white/10 transition-all">废弃并返回</button>
             <button v-if="canUseDrafts" @click="saveAsDraft" class="px-10 py-4 rounded-2xl border-2 border-white/5 text-[11px] font-black uppercase tracking-widest hover:bg-white/5 transition-all flex items-center gap-2">
                <X :size="16" class="rotate-45" /> {{ editingId && activeManageTab === 'drafts' ? '更新草稿' : '存为草稿' }}
             </button>
             <button @click="saveAnnouncement" class="px-14 py-4 bg-blue-600 text-white rounded-2xl text-[11px] font-black uppercase tracking-[0.3em] shadow-2xl shadow-blue-600/40 hover:bg-blue-500 hover:scale-[1.02] active:scale-[0.98] transition-all flex items-center gap-3">
                <Send :size="18" /> {{ editingId ? '更新并发布' : '确认授权并发布' }}
             </button>
          </div>
       </div>

       <!-- Manage List -->
       <div v-else :class="['flex-1 border rounded-[3rem] overflow-hidden flex flex-col transition-all duration-700', themeClasses.surface, themeClasses.border]">
          <div class="overflow-x-auto flex-1 custom-scrollbar">
             <table class="w-full text-left border-collapse">
                <thead>
                   <tr class="bg-black/10 text-[10px] font-black uppercase tracking-[0.3em] opacity-40">
                      <th class="px-10 py-6 text-center">固定</th>
                      <th class="px-10 py-6 text-center">发布人</th>
                      <th class="px-10 py-6 text-center">公告标题</th>
                      <th class="px-10 py-6 text-center">类型</th>
                      <th class="px-10 py-6 text-center">{{ activeManageTab === 'published' ? '发布日期' : '保存日期' }}</th>
                      <th v-if="activeManageTab === 'published'" class="px-10 py-6 text-center">阅读</th>
                      <th class="px-10 py-6 text-center">操作</th>
                   </tr>
                </thead>
                <tbody class="divide-y divide-white/5">
                   <tr v-for="a in filteredAnnouncements" :key="a.id" class="hover:bg-white/[0.02] transition-colors group">
                      <td class="px-10 py-6 text-center">
                         <Pin v-if="a.isPinned" inline-block :size="14" class="text-amber-500" />
                         <span v-else class="text-[10px] opacity-10 inline-block">-</span>
                      </td>
                      <td class="px-10 py-6 text-center">
                         <span class="text-[11px] font-bold opacity-50">{{ a.author }}</span>
                      </td>
                      <td class="px-10 py-6 text-center">
                         <span class="text-sm font-bold opacity-80 group-hover:text-blue-500 transition-all">{{ a.title }}</span>
                      </td>
                      <td class="px-10 py-6 text-center">
                         <span :class="['text-[9px] font-black px-3 py-1 rounded-full uppercase border', getTypeStyle(a.type).color, getTypeStyle(a.type).border, getTypeStyle(a.type).bg]">
                            {{ getTypeStyle(a.type).label }}
                         </span>
                      </td>
                      <td class="px-10 py-6 text-center">
                         <span class="text-[11px] font-mono opacity-40">{{ a.date }}</span>
                      </td>
                      <td v-if="activeManageTab === 'published'" class="px-10 py-6 text-center">
                         <span class="text-[11px] font-mono opacity-40">{{ a.readCount }}</span>
                      </td>
                      <td class="px-10 py-6 text-center">
                         <div class="flex items-center justify-center gap-3 opacity-0 group-hover:opacity-100 transition-all scale-95 group-hover:scale-100">
                            <button @click.stop="startEdit(a)" class="p-2.5 rounded-lg hover:bg-blue-500/20 text-blue-400" :title="activeManageTab === 'drafts' ? '继续编辑' : '编辑'">
                               <Edit3 :size="16" />
                            </button>
                            <button @click.stop="requestDeleteAnnouncement(a.id, activeManageTab === 'drafts')" class="p-2.5 rounded-lg hover:bg-red-500/20 text-red-500" title="删除">
                               <Trash2 :size="16" />
                            </button>
                         </div>
                      </td>
                   </tr>
                   <tr v-if="filteredAnnouncements.length === 0">
                      <td :colspan="activeManageTab === 'published' ? 7 : 6" class="px-10 py-20 text-center opacity-20 italic text-sm">
                         暂无相关的{{ activeManageTab === 'drafts' ? '草稿' : '公告' }}记录
                      </td>
                   </tr>
                </tbody>
             </table>
          </div>
       </div>
    </div>

    <!-- CUSTOM NOTIFICATION TOAST -->
    <Teleport to="body">
       <transition name="fade">
          <div v-if="notification.message" 
               :class="['fixed bottom-10 left-1/2 -translate-x-1/2 z-[10001] px-8 py-4 rounded-2xl shadow-2xl flex items-center gap-4 animate-scale-in border-2', 
                        notification.type === 'error' ? 'bg-red-500 border-red-400 text-white' : 'bg-blue-600 border-blue-500 text-white']">
             <ShieldAlert v-if="notification.type === 'error'" :size="20" />
             <CheckCircle2 v-else :size="20" />
             <span class="text-sm font-black uppercase tracking-widest">{{ notification.message }}</span>
          </div>
       </transition>
    </Teleport>

    <!-- CUSTOM CONFIRMATION MODAL -->
    <Teleport to="body">
       <transition name="fade">
          <div v-if="confirmModal?.show" class="fixed inset-0 z-[10000] flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm">
             <div :class="['w-full max-w-md p-10 rounded-[2.5rem] border-2 shadow-2xl animate-scale-in', 
                          currentTheme === 'snow' ? 'bg-white border-slate-200 text-slate-800' : 'bg-[#1a1c23] border-white/10 text-white']">
                <div class="flex items-center gap-4 mb-6">
                   <div class="w-12 h-12 rounded-2xl bg-red-500/10 text-red-500 flex items-center justify-center">
                      <AlertTriangle :size="24" />
                   </div>
                   <h3 class="text-xl font-black uppercase tracking-tight">{{ confirmModal.title }}</h3>
                </div>
                <p class="text-[14px] leading-relaxed opacity-60 font-medium mb-10">{{ confirmModal.content }}</p>
                <div class="flex gap-4">
                   <button @click="confirmModal.onCancel()" class="flex-1 py-4 rounded-2xl bg-white/5 hover:bg-white/10 text-[11px] font-black uppercase tracking-widest transition-all">取消</button>
                   <button @click="confirmModal.onConfirm()" class="flex-1 py-4 rounded-2xl bg-red-500 text-white text-[11px] font-black uppercase tracking-widest hover:bg-red-600 shadow-lg shadow-red-500/20 transition-all">确认删除</button>
                </div>
             </div>
          </div>
       </transition>
    </Teleport>

    <!-- IN-PLACE DETAIL VIEW -->
    <div v-if="isViewMode && selectedAnnouncement" 
         :class="['p-12 md:p-16 rounded-[3.5rem] border transition-all duration-500 relative animate-fade-in', themeClasses.surface, themeClasses.border]">
       
       <button @click="selectedAnnouncement = null" 
               class="absolute right-10 top-10 w-12 h-12 rounded-2xl flex items-center justify-center transition-all bg-black/5 hover:bg-black/10 dark:bg-white/5 dark:hover:bg-white/10 group">
          <X :size="20" class="opacity-40 group-hover:opacity-100" />
       </button>
       
       <div class="max-w-4xl mx-auto space-y-12">
          <div class="flex flex-wrap items-center gap-6">
             <div :class="['px-6 py-2 rounded-xl border text-[11px] font-black uppercase tracking-widest flex items-center gap-2.5', 
                         getTypeStyle(selectedAnnouncement.type).color, getTypeStyle(selectedAnnouncement.type).border, getTypeStyle(selectedAnnouncement.type).bg]">
                <span class="w-2 h-2 rounded-full bg-current shadow-[0_0_8px_currentColor]"></span>
                {{ getTypeStyle(selectedAnnouncement.type).label }}
             </div>
             <div class="flex items-center gap-2.5 text-[11px] font-bold tracking-widest opacity-40">
                <Calendar :size="15" class="text-blue-500" />
                <span>发布时间: <span>{{ selectedAnnouncement.date }}</span></span>
             </div>
          </div>

          <div class="space-y-6">
             <h1 class="text-4xl md:text-5.5xl font-black tracking-tight leading-[1.1]">
                {{ selectedAnnouncement.title }}
             </h1>
             <div class="w-24 h-2 bg-blue-600 rounded-full"></div>
          </div>
          
          <article class="text-[19px] md:text-[21px] leading-[1.8] font-medium whitespace-pre-wrap py-2 tracking-tight opacity-70">
             {{ selectedAnnouncement.content }}
          </article>

          <div class="pt-8 border-t border-white/5 space-y-10">
             <div class="flex items-center gap-6">
                <div class="w-14 h-14 rounded-2xl bg-blue-500 text-white flex items-center justify-center font-black text-xl shadow-xl shadow-blue-500/20">签</div>
                <div class="flex flex-col">
                   <div class="text-[16px] font-black tracking-wide">
                      签发人：{{ selectedAnnouncement.author }}
                   </div>
                   <div class="flex items-center gap-2 mt-1 opacity-40">
                      <ShieldAlert :size="12" class="text-blue-500" />
                      <span class="text-[9px] font-black uppercase tracking-[0.3em]">
                         智慧交通云控中心管理控制台
                      </span>
                   </div>
                </div>
             </div>
          </div>
       </div>
    </div>

  </div>
</template>

<style scoped>
.animate-fade-rise { animation: fade-rise 0.8s cubic-bezier(0.23, 1, 0.32, 1) both; }
.animate-fade-in { animation: fadeIn 0.4s ease-out forwards; }
.animate-scale-in { animation: scaleIn 0.5s cubic-bezier(0.34, 1.56, 0.64, 1) forwards; }

@keyframes fade-rise { from { opacity: 0; transform: translateY(30px); } to { opacity: 1; transform: translateY(0); } }
@keyframes fadeIn { from { opacity: 0; } to { opacity: 1; } }
@keyframes scaleIn { from { opacity: 0; transform: scale(0.95); } to { opacity: 1; transform: scale(1); } }

.no-scrollbar::-webkit-scrollbar { display: none; }
.custom-scrollbar::-webkit-scrollbar { width: 4px; }
.custom-scrollbar::-webkit-scrollbar-thumb { background: rgba(255, 255, 255, 0.05); border-radius: 10px; }

.fade-enter-active, .fade-leave-active { transition: opacity 0.4s ease; }
.fade-enter-from, .fade-leave-to { opacity: 0; }
</style>
