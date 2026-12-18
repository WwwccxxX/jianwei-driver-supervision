<script setup lang="ts">
import { ref, computed, onMounted } from 'vue';
import { 
  Shield, Eye, 
  Radio,
  Upload, FileText, AlertCircle,
  Info, X
} from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';
import { getCurrentUser, updateCurrentUser, changePassword } from '../../api/auth';
import { fetchDriverProfile } from '../../api/driver';

const props = defineProps<{
  activeSubTab: string;
}>();

const { themeClasses, currentTheme } = useTheme();

const fieldSurfaceClass = computed(() => currentTheme.value === 'snow' ? 'bg-slate-50 border-slate-200' : 'bg-white/5 border-white/10');
const mutedFieldSurfaceClass = computed(() => currentTheme.value === 'snow' ? 'bg-slate-100 border-slate-200 opacity-75' : 'bg-white/[0.03] border-white/10 opacity-60');
const editingFieldClass = computed(() => currentTheme.value === 'snow' ? 'bg-slate-50 border-indigo-500/30' : 'bg-indigo-500/10 border-indigo-400/30');
const disabledPasswordButtonClass = computed(() => currentTheme.value === 'snow' ? 'bg-black/10 text-black/20 cursor-not-allowed shadow-none' : 'bg-white/10 text-white/30 cursor-not-allowed shadow-none');

const originalProfile = ref({
  name: '',
  id: '',
  phone: '',
  email: '',
  licenseType: '',
  experience: '-',
  gender: '',
  age: 0,
  entryDate: '',
  address: '',
  avatar: '',
});

const userProfile = ref({
  ...originalProfile.value
});

const passwordForm = ref({
  current: '',
  new: '',
  confirm: ''
});

const passwordError = computed(() => {
  if (passwordForm.value.new && passwordForm.value.confirm && passwordForm.value.new !== passwordForm.value.confirm) {
    return '两次输入的新密码不一致';
  }
  if (passwordForm.value.new && passwordForm.value.new.length < 8) {
    return '新密码长度至少需要 8 位';
  }
  return '';
});

const licenseOptions = ['A1 驾驶证', 'A2 驾驶证', 'A3 驾驶证', 'B1 驾驶证', 'B2 驾驶证', 'C1 驾驶证'];

const docs = ref<any[]>([]);

const handleAvatarChange = () => {
  alert('图像已提交分析');
};

const isEditing = ref(false);

const startEditing = () => {
  isEditing.value = true;
};

const cancelEditing = () => {
  userProfile.value = { ...originalProfile.value };
  isEditing.value = false;
};

const saveProfile = async () => {
  originalProfile.value = { ...userProfile.value };
  await updateCurrentUser({
    realName: userProfile.value.name,
    email: userProfile.value.email,
    phone: userProfile.value.phone,
    avatarUrl: userProfile.value.avatar || '',
  });
  isEditing.value = false;
  alert('资料已同步至云端档案库');
};

const updatePassword = async () => {
  if (passwordError.value) return;
  await changePassword({ oldPassword: passwordForm.value.current, newPassword: passwordForm.value.new });
  alert('身份验证通过，密码修改成功');
};

const handleFileUpload = (doc: any) => {
  doc.status = 'pending';
  alert(`${doc.name} 上传接口待接入`);
};

onMounted(async () => {
  const me = await getCurrentUser();
  let detail: any = null;
  try {
    detail = await fetchDriverProfile();
  } catch (_) {
    detail = null;
  }
  const profile = {
    name: detail?.name || me.realName || '',
    id: detail?.employeeId || me.username || '',
    phone: detail?.phone || me.phone || '',
    email: detail?.email || me.email || '',
    licenseType: detail?.licenseType ? `${detail.licenseType} 驾驶证` : '',
    experience: detail?.entryDate ? `${Math.max(0, new Date().getFullYear() - Number(String(detail.entryDate).slice(0, 4)))}年驾龄` : '-',
    gender: detail?.gender || '-',
    age: detail?.age || 0,
    entryDate: detail?.entryDate || '-',
    address: detail?.address || '-',
    avatar: detail?.avatar || detail?.avatarUrl || me.avatarUrl || 'https://api.dicebear.com/7.x/avataaars/svg?seed=driver',
  };
  originalProfile.value = profile;
  userProfile.value = { ...profile };
  docs.value = (detail?.docs || []).map((doc: any, index: number) => ({
    id: index + 1,
    name: doc.name,
    status: doc.uploaded ? 'verified' : 'unloaded',
    date: doc.uploaded ? '已上传' : '-',
    fileUrl: doc.fileUrl || '',
  }));
});
</script>

<template>
  <div class="space-y-8 pb-12 max-w-5xl mx-auto animate-fade-rise">
    <!-- Profile View -->
    <div v-if="activeSubTab === 'profile'" class="grid grid-cols-1 lg:grid-cols-3 gap-8 items-stretch">
      <!-- Left: Avatar & Stats -->
      <div class="space-y-8 h-full flex flex-col">
        <div :class="['p-10 rounded-[3.5rem] border flex flex-col items-center gap-8', themeClasses.surface, themeClasses.border]">
          <div class="relative group">
            <div class="w-28 h-28 rounded-[2.5rem] overflow-hidden border-4 border-indigo-500/20 shadow-2xl rotate-3 group-hover:rotate-0 transition-all duration-500 bg-black/5">
              <img :src="userProfile.avatar" alt="avatar" class="w-full h-full object-cover" />
            </div>
            <label class="absolute -bottom-2 -right-2 p-3 bg-indigo-600 text-white rounded-2xl shadow-xl hover:scale-110 cursor-pointer transition-all">
              <Upload :size="16" />
              <input type="file" class="hidden" @change="handleAvatarChange" />
            </label>
          </div>
          
          <div class="text-center pb-2">
             <h2 class="text-2xl font-black italic tracking-tighter">{{ userProfile.name }}</h2>
             <p class="text-[10px] font-black opacity-30 mt-1 uppercase tracking-[0.4em] leading-none">Senior Drive Partner</p>
          </div>
        </div>

        <!-- Electronic Docs -->
        <div :class="['p-10 rounded-[3.5rem] border space-y-6 flex-1', themeClasses.surface, themeClasses.border]">
           <div class="flex items-center justify-between">
              <h3 class="text-sm font-black uppercase tracking-widest">电子资料</h3>
              <Info :size="14" class="opacity-20" />
           </div>
           <div class="space-y-4">
              <div v-for="doc in docs" :key="doc.id" 
                   class="p-4 rounded-2xl bg-black/5 border border-transparent hover:border-indigo-500/20 transition-all group flex items-center justify-between">
                 <div class="flex items-center gap-3">
                    <div :class="['p-2 rounded-xl', doc.status === 'verified' ? 'bg-emerald-500/10 text-emerald-500' : 'bg-black/5 text-current opacity-30']">
                       <FileText :size="16" />
                    </div>
                    <div>
                       <div class="text-[12px] font-bold">{{ doc.name }}</div>
                       <div class="text-[9px] opacity-30 uppercase tracking-widest mt-0.5">{{ doc.status === 'verified' ? '已核验' : '未上传' }}</div>
                    </div>
                 </div>
                 <button @click="handleFileUpload(doc)" class="p-2 opacity-0 group-hover:opacity-100 transition-all hover:text-indigo-600">
                    <Upload :size="14" />
                 </button>
              </div>
           </div>
        </div>
      </div>

      <!-- Right: Detailed Info Form -->
      <div class="lg:col-span-2 space-y-8">
        <div :class="['p-12 rounded-[3.5rem] border shadow-sm flex flex-col gap-10', themeClasses.surface, themeClasses.border]">
          <div class="flex items-center justify-between gap-4">
             <h3 class="text-xl font-black italic tracking-tighter">档案信息</h3>
             <div class="flex items-center gap-3">
               <button v-if="isEditing" @click="cancelEditing" class="px-6 py-2 rounded-xl text-[10px] font-black uppercase tracking-widest transition-all border" :class="[themeClasses.border, currentTheme === 'snow' ? 'bg-white text-slate-500 hover:bg-slate-50' : 'bg-white/5 text-white/60 hover:bg-white/10']">
                  <X :size="14" class="inline mr-2" />取消修改
               </button>
               <button @click="isEditing ? saveProfile() : startEditing()" :class="['px-6 py-2 rounded-xl text-[10px] font-black uppercase tracking-widest transition-all', isEditing ? 'bg-emerald-500 text-white shadow-lg' : 'bg-black/5 opacity-40 hover:opacity-100']">
                  {{ isEditing ? '完成编辑' : '编辑资料' }}
               </button>
             </div>
          </div>

          <div class="grid grid-cols-1 md:grid-cols-2 gap-x-12 gap-y-8">
             <div class="space-y-3">
                <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">驾驶员姓名</label>
                <input v-model="userProfile.name" :readonly="!isEditing" type="text" :class="['w-full border px-8 py-5 rounded-2xl text-[15px] font-bold outline-none transition-all', isEditing ? editingFieldClass : fieldSurfaceClass]" />
             </div>
             <div class="space-y-3">
                <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">主键工号 (不可更改)</label>
                <div :class="['w-full border px-8 py-5 rounded-2xl text-[15px] font-bold font-mono transition-all', isEditing ? editingFieldClass : mutedFieldSurfaceClass]">
                   {{ userProfile.id }}
                </div>
             </div>
             <div class="space-y-3">
                <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">性别</label>
                <div :class="['w-full border px-8 py-5 rounded-2xl text-[15px] font-bold transition-all', isEditing ? editingFieldClass : fieldSurfaceClass]">
                   {{ userProfile.gender }}
                </div>
             </div>
             <div class="space-y-3">
                <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">年龄</label>
                <input v-model="userProfile.age" :readonly="!isEditing" type="number" min="18" max="80" :class="['w-full border px-8 py-5 rounded-2xl text-[15px] font-bold outline-none transition-all', isEditing ? editingFieldClass : fieldSurfaceClass]" />
             </div>
             <div class="space-y-3">
                <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">绑定联系电话</label>
                <div class="relative group">
                   <input v-model="userProfile.phone" :readonly="!isEditing" type="text" :class="['w-full border px-8 py-5 rounded-2xl text-[15px] font-bold outline-none transition-all', isEditing ? editingFieldClass : fieldSurfaceClass]">
                </div>
             </div>
             <div class="space-y-3">
                <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">认证电子邮箱</label>
                <div class="relative group">
                   <input v-model="userProfile.email" :readonly="!isEditing" type="email" :class="['w-full border px-8 py-5 rounded-2xl text-[15px] font-bold outline-none transition-all', isEditing ? editingFieldClass : fieldSurfaceClass]">
                </div>
             </div>
             <div class="space-y-3">
                <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">准驾资质等级</label>
                <select v-model="userProfile.licenseType" :disabled="!isEditing" :class="['w-full border px-8 py-5 rounded-2xl text-[15px] font-bold outline-none transition-all appearance-none', isEditing ? editingFieldClass : mutedFieldSurfaceClass]">
                   <option v-for="license in licenseOptions" :key="license" :value="license">{{ license }}</option>
                </select>
             </div>
             <div class="space-y-3">
                <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">注册入职日期</label>
                <div :class="['w-full border px-8 py-5 rounded-2xl text-[15px] font-bold transition-all', isEditing ? editingFieldClass : mutedFieldSurfaceClass]">
                   {{ userProfile.entryDate }}
                </div>
             </div>
             <div class="space-y-3 md:col-span-2">
                <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">常驻居住地址</label>
                <div class="relative group">
                   <input v-model="userProfile.address" :readonly="!isEditing" type="text" :class="['w-full border px-8 py-5 rounded-2xl text-[15px] font-bold outline-none transition-all', isEditing ? editingFieldClass : fieldSurfaceClass]">
                </div>
             </div>
          </div>

          </div>
      </div>
    </div>

    <!-- Security/Password View -->
    <div v-if="activeSubTab === 'security'" class="space-y-8 animate-in fade-in zoom-in duration-700 max-w-2xl mx-auto">
      <div :class="['p-12 rounded-[3.5rem] border shadow-2xl relative overflow-hidden', themeClasses.surface, themeClasses.border]">
        <!-- Decorative bg -->
        <div class="absolute -right-20 -top-20 w-64 h-64 bg-rose-500/5 rounded-full blur-[80px]"></div>

        <div class="flex items-center gap-6 relative z-10 mb-12">
           <div>
              <h3 class="text-3xl font-black italic tracking-tighter">更改密钥凭证</h3>
           </div>
        </div>

        <div class="space-y-10 relative z-10">
           <div class="space-y-3">
              <div class="flex justify-between items-end">
                 <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">当前通行密码</label>
                 <span class="text-[10px] font-bold text-indigo-500 cursor-pointer">忘记密码？</span>
              </div>
              <div class="relative group">
                 <input v-model="passwordForm.current" type="password" placeholder="请输入当前旧密码进行身份验证" :class="['w-full bg-black/5 border pl-16 pr-16 py-6 rounded-3xl text-sm font-bold focus:outline-none focus:border-rose-500 transition-all font-mono', themeClasses.border]">
                 <Shield :size="20" class="absolute left-6 top-1/2 -translate-y-1/2 opacity-20" />
                 <Eye :size="20" class="absolute right-6 top-1/2 -translate-y-1/2 opacity-20 hover:opacity-100 cursor-pointer" />
              </div>
           </div>
           
           <div class="space-y-6">
              <div class="grid grid-cols-1 gap-8">
                <div class="space-y-3">
                   <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">设置新密码</label>
                   <div class="relative">
                      <input v-model="passwordForm.new" type="password" placeholder="安全性极强密码" :class="['w-full bg-black/5 border px-8 py-6 rounded-3xl text-sm font-bold focus:outline-none focus:border-rose-500 transition-all font-mono', themeClasses.border]">
                   </div>
                </div>
                <div class="space-y-3">
                   <label class="text-[10px] font-black uppercase tracking-[0.3em] opacity-40 ml-1">重复新密码</label>
                   <div class="relative">
                      <input v-model="passwordForm.confirm" type="password" placeholder="再次确认一致性" :class="['w-full bg-black/5 border px-8 py-6 rounded-3xl text-sm font-bold focus:outline-none focus:border-rose-500 transition-all font-mono', themeClasses.border, passwordError ? 'border-rose-500/50' : '']">
                   </div>
                </div>
              </div>

              <!-- Error Multiplier View -->
              <transition name="fade">
                 <div v-if="passwordError" class="flex items-center gap-3 p-4 rounded-2xl bg-rose-500/10 border border-rose-500/20 text-rose-500">
                    <AlertCircle :size="16" />
                    <span class="text-[11px] font-black uppercase tracking-widest">{{ passwordError }}</span>
                 </div>
              </transition>
           </div>

           <div class="pt-6">
              <button @click="updatePassword" :disabled="!!passwordError || !passwordForm.new" :class="['w-full py-6 rounded-3xl font-black tracking-[0.3em] uppercase flex items-center justify-center gap-3 transition-all transform active:scale-95 shadow-2xl', 
                 passwordError || !passwordForm.new ? disabledPasswordButtonClass : 'bg-rose-600 hover:bg-rose-500 text-white shadow-rose-600/30 hover:-translate-y-1']">
                更新身份密钥鉴权 <Radio :size="18" />
              </button>
           </div>

           <div class="p-6 rounded-2xl bg-indigo-500/5 border border-indigo-500/10 flex items-start gap-4">
              <Info :size="18" class="text-indigo-500 mt-0.5" />
              <div class="space-y-1">
                 <p class="text-[11px] font-black text-indigo-500 opacity-60 uppercase tracking-widest">安全建议</p>
                 <p class="text-[12px] font-medium opacity-40 leading-relaxed italic">请确保您的新密码包含字母、数字和特殊字符，且与当前密码完全不同。建议每 90 天更换一次密钥凭证。</p>
              </div>
           </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.animate-fade-rise { animation: fade-rise 0.8s cubic-bezier(0.23, 1, 0.32, 1) both; }
@keyframes fade-rise { from { opacity: 0; transform: translateY(30px); } to { opacity: 1; transform: translateY(0); } }

.fade-enter-active, .fade-leave-active { transition: all 0.3s ease; }
.fade-enter-from, .fade-leave-to { opacity: 0; transform: translateY(-10px); }

input::placeholder { font-weight: 500; font-family: sans-serif; }
</style>
