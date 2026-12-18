<script setup lang="ts">
import { ref, watch, onMounted } from 'vue';
import { 
  User, Shield, Bell, Eye, Zap, 
  Activity, Clock, AlertTriangle, Settings,
  CheckCircle2, Info, Save, RotateCcw,
  UserCheck, ShieldCheck, Fingerprint, Lock,
  Camera, Briefcase, Mail, Phone, MapPin,
  ChevronRight, Brain, Cpu, Database, Loader2
} from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';
import { fetchSystemSettings, saveSystemSettings } from '../../api/system-settings';

const props = defineProps<{
  activeSubTab: string;
}>();

const { themeClasses, currentTheme } = useTheme();

// --- STATE: Personal Center ---
const userProfile = ref({
  name: '', role: '管理员', id: '', email: '', phone: '',
  joinDate: '', enterprise: '', lastLogin: '', avatar: ''
});

const showProfileModal = ref(false);
const showPasswordModal = ref(false);

const tempProfile = ref({ ...userProfile.value });
const passwordForm = ref({ old: '', new: '', confirm: '' });

// --- Notification State ---
const notification = ref<{ message: string; type: 'success' | 'error' | 'info' | null }>({ message: '', type: null });

const showNotification = (msg: string, type: 'success' | 'error' | 'info' = 'success') => {
  notification.value = { message: msg, type };
  setTimeout(() => {
    notification.value = { message: '', type: null };
  }, 3000);
};

// --- STATE: Threshold Config ---
const INITIAL_VALUES = {
  eyeClosureWarning: 1.5,
  eyeClosureFatigue: 2.5,
  blinkNormalMin: 5,
  blinkNormalMax: 15,
  perclosNormal: 2.8,
  perclosWarning: 10.0,
  perclosFatigue: 30.0,
  yawnFatigue: 2,
  yawnSevere: 5,
  nodPitchDiff: 15,
  nodDuration: 0.5,
  nodFrequency: 3,
  headForwardPitchDiff: 25,
  headForwardDuration: 1.0,
  tiltRollDiff: 12,
  tiltDuration: 0.5,
  distractionThresholdMild: 2.0,
  distractionThresholdSevere: 5.0,
  emotionDurationThreshold: 10,
  enableFatigueRecognition: true,
  enableEmotionRecognition: true,
  enableBehaviorRecognition: true,
  calibrationPeriod: 30
};

const config = ref({ ...INITIAL_VALUES });
const isSaving = ref(false);

const saveConfig = async () => {
  isSaving.value = true;
  try {
    await saveSystemSettings({ ...userProfile.value, thresholds: { ...config.value } });
    showNotification('同步成功：最新的感知算法标准已下发至所有活跃终端。', 'success');
  } finally {
    isSaving.value = false;
  }
};

const resetConfig = () => {
  if (confirm('系统警示：确定要将所有监测阈值还原为系统初始基准值吗？')) {
    // Force a fresh object spread to ensure reactivity triggers across all bound inputs
    config.value = { ...INITIAL_VALUES };
    showNotification('重置成功：已恢复初始基准值。', 'success');
  }
};

const updateProfile = async () => {
  userProfile.value = { ...tempProfile.value };
  showProfileModal.value = false;
  await saveSystemSettings({ ...userProfile.value, thresholds: { ...config.value } });
  showNotification('档案系统：个人信息更新成功', 'success');
};

const changePassword = () => {
  if (!passwordForm.value.old || !passwordForm.value.new || !passwordForm.value.confirm) {
    showNotification('验证失败：请填写所有必填项目', 'error');
    return;
  }
  if (passwordForm.value.new !== passwordForm.value.confirm) {
    showNotification('两次输入的密码不一致', 'error');
    return;
  }
  showPasswordModal.value = false;
  passwordForm.value = { old: '', new: '', confirm: '' };
  showNotification('安全验证：系统密码修改成功', 'success');
};

const loadSettings = async () => {
  const data = await fetchSystemSettings();
  userProfile.value = {
    name: data.name,
    role: data.role,
    id: data.id,
    email: data.email,
    phone: data.phone,
    joinDate: data.joinDate,
    enterprise: data.enterprise,
    lastLogin: data.lastLogin,
    avatar: data.avatar,
  };
  tempProfile.value = { ...userProfile.value };
  config.value = { ...data.thresholds };
};

onMounted(() => {
  loadSettings();
});

</script>

<template>
  <div class="animate-fade-in space-y-8">
    <!-- Category: Threshold Configuration -->
    <div v-if="activeSubTab === 'thresholds'" class="space-y-6">
      
      <div class="grid grid-cols-2 gap-6">
        <!-- Main Configuration Area -->
        <div class="col-span-2 space-y-6">
          
          <!-- Top Section: Switches -->
          <section :class="['p-6 rounded-[2rem] border', themeClasses.surface, themeClasses.border]">
            <div class="flex items-center justify-between mb-6 border-b pb-3" :class="themeClasses.border">
              <h3 class="text-lg font-black">系统功能开关</h3>
              <div class="flex gap-4">
                 <button @click="resetConfig" class="flex items-center gap-2 px-6 py-2.5 rounded-xl border text-[11px] font-black uppercase tracking-widest transition-all hover:bg-black/5" :class="themeClasses.border">
                   重置标准
                 </button>
                 <button @click="saveConfig" class="flex items-center gap-2 px-8 py-2.5 rounded-xl bg-blue-600 text-white text-[11px] font-black uppercase tracking-widest transition-all hover:scale-105 active:scale-95 shadow-lg shadow-blue-600/30">
                   {{ isSaving ? '同步中...' : '保存更改' }}
                 </button>
              </div>
            </div>
            <div class="grid grid-cols-3 gap-6">
              <div v-for="(val, key) in { 
                '疲劳驾驶识别': 'enableFatigueRecognition', 
                '情绪状态监测': 'enableEmotionRecognition', 
                '危险行为识别': 'enableBehaviorRecognition'
              }" :key="key" 
                   :class="['p-5 rounded-2xl border flex items-center justify-between transition-all group cursor-pointer', config[val] ? 'bg-blue-500/5 border-blue-500/10' : 'bg-black/[0.02] border-white/5']"
                   @click="config[val] = !config[val]">
                 <span class="text-[12px] font-black">{{ key }}</span>
                 <div :class="['w-10 h-5 rounded-full relative transition-all duration-300', config[val] ? 'bg-blue-600' : 'bg-slate-300']">
                    <div :class="['absolute top-0.5 w-4 h-4 bg-white rounded-full transition-all duration-300 shadow-sm', config[val] ? 'left-5.5' : 'left-0.5']"></div>
                 </div>
              </div>
            </div>
          </section>

          <div class="grid grid-cols-2 gap-6 items-stretch">
            <!-- Left Side: Fatigue Parameters (Merged) -->
            <div class="space-y-6 flex flex-col">
              <section :class="['p-6 rounded-[2rem] border flex-1', themeClasses.surface, themeClasses.border]">
                <h3 class="text-lg font-black mb-4 border-b pb-3" :class="themeClasses.border">疲劳驾驶感知标准</h3>
                
                <div class="space-y-6">
                  <!-- Eye Closure -->
                  <div class="space-y-3">
                    <div class="flex justify-between items-center">
                      <label class="text-[11px] font-black uppercase tracking-widest opacity-60">闭眼感知时长 (s)</label>
                      <div class="flex gap-4">
                        <div class="flex items-center gap-2">
                          <span class="text-[9px] font-black p-1 px-2 rounded bg-amber-500/10 text-amber-500">轻度</span>
                          <input type="number" v-model.number="config.eyeClosureWarning" step="0.1" class="w-8 bg-transparent text-[10px] font-black outline-none border-b border-amber-500/20" />
                        </div>
                        <div class="flex items-center gap-2">
                          <span class="text-[9px] font-black p-1 px-2 rounded bg-red-500/10 text-red-500">严重</span>
                          <input type="number" v-model.number="config.eyeClosureFatigue" step="0.1" class="w-8 bg-transparent text-[10px] font-black outline-none border-b border-red-500/20" />
                        </div>
                      </div>
                    </div>
                    <div class="flex gap-4">
                       <input type="range" min="0.1" max="2" step="0.1" v-model.number="config.eyeClosureWarning" class="flex-1" />
                       <input type="range" min="1" max="5" step="0.1" v-model.number="config.eyeClosureFatigue" class="flex-1" />
                    </div>
                  </div>

                  <!-- PERCLOS -->
                  <div class="space-y-3">
                    <div class="flex justify-between items-center">
                      <label class="text-[11px] font-black uppercase tracking-widest opacity-60">PERCLOS 占比阈值 (%)</label>
                      <div class="flex gap-4">
                        <div class="flex items-center gap-2">
                          <span class="text-[9px] font-black p-1 px-2 rounded bg-amber-500/10 text-amber-500">轻度</span>
                          <input type="number" v-model.number="config.perclosWarning" step="0.1" class="w-10 bg-transparent text-[10px] font-black outline-none border-b border-amber-500/20" />
                        </div>
                        <div class="flex items-center gap-2">
                          <span class="text-[9px] font-black p-1 px-2 rounded bg-red-500/10 text-red-500">严重</span>
                          <input type="number" v-model.number="config.perclosFatigue" step="0.1" class="w-10 bg-transparent text-[10px] font-black outline-none border-b border-red-500/20" />
                        </div>
                      </div>
                    </div>
                    <div class="relative h-8 flex gap-1 items-stretch">
                       <div class="flex-[30] bg-green-500/20 rounded-l-2xl flex flex-col items-center justify-center text-[9px] font-black text-green-600">正常</div>
                       <div class="flex-[70] bg-amber-500/20 flex flex-col items-center justify-center text-[9px] font-black text-amber-600">轻度</div>
                       <div class="flex-[100] bg-red-500/20 rounded-r-2xl flex flex-col items-center justify-center text-[9px] font-black text-red-600">严重</div>
                    </div>
                    <div class="flex gap-4">
                       <input type="range" min="5" max="20" step="0.5" v-model.number="config.perclosWarning" class="flex-1" />
                       <input type="range" min="15" max="50" step="0.5" v-model.number="config.perclosFatigue" class="flex-1" />
                    </div>
                  </div>

                  <!-- Blink & Yawn (Integrated) -->
                  <div class="grid grid-cols-2 gap-6 pt-4 border-t" :class="themeClasses.border">
                    <div class="space-y-3">
                      <h4 class="text-[10px] font-black opacity-40 uppercase tracking-widest">眨眼频率 (次/min)</h4>
                      <div class="space-y-2">
                         <div class="p-2.5 rounded-lg bg-black/[0.02] border border-white/5 flex justify-between items-center text-[10px]">
                            <span class="opacity-40">轻度下限</span>
                            <input type="number" v-model.number="config.blinkNormalMin" class="w-8 bg-transparent text-right font-black outline-none" />
                         </div>
                         <div class="p-2.5 rounded-lg bg-black/[0.02] border border-white/5 flex justify-between items-center text-[10px]">
                            <span class="opacity-40">严重上限</span>
                            <input type="number" v-model.number="config.blinkNormalMax" class="w-8 bg-transparent text-right font-black outline-none" />
                         </div>
                      </div>
                    </div>
                    <div class="space-y-3">
                      <h4 class="text-[10px] font-black opacity-40 uppercase tracking-widest">打哈欠频率 (次/min)</h4>
                      <div class="space-y-2">
                         <div class="p-2.5 rounded-lg bg-black/[0.02] border border-white/5 flex justify-between items-center text-[10px]">
                            <span class="font-black text-amber-600">轻度 ></span>
                            <input type="number" v-model.number="config.yawnFatigue" class="w-8 bg-transparent text-right font-black outline-none" />
                         </div>
                         <div class="p-2.5 rounded-lg bg-black/[0.02] border border-white/5 flex justify-between items-center text-[10px]">
                            <span class="font-black text-red-600">严重 ></span>
                            <input type="number" v-model.number="config.yawnSevere" class="w-8 bg-transparent text-right font-black outline-none" />
                         </div>
                      </div>
                    </div>
                  </div>
                </div>
              </section>

              <!-- Behavior Grid (Moved to Left Side) -->
              <section :class="['p-6 rounded-[2rem] border', themeClasses.surface, themeClasses.border]">
                 <div class="grid grid-cols-2 gap-6">
                    <div class="space-y-3">
                       <h4 class="text-[10px] font-black opacity-40 uppercase tracking-widest">分心监测时长 (s)</h4>
                       <div class="space-y-2">
                          <input type="range" min="1" max="10" step="0.5" v-model.number="config.distractionThresholdSevere" class="w-full h-1" />
                          <div class="flex justify-between text-[9px] font-black">
                             <span class="opacity-30">严重阈值:</span>
                             <span class="text-blue-600">{{ config.distractionThresholdSevere }}s</span>
                          </div>
                       </div>
                    </div>
                    <div class="space-y-3">
                       <h4 class="text-[10px] font-black opacity-40 uppercase tracking-widest">情绪判定时长 (s)</h4>
                       <div class="space-y-2">
                          <input type="range" min="3" max="30" v-model.number="config.emotionDurationThreshold" class="w-full h-1" />
                          <div class="flex justify-between text-[9px] font-black">
                             <span class="opacity-30">判定阈值:</span>
                             <span class="text-rose-600">{{ config.emotionDurationThreshold }}s</span>
                          </div>
                       </div>
                    </div>
                 </div>
              </section>
            </div>

            <!-- Right Side: Pose & Behavior -->
            <div class="space-y-6 flex flex-col">
              <!-- Head Pose -->
              <section :class="['p-6 rounded-[2rem] border flex-1', themeClasses.surface, themeClasses.border]">
                <div class="flex items-center justify-between mb-4 pb-3 border-b" :class="themeClasses.border">
                   <h3 class="text-lg font-black">头部姿态判定</h3>
                   <div class="flex items-center gap-2">
                      <span class="text-[9px] font-black opacity-30">基准校准 (s)</span>
                      <input type="number" v-model.number="config.calibrationPeriod" class="w-8 bg-transparent text-[10px] font-black text-center outline-none border-b border-blue-500/20" />
                   </div>
                </div>

                <div class="space-y-4">
                   <!-- Nod -->
                   <div class="p-4 rounded-xl bg-black/[0.02] border border-white/5 space-y-3">
                      <div class="flex justify-between items-center">
                         <span class="text-[10px] font-black text-blue-600">点头判定 (Pitch)</span>
                         <span class="text-[9px] font-black p-1 px-2 rounded bg-blue-500/10 text-blue-600">轻度</span>
                      </div>
                      <div class="grid grid-cols-3 gap-3">
                         <div class="space-y-1.5">
                            <span class="text-[9px] opacity-40 block">角度 (°)</span>
                            <input type="number" v-model.number="config.nodPitchDiff" class="w-full bg-transparent text-[10px] font-black outline-none border-b border-blue-500/10" />
                            <input type="range" min="5" max="30" v-model.number="config.nodPitchDiff" class="w-full h-1" />
                         </div>
                         <div class="space-y-1.5">
                            <span class="text-[9px] opacity-40 block">时长 (s)</span>
                            <input type="number" v-model.number="config.nodDuration" step="0.1" class="w-full bg-transparent text-[10px] font-black outline-none border-b border-blue-500/10" />
                            <input type="range" min="0.1" max="2" step="0.1" v-model.number="config.nodDuration" class="w-full h-1" />
                         </div>
                         <div class="space-y-1.5">
                            <span class="text-[9px] opacity-40 block">频次 (min)</span>
                            <input type="number" v-model.number="config.nodFrequency" class="w-full bg-transparent text-[10px] font-black outline-none border-b border-blue-500/10" />
                            <input type="range" min="1" max="10" v-model.number="config.nodFrequency" class="w-full h-1" />
                         </div>
                      </div>
                   </div>

                   <!-- Forward Leaning -->
                   <div class="p-4 rounded-xl bg-black/[0.02] border border-white/5 space-y-3">
                      <div class="flex justify-between items-center">
                         <span class="text-[10px] font-black text-indigo-600">头部前倾 (Pitch)</span>
                         <span class="text-[9px] font-black p-1 px-2 rounded bg-indigo-500/10 text-indigo-600">轻度</span>
                      </div>
                      <div class="grid grid-cols-2 gap-3">
                         <div class="space-y-1.5">
                            <span class="text-[9px] opacity-40 block">角度 (°)</span>
                            <input type="number" v-model.number="config.headForwardPitchDiff" class="w-full bg-transparent text-[10px] font-black outline-none border-b border-indigo-500/10" />
                            <input type="range" min="10" max="45" v-model.number="config.headForwardPitchDiff" class="w-full h-1" />
                         </div>
                         <div class="space-y-1.5">
                            <span class="text-[9px] opacity-40 block">时长 (s)</span>
                            <input type="number" v-model.number="config.headForwardDuration" step="0.1" class="w-full bg-transparent text-[10px] font-black outline-none border-b border-indigo-500/10" />
                            <input type="range" min="0.2" max="3" step="0.1" v-model.number="config.headForwardDuration" class="w-full h-1" />
                         </div>
                      </div>
                   </div>

                   <!-- Side Tilt -->
                   <div class="p-4 rounded-xl bg-black/[0.02] border border-white/5 space-y-3">
                      <div class="flex justify-between items-center">
                         <span class="text-[10px] font-black text-rose-600">持续侧倾 (Roll)</span>
                         <span class="text-[9px] font-black p-1 px-2 rounded bg-rose-500/10 text-rose-600">轻度</span>
                      </div>
                      <div class="grid grid-cols-2 gap-3">
                         <div class="space-y-1.5">
                            <span class="text-[9px] opacity-40 block">角度 (°)</span>
                            <input type="number" v-model.number="config.tiltRollDiff" class="w-full bg-transparent text-[10px] font-black outline-none border-b border-rose-500/10" />
                            <input type="range" min="5" max="30" v-model.number="config.tiltRollDiff" class="w-full h-1" />
                         </div>
                         <div class="space-y-1.5">
                            <span class="text-[9px] opacity-40 block">时长 (s)</span>
                            <input type="number" v-model.number="config.tiltDuration" step="0.1" class="w-full bg-transparent text-[10px] font-black outline-none border-b border-rose-500/10" />
                            <input type="range" min="0.2" max="3" step="0.1" v-model.number="config.tiltDuration" class="w-full h-1" />
                         </div>
                      </div>
                   </div>
                </div>
              </section>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Category: Personal Center -->
    <div v-if="activeSubTab === 'profile'" class="max-w-6xl mx-auto py-12">
       <div :class="['p-12 lg:p-20 rounded-[4rem] border shadow-2xl relative overflow-hidden', themeClasses.surface, themeClasses.border]">
          <!-- Background FX -->
          <div class="absolute top-0 right-0 w-[50rem] h-[50rem] bg-blue-500/[0.04] rounded-full -translate-y-1/2 translate-x-1/2 blur-[100px] pointer-events-none"></div>
          
          <div class="relative space-y-16">
             <!-- Top: Identity & Actions -->
             <div class="flex flex-col lg:flex-row items-center justify-between gap-12">
                <div class="flex flex-col lg:flex-row items-center gap-10">
                   <div class="relative group">
                      <div class="w-48 h-48 rounded-[3.5rem] overflow-hidden p-2 border-4 border-blue-500/10 group-hover:border-blue-500/30 transition-all duration-700 bg-white/5">
                         <img :src="userProfile.avatar" class="w-full h-full object-cover rounded-[3rem]" alt="Avatar" />
                      </div>
                      <div class="absolute -bottom-2 -right-2 w-12 h-12 rounded-2xl bg-blue-600 text-white flex items-center justify-center shadow-2xl hover:scale-110 active:scale-95 transition-all cursor-pointer">
                         <Camera :size="20" />
                      </div>
                   </div>
                   <div class="text-center lg:text-left space-y-4">
                      <div class="inline-flex items-center gap-2.5 px-5 py-2 rounded-full bg-blue-500/10 text-blue-600 border border-blue-500/20 text-[10px] font-black uppercase tracking-[0.2em]">
                         <ShieldCheck :size="14" />
                         {{ userProfile.role }}
                      </div>
                      <h2 class="text-6xl font-black tracking-tighter leading-none">{{ userProfile.name }}</h2>
                   </div>
                </div>

                <div class="flex flex-col sm:flex-row gap-4 w-full lg:w-auto">
                   <button @click="showProfileModal = true; tempProfile = { ...userProfile }" class="px-10 py-5 rounded-2xl bg-blue-600 text-white text-[11px] font-black uppercase tracking-widest hover:scale-[1.05] active:scale-[0.95] transition-all shadow-xl shadow-blue-600/20">
                      更新档案信息
                   </button>
                   <button @click="showPasswordModal = true" class="px-10 py-5 rounded-2xl border text-[11px] font-black uppercase tracking-widest hover:bg-black/5 active:scale-[0.95] transition-all" :class="themeClasses.border">
                      修改系统密码
                   </button>
                </div>
             </div>

             <!-- Info Matrix: Horizontal Grid -->
             <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-y-10 gap-x-12 pt-16 border-t" :class="themeClasses.border">
                <div v-for="(val, label) in { 
                   '管理员申请时间': userProfile.joinDate,
                   '企业名称': userProfile.enterprise,
                   '核心邮件地址': userProfile.email,
                   '管理员联系电话': userProfile.phone,
                   '最后一次登陆': userProfile.lastLogin,
                   '账户唯一识别码': userProfile.id
                }" :key="label" class="space-y-3">
                   <div class="text-[10px] font-black uppercase tracking-widest opacity-30">{{ label }}</div>
                   <div class="text-[15px] font-bold tracking-tight opacity-80">{{ val }}</div>
                </div>
             </div>
          </div>
       </div>

       <!-- Modals -->
       <div v-if="showProfileModal || showPasswordModal" class="fixed inset-0 z-[100] flex items-center justify-center p-6 backdrop-blur-md bg-black/60">
          <!-- Profile Edit Modal -->
          <div v-if="showProfileModal" :class="['w-full max-w-xl p-10 rounded-[3rem] border shadow-2xl animate-fade-in', themeClasses.surface, themeClasses.border]">
             <h3 class="text-2xl font-black tracking-tight mb-8">编辑个人档案</h3>
             <div class="space-y-6">
                <div v-for="field in ['name', 'email', 'phone', 'enterprise']" :key="field" class="space-y-2">
                   <label class="text-[10px] font-black uppercase opacity-40">{{ field === 'name' ? '姓名' : field === 'email' ? '电邮' : field === 'phone' ? '电话' : '企业' }}</label>
                   <input v-model="tempProfile[field]" type="text" :class="['w-full p-4 rounded-xl border bg-transparent font-bold outline-none focus:border-blue-500 transition-colors', themeClasses.border]" />
                </div>
                <div class="flex gap-4 pt-6">
                   <button @click="showProfileModal = false" class="flex-1 py-4 rounded-2xl border text-[11px] font-black uppercase tracking-widest" :class="themeClasses.border">取消</button>
                   <button @click="updateProfile" class="flex-1 py-4 rounded-2xl bg-blue-600 text-white text-[11px] font-black uppercase tracking-widest hover:scale-105 transition-all">确认更新</button>
                </div>
             </div>
          </div>

          <!-- Password Modal -->
          <div v-if="showPasswordModal" :class="['w-full max-w-xl p-10 rounded-[3rem] border shadow-2xl animate-fade-in', themeClasses.surface, themeClasses.border]">
             <h3 class="text-2xl font-black tracking-tight mb-8">修改系统密码</h3>
             <div class="space-y-6">
                <div class="space-y-2">
                   <label class="text-[10px] font-black uppercase opacity-40">原密码</label>
                   <input v-model="passwordForm.old" type="password" :class="['w-full p-4 rounded-xl border bg-transparent outline-none focus:border-blue-500', themeClasses.border]" />
                </div>
                <div class="space-y-2">
                   <label class="text-[10px] font-black uppercase opacity-40">新密码</label>
                   <input v-model="passwordForm.new" type="password" :class="['w-full p-4 rounded-xl border bg-transparent outline-none focus:border-blue-500', themeClasses.border]" />
                </div>
                <div class="space-y-2">
                   <label class="text-[10px] font-black uppercase opacity-40">确认新密码</label>
                   <input v-model="passwordForm.confirm" type="password" :class="['w-full p-4 rounded-xl border bg-transparent outline-none focus:border-blue-500', themeClasses.border]" />
                </div>
                <div class="flex gap-4 pt-6">
                   <button @click="showPasswordModal = false" class="flex-1 py-4 rounded-2xl border text-[11px] font-black uppercase tracking-widest" :class="themeClasses.border">取消</button>
                   <button @click="changePassword" class="flex-1 py-4 rounded-2xl bg-blue-600 text-white text-[11px] font-black uppercase tracking-widest hover:scale-105 transition-all">重置密码</button>
                </div>
             </div>
          </div>
       </div>
    </div>
  </div>
  
  <!-- CUSTOM NOTIFICATION TOAST (Teleport to Body) -->
  <Teleport to="body">
    <Transition name="toast">
      <div v-if="notification.message" 
           :class="['fixed bottom-10 left-1/2 -translate-x-1/2 z-[10001] px-8 py-4 rounded-2xl shadow-2xl flex items-center gap-4 border-2 transition-all duration-300', 
                    notification.type === 'error' ? 'bg-red-500 border-red-400 text-white' : 'bg-blue-600 border-blue-500 text-white']">
        <ShieldAlert v-if="notification.type === 'error'" :size="20" />
        <CheckCircle2 v-else :size="20" />
        <span class="text-sm font-black uppercase tracking-widest">{{ notification.message }}</span>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.toast-enter-active, .toast-leave-active {
  transition: all 0.4s cubic-bezier(0.34, 1.56, 0.64, 1);
}
.toast-enter-from {
  opacity: 0;
  transform: translate(-50%, 20px) scale(0.9);
}
.toast-leave-to {
  opacity: 0;
  transform: translate(-50%, 20px) scale(0.9);
}

.animate-fade-in {
  animation: fadeIn 0.8s cubic-bezier(0.16, 1, 0.3, 1) forwards;
}

@keyframes fadeIn {
  from { opacity: 0; transform: translateY(20px); }
  to { opacity: 1; transform: translateY(0); }
}

input[type=range] {
  -webkit-appearance: none;
  width: 100%;
  background: transparent;
}

input[type=range]::-webkit-slider-thumb {
  -webkit-appearance: none;
  height: 20px;
  width: 20px;
  border-radius: 50%;
  background: #3b82f6;
  cursor: pointer;
  margin-top: -8px;
  box-shadow: 0 0 10px rgba(59, 130, 246, 0.5);
}

input[type=range]::-webkit-slider-runnable-track {
  width: 100%;
  height: 4px;
  cursor: pointer;
  background: rgba(59, 130, 246, 0.1);
  border-radius: 10px;
}
</style>
