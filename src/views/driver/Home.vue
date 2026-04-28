<script setup lang="ts">
import { ref, onMounted, nextTick } from 'vue';
import { useRouter } from 'vue-router';
import * as echarts from 'echarts';
import { 
  ShieldAlert, Route, Star, Play, 
  TrendingUp, Calendar, Clock, MapPin
} from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';

const props = defineProps<{
  activeSubTab: string;
}>();

const router = useRouter();
const { themeClasses } = useTheme();

const violationChartRef = ref<HTMLElement | null>(null);
const tripChartRef = ref<HTMLElement | null>(null);
const scoreChartRef = ref<HTMLElement | null>(null);

const stats = [
  { label: '今日行程数', value: '4', unit: '趟', trend: '+1', color: 'text-blue-500', icon: Route },
  { label: '本周安全评分', value: '98.5', unit: '分', trend: '稳定', color: 'text-emerald-500', icon: Star },
  { label: '本周行程数', value: '28', unit: '趟', trend: '+5', color: 'text-indigo-500', icon: Calendar },
];

const initCharts = () => {
  if (tripChartRef.value) {
    if (echarts.getInstanceByDom(tripChartRef.value)) echarts.dispose(tripChartRef.value);
    const chart = echarts.init(tripChartRef.value);
    chart.setOption({
      backgroundColor: 'transparent',
      tooltip: { 
        trigger: 'axis',
        backgroundColor: '#111',
        textStyle: { color: '#fff' }
      },
      grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
      xAxis: { 
        type: 'category', 
        data: ['周一', '周二', '周三', '周四', '周五', '周六', '周日'], 
        axisLine: { show: false },
        axisLabel: { color: 'rgba(0,0,0,0.4)', fontSize: 10 }
      },
      yAxis: { 
        type: 'value', 
        splitLine: { lineStyle: { type: 'dashed', opacity: 0.1 } },
        axisLabel: { color: 'rgba(0,0,0,0.4)', fontSize: 10 }
      },
      series: [{
        name: '行程数',
        data: [4, 5, 3, 6, 4, 3, 3],
        type: 'bar',
        barWidth: '40%',
        itemStyle: { 
          borderRadius: [8, 8, 0, 0],
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: '#6366f1' },
            { offset: 1, color: '#818cf8' }
          ])
        },
        emphasis: {
          itemStyle: { color: '#4f46e5' }
        }
      }]
    });
  }
};

onMounted(() => {
  nextTick(initCharts);
});

const startDriving = () => {
  // Jump to something like monitor
  router.push('/admin/monitor');
};
</script>

<template>
  <div class="space-y-8 pb-12 animate-in fade-in slide-in-from-bottom-4 duration-700">
    <!-- Stats Cards (Unified with Admin) -->
    <div class="grid grid-cols-1 sm:grid-cols-3 gap-6">
      <div v-for="s in stats" :key="s.label" 
        :class="['pt-6 px-8 pb-8 rounded-3xl border shadow-sm relative overflow-hidden transition-all duration-500 hover:border-current group flex flex-col justify-between h-36', themeClasses.surface, themeClasses.border]">
        <div class="flex items-center justify-between relative z-10">
          <span class="text-[13px] font-black uppercase tracking-[0.1em] opacity-40">{{ s.label }}</span>
          <div :class="['px-3 py-1 rounded-lg text-[9px] font-bold tracking-widest border', themeClasses.item, themeClasses.border]">
            {{ s.trend }}
          </div>
        </div>
        <div class="flex items-baseline gap-6 mt-4 relative z-10">
          <span :class="['text-5xl font-black font-mono italic tracking-tight transition-transform group-hover:scale-105 duration-500', s.color]">{{ s.value }}</span>
          <span class="text-base font-black opacity-30">{{ s.unit }}</span>
        </div>
        <!-- Decorative Background Icon -->
        <div class="absolute -right-4 -bottom-4 opacity-[0.05] scale-150 rotate-12 transition-transform group-hover:rotate-0 duration-700" :class="s.color">
          <component :is="s.icon" :size="100" />
        </div>
      </div>
    </div>

    <!-- Quick Action -->
    <div :class="['p-10 rounded-[3rem] border border-emerald-500/20 bg-emerald-500/5 flex flex-col md:flex-row items-center justify-between gap-8', themeClasses.surface]">
      <div class="space-y-2 text-center md:text-left">
        <h2 class="text-3xl font-black tracking-tighter italic">准备好出发了吗?</h2>
        <p class="text-sm opacity-50 font-medium tracking-wide">开启实时安全辅助系统，保障您的每一次出行</p>
      </div>
      <button 
        @click="startDriving"
        class="px-10 py-5 bg-emerald-600 hover:bg-emerald-500 text-white rounded-full font-black tracking-widest uppercase flex items-center gap-3 transition-all hover:scale-105 active:scale-95 shadow-xl shadow-emerald-600/20"
      >
        <Play :size="20" fill="currentColor" /> 开始辅助驾驶
      </button>
    </div>

    <!-- Charts Grid -->
    <div class="grid grid-cols-1">
      <div :class="['p-10 rounded-[3rem] border flex flex-col h-[500px]', themeClasses.surface, themeClasses.border]">
        <div class="flex items-center justify-between mb-12">
          <div>
            <h3 class="text-xl font-black tracking-tight uppercase">行程数可视化分析</h3>
            <p class="text-[10px] opacity-20 font-black uppercase tracking-[0.2em] mt-1">Trip Count Temporal Analysis Matrix</p>
          </div>
          <div class="p-3 rounded-2xl bg-black/5 opacity-40">
            <TrendingUp :size="20" />
          </div>
        </div>
        <div ref="tripChartRef" class="flex-1"></div>
      </div>
    </div>
  </div>
</template>
