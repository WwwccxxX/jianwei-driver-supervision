<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue';
import { 
  Users, Search, Filter, Maximize2, AlertTriangle, 
  ShieldCheck, Activity, Layout, Wind, Cloud, Grid, LayoutGrid,
  Video, Eye, MoreVertical, Play, Power, AlertCircle, Command,
  Expand
} from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';
import { inject } from 'vue';

const { themeClasses, currentTheme } = useTheme();
const changeSubTab = inject<any>('changeSubTab');

// --- Types ---
interface Driver {
  id: string;
  name: string;
  plate: string;
  status: 'normal' | 'mild' | 'moderate' | 'severe';
  score: number;
  avatar: string;
  isLive: boolean;
  violation?: string;
}

// --- State ---
const generateDrivers = () => {
  const names = ['李强', '张伟', '王建国', '赵敏', '孙华', '周琴', '郑博', '周杰', '沈伟', '陈静', '陆涛', '徐波', '朱芳', '何平', '钱多多', '孙悟空', '林黛玉', '贾宝玉'];
  const statuses: ('normal' | 'mild' | 'moderate' | 'severe')[] = ['normal', 'mild', 'moderate', 'severe'];
  const violations = ['接打电话', '疲劳视疲劳', '吸烟', '未系安全带', '极度分心'];
  
  return Array.from({ length: 24 }).map((_, i) => {
    const status = statuses[Math.floor(Math.random() * 4)]; 
    return {
      id: (i + 1).toString().padStart(3, '0'),
      name: names[i % names.length],
      plate: `沪A·8K${i + 100}`,
      status,
      score: status === 'severe' ? 30 + Math.random() * 20 : (status === 'moderate' ? 50 + Math.random() * 20 : 80 + Math.random() * 20),
      avatar: `https://picsum.photos/seed/driver${i}/100/100`,
      isLive: true,
      violation: status === 'severe' || status === 'moderate' ? violations[Math.floor(Math.random() * violations.length)] : undefined
    };
  });
};

const drivers = ref<Driver[]>(generateDrivers());
const searchText = ref('');
const filterStatus = ref('all');
const gridCols = ref(4);

// --- Modal State ---
const activeDriver = ref<Driver | null>(null);

const openDetail = (driver: Driver) => {
  activeDriver.value = driver;
};

const closeDetail = () => {
  activeDriver.value = null;
};

const inspectDriver = (driver: Driver) => {
  if (changeSubTab) {
    changeSubTab('driver-detail', driver);
  }
};

const filteredDrivers = computed(() => {
  return drivers.value.filter(d => {
    const matchesFilter = filterStatus.value === 'all' || d.status === filterStatus.value;
    const matchesSearch = d.name.includes(searchText.value) || d.id.includes(searchText.value) || d.plate.includes(searchText.value);
    return matchesFilter && matchesSearch;
  });
});

const getStatusColor = (status: string) => {
  switch(status) {
    case 'severe': return 'bg-red-500';
    case 'moderate': return 'bg-orange-500';
    case 'mild': return 'bg-yellow-500';
    default: return 'bg-emerald-500';
  }
};

const getStatusBorder = (status: string) => {
  switch(status) {
    case 'severe': return 'border-red-500/50 shadow-[0_0_20px_rgba(239,68,68,0.2)]';
    case 'moderate': return 'border-orange-500/50';
    case 'mild': return 'border-yellow-500/50';
    default: return 'border-white/5';
  }
};

// Simulation for random status changes
let interval: any = null;
onMounted(() => {
  interval = setInterval(() => {
    const idx = Math.floor(Math.random() * drivers.value.length);
    if (Math.random() > 0.8) {
      const statuses: ('normal' | 'mild' | 'moderate' | 'severe')[] = ['normal', 'mild', 'moderate', 'severe'];
      drivers.value[idx].status = statuses[Math.floor(Math.random() * 4)];
      if (drivers.value[idx].status === 'severe' || drivers.value[idx].status === 'moderate') {
         drivers.value[idx].violation = ['接打电话', '疲劳驾驶', '吸烟'][Math.floor(Math.random() * 3)];
      } else {
         drivers.value[idx].violation = undefined;
      }
    }
  }, 3000);
});
onUnmounted(() => clearInterval(interval));

</script>

<template>
  <div class="relative space-y-6 animate-fade-rise min-h-[70vh]">
    <!-- Standardized Control Bar -->
    <div :class="['border p-6 flex flex-col xl:flex-row justify-between items-center gap-6 rounded-[2rem] transition-all', themeClasses.surface, themeClasses.border]">
      <div class="flex items-center gap-6 w-full md:w-auto">
          <!-- Standardized Search UI from IndividualMonitor -->
          <div :class="['flex items-center gap-4 px-6 py-4 border w-full md:w-96 transition-all rounded-2xl', themeClasses.border, themeClasses.item]">
            <Search :size="18" class="opacity-30" />
            <input v-model="searchText" type="text" placeholder="检索驾驶员特征或姓名..." class="bg-transparent border-none outline-none text-sm w-full font-sans" />
          </div>
      </div>

      <div class="flex flex-wrap items-center gap-4">
        <!-- Filter Status (Offline Removed) -->
        <div :class="['flex p-1 rounded-2xl border', themeClasses.border, themeClasses.item]">
           <button 
             v-for="f in [{id:'all', label:'全部'}, {id:'normal', label:'正常', color:'bg-emerald-500'}, {id:'mild', label:'轻度', color:'bg-yellow-500'}, {id:'moderate', label:'中度', color:'bg-orange-500'}, {id:'severe', label:'严重', color:'bg-red-500'}]"
             :key="f.id"
             @click="filterStatus = f.id"
             :class="['px-4 py-2 rounded-xl text-[11px] font-bold transition-all flex items-center gap-2', filterStatus === f.id ? themeClasses.accent : 'opacity-40 hover:opacity-100']"
           >
             <div v-if="f.color" :class="['w-2 h-2 rounded-full', f.color]"></div>
             {{ f.label }}
           </button>
        </div>

        <!-- Grid Layout Switcher -->
        <div :class="['flex p-1 rounded-2xl border', themeClasses.border, themeClasses.item]">
           <button @click="gridCols = 3" :class="['p-2 rounded-xl transition-all', gridCols === 3 ? themeClasses.accent : 'opacity-40 hover:opacity-100']" title="宽屏视图"><LayoutGrid :size="16" /></button>
           <button @click="gridCols = 4" :class="['p-2 rounded-xl transition-all', gridCols === 4 ? themeClasses.accent : 'opacity-40 hover:opacity-100']" title="标准视图"><Grid :size="16" /></button>
           <button @click="gridCols = 6" :class="['p-2 rounded-xl transition-all', gridCols === 6 ? themeClasses.accent : 'opacity-40 hover:opacity-100']" title="高密度视图"><Layout :size="16" /></button>
        </div>
      </div>
    </div>

    <!-- Video Grid -->
    <div 
      class="grid gap-6 transition-all duration-700"
      :style="{ gridTemplateColumns: `repeat(${gridCols}, minmax(0, 1fr))` }"
    >
      <div 
        v-for="driver in filteredDrivers" 
        :key="driver.id"
        :class="['aspect-video border relative group overflow-hidden rounded-[2rem] transition-all duration-500 hover:scale-[1.02] cursor-pointer', themeClasses.surface, getStatusBorder(driver.status)]"
      >
        <!-- Canvas/Video Simulator -->
        <div class="absolute inset-0 bg-slate-900 overflow-hidden">
           <img 
              :src="`https://picsum.photos/seed/${driver.id}/640/360?blur=10`" 
              class="w-full h-full object-cover opacity-40 blur-[2px]"
           />
           <!-- Mock Scanlines -->
           <div class="absolute inset-0 opacity-[0.03] pointer-events-none" style="background: linear-gradient(rgba(18, 16, 16, 0) 50%, rgba(0, 0, 0, 0.25) 50%), linear-gradient(90deg, rgba(255, 0, 0, 0.06), rgba(0, 255, 0, 0.02), rgba(0, 0, 255, 0.06)); background-size: 100% 2px, 3px 100%;"></div>
           
           <!-- Monitoring Elements -->
           <div class="absolute inset-0 p-4 flex flex-col justify-between">
              <!-- Top Info Bar -->
              <div class="flex justify-between items-start">
                 <div class="flex flex-col">
                    <span class="text-[10px] font-black text-white/50 tracking-widest font-mono uppercase">{{ driver.id }}</span>
                    <span class="text-sm font-black text-white uppercase tracking-tight">{{ driver.name }}</span>
                 </div>
                 <div class="flex items-center gap-2">
                    <div v-if="driver.isLive" class="flex items-center gap-1.5 px-2 py-1 bg-red-600/20 border border-red-500/50 rounded-lg">
                       <div class="w-1.5 h-1.5 bg-red-500 rounded-full animate-pulse"></div>
                       <span class="text-[8px] font-black text-red-500 tracking-widest uppercase">REC</span>
                    </div>
                 </div>
              </div>

              <!-- Center Violation Badge -->
              <div v-if="driver.violation" class="mx-auto animate-bounce pb-4">
                 <div class="bg-red-600 text-white px-3 py-1.5 rounded-xl border border-red-400/50 shadow-[0_0_20px_rgba(239,68,68,0.5)] flex items-center gap-2">
                    <AlertCircle :size="14" class="animate-pulse" />
                    <span class="text-[10px] font-black tracking-widest uppercase">{{ driver.violation }}</span>
                 </div>
              </div>

              <!-- Bottom Bar -->
              <div class="flex justify-between items-end">
                 <div class="flex flex-col gap-1">
                    <span class="text-[9px] font-black text-white/30 tracking-widest font-mono uppercase">{{ driver.plate }}</span>
                    <div class="flex items-center gap-2">
                       <div :class="['w-2 h-2 rounded-full', getStatusColor(driver.status)]"></div>
                       <span class="text-[10px] font-black text-white/60 tracking-wider uppercase">
                          {{ driver.status === 'severe' ? '危急' : (driver.status === 'moderate' ? '异常' : '正常') }}
                       </span>
                    </div>
                 </div>
                 <div class="text-right">
                    <span :class="['text-2xl font-display italic tracking-tighter leading-none', driver.score < 80 ? 'text-red-500' : 'text-emerald-400']">
                      {{ Math.floor(driver.score) }}
                    </span>
                 </div>
              </div>
           </div>
        </div>

        <!-- Overlay on Hover -->
        <div class="absolute inset-0 bg-black/60 opacity-0 group-hover:opacity-100 transition-opacity duration-300 flex flex-col items-center justify-center gap-4 backdrop-blur-sm">
            <div class="flex gap-4">
              <button 
                @click.stop="openDetail(driver)"
                class="w-12 h-12 rounded-full bg-blue-600 text-white flex flex-col items-center justify-center hover:scale-110 active:scale-95 transition-all shadow-xl shadow-blue-500/30" 
                title="局部放大快照"
              >
                 <Expand :size="20" />
              </button>
              <button 
                @click.stop="inspectDriver(driver)"
                class="w-12 h-12 rounded-full bg-white/10 text-white flex flex-col items-center justify-center hover:scale-110 active:scale-95 transition-all border border-white/20" 
                title="个体实时追踪"
              >
                 <Eye :size="20" />
              </button>
            </div>
            <p class="text-[9px] font-black uppercase tracking-[0.2em] text-white/40 animate-pulse">进入监控中心</p>
        </div>
      </div>
    </div>

    <!-- Inspector / Zoom View (In-page Absolute Overlay) -->
    <Transition name="fade">
      <div v-if="activeDriver" class="absolute inset-0 z-50 bg-black/95 backdrop-blur-2xl rounded-[3rem] border border-white/10 flex flex-col overflow-hidden shadow-[0_0_100px_rgba(0,0,0,0.5)]">
        <!-- Enlarged Video Section -->
        <div class="relative flex-1 bg-black">
           <img :src="`https://picsum.photos/seed/${activeDriver.id}/1920/1080`" class="w-full h-full object-cover opacity-60" />
           
           <!-- Scanning Effect -->
           <div class="absolute inset-0 pointer-events-none opacity-20 bg-[linear-gradient(rgba(18,16,16,0)_50%,rgba(0,0,0,0.25)_50%),linear-gradient(90deg,rgba(255,0,0,0.06),rgba(0,255,0,0.02),rgba(0,0,255,0.06))] bg-[length:100%_4px,4px_100%]"></div>

           <!-- Precise Close/Minimize Button -->
           <button 
             @click="closeDetail" 
             class="absolute top-10 right-10 w-16 h-16 bg-white/10 hover:bg-red-500 hover:text-white border border-white/20 rounded-2xl text-white/40 flex items-center justify-center transition-all z-50 backdrop-blur-xl group"
             title="退出放大模式"
           >
              <Maximize2 class="rotate-45 group-hover:scale-125 transition-transform" />
           </button>

           <!-- HUD Overlay inside Zoom -->
           <div class="absolute inset-0 p-16 flex flex-col justify-between pointer-events-none">
              <div class="flex justify-between items-start">
                 <div class="flex flex-col gap-3">
                    <div :class="['px-6 py-3 rounded-2xl border-l-[6px] font-mono', getStatusBorder(activeDriver.status), 'bg-black/60 backdrop-blur-md']">
                       <p class="text-[12px] opacity-50 uppercase tracking-[0.5em] font-black">Localized Area Monitoring</p>
                       <h3 class="text-6xl font-black uppercase tracking-tighter mt-1">{{ activeDriver.name }} <span class="text-2xl opacity-30 font-display italic">/ {{ activeDriver.plate }}</span></h3>
                    </div>
                 </div>
                 <div class="flex gap-6">
                   <div class="px-8 py-6 bg-black/60 backdrop-blur-xl border border-white/10 rounded-[2rem] flex flex-col items-center min-w-[160px]">
                      <span class="text-[12px] font-black opacity-30 uppercase tracking-[0.4em]">当前健康度</span>
                      <span :class="['text-6xl font-mono font-bold leading-none mt-2', activeDriver.score < 80 ? 'text-red-500' : 'text-emerald-500']">{{ Math.floor(activeDriver.score) }}</span>
                   </div>
                 </div>
              </div>

              <div class="flex justify-between items-end">
                 <div class="flex gap-8 items-center">
                    <div class="flex items-center gap-4 px-8 py-5 bg-blue-600/20 border border-blue-500/50 rounded-[2rem]">
                       <Activity class="text-blue-500 animate-pulse" :size="24" />
                       <span class="text-lg font-black text-blue-500 tracking-[0.4em] uppercase">ENLARGED_PREVIEW_ON</span>
                    </div>
                    <div class="flex flex-col gap-1 font-mono text-[10px] opacity-40 uppercase tracking-widest">
                       <p>Frame rate: 60fps</p>
                       <p>Latency: 0.04s</p>
                    </div>
                 </div>
                 <div class="text-right">
                    <p class="text-[12px] font-mono opacity-30 uppercase tracking-widest">JW-INTEL-FEED-{{ activeDriver.id }}</p>
                    <p class="text-sm font-bold text-white/50 tracking-tighter">System Status: OPTIMAL</p>
                 </div>
              </div>
           </div>
        </div>
      </div>
    </Transition>

    <!-- No results -->
    <div v-if="filteredDrivers.length === 0" class="py-24 flex flex-col items-center justify-center opacity-20">
       <Video :size="64" />
       <p class="text-xl font-bold mt-4 uppercase tracking-[0.4em]">暂无匹配的监控流</p>
    </div>
  </div>
</template>

<style scoped>
.font-display { font-family: 'Instrument Serif', serif; }
.animate-fade-rise { animation: fade-rise 0.8s cubic-bezier(0.23, 1, 0.32, 1) both; }
@keyframes fade-rise { from { opacity: 0; transform: translateY(15px); } to { opacity: 1; transform: translateY(0); } }
</style>
