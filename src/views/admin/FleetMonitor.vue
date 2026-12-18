<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue';
import {
  Search, Layout, Grid, LayoutGrid,
  Video, Eye, AlertCircle
} from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';
import { inject } from 'vue';
import { fetchRealtimeSessions, type DriverRealtimeSession } from '../../api/realtime-monitor';

const { themeClasses, currentTheme } = useTheme();
const changeSubTab = inject<any>('changeSubTab');

// --- Types ---
interface Driver {
  id: string;
  name: string;
  plate: string;
  status: 'normal' | 'mild' | 'moderate' | 'severe';
  score: number;
  isLive: boolean;
  violation?: string;
  sessionId?: string;
  roomId?: number;
  note?: string;
}

const normalizeStatus = (level?: string | null, score?: number | null): Driver['status'] => {
  if (level === 'critical' || level === 'severe') return 'severe';
  if (level === 'moderate') return 'moderate';
  if (level === 'mild') return 'mild';
  if ((score ?? 100) < 60) return 'severe';
  if ((score ?? 100) < 75) return 'moderate';
  if ((score ?? 100) < 90) return 'mild';
  return 'normal';
};

const mapSessionToDriver = (session: DriverRealtimeSession): Driver => ({
  id: String(session.driverId ?? session.driverUserId ?? session.sessionId),
  name: session.driverName,
  plate: session.vehiclePlate,
  status: normalizeStatus(session.currentViolationLevel, session.score),
  score: Number(session.score ?? 100),
  isLive: true,
  violation: session.currentViolation || undefined,
  note: session.note,
  roomId: session.roomId,
  sessionId: session.sessionId,
});

const drivers = ref<Driver[]>([]);
const searchText = ref('');
const filterStatus = ref('all');
const gridCols = ref(4);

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

let interval: any = null;
const loadRealtimeSessions = async () => {
  const sessions = await fetchRealtimeSessions().catch(() => [] as DriverRealtimeSession[]);
  drivers.value = (sessions || []).map(mapSessionToDriver);
};
onMounted(() => {
  loadRealtimeSessions();
  interval = setInterval(() => {
    loadRealtimeSessions();
  }, 5000);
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
        @click="inspectDriver(driver)"
        :class="['aspect-video border relative group overflow-hidden rounded-[2rem] transition-all duration-500 hover:scale-[1.02] cursor-pointer', themeClasses.surface, getStatusBorder(driver.status)]"
      >
        <div class="absolute inset-0 bg-gradient-to-br from-slate-800 to-slate-950 overflow-hidden">
           <div v-if="!driver.violation" class="absolute inset-0 grid place-content-center text-slate-300 gap-1 text-xs">
             <Video class="mx-auto" :size="22" /> 查看实时画面
           </div>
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
                       <span class="text-[8px] font-black text-red-500 tracking-widest uppercase">行程中</span>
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
