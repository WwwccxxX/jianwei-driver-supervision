<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue';
import {
  UserCheck, Mail,
  Trash2, Ban, Check, X, Search,
  Phone, MessageSquare, ArrowUpRight,
  User, UserPlus, Fingerprint, Activity,
  MapPin, Award,
  ChevronLeft, ChevronRight, Edit3,
  Bell, Key, ShieldCheck, Building2,
} from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';
import { authErrorMessage, getAdminApplies, reviewAdminApply } from '../../api/auth';
import { fetchUserAuditList, updateUserStatus } from '../../api/user-audit';
import type { AdminApplyListItem, UserAuditItem } from '../../api/types';

const props = defineProps<{
  activeSubTab: string;
}>();

const { themeClasses, currentTheme } = useTheme();

const auditList = ref<UserAuditItem[]>([]);

const selectedMember = ref<any>(null);
const requests = ref<AdminApplyListItem[]>([]);
const loadingRequests = ref(false);
const requestError = ref('');
const requestSuccess = ref('');
const currentPage = ref(1);
const pageSize = ref(10);
const searchText = ref('');
const companyFilter = ref('all');
const roleFilter = ref('all');
const statusFilter = ref('all');
const selectedRequests = ref<number[]>([]);
const requestActionLoading = ref<Record<number, boolean>>({});

const filteredAuditList = computed(() => {
  return auditList.value.filter(item => {
    const matchesSearch = item.name.includes(searchText.value) || item.phone.includes(searchText.value);
    const matchesCompany = companyFilter.value === 'all' || item.company.includes(
      companyFilter.value === 'sf' ? '顺丰' :
      companyFilter.value === 'jt' ? '极兔' :
      companyFilter.value === 'pa' ? '平安' : ''
    );
    const matchesRole = roleFilter.value === 'all' || item.type === roleFilter.value;
    const matchesStatus = statusFilter.value === 'all' || item.status === statusFilter.value;
    return matchesSearch && matchesCompany && matchesRole && matchesStatus;
  });
});

const onlineCount = computed(() => filteredAuditList.value.filter(i => i.lastActive === '刚刚').length);
const paginatedAuditList = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value;
  return filteredAuditList.value.slice(start, start + pageSize.value);
});
const totalPages = computed(() => Math.ceil(filteredAuditList.value.length / pageSize.value) || 1);
const totalRequests = computed(() => requests.value.length);

const formatCompany = (item: AdminApplyListItem) => item.companyName || '未填写企业';
const formatContactName = (item: AdminApplyListItem) => item.contactName || item.username || item.email;
const formatRequestDetail = (item: AdminApplyListItem) => item.purpose;

const loadAuditList = async () => {
  const company = companyFilter.value === 'sf' ? '顺丰' : companyFilter.value === 'jt' ? '极兔' : companyFilter.value === 'pa' ? '平安' : undefined;
  const result = await fetchUserAuditList({
    keyword: searchText.value || undefined,
    company,
    role: roleFilter.value,
    status: statusFilter.value,
    page: currentPage.value,
    pageSize: pageSize.value,
  });
  auditList.value = result?.list || [];
};

const loadRequests = async () => {
  loadingRequests.value = true;
  requestError.value = '';
  try {
    requests.value = await getAdminApplies(0);
    selectedRequests.value = selectedRequests.value.filter(id => requests.value.some(item => item.id === id));
  } catch (error: any) {
    requestError.value = authErrorMessage(error, '申请列表加载失败');
  } finally {
    loadingRequests.value = false;
  }
};

const toggleRequestSelection = (id: number) => {
  if (selectedRequests.value.includes(id)) {
    selectedRequests.value = selectedRequests.value.filter(item => item !== id);
  } else {
    selectedRequests.value.push(id);
  }
};

const toggleSelectAllRequests = () => {
  if (selectedRequests.value.length === requests.value.length) {
    selectedRequests.value = [];
  } else {
    selectedRequests.value = requests.value.map(r => r.id);
  }
};

const applyReview = async (reqId: number, approved: boolean) => {
  requestSuccess.value = '';
  requestError.value = '';
  requestActionLoading.value = { ...requestActionLoading.value, [reqId]: true };
  try {
    await reviewAdminApply(reqId, {
      status: approved ? 1 : 2,
      reason: approved ? '超级管理员审核通过' : '超级管理员审核拒绝',
    });
    requestSuccess.value = approved ? '已通过申请并创建管理员账号' : '已拒绝该申请';
    await loadRequests();
  } catch (error: any) {
    requestError.value = authErrorMessage(error, '审核操作失败');
  } finally {
    requestActionLoading.value = { ...requestActionLoading.value, [reqId]: false };
    selectedRequests.value = selectedRequests.value.filter(id => id !== reqId);
  }
};

const handleBatchApproval = async (approved: boolean) => {
  if (selectedRequests.value.length === 0) return;
  for (const reqId of [...selectedRequests.value]) {
    await applyReview(reqId, approved);
  }
};

const toggleStatus = async (item: any) => {
  const nextStatus = item.status === 'active' ? 'disabled' : 'active';
  await updateUserStatus(item.id, nextStatus === 'active' ? 1 : 0);
  item.status = nextStatus;
  item.lastActive = nextStatus === 'active' ? '刚刚' : '离线';
};

const handleRequest = async (reqId: number, approved: boolean) => {
  await applyReview(reqId, approved);
};

const openProfile = (member: any) => {
  selectedMember.value = { ...member };
};

const closeProfile = () => {
  selectedMember.value = null;
};

watch(() => props.activeSubTab, (tab) => {
  if (tab === 'requests') {
    loadRequests();
  }
  if (tab === 'list') {
    loadAuditList();
  }
}, { immediate: true });

watch([searchText, companyFilter, roleFilter, statusFilter, currentPage], () => {
  if (props.activeSubTab === 'list') {
    loadAuditList();
  }
});

onMounted(() => {
  if (props.activeSubTab === 'requests') {
    loadRequests();
  }
  if (props.activeSubTab === 'list') {
    loadAuditList();
  }
});
</script>

<template>
  <div class="h-full">
    <transition name="page" mode="out-in">
      <!-- MAIN VIEW -->
      <div v-if="!selectedMember" class="space-y-10 pb-12 animate-fade-rise">
        <!-- Audit List View -->
        <div v-if="activeSubTab === 'list'" class="space-y-6">
          <div :class="['p-2 rounded-[2.5rem] border shadow-2xl transition-all', themeClasses.surface, themeClasses.border]">
            <div class="flex items-center gap-3">
              <!-- Name Search -->
              <div :class="['flex items-center gap-3 rounded-[2rem] px-6 py-3.5 border flex-1 group transition-all', 
                 currentTheme === 'snow' ? 'bg-white border-slate-200 focus-within:ring-4 focus-within:ring-indigo-500/10' : 'bg-black/10 border-white/5 focus-within:bg-indigo-500/5 focus-within:border-indigo-500/20 shadow-inner']">
                 <Search :size="18" class="opacity-20" />
                 <input v-model="searchText" type="text" placeholder="搜索姓名或联系方式..." class="bg-transparent border-none text-[14px] font-bold flex-1 p-0 focus:ring-0 outline-none placeholder:opacity-20" />
              </div>

              <!-- Company Filter -->
              <div :class="['flex items-center gap-2 rounded-[2rem] p-1 border h-full', 
                 currentTheme === 'snow' ? 'bg-white border-slate-200' : 'bg-black/10 border-white/5']">
                 <div class="flex items-center gap-2 px-5 py-2.5 hover:bg-indigo-500/5 rounded-full transition-colors group">
                    <Building2 :size="16" class="opacity-30 group-hover:text-indigo-500" />
                    <select v-model="companyFilter" class="bg-transparent border-none text-[13px] font-black p-0 focus:ring-0 outline-none cursor-pointer min-w-[120px] appearance-none text-center">
                       <option value="all">所属公司 (全部)</option>
                       <option value="sf">顺丰速运</option>
                       <option value="jt">极兔速递</option>
                       <option value="pa">平安货运</option>
                    </select>
                 </div>
              </div>

              <!-- Role Filter -->
              <div :class="['flex items-center gap-2 rounded-[2rem] p-1 border h-full', 
                 currentTheme === 'snow' ? 'bg-white border-slate-200' : 'bg-black/10 border-white/5']">
                 <div class="flex items-center gap-2 px-5 py-2.5 hover:bg-indigo-500/5 rounded-full transition-colors group">
                    <ShieldCheck :size="16" class="opacity-30 group-hover:text-indigo-500" />
                    <select v-model="roleFilter" class="bg-transparent border-none text-[13px] font-black p-0 focus:ring-0 outline-none cursor-pointer min-w-[120px] appearance-none text-center">
                       <option value="all">身份权限 (全部)</option>
                       <option value="admin">管理者</option>
                       <option value="driver">驾驶员</option>
                    </select>
                 </div>
              </div>

              <!-- Status Filter -->
              <div :class="['flex items-center gap-2 rounded-[2rem] p-1 border h-full', 
                 currentTheme === 'snow' ? 'bg-white border-slate-200' : 'bg-black/10 border-white/5']">
                 <div class="flex items-center gap-2 px-5 py-2.5 hover:bg-emerald-500/5 rounded-full transition-colors group">
                    <Activity :size="16" class="opacity-30 group-hover:text-emerald-500" />
                    <select v-model="statusFilter" class="bg-transparent border-none text-[13px] font-black p-0 focus:ring-0 outline-none cursor-pointer min-w-[120px] appearance-none text-center">
                       <option value="all">账户状态 (全部)</option>
                       <option value="active">正常运行</option>
                       <option value="disabled">锁定禁入</option>
                    </select>
                 </div>
              </div>
            </div>
          </div>

          <!-- Table Content (Unified Admin Style) -->
          <div :class="['rounded-[3.5rem] border overflow-hidden flex flex-col shadow-xl transition-all min-h-[600px]', themeClasses.surface, themeClasses.border]">
            <div class="px-10 py-6 border-b border-black/5 flex items-center justify-between bg-black/[0.01]">
              <div class="flex items-center gap-4">
                <div class="w-2 h-2 rounded-full bg-emerald-500 animate-pulse"></div>
                <p class="text-sm font-bold opacity-60">当前筛选条件下在线: <span class="text-emerald-600 font-black">{{ onlineCount }}</span> 人</p>
              </div>
              <p class="text-[10px] font-black opacity-30 uppercase tracking-[0.2em]">全域使用者审计监控终端</p>
            </div>
            
            <div class="flex-1 overflow-x-auto no-scrollbar">
              <table class="w-full text-left border-collapse">
                <thead>
                  <tr class="bg-black/5 text-[11px] font-black uppercase tracking-widest opacity-40">
                    <th class="px-8 py-8">身份信息 / UUID</th>
                    <th class="px-8 py-8">联系方式</th>
                    <th class="px-8 py-8 text-center">所属公司</th>
                    <th class="px-8 py-8 text-center">身份权限</th>
                    <th class="px-8 py-8 text-center">最后活跃</th>
                    <th class="px-8 py-8 text-right">账号状态 / 操作</th>
                  </tr>
                </thead>
                <tbody class="divide-y divide-black/5">
                  <tr v-for="item in paginatedAuditList" :key="item.id" 
                       @click="openProfile(item)"
                       :class="['group hover:bg-black/[0.02] transition-colors cursor-pointer', item.status === 'disabled' ? 'bg-black/[0.02] opacity-60' : '']">
                    <td class="px-8 py-7">
                      <div class="flex items-center gap-5">
                        <div :class="['w-14 h-14 rounded-2xl flex items-center justify-center font-mono text-xl font-black transition-all bg-black/[0.03] group-hover:bg-indigo-600 group-hover:text-white', 
                                    item.type === 'admin' ? 'text-indigo-500' : 'text-emerald-500']">
                          <Fingerprint v-if="item.type === 'admin'" :size="24" />
                          <User v-else :size="24" />
                        </div>
                        <div>
                          <p class="text-base font-black tracking-tight italic uppercase group-hover:text-indigo-600 transition-colors">{{ item.name }}</p>
                          <p class="text-[10px] font-mono opacity-30 mt-0.5 tracking-widest font-bold">#{{ item.id }}</p>
                        </div>
                      </div>
                    </td>
                    
                    <td class="px-8 py-7">
                      <div class="space-y-1">
                        <p class="text-xs font-bold font-mono opacity-80 flex items-center gap-2">
                           <Mail :size="12" class="opacity-30" />
                           {{ item.email }}
                        </p>
                        <p class="text-xs font-bold font-mono opacity-80 flex items-center gap-2">
                           <Phone :size="12" class="opacity-30" />
                           {{ item.phone }}
                        </p>
                      </div>
                    </td>

                    <td class="px-8 py-7 text-center">
                      <span class="px-4 py-1.5 rounded-xl bg-black/5 text-[11px] font-black italic uppercase tracking-widest">{{ item.company }}</span>
                    </td>

                    <td class="px-8 py-7 text-center">
                      <span :class="['px-3 py-1 rounded-lg text-[9px] font-black uppercase tracking-tighter border', 
                                   item.type === 'admin' ? 'bg-indigo-500/10 text-indigo-500 border-indigo-500/20' : 'bg-emerald-500/10 text-emerald-600 border-emerald-500/20']">
                        {{ item.type === 'admin' ? '管理者' : '驾驶员' }}
                      </span>
                    </td>

                    <td class="px-8 py-7 text-center">
                      <div class="flex flex-col items-center gap-1">
                        <div v-if="item.lastActive === '刚刚'" class="flex items-center gap-2 px-3 py-1 rounded-full bg-emerald-500/10 text-emerald-600 border border-emerald-500/20 animate-pulse">
                          <div class="w-1.5 h-1.5 rounded-full bg-emerald-500"></div>
                          <span class="text-[9px] font-black">在线</span>
                        </div>
                        <span v-else class="text-xs font-bold opacity-40 underline decoration-dotted decoration-indigo-500/30 underline-offset-4 tracking-tighter">{{ item.lastActive }}</span>
                      </div>
                    </td>

                    <td class="px-8 py-7 flex items-center justify-end gap-3" @click.stop>
                      <button @click="toggleStatus(item)" 
                              :class="['px-5 py-2 rounded-xl text-[11px] font-black uppercase border transition-all hover:scale-105 active:scale-95 shadow-sm', 
                                item.status === 'active' ? 'bg-emerald-500/10 text-emerald-600 border-emerald-500/20 hover:bg-rose-500/10 hover:text-rose-600 hover:border-rose-500' : 'bg-rose-500/5 text-rose-600 border-rose-500/10 hover:bg-emerald-500/10 hover:text-emerald-600 hover:border-emerald-500']">
                        {{ item.status === 'active' ? '启用' : '禁用' }}
                      </button>
                      <button class="p-3.5 rounded-2xl bg-indigo-500/10 text-indigo-500 hover:bg-indigo-500 hover:text-white transition-all shadow-lg shadow-indigo-500/0 hover:shadow-indigo-500/20">
                        <ArrowUpRight :size="18" />
                      </button>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>

            <!-- Pagination Footer (Admin style) -->
            <div :class="['px-12 py-8 border-t border-black/5 flex items-center justify-between bg-black/[0.02]', themeClasses.border]">
              <div class="flex items-center gap-6">
                <p class="text-[12px] font-bold opacity-40">显示 {{ (currentPage - 1) * pageSize + 1 }} 至 {{ Math.min(currentPage * pageSize, filteredAuditList.length) }} 条，共 {{ filteredAuditList.length }} 条记录</p>
              </div>
              <div class="flex items-center gap-2">
                  <button @click="currentPage > 1 && (currentPage--)" 
                          :disabled="currentPage === 1"
                          :class="['p-3 rounded-xl border border-black/10 transition-all', currentPage === 1 ? 'opacity-20 cursor-not-allowed' : 'hover:bg-black/5 text-indigo-600']">
                      <ChevronLeft :size="16" />
                  </button>
                  <div class="flex items-center gap-1.5 mx-2">
                      <button v-for="p in totalPages" :key="p" 
                              @click="currentPage = p"
                              :class="['w-10 h-10 rounded-xl text-[12px] font-black transition-all border', 
                                  p === currentPage ? 'bg-indigo-600 border-indigo-600 text-white shadow-lg shadow-indigo-600/20' : 'border-black/5 hover:border-black/20 opacity-40 hover:opacity-100']">
                          {{ p }}
                      </button>
                  </div>
                  <button @click="currentPage < totalPages && (currentPage++)"
                          :disabled="currentPage === totalPages"
                          :class="['p-3 rounded-xl border border-black/10 transition-all', currentPage === totalPages ? 'opacity-20 cursor-not-allowed' : 'hover:bg-black/5 text-indigo-600']">
                      <ChevronRight :size="16" />
                  </button>
              </div>
            </div>
          </div>
        </div>

        <!-- Requests View -->
        <div v-if="activeSubTab === 'requests'" class="space-y-10 animate-fade-rise">
           <div :class="['p-8 rounded-[3rem] border border-indigo-500/20 bg-indigo-500/5 flex items-center justify-between', themeClasses.surface]">
              <div class="flex items-center gap-6">
                 <div class="w-16 h-16 rounded-[2rem] bg-indigo-600 text-white flex items-center justify-center shadow-2xl shadow-indigo-600/30 cursor-pointer" @click="toggleSelectAllRequests">
                    <UserPlus v-if="selectedRequests.length === 0" :size="28" />
                    <Check v-else :size="28" />
                 </div>
                 <div>
                    <h2 class="text-2xl font-black italic tracking-tighter">待审核资质申请</h2>
                    <p class="text-sm opacity-50 font-medium">当前共有 <span class="text-indigo-600 font-black">{{ totalRequests }}</span> 位用户申请，已选 <span class="text-indigo-600 font-black">{{ selectedRequests.length }}</span> 项</p>
                 </div>
              </div>
              <div class="flex gap-4">
                <button @click="handleBatchApproval(false)" :disabled="selectedRequests.length === 0 || loadingRequests" :class="['px-8 py-4 rounded-2xl bg-rose-600 text-white text-sm font-black shadow-xl shadow-rose-600/20 hover:scale-105 active:scale-95 transition-all disabled:opacity-20 disabled:cursor-not-allowed']">一键拒绝</button>
                <button @click="handleBatchApproval(true)" :disabled="selectedRequests.length === 0 || loadingRequests" :class="['px-8 py-4 rounded-2xl bg-indigo-600 text-white text-sm font-black shadow-xl shadow-indigo-600/20 hover:scale-105 active:scale-95 transition-all disabled:opacity-20 disabled:cursor-not-allowed']">一键通过</button>
              </div>
           </div>

           <div v-if="requestError" class="rounded-[2rem] border border-red-400/20 bg-red-400/10 px-6 py-4 text-sm text-red-300">{{ requestError }}</div>
           <div v-if="requestSuccess" class="rounded-[2rem] border border-emerald-400/20 bg-emerald-400/10 px-6 py-4 text-sm text-emerald-200">{{ requestSuccess }}</div>
           <div v-if="loadingRequests" class="py-24 text-center opacity-40 font-bold">正在加载申请列表...</div>

           <div v-else-if="requests.length === 0" class="py-32 text-center space-y-6 opacity-30">
              <UserCheck :size="64" class="mx-auto" />
              <p class="text-2xl font-black italic tracking-tighter">全域申请已处理完毕</p>
           </div>

           <div v-for="req in requests" v-else :key="req.id" :class="['p-10 rounded-[3.5rem] border flex flex-col gap-8 group transition-all hover:border-indigo-500/30 position-relative', themeClasses.surface, themeClasses.border, selectedRequests.includes(req.id) ? 'border-indigo-500/50 bg-indigo-500/5' : '']">
             <div class="flex items-start justify-between">
                <div class="flex items-center gap-6">
                   <div @click="toggleRequestSelection(req.id)" :class="['w-8 h-8 rounded-xl border-2 flex items-center justify-center transition-all cursor-pointer', selectedRequests.includes(req.id) ? 'bg-indigo-600 border-indigo-600 text-white' : 'border-black/10 hover:border-indigo-500/50']">
                      <Check v-if="selectedRequests.includes(req.id)" :size="16" />
                   </div>

                   <div class="space-y-2">
                     <div class="flex items-center gap-4">
                        <h4 class="text-2xl font-black tracking-tight italic">{{ formatContactName(req) }}</h4>
                        <span class="px-3 py-1 rounded-lg bg-indigo-500/10 text-[10px] font-black text-indigo-600 uppercase tracking-widest">资质待审</span>
                     </div>
                     <div class="flex flex-wrap items-center gap-6 text-[11px] font-bold opacity-40 uppercase tracking-widest">
                        <span class="flex items-center gap-2"><Building2 :size="14" /> {{ formatCompany(req) }}</span>
                        <span class="flex items-center gap-2"><Mail :size="14" /> {{ req.email }}</span>
                        <span class="flex items-center gap-2"><User :size="14" /> {{ req.username }}</span>
                        <span class="ml-auto opacity-30 italic">{{ req.createTime || '刚刚提交' }}</span>
                     </div>
                   </div>
                </div>
                <div class="flex gap-4">
                   <button @click="handleRequest(req.id, false)" :disabled="requestActionLoading[req.id]" class="p-5 rounded-2xl bg-rose-500/10 text-rose-500 hover:bg-rose-500 transition-all hover:text-white shadow-xl shadow-rose-500/5 group-hover:scale-105 duration-300 disabled:opacity-50">
                      <X :size="24" />
                   </button>
                   <button @click="handleRequest(req.id, true)" :disabled="requestActionLoading[req.id]" class="p-5 rounded-2xl bg-emerald-500/10 text-emerald-500 hover:bg-emerald-500 transition-all hover:text-white shadow-xl shadow-emerald-500/5 group-hover:scale-105 duration-300 disabled:opacity-50">
                      <Check :size="24" />
                   </button>
                </div>
             </div>

             <div :class="['p-6 rounded-2xl bg-black/5 flex gap-4 items-start', themeClasses.text]">
                <MessageSquare :size="20" class="opacity-20 shrink-0 mt-1" />
                <div class="space-y-1">
                   <p class="text-[10px] font-black uppercase tracking-[0.2em] opacity-30">申请陈述详情</p>
                   <p class="text-sm font-bold opacity-70 leading-relaxed">{{ formatRequestDetail(req) }}</p>
                </div>
             </div>
           </div>
        </div>
      </div>

      <!-- PROFILE VIEW (PERSONAL CENTER STYLE) -->
      <div v-else class="max-w-6xl mx-auto space-y-10 pb-20 animate-page-in">
        <!-- Back Header -->
        <div class="flex items-center justify-between">
          <button @click="closeProfile" :class="['flex items-center gap-3 px-6 py-3 rounded-2xl border text-sm font-black transition-all hover:gap-5', themeClasses.border]">
            <ChevronLeft :size="20" /> 全域使用者审计中心
          </button>
          <div class="flex gap-4">
            <button class="p-4 rounded-2xl bg-black/5 hover:bg-black/10 transition-all"><Bell :size="20" /></button>
            <button class="flex items-center gap-3 px-8 py-3 rounded-2xl bg-indigo-600 text-white text-sm font-black shadow-xl shadow-indigo-600/20 hover:scale-105 transition-all">
              <Edit3 :size="18" /> 更新权限矩阵
            </button>
          </div>
        </div>

        <!-- Personal Center Header -->
        <div :class="['p-12 rounded-[4rem] border relative overflow-hidden', themeClasses.surface, themeClasses.border]">
          <div class="absolute right-0 top-0 w-1/2 h-full opacity-[0.03] pointer-events-none">
             <Fingerprint :size="400" />
          </div>
          <div class="flex items-end gap-12 relative z-10">
            <div class="w-40 h-40 rounded-[3rem] bg-indigo-600 text-white flex items-center justify-center text-6xl font-kaiti shadow-2xl shadow-indigo-600/30">
               {{ selectedMember.name.charAt(0) }}
            </div>
            <div class="flex-1 space-y-4 pb-4">
              <div class="flex items-center gap-6">
                <h2 class="text-5xl font-black tracking-tighter italic">{{ selectedMember.name }}</h2>
                <span :class="['px-6 py-2 rounded-2xl text-[11px] font-black uppercase tracking-[0.2em] border shadow-sm', 
                            selectedMember.type === 'admin' ? 'bg-indigo-500/10 text-indigo-600 border-indigo-500/20' : 'bg-emerald-500/10 text-emerald-600 border-emerald-500/20']">
                  {{ selectedMember.type === 'admin' ? '管理矩阵成员' : '全域系统使用者' }}
                </span>
                <span :class="['px-6 py-2 rounded-2xl text-[11px] font-black uppercase tracking-[0.2em] border', selectedMember.status === 'active' ? 'bg-emerald-500/5 text-emerald-600 border-emerald-500/10' : 'bg-rose-500/5 text-rose-600 border-rose-500/10']">
                  {{ selectedMember.status === 'active' ? 'ONLINE_VERIFIED' : 'CORE_LOCKED' }}
                </span>
              </div>
              <div class="flex items-center gap-10 text-sm font-bold opacity-40 uppercase tracking-widest">
                <span class="flex items-center gap-2"><Fingerprint :size="16" /> UID: {{ selectedMember.id }}</span>
                <span class="flex items-center gap-2"><MapPin :size="16" /> 归属区域: {{ selectedMember.region }}</span>
                <span class="flex items-center gap-2"><Award :size="16" /> 系统贡献度: {{ selectedMember.points }} PT</span>
              </div>
            </div>
          </div>
        </div>

        <!-- Info Grid -->
        <div class="grid grid-cols-12 gap-8">
           <!-- Basic Info -->
           <div class="col-span-12 lg:col-span-8 space-y-8">
              <div :class="['p-10 rounded-[3.5rem] border space-y-10', themeClasses.surface, themeClasses.border]">
                 <div class="flex items-center justify-between">
                    <h3 class="text-xl font-black uppercase tracking-widest">基础信息审计</h3>
                    <button class="text-[10px] font-black text-indigo-600 uppercase tracking-widest opacity-60 hover:opacity-100">查看历史日志</button>
                 </div>
                 <div class="grid grid-cols-2 gap-y-10 gap-x-12">
                   <div v-for="label in ['全域姓名', '所属企业/机构', '绑定邮箱', '联系电话', '系统权限级别', '账号创建日期']" :key="label" 
                        class="p-6 rounded-2xl bg-black/5 space-y-2 group hover:bg-indigo-500/5 transition-all">
                      <p class="text-[9px] font-black uppercase tracking-[0.2em] opacity-30">{{ label }}</p>
                      <p class="font-bold opacity-80 group-hover:text-indigo-500 transition-colors">
                        {{ 
                         label === '全域姓名' ? selectedMember.name :
                         label === '所属企业/机构' ? selectedMember.company :
                         label === '绑定邮箱' ? selectedMember.email :
                         label === '联系电话' ? selectedMember.phone :
                         label === '系统权限级别' ? (selectedMember.type === 'admin' ? 'Level 2: Administrator' : 'Level 0: End User') :
                         label === '账号创建日期' ? selectedMember.joinDate : '-'
                        }}
                      </p>
                   </div>
                 </div>
              </div>

              <!-- Extra Logs / Activity -->
              <div :class="['p-10 rounded-[3.5rem] border', themeClasses.surface, themeClasses.border]">
                 <div class="flex items-center gap-4 mb-10">
                    <Activity :size="20" class="text-indigo-500" />
                    <h3 class="text-xl font-black uppercase tracking-widest">全域活动时流</h3>
                 </div>
                 <div class="space-y-6">
                    <div v-for="i in [1, 2, 3]" :key="i" class="flex gap-6 relative">
                       <div v-if="i<3" class="absolute left-4 top-10 bottom-[-24px] w-[2px] bg-black/5"></div>
                       <div class="w-8 h-8 rounded-full bg-black/5 flex items-center justify-center shrink-0">
                          <div class="w-2 h-2 rounded-full bg-indigo-500 shadow-[0_0_8px_#6366f1]"></div>
                       </div>
                       <div class="flex-1 pb-6">
                          <div class="flex items-center justify-between mb-1">
                             <p class="text-sm font-black tracking-tight">登录至矩阵管理工作台</p>
                             <span class="text-[10px] font-mono opacity-20 uppercase">2026.04.{{ 26-i }} 09:12</span>
                          </div>
                          <p class="text-xs font-medium opacity-40">所属区域: {{ selectedMember.region || '未填写' }}</p>
                       </div>
                    </div>
                 </div>
              </div>
           </div>

           <!-- Right Column: Settings / Quick Actions -->
           <div class="col-span-12 lg:col-span-4 space-y-8">
              <div :class="['p-8 rounded-[3rem] border flex flex-col gap-6', themeClasses.surface, themeClasses.border]">
                 <h4 class="text-sm font-black uppercase tracking-[0.2em] opacity-40">敏感权限控制</h4>
                 <div class="space-y-4">
                    <button class="w-full flex items-center justify-between p-5 rounded-2xl border bg-black/5 hover:bg-black/10 transition-all border-white/5 font-bold">
                       <span class="flex items-center gap-3"><Key :size="18" class="opacity-40" /> 重置多因子验证</span>
                       <ChevronRight :size="16" />
                    </button>
                    <button @click="toggleStatus(selectedMember)" :class="['w-full flex items-center justify-between p-5 rounded-2xl border transition-all font-bold', selectedMember.status === 'active' ? 'bg-amber-500/5 border-amber-500/20 text-amber-600 hover:bg-amber-500 hover:text-white' : 'bg-emerald-500/5 border-emerald-500/20 text-emerald-600 hover:bg-emerald-500 hover:text-white']">
                       <span class="flex items-center gap-3"><Ban :size="18" /> {{ selectedMember.status === 'active' ? '立即锁定账户' : '强制解除锁定' }}</span>
                       <ChevronRight :size="16" />
                    </button>
                    <button class="w-full flex items-center justify-between p-5 rounded-2xl border bg-rose-500/5 border-rose-500/10 text-rose-500 hover:bg-rose-500 hover:text-white transition-all font-bold">
                       <span class="flex items-center gap-3"><Trash2 :size="18" /> 彻底注销该节点</span>
                       <ChevronRight :size="16" />
                    </button>
                 </div>
                 <div class="mt-4 p-6 rounded-2xl bg-indigo-600 text-white shadow-2xl shadow-indigo-600/30 space-y-4">
                    <p class="text-xs font-black uppercase tracking-widest opacity-80">安全等级提议</p>
                    <p class="text-[13px] font-bold leading-relaxed">系统通过 AI 审计建议为此账号开启三级加密验证，因其近期频繁跨时区登录。</p>
                    <button class="w-full py-3 bg-white/10 hover:bg-white/20 rounded-xl text-[10px] font-black uppercase tracking-widest transition-all">开启高级防护</button>
                 </div>
              </div>
           </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<style scoped>
.animate-fade-rise { animation: fade-rise 0.8s cubic-bezier(0.23, 1, 0.32, 1) both; }
.animate-page-in { animation: page-in 0.6s cubic-bezier(0.16, 1, 0.3, 1) both; }

@keyframes fade-rise { from { opacity: 0; transform: translateY(15px); } to { opacity: 1; transform: translateY(0); } }
@keyframes page-in { from { opacity: 0; transform: translateX(30px); } to { opacity: 1; transform: translateX(0); } }

.page-enter-active, .page-leave-active { transition: all 0.5s cubic-bezier(0.16, 1, 0.3, 1); }
.page-enter-from { opacity: 0; transform: translateX(30px); }
.page-leave-to { opacity: 0; transform: translateX(-30px); }
</style>

