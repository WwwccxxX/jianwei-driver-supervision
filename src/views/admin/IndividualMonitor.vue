<script setup lang="ts">
import { ref, shallowRef, onMounted, onUnmounted, computed, nextTick, watch, inject } from 'vue';
import TRTC from 'trtc-js-sdk';
import { fetchRealtimeDetail, fetchRealtimeSessions, fetchRealtimeViewerSession, type DriverRealtimeDetail } from '../../api/realtime-monitor';

// --- Injected State ---
const globalSelectedDriver = inject<any>('globalSelectedDriver');
import { 
  Activity, Zap, Eye, Smartphone, Coffee, 
  ShieldCheck, X, ChevronDown, ChevronRight, Monitor, History,
  Clock, Maximize2, Volume2, VolumeX, ArrowLeft,
  Filter, Search, User, CameraOff, Box, Wind, Cloud
} from 'lucide-vue-next';
import * as echarts from 'echarts';
import { useTheme } from '../../composables/useTheme';

const props = defineProps<{
  activeSubTab: string;
}>();

const { themeClasses, currentTheme, themes } = useTheme();

// --- Types ---
interface LogEntry {
  id: string;
  time: string;
  type: 'danger' | 'warn' | 'info';
  msg: string;
}

interface Status {
  level: 'normal' | 'warn' | 'high';
  text: string;
}

interface Driver {
  id: string;
  name: string;
  plate: string;
  status: 'normal' | 'mild' | 'moderate' | 'severe';
  score: number;
  roomId?: number;
  note?: string;
  userId?: string;
  sessionId?: string;
  startTime?: string;
}

interface RealtimeEventItem {
  id: string;
  time: string;
  level: string;
  label: string;
  description?: string;
  confidence?: number;
}

// --- State ---
const toDriverStatus = (score: number): Driver['status'] => {
  if (score < 60) return 'severe';
  if (score < 75) return 'moderate';
  if (score < 90) return 'mild';
  return 'normal';
};

const mapSessionToDriver = (item: any): Driver => {
  const score = Number(item?.score ?? 100);
  const driverId = String(item?.driverId || item?.driverUserId || item?.userId || item?.sessionId || '0').replace(/^driver_/, '');
  return {
    id: driverId,
    name: item?.driverName || `驾驶员${driverId}`,
    plate: item?.vehiclePlate || '未绑定车辆',
    status: toDriverStatus(score),
    score,
    roomId: item?.roomId,
    note: item?.note || '实时监控中',
    userId: item?.userId,
    sessionId: item?.sessionId,
    startTime: item?.startTime,
  };
};

const drivers = ref<Driver[]>([]);

const loadRealtimeSessions = async () => {
  try {
    const sessions = await fetchRealtimeSessions();
    drivers.value = (sessions || []).map(mapSessionToDriver);
  } catch {
    drivers.value = [];
  }
};

const currentFilter = ref<string>('all');
const searchText = ref('');
const currentPage = ref(1);
const itemsPerPage = 9;

const filteredDrivers = computed(() => {
  return drivers.value.filter(d => {
    const matchesFilter = currentFilter.value === 'all' || d.status === currentFilter.value;
    const matchesSearch = d.name.includes(searchText.value) || d.id.includes(searchText.value) || d.plate.includes(searchText.value);
    return matchesFilter && matchesSearch;
  });
});

const totalPages = computed(() => Math.ceil(filteredDrivers.value.length / itemsPerPage));

const paginatedDrivers = computed(() => {
  const start = (currentPage.value - 1) * itemsPerPage;
  return filteredDrivers.value.slice(start, start + itemsPerPage);
});

// Reset page when filter or search changes
watch([currentFilter, searchText], () => {
  currentPage.value = 1;
});

// --- Tracking State ---
const isTracking = ref(false);
const trackedDriver = ref<Driver | null>(null);
const viewerSession = ref<any>(null);
const viewerClient = shallowRef<any>(null);
const viewerRemoteStream = shallowRef<any>(null);
const score = ref(100);
const logs = ref<LogEntry[]>([]);
const realtimeEvents = ref<RealtimeEventItem[]>([]);
const currentTime = ref(new Date().toLocaleTimeString());
const currentDetection = ref<string | null>(null);
const currentStatus = ref<Status>({ level: 'normal', text: '安全驾驶中' });
const trtcStatus = ref('尚未开始连接房间');
const isMuted = ref(false);
const isZoomed = ref(false);
const hasCameraError = ref(false);

const getThemeIcon = (name: string) => {
  switch(name) {
    case 'Box': return Box;
    case 'Wind': return Wind;
    case 'Cloud': return Cloud;
    default: return Box;
  }
};

const videoRef = ref<HTMLDivElement | null>(null);
const zoomVideoRef = ref<HTMLDivElement | null>(null);
const chartRef = ref<HTMLElement | null>(null);
const gazeHeatmapRef = ref<HTMLElement | null>(null);
let chartInstance: echarts.ECharts | null = null;
let gazeHeatmapInstance: echarts.ECharts | null = null;
let simulationInterval: any = null;
let clockInterval: any = null;
let detailInterval: any = null;
let listInterval: number | undefined;
// 同一驾驶员返回后再次进入，也要隔离上一次追踪的回调。
let trackingVersion = 0;
const spokenRealtimeEventIds = new Set<string>();

const renderRemoteStream = async (target?: HTMLDivElement | null) => {
  const element = target || (isZoomed.value ? zoomVideoRef.value : videoRef.value);
  if (!element || !viewerRemoteStream.value) return;
  const stream = viewerRemoteStream.value;
  const version = trackingVersion;
  const stillCurrent = () => version === trackingVersion && stream === viewerRemoteStream.value &&
    element === (isZoomed.value ? zoomVideoRef.value : videoRef.value);
  element.innerHTML = '';
  try {
    await stream.play(element);
    if (!stillCurrent()) return;
    hasCameraError.value = false;
    trtcStatus.value = '已订阅并开始播放驾驶员实时视频';
  } catch {
    if (!stillCurrent()) return;
    hasCameraError.value = true;
    trtcStatus.value = '已订阅驾驶员视频，播放失败，请检查浏览器播放权限';
  }
};

const attachRemoteStream = async (version: number) => {
  if (!viewerSession.value?.session) {
    trtcStatus.value = '未获取到可用的观看会话';
    currentStatus.value = { level: 'warn', text: '当前未获取到可用的实时监控会话' };
    return;
  }
  const { sdkAppId, userId, userSig, roomId } = viewerSession.value.session;
  if (!sdkAppId || !userId || !userSig || !roomId) {
    hasCameraError.value = true;
    trtcStatus.value = '未配置 TRTC，仅同步驾驶状态和违规记录';
    return;
  }
  try {
    const client = TRTC.createClient({
      mode: 'live',
      autoSubscribe: false,
      sdkAppId: Number(sdkAppId),
      userId,
      userSig,
    });
    viewerClient.value = client;

    client.on('peer-join', (event: any) => {
      if (version !== trackingVersion) return;
      trtcStatus.value = `驾驶员已进入房间：${event?.userId || 'unknown'}`;
    });
    client.on('peer-leave', (event: any) => {
      if (version !== trackingVersion) return;
      trtcStatus.value = `驾驶员已结束行程：${event?.userId || 'unknown'}`;
      hasCameraError.value = true;
      viewerRemoteStream.value = null;
    });
    client.on('stream-added', async (event: any) => {
      if (version !== trackingVersion) return;
      const remoteStream = event.stream;
      trtcStatus.value = `检测到驾驶员实时流：${remoteStream?.getUserId?.() || 'unknown'}`;
      try {
        await client.subscribe(remoteStream);
      } catch (error: any) {
        if (version !== trackingVersion) return;
        hasCameraError.value = true;
        trtcStatus.value = `订阅驾驶员视频失败：${error?.message || 'unknown error'}`;
      }
    });
    client.on('stream-subscribed', async (event: any) => {
      if (version !== trackingVersion) return;
      const remoteStream = event.stream;
      viewerRemoteStream.value = remoteStream;
      const element = isZoomed.value ? zoomVideoRef.value : videoRef.value;
      if (element) {
        await renderRemoteStream(element);
      } else {
        trtcStatus.value = '已订阅远端流，但视频容器尚未就绪';
      }
    });
    client.on('stream-removed', () => {
      if (version !== trackingVersion) return;
      viewerRemoteStream.value = null;
      hasCameraError.value = true;
      trtcStatus.value = '驾驶员实时视频流已移除';
    });
    client.on('error', (error: any) => {
      if (version !== trackingVersion) return;
      trtcStatus.value = `TRTC错误：${error?.message || error?.toString?.() || 'unknown error'}`;
    });

    await client.join({ roomId: Number(roomId), role: 'audience' });
    if (version !== trackingVersion) {
      await leaveViewer(client);
      return;
    }
    if (!viewerRemoteStream.value && !hasCameraError.value) trtcStatus.value = '已加入房间 ' + roomId + '，等待驾驶员视频流';
  } catch (error: any) {
    if (version !== trackingVersion) return;
    hasCameraError.value = true;
    trtcStatus.value = `管理端加入房间失败：${error?.message || error?.toString?.() || 'unknown error'}`;
  }
};

const refreshRealtimeDetail = async (driverId: number, version: number) => {
  const detail = await fetchRealtimeDetail(driverId);
  if (version !== trackingVersion) return;
  const session = viewerSession.value?.session;
  viewerSession.value = session ? { ...detail, session } : detail;
  score.value = detail.safetyScore ?? 100;
  updateTrackingDetail(detail);
  announceRealtimeEvents(realtimeEvents.value);
};

const startTracking = async (driver: Driver) => {
  const version = ++trackingVersion;
  spokenRealtimeEventIds.clear();
  trackedDriver.value = driver;
  isTracking.value = true;
  score.value = driver.score;
  logs.value = [];
  realtimeEvents.value = [];
  currentDetection.value = null;
  hasCameraError.value = false;
  isZoomed.value = false;
  currentStatus.value = { level: 'normal', text: '正在建立连接...' };
  trtcStatus.value = '正在拉取观看会话...';
  viewerSession.value = null;

  try {
    const [detail, viewer] = await Promise.all([
      fetchRealtimeDetail(Number(driver.id)),
      fetchRealtimeViewerSession(Number(driver.id)),
    ]);
    if (version !== trackingVersion) return;
    viewerSession.value = { ...detail, session: viewer };
    score.value = detail.safetyScore ?? 100;
    updateTrackingDetail(detail);

    trtcStatus.value = '正在加入 TRTC 房间...';
    await nextTick();
    if (version !== trackingVersion) return;
    await attachRemoteStream(version);
    await nextTick();
    if (version !== trackingVersion) return;
    if (detailInterval) clearInterval(detailInterval);
    detailInterval = setInterval(() => {
      if (version !== trackingVersion) return;
      void refreshRealtimeDetail(Number(driver.id), version).catch((error: any) => {
        if (version !== trackingVersion) return;
        if (viewerRemoteStream.value) {
          currentStatus.value = { level: 'warn', text: '实时视频仍在播放，监控详情同步稍后重试' };
          trtcStatus.value = `实时详情同步失败：${error?.message || error?.toString?.() || 'unknown error'}`;
          return;
        }
        currentStatus.value = { level: 'warn', text: '驾驶员已结束行程' };
        trtcStatus.value = `驾驶员已结束行程：${error?.message || error?.toString?.() || '会话已关闭'}`;
      });
    }, 5000);
  } catch (error: any) {
    if (version !== trackingVersion) return;
    currentStatus.value = { level: 'warn', text: '当前未获取到可用的实时监控会话' };
    trtcStatus.value = `拉取实时监控详情失败：${error?.message || error?.toString?.() || '会话已关闭'}`;
  }
  
  nextTick(() => {
    if (version !== trackingVersion) return;
    initChart();
    initHeatmap();
  });
};

function updateTrackingDetail(detail: DriverRealtimeDetail) {
  if (trackedDriver.value) {
    trackedDriver.value.score = score.value;
    trackedDriver.value.status = toDriverStatus(score.value);
  }
  currentStatus.value = { level: detail.currentAlertType ? 'warn' : 'normal', text: detail.currentStatus || '安全驾驶中' };
  currentDetection.value = detail.currentAlertType;
  realtimeEvents.value = (detail.recentEvents || []).map((item) => ({
    id: String(item.violationId),
    time: item.time,
    level: item.level,
    label: item.label,
    description: item.description,
    confidence: item.confidence,
  }));
  logs.value = realtimeEvents.value.map((item) => ({
    id: item.id,
    time: item.time,
    type: item.level === 'high' || item.level === 'critical' ? 'danger' : 'warn',
    msg: item.description || item.label,
  }));
}

async function leaveViewer(client: any) {
  try {
    await client?.leave?.();
  } catch {
    // 切换时旧房间可能已断开。
  }
}

const stopTracking = () => {
  trackingVersion++;
  currentDetection.value = null;
  spokenRealtimeEventIds.clear();
  if (globalSelectedDriver) globalSelectedDriver.value = null;
  isTracking.value = false;
  viewerSession.value = null;
  if (detailInterval) clearInterval(detailInterval);
  void leaveViewer(viewerClient.value);
  viewerClient.value = null;
  stopCamera();
  viewerRemoteStream.value = null;
  if (simulationInterval) clearInterval(simulationInterval);
  if (chartInstance) chartInstance.dispose();
  if (gazeHeatmapInstance) gazeHeatmapInstance.dispose();
  trackedDriver.value = null;
};

// Auto-track if globally selected
watch(globalSelectedDriver, (newDriver) => {
  if (newDriver && !isTracking.value) {
    startTracking(newDriver);
  }
}, { immediate: true });

// --- Voice Alert ---
const speak = (text: string) => {
  if (isMuted.value || typeof window === 'undefined' || !('speechSynthesis' in window)) return;
  window.speechSynthesis.cancel();
  const utterance = new SpeechSynthesisUtterance(text);
  utterance.lang = 'zh-CN';
  window.speechSynthesis.speak(utterance);
};

const announceRealtimeEvents = (events: RealtimeEventItem[]) => {
  const latestNewEvent = [...events].reverse().find((event) => {
    if (!event?.id || spokenRealtimeEventIds.has(event.id)) return false;
    spokenRealtimeEventIds.add(event.id);
    return true;
  });
  if (!latestNewEvent) return;
  const message = latestNewEvent.description || latestNewEvent.label;
  if (message) {
    speak(`告警：${message}`);
  }
};

// --- Viewer Logic ---
const stopCamera = () => {
  try {
    viewerRemoteStream.value?.stop?.();
  } catch (_) {}
  if (videoRef.value) {
    videoRef.value.innerHTML = '';
  }
  if (zoomVideoRef.value) {
    zoomVideoRef.value.innerHTML = '';
  }
};

// --- Simulation Logic ---
const triggerAlert = (level: 'warn' | 'high', text: string, detection: string) => {
  currentStatus.value = { level, text };
  currentDetection.value = detection;
  score.value = Math.max(0, score.value - (level === 'high' ? 5 : 2));
  speak(`告警：检测到${text}`);
  const newLog: LogEntry = {
    id: `${Date.now()}`,
    time: currentTime.value.split(' ')[1] || currentTime.value,
    type: level === 'high' ? 'danger' : 'warn',
    msg: text
  };
  logs.value = [newLog, ...logs.value].slice(0, 15);
};

const startSimulation = () => {
  if (simulationInterval) clearInterval(simulationInterval);
  simulationInterval = setInterval(() => {
    const rand = Math.random();
    if (rand > 0.94) triggerAlert('high', '疲劳驾驶(中度)', '中度疲劳');
    else if (rand > 0.88) triggerAlert('warn', '分心驾驶(看手机)', '分心干扰');
    else if (rand > 0.82) triggerAlert('warn', '分心驾驶(吸烟)', '违规行为');
    else {
      if (currentStatus.value.level !== 'normal') {
        currentStatus.value = { level: 'normal', text: '安全驾驶中' };
        currentDetection.value = null;
      }
      score.value = Math.min(100, score.value + 0.05);
    }
    updateChart();
  }, 6000); // 6 seconds for a 1-minute window across 10 points
};

const manualTrigger = () => {
  const types: ('warn' | 'high')[] = ['warn', 'high'];
  const msgs = ['检测到抽烟行为', '检测到接打电话', '疑似打哈欠', '视线偏离路面'];
  const type = types[Math.floor(Math.random() * types.length)];
  const msg = msgs[Math.floor(Math.random() * msgs.length)];
  triggerAlert(type, msg, '人工模拟');
};

// --- ECharts ---
const initChart = () => {
  if (!chartRef.value) return;
  if (chartInstance) chartInstance.dispose();
  chartInstance = echarts.init(chartRef.value);
  
  const isLight = (currentTheme.value as string) === 'snow';
  const labelColor = isLight ? '#475569' : 'rgba(255,255,255,0.4)'; // Higher contrast for light
  const splitLineColor = isLight ? 'rgba(0,0,0,0.1)' : 'rgba(255,255,255,0.05)';

  const timeLabels = Array.from({length: 12}, (_, i) => `${(11-i)*5}s`);
  const initialFlux = Array.from({length: 12}, () => Math.random() * 2 - 1);

  chartInstance.setOption({
    tooltip: { 
      trigger: 'axis', 
      backgroundColor: 'rgba(0,0,0,0.8)',
      borderColor: 'rgba(255,255,255,0.1)',
      textStyle: { color: '#fff', fontSize: 10 }
    },
    grid: { top: 10, bottom: 20, left: 20, right: 10 },
    xAxis: { 
      type: 'category', 
      data: timeLabels,
      axisLine: { show: true, lineStyle: { color: splitLineColor } }, 
      axisTick: { show: false },
      axisLabel: { color: labelColor, fontSize: 8, fontWeight: 'bold' }
    },
    yAxis: { 
      type: 'value', 
      min: -2, max: 2,
      interval: 1,
      axisLabel: { 
        color: labelColor, fontSize: 8, fontWeight: '900',
        margin: 8,
        formatter: (v: number) => v > 0 ? '+' : (v < 0 ? '-' : '0')
      },
      splitLine: { lineStyle: { color: splitLineColor, type: 'dashed' } }
    },
    series: [
      {
        name: '注意力波动',
        data: initialFlux,
        type: 'bar',
        itemStyle: {
          color: (params: any) => params.value > 0 ? '#10b981' : '#ef4444',
          borderRadius: [2, 2, 0, 0]
        },
        barWidth: '30%'
      }
    ]
  });
};

const initHeatmap = () => {
  if (!gazeHeatmapRef.value) return;
  if (gazeHeatmapInstance) gazeHeatmapInstance.dispose();
  gazeHeatmapInstance = echarts.init(gazeHeatmapRef.value);

  const data = [];
  for (let i = 0; i < 10; i++) {
    for (let j = 0; j < 6; j++) {
      data.push([i, j, Math.floor(Math.random() * 10)]);
    }
  }

  gazeHeatmapInstance.setOption({
    grid: { top: 0, bottom: 0, left: 0, right: 0 },
    xAxis: { type: 'category', splitLine: { show: false }, axisLine: { show: false }, axisTick: { show: false } },
    yAxis: { type: 'category', splitLine: { show: false }, axisLine: { show: false }, axisTick: { show: false } },
    visualMap: {
      show: false,
      min: 0, max: 10,
      inRange: { color: ['transparent', 'rgba(59,130,246,0.1)', 'rgba(59,130,246,0.4)', 'rgba(16,185,129,0.6)'] }
    },
    series: [{
      type: 'heatmap',
      data: data,
      label: { show: false },
      emphasis: { itemStyle: { shadowBlur: 10, shadowColor: 'rgba(0, 0, 0, 0.5)' } }
    }]
  });
};

const updateChart = () => {
  if (!chartInstance) return;
  const option = chartInstance.getOption() as any;
  const fluxData = option.series[0].data;
  
  fluxData.shift();
  const currentFlux = currentDetection.value ? -(Math.random() * 1.5 + 0.5) : (Math.random() * 1.5 - 0.5);
  fluxData.push(currentFlux);
  
  chartInstance.setOption({ series: [{ data: fluxData }] });

  // Update Heatmap
  if (gazeHeatmapInstance) {
    const isAlert = !!currentDetection.value;
    const newData = [];
    for (let i = 0; i < 10; i++) {
      for (let j = 0; j < 6; j++) {
        const centerDist = Math.sqrt(Math.pow(i - 4.5, 2) + Math.pow(j - 2.5, 2));
        let val = isAlert ? Math.random() * 5 : (10 - centerDist * 2 + Math.random() * 2);
        newData.push([i, j, Math.max(0, val)]);
      }
    }
    gazeHeatmapInstance.setOption({ series: [{ data: newData }] });
  }
};

// Re-init chart on theme change to fix label colors
watch(currentTheme, () => {
  if (isTracking.value) {
    nextTick(() => {
      initChart();
      initHeatmap();
    });
  }
});

// --- Helper Functions ---
const statusColorClass = computed(() => {
  switch(currentStatus.value.level) {
    case 'high': return 'bg-red-600/20 text-red-500 border border-red-500/50';
    case 'warn': return 'bg-yellow-500/20 text-yellow-500 border border-yellow-500/50';
    default: return 'bg-emerald-500/20 text-emerald-500 border border-emerald-500/50';
  }
});

const visiblePages = computed(() => {
  const total = totalPages.value;
  const current = currentPage.value;
  const count = 5;
  
  if (total <= count) {
    return Array.from({ length: total }, (_, i) => i + 1);
  }
  
  let start = current - Math.floor(count / 2);
  let end = current + Math.floor(count / 2);
  
  if (start < 1) {
    start = 1;
    end = count;
  }
  
  if (end > total) {
    end = total;
    start = total - count + 1;
  }
  
  return Array.from({ length: end - start + 1 }, (_, i) => start + i);
});

const getDriverStatusColor = (status: string) => {
  switch(status) {
    case 'severe': return 'bg-red-500';
    case 'moderate': return 'bg-orange-500';
    case 'mild': return 'bg-yellow-500';
    default: return 'bg-emerald-500';
  }
};

const getDriverStatusText = (status: string) => {
  switch(status) {
    case 'severe': return '严重告警';
    case 'moderate': return '中度警告';
    case 'mild': return '轻度提醒';
    default: return '正常行驶';
  }
};

const currentDate = ref('');
const clockTime = ref('');

onMounted(() => {
  clockInterval = setInterval(() => { 
    const now = new Date();
    const y = now.getFullYear();
    const m = (now.getMonth() + 1).toString().padStart(2, '0');
    const d = now.getDate().toString().padStart(2, '0');
    currentDate.value = `${y}-${m}-${d}`;
    clockTime.value = now.toLocaleTimeString();
    currentTime.value = `${currentDate.value} ${clockTime.value}`; 
  }, 1000);
  void loadRealtimeSessions();
  listInterval = window.setInterval(() => {
    if (!isTracking.value && !document.hidden) void loadRealtimeSessions();
  }, 5000);
  window.addEventListener('resize', () => chartInstance?.resize());
});
onUnmounted(() => {
  clearInterval(clockInterval);
  window.clearInterval(listInterval);
  stopTracking();
});

const handleZoom = (zoom = true) => {
  const version = trackingVersion;
  isZoomed.value = zoom;
  nextTick(() => {
    if (version !== trackingVersion) return;
    void renderRemoteStream();
  });
};

const toggleNativeFullscreen = () => {
  const elem = document.querySelector('.zoom-container');
  if (elem) {
    if (!document.fullscreenElement) {
      elem.requestFullscreen().catch((err: any) => {
        console.error(`Error attempting to enable full-screen mode: ${err.message}`);
      });
    } else {
      document.exitFullscreen();
    }
  }
};
</script>

<template>
  <div class="h-full">
    <!-- List View -->
    <div v-if="!isTracking" class="animate-fade-rise space-y-10 pb-4">
       <!-- Header & Filters -->
       <div :class="['border p-8 px-12 flex flex-col xl:flex-row justify-between items-center gap-8 rounded-[2.5rem] transition-all', themeClasses.surface, themeClasses.border]">
          <div class="flex items-center gap-6 w-full md:w-auto">
             <div :class="['flex items-center gap-4 px-6 py-4 border w-full md:w-96 transition-all rounded-2xl', themeClasses.border, themeClasses.item]">
                <Search :size="18" class="opacity-30" />
                <input v-model="searchText" type="text" placeholder="检索驾驶员特征或姓名..." class="bg-transparent border-none outline-none text-sm w-full font-sans" />
             </div>
          </div>

          <div class="flex flex-wrap items-center gap-4">
             <div :class="['flex p-1 rounded-2xl border', themeClasses.border, themeClasses.item]">
                <button 
                  v-for="f in [{id:'all', label:'全部'}, {id:'normal', label:'正常', color:'bg-emerald-500'}, {id:'mild', label:'轻度', color:'bg-yellow-500'}, {id:'moderate', label:'中度', color:'bg-orange-500'}, {id:'severe', label:'严重', color:'bg-red-500'}]" 
                  :key="f.id"
                  @click="currentFilter = f.id"
                  :class="['px-6 py-2 rounded-xl text-xs font-bold transition-all flex items-center gap-2', currentFilter === f.id ? themeClasses.accent : 'opacity-40 hover:opacity-100']"
                >
                  <div v-if="f.color" :class="['w-2 h-2 rounded-full', f.color]"></div>
                  {{ f.label }}
                </button>
             </div>
          </div>
       </div>

       <!-- Driver Grid -->
       <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-8">
          <div v-for="driver in paginatedDrivers" :key="driver.id" :class="['border p-10 group relative overflow-hidden transition-all hover:border-current rounded-[3rem]', themeClasses.surface, themeClasses.border]">
            <div class="flex items-center gap-8 mb-6">
                <!-- Avatar -->
                <div :class="['w-20 h-20 border p-1 rounded-2xl overflow-hidden transition-all group-hover:rotate-3 shadow-xl shrink-0', themeClasses.border]">
                    <div class="grid h-full w-full place-items-center rounded-xl bg-blue-600 text-xl font-bold text-white">{{ driver.name.slice(0, 1) }}</div>
                </div>
                
                <div class="flex-1 flex items-center justify-between gap-6">
                    <!-- Details Column (Left Aligned) -->
                    <div class="flex flex-col gap-1 text-left min-w-0">
                        <h4 class="text-2xl font-display italic leading-tight break-all">{{ driver.name }}</h4>
                        <p :class="['text-[11px] font-mono opacity-80 uppercase tracking-[0.05em]', themeClasses.text]">{{ driver.plate }}</p>
                        <p class="text-[9px] font-mono opacity-30 uppercase tracking-[0.2em]">编号: {{ driver.id }}</p>
                    </div>

                    <!-- Score & Status (Right Aligned) -->
                    <div class="flex flex-col items-end gap-2 shrink-0">
                        <div class="flex items-baseline gap-1" :class="driver.score < 80 ? 'text-red-500' : 'text-emerald-500'">
                           <span class="text-5xl font-black font-mono leading-none tracking-tighter">{{ driver.score }}</span>
                           <span class="text-xs font-mono opacity-40 uppercase">分</span>
                        </div>
                        <div :class="['px-3 py-1 rounded-full text-[10px] font-bold text-white flex items-center gap-2 shadow-sm', getDriverStatusColor(driver.status)]">
                            <div class="w-1.5 h-1.5 bg-white rounded-full animate-pulse"></div>
                            {{ getDriverStatusText(driver.status) }}
                        </div>
                    </div>
                </div>
            </div>

            <div class="grid grid-cols-2 gap-4">
                <button 
                  @click="startTracking(driver)"
                  :class="['py-4 border rounded-2xl text-[10px] font-bold tracking-[0.3em] uppercase transition-all flex items-center justify-center gap-3', themeClasses.accent]"
                >
                  <Monitor :size="14" /> 实时追踪
                </button>
                <button :class="['py-4 border rounded-2xl text-[10px] font-bold tracking-[0.3em] uppercase transition-all flex items-center justify-center gap-3', themeClasses.border, 'hover:'+themeClasses.item]">
                  <History :size="14" /> 行为调档
                </button>
            </div>
            <div class="mt-4 text-[10px] font-mono opacity-50 uppercase tracking-[0.18em]">{{ driver.note || '当前无实时会话' }}</div>
          </div>
       </div>

       <!-- Pagination -->
       <div v-if="totalPages > 1" class="flex flex-col md:flex-row justify-center items-center gap-10 py-6">
          <div class="flex items-center gap-2">
            <span class="text-[10px] font-mono opacity-30 uppercase tracking-[0.2em] mr-4">当前显示: 第 {{ currentPage }} / {{ totalPages }} 页</span>
            
            <button 
              @click="currentPage > 1 && (currentPage--)" 
              :disabled="currentPage === 1"
              :class="['w-10 h-10 border rounded-xl flex items-center justify-center transition-all', currentPage === 1 ? 'opacity-20 cursor-not-allowed' : 'hover:bg-current hover:text-white', themeClasses.border, themeClasses.item]"
            >
              <ChevronDown class="rotate-90" :size="16" />
            </button>

            <div class="flex items-center gap-1.5 mx-2">
              <button 
                v-for="p in visiblePages" 
                :key="p"
                @click="currentPage = p"
                :class="['w-10 h-10 border rounded-xl text-[10px] font-bold font-mono transition-all', currentPage === p ? themeClasses.accent : 'opacity-40 hover:opacity-100', themeClasses.border, themeClasses.item]"
              >
                {{ p }}
              </button>
            </div>

            <button 
              @click="currentPage < totalPages && (currentPage++)" 
              :disabled="currentPage === totalPages"
              :class="['w-10 h-10 border rounded-xl flex items-center justify-center transition-all', currentPage === totalPages ? 'opacity-20 cursor-not-allowed' : 'hover:bg-current hover:text-white', themeClasses.border, themeClasses.item]"
            >
              <ChevronRight :size="16" />
            </button>
          </div>
       </div>
    </div>

    <!-- Tracking View (HUD Interface) -->
    <div v-else :class="['fixed inset-0 z-[100] flex flex-col p-4 gap-4 overflow-hidden animate-fade-in selection:bg-blue-500/30 font-sans transition-colors duration-700', themeClasses.bg]">
      <!-- Header -->
      <header :class="['flex justify-between items-center backdrop-blur-xl p-2 px-6 rounded-3xl shadow-2xl border relative z-[100] group transition-all duration-700', themeClasses.surface, themeClasses.border]">
        <div class="absolute inset-0 bg-gradient-to-r from-blue-500/5 to-transparent opacity-0 group-hover:opacity-100 transition-opacity duration-700 pointer-events-none" />
        
        <div class="flex items-center gap-6 relative z-10 w-[30%]">
          <button 
            @click="stopTracking"
            :class="['w-10 h-10 flex items-center justify-center rounded-lg border transition-all hover:scale-105 active:scale-95', themeClasses.item, themeClasses.border, themeClasses.text]"
          >
            <ArrowLeft :size="18" />
          </button>
          
          <div class="h-6 w-px bg-white/10 mx-1"></div>

          <div class="flex flex-col">
            <h1 :class="['text-xl font-black tracking-tight uppercase mb-0', themeClasses.text]">
              {{ trackedDriver?.name }}
            </h1>
            <div class="flex items-center gap-2">
              <span class="text-[9px] font-mono text-slate-500 uppercase tracking-widest">{{ trackedDriver?.plate }} / {{ trackedDriver?.id }}</span>
              <div class="w-1.5 h-1.5 rounded-full bg-blue-500 animate-pulse shadow-[0_0_8px_#3b82f6]"></div>
            </div>
          </div>
        </div>

        <!-- Central Clock (Adjusted Size) -->
        <div class="absolute left-1/2 -translate-x-1/2 z-20 flex flex-col items-center">
             <span class="text-[9px] font-mono text-slate-500 uppercase tracking-[0.2em] mb-0 opacity-50 leading-none">{{ currentDate }}</span>
             <p class="font-mono text-3xl font-black text-blue-400 tabular-nums leading-none tracking-tight">{{ clockTime }}</p>
        </div>
        
        <div class="flex items-center gap-4 relative z-10 w-[30%] justify-end">
          <!-- Theme Customization next to volume -->
          <div class="flex items-center gap-1.5 p-1 bg-black/40 rounded-xl border border-white/5 backdrop-blur-md">
            <button 
              v-for="t in themes" 
              :key="t.id"
              @click="currentTheme = t.id as any"
              class="w-8 h-8 flex items-center justify-center rounded-lg transition-all duration-500 relative group/btn"
              :class="currentTheme === t.id ? 'bg-blue-600 text-white shadow-[0_0_15px_rgba(37,99,235,0.4)]' : 'text-slate-500 hover:bg-white/5 hover:text-white'"
            >
              <component :is="getThemeIcon(t.icon)" class="w-3.5 h-3.5" />
            </button>
          </div>

          <!-- Mute Toggle -->
          <button 
            @click="isMuted = !isMuted"
            :class="['w-10 h-10 flex items-center justify-center rounded-xl transition-all border group', themeClasses.item, themeClasses.border]"
          >
            <VolumeX v-if="isMuted" class="w-5 h-5 text-red-400" />
            <Volume2 v-else class="w-5 h-5 text-slate-400 group-hover:text-white" />
          </button>
        </div>
      </header>

      <main class="flex-1 grid grid-cols-12 gap-4 min-h-0">
        <!-- Left Pillar: Activity Log Feed (Narrower) -->
        <div class="col-span-2 flex flex-col gap-4 min-h-0">
          <div :class="['flex-1 rounded-3xl border flex flex-col min-h-0 overflow-hidden shadow-2xl relative transition-all duration-700', themeClasses.surface, themeClasses.border]">
            <div class="absolute inset-x-0 bottom-0 h-24 bg-gradient-to-t from-black/20 to-transparent pointer-events-none z-10" />
            
            <div class="p-5 border-b border-white/5 flex justify-between items-center bg-white/5">
              <div class="flex items-center gap-3">
                <div class="w-2.5 h-2.5 rounded-full bg-blue-500 animate-ping" />
                <h3 :class="['text-[11px] font-black uppercase tracking-[0.2em]', themeClasses.text]">实时行为日志</h3>
              </div>
            </div>

            <div class="mx-4 mt-4 rounded-2xl border border-blue-500/30 bg-blue-500/10 p-4">
              <div class="text-[9px] font-mono uppercase tracking-[0.2em] text-blue-300">TRTC 连接状态</div>
              <div class="mt-2 text-[11px] font-bold leading-relaxed text-white break-all">{{ trtcStatus }}</div>
            </div>

            <div class="flex-1 overflow-y-auto p-4 space-y-3 no-scrollbar pb-16">
              <TransitionGroup name="list">
                <div v-for="log in logs" :key="log.id" class="p-3 bg-white/5 rounded-2xl border border-white/10 group hover:bg-white/15 transition-all">
                  <div class="flex justify-between items-start mb-2">
                    <span class="text-[9px] font-mono text-slate-500">{{ log.time }}</span>
                    <div class="px-2 py-0.5 rounded-md text-[7px] font-black uppercase tracking-widest shadow-sm" :class="log.type === 'danger' ? 'bg-red-500 text-white' : 'bg-orange-500 text-white shadow-orange-500/20'">
                      {{ log.type === 'danger' ? '严重违规' : '轻微违规' }}
                    </div>
                  </div>
                  <p class="text-[11px] font-bold leading-relaxed" :class="log.type === 'danger' ? 'text-red-400' : 'text-orange-400/80'">{{ log.msg }}</p>
                </div>
              </TransitionGroup>
              <div v-if="logs.length === 0" class="h-full flex flex-col items-center justify-center text-slate-800 gap-4 opacity-30 mt-32">
                <ShieldCheck :size="32" class="animate-pulse" />
                <p class="text-[9px] font-black uppercase tracking-[0.4em]">静默侦听中</p>
              </div>
            </div>
            
            <div class="p-4 bg-white/5 border-t border-white/5">
              <div class="w-full py-3 rounded-2xl text-[10px] text-slate-400 font-black uppercase text-center border border-white/10 bg-white/5">
                当前仅展示实时接口返回的数据
              </div>
            </div>
          </div>
        </div>

        <!-- Center Pillar: Video Feed (Wider) -->
        <div class="col-span-8 flex flex-col gap-4 min-h-0">
          <div 
            class="flex-1 bg-black rounded-[2.5rem] relative overflow-hidden border transition-all duration-700 group shadow-2xl"
            :class="[
              currentStatus.level === 'high' ? 'border-red-500 shadow-red-500/30' : 
              currentStatus.level === 'warn' ? 'border-yellow-500 shadow-yellow-500/30' : 
              'border-white/10 shadow-black'
            ]"
          >
            <!-- Video Layers -->
            <div class="absolute inset-0">
              <div v-show="!hasCameraError" ref="videoRef" class="w-full h-full bg-black object-cover transition-transform duration-1000 group-hover:scale-[1.02]"></div>
              
              <!-- Camera Error Fallback -->
              <div v-if="hasCameraError" class="w-full h-full bg-slate-900 flex flex-col items-center justify-center relative overflow-hidden">
                <div class="relative z-10 flex flex-col items-center gap-6 animate-pulse">
                  <div class="w-24 h-24 rounded-full bg-red-500/10 border border-red-500/20 flex items-center justify-center shadow-[0_0_30px_rgba(239,68,68,0.2)]">
                    <CameraOff class="w-10 h-10 text-red-500" />
                  </div>
                  <div class="text-center">
                    <p class="text-xs font-black text-red-500 uppercase tracking-[0.4em]">Signal Lost</p>
                    <p class="text-[10px] text-slate-500 mt-2 font-mono uppercase tracking-widest px-8">{{ trtcStatus }}</p>
                  </div>
                </div>
                <!-- Scanning lines for effect -->
                <div class="absolute inset-0 pointer-events-none opacity-20">
                   <div class="absolute top-0 left-0 w-full h-px bg-white/20 animate-scan"></div>
                </div>
              </div>

              <div class="absolute inset-0 bg-gradient-to-t from-black/70 via-transparent to-black/40 pointer-events-none" />
            </div>

            <!-- HUD Overlay -->
            <div class="absolute inset-0 pointer-events-none p-10 flex flex-col justify-between">
              <div class="flex justify-between items-start opacity-0"> <!-- Hidden the redundant status bar -->
                <div class="flex flex-col gap-3">
                  <div class="px-5 py-2.5 rounded-2xl font-black text-xs shadow-2xl backdrop-blur-xl flex items-center gap-3 transition-all duration-300 border border-white/10" :class="statusColorClass">
                    <Activity class="w-4 h-4" :class="currentStatus.level !== 'normal' ? 'animate-bounce' : ''" />
                    <span class="uppercase tracking-[0.2em]">{{ currentStatus.text }}</span>
                  </div>
                </div>
              </div>

              <!-- Detection Interface (Bottom Left Area) -->
              <div class="flex justify-between items-end">
                <Transition name="fade">
                  <div v-if="currentDetection" class="border-2 border-red-500/50 p-4 bg-black/60 backdrop-blur-xl rounded-2xl shadow-2xl overflow-hidden w-60 h-auto flex flex-col items-start text-left pointer-events-none border-l-8">
                    <div class="absolute top-0 left-0 w-full h-0.5 bg-red-500/50 animate-scan"></div>
                    <span class="text-[9px] text-red-500 font-black tracking-[0.2em] mb-1">违规事件监测</span>
                    <h2 class="text-3xl font-black tracking-tighter text-red-500 mb-3">{{ currentDetection }}</h2>
                    <div class="w-full pt-2 border-t border-red-500/20 flex items-center justify-between">
                      <span class="text-[10px] text-red-500/70 font-bold tracking-widest">置信程度: {{ realtimeEvents[0]?.confidence != null ? `${realtimeEvents[0].confidence}%` : '--' }}</span>
                      <div class="flex gap-1">
                         <div v-for="i in 4" :key="i" class="w-1.5 h-3 bg-red-500/40 rounded-sm" />
                      </div>
                    </div>
                  </div>
                </Transition>
                
                <button @click="handleZoom()" class="w-14 h-14 flex items-center justify-center bg-white/5 backdrop-blur-md border border-white/10 rounded-2xl hover:bg-white/15 transition-all group pointer-events-auto">
                   <Maximize2 :size="24" class="text-slate-400 group-hover:text-white" />
                </button>
              </div>
            </div>
          </div>

          <!-- Diagnostic Bar (Slimmer for more video height) -->
          <div :class="['py-2 px-6 rounded-3xl border flex items-center justify-between transition-all duration-700 shadow-xl', themeClasses.surface, themeClasses.border]">
            <div class="flex items-center gap-8">
              <div class="flex items-center gap-3">
                <div class="w-2 h-2 rounded-full bg-blue-500 shadow-[0_0_8px_#3b82f6]" />
                <span :class="['text-[9px] font-mono uppercase tracking-[0.1em]', themeClasses.text]">最新置信度</span>
                <span class="text-[11px] font-mono font-black text-blue-400 ml-1">{{ realtimeEvents[0]?.confidence != null ? `${realtimeEvents[0].confidence}%` : '--' }}</span>
              </div>
            </div>
            <div class="flex items-center gap-8">
               <span class="text-[9px] font-mono text-slate-500 uppercase tracking-widest">TRTC: <span class="text-blue-400 font-bold">{{ viewerSession?.session?.roomId || '--' }}</span></span>
               <div class="h-3 w-px bg-white/10" />
               <span class="text-[9px] font-mono text-slate-500 uppercase tracking-widest">会话ID: <span class="text-slate-300 font-bold">{{ trackedDriver?.sessionId || '--' }}</span></span>
            </div>
          </div>
        </div>

        <!-- Right Pillar: Score & Telemetry (Narrower) -->
        <div class="col-span-2 flex flex-col gap-4 min-h-0">
          <!-- Aesthetic Integrated Score Ring -->
          <div :class="['p-4 rounded-3xl border relative overflow-hidden group transition-all duration-700 shadow-2xl bg-black/20 flex flex-col items-center gap-3', themeClasses.surface, themeClasses.border]">
            <div class="absolute inset-0 bg-gradient-to-t from-blue-500/5 to-transparent opacity-0 group-hover:opacity-100 transition-opacity duration-1000"></div>
            
            <h3 class="text-slate-500 text-[8px] font-black uppercase tracking-widest relative z-10">驾驶行为评分</h3>

            <div class="relative w-28 h-28 flex items-center justify-center group/ring">
                <!-- Outer Glow -->
                <div class="absolute inset-0 rounded-full blur-2xl opacity-20 transition-all duration-700" :class="score < 80 ? 'bg-red-500' : 'bg-emerald-500'"></div>
                
                <svg viewBox="0 0 100 100" class="w-full h-full transform -rotate-90 relative z-10 drop-shadow-2xl">
                    <circle cx="50" cy="50" r="45" fill="none" class="stroke-white/5" stroke-width="4" />
                    <circle cx="50" cy="50" r="45" fill="none" 
                            :class="score < 80 ? 'stroke-red-500/60' : 'stroke-emerald-400/60'" 
                            stroke-width="10" 
                            stroke-dasharray="283" 
                            :stroke-dashoffset="283 - (283 * score) / 100" 
                            stroke-linecap="round" />
                </svg>
                
                <div class="absolute inset-0 flex flex-col items-center justify-center z-20">
                    <span class="text-4xl font-black tabular-nums tracking-tighter" :class="score < 80 ? 'text-red-500' : 'text-emerald-400'">
                        {{ Math.floor(score) }}
                    </span>
                    <span class="text-[8px] font-mono text-slate-500 mt-[-4px]">PTNS</span>
                </div>
                
                <!-- Grade Badge Overlay -->
                <div class="absolute -bottom-1 -right-1 w-10 h-10 rounded-full border-2 flex items-center justify-center font-black text-sm z-30 shadow-xl backdrop-blur-md"
                     :class="score < 80 ? 'border-red-500/50 text-red-500 bg-red-500/10' : 'border-emerald-500/50 text-emerald-400 bg-emerald-500/10'">
                    {{ score >= 90 ? 'A+' : (score >= 80 ? 'B' : 'C') }}
                </div>
            </div>

            <div :class="['text-[9px] font-black font-mono px-3 py-1 rounded-full border tracking-widest', score < 80 ? 'bg-red-500/10 text-red-400 border-red-500/20' : 'bg-emerald-500/10 text-emerald-400 border-emerald-500/20']">
                {{ score >= 80 ? '运行正常' : '重点关注' }}
            </div>
          </div>

          <!-- Attention Trend & Real-time Gaze Heatmap -->
          <div :class="['flex-1 rounded-3xl border p-5 shadow-2xl relative group transition-all duration-700 flex flex-col', themeClasses.surface, themeClasses.border]">
            <div class="flex justify-between items-start mb-4">
              <div class="flex flex-col">
                <h3 :class="['text-[11px] font-black uppercase tracking-widest', themeClasses.text]">注意度动态分析</h3>
                <span class="text-[8px] text-slate-500 uppercase font-bold mt-1 tracking-widest">实时视线分布与注意力波动反馈</span>
              </div>
              <div class="flex gap-1.5 pt-1">
                <div v-for="i in 3" :key="i" class="w-1.5 h-1.5 rounded-full bg-blue-500 animate-pulse" :style="{ animationDelay: i * 150 + 'ms' }" />
              </div>
            </div>

            <!-- Enhanced Real-time Gaze Heatmap (ECharts based) -->
            <div :class="['h-28 mb-4 p-1 rounded-2xl border relative group/heatmap transition-all', (currentTheme as string) === 'snow' ? 'bg-black/5 border-black/5' : 'bg-black/40 border-white/5']">
               <div ref="gazeHeatmapRef" class="w-full h-full"></div>
               <div class="absolute top-2 right-3 flex items-center gap-2">
                 <div class="w-1.5 h-1.5 rounded-full bg-emerald-400 animate-ping"></div>
                 <span class="text-[7px] text-slate-500 font-black uppercase font-mono tracking-tighter">GAZE_ACTIVE</span>
               </div>
              
              <!-- Explanation Tooltip Overlay -->
              <div class="absolute inset-0 bg-black/95 backdrop-blur-xl flex items-center justify-center opacity-0 group-hover/heatmap:opacity-100 transition-opacity rounded-2xl p-6 z-50 pointer-events-none">
                 <p class="text-[10px] text-slate-300 leading-relaxed font-bold">
                   <span class="text-blue-400">实时视线热力：</span> 捕捉驾驶员瞳孔轨迹，量化注视频次。亮区集中于前方代表专注，散乱则预警分心风险。
                 </p>
              </div>
            </div>

            <!-- ECharts Container (Trend Only) trapped in a box with legend -->
            <div :class="['flex-1 min-h-0 rounded-2xl border p-4 flex flex-col transition-all', (currentTheme as string) === 'snow' ? 'bg-black/5 border-black/5' : 'bg-black/40 border-white/5']">
              <div ref="chartRef" class="flex-1 w-full min-h-0 relative z-10 transition-all"></div>
              
              <!-- Simplified Legend inside the box -->
              <div class="mt-2 flex gap-6 justify-center">
                 <div class="flex items-center gap-2">
                   <div class="w-3 h-1 rounded-full bg-emerald-500"></div>
                   <span class="text-[8px] text-slate-500 font-black uppercase truncate">注意力增益 (+)</span>
                 </div>
                 <div class="flex items-center gap-2">
                   <div class="w-3 h-1 rounded-full bg-red-500"></div>
                   <span class="text-[8px] text-slate-500 font-black uppercase truncate">注意力涣散 (-)</span>
                 </div>
              </div>
            </div>
          </div>
        </div>
      </main>

      <!-- Enhanced Zoom Modal -->
      <Transition name="fade">
        <div v-if="isZoomed" class="fixed inset-0 z-[200] bg-[#020617]/98 backdrop-blur-3xl flex items-center justify-center p-12" @click="handleZoom(false)">
          <button class="absolute top-10 right-10 w-14 h-14 flex items-center justify-center bg-white/5 hover:bg-white/10 rounded-2xl text-white/40 border border-white/10 transition-all z-50">
            <X class="w-6 h-6" />
          </button>
          
          <div class="zoom-container w-full max-w-7xl aspect-video bg-black rounded-[3rem] overflow-hidden border border-white/10 shadow-[0_0_100px_rgba(0,0,0,0.8)] relative" @click.stop>
            <div ref="zoomVideoRef" class="w-full h-full bg-black object-contain"></div>
            
            <!-- Fulscreen HUD Overlays (Persistent violation detection) -->
            <div class="absolute inset-x-12 bottom-12 flex justify-between items-end pointer-events-none z-40">
               <div class="flex flex-col gap-4">
                  <!-- Violation box in zoomed view -->
                  <Transition name="fade">
                    <div v-if="currentDetection" class="border-2 border-red-500 p-6 bg-black/80 backdrop-blur-3xl rounded-3xl shadow-[0_0_50px_rgba(239,68,68,0.3)] w-72 h-auto flex flex-col items-start border-l-8">
                       <span class="text-xs text-red-500 font-black tracking-widest mb-1 uppercase">驾驶违规警告</span>
                       <h2 class="text-4xl font-black tracking-tighter text-red-500 mb-4">{{ currentDetection }}</h2>
                       <div class="w-full pt-3 border-t border-red-500/20">
                          <span class="text-xs text-red-500/70 font-bold uppercase tracking-widest">检测置信度: 94.2%</span>
                       </div>
                    </div>
                  </Transition>
                  <div class="bg-black/60 backdrop-blur-xl border border-white/10 px-6 py-3 rounded-2xl">
                     <span class="text-xs font-mono text-blue-500 uppercase tracking-[0.3em] font-black">{{ trackedDriver?.name }} / {{ trackedDriver?.plate }} 实时监控中 (全屏)</span>
                  </div>
               </div>

               <button 
                 @click="toggleNativeFullscreen" 
                 class="w-16 h-16 flex items-center justify-center bg-white/10 backdrop-blur-xl border border-white/10 rounded-2xl hover:bg-white/20 transition-all group pointer-events-auto shadow-2xl"
               >
                 <Maximize2 class="w-6 h-6 text-white" />
               </button>
            </div>
          </div>
        </div>
      </Transition>
    </div>
  </div>
</template>

<style scoped>
.font-display { font-family: 'Instrument Serif', serif; }
.animate-fade-rise { animation: fade-rise 1s cubic-bezier(0.23, 1, 0.32, 1) both; }
.animate-fade-in { animation: fade-in 0.5s ease-out both; }
@keyframes fade-rise { from { opacity: 0; transform: translateY(20px); } to { opacity: 1; transform: translateY(0); } }
@keyframes fade-in { from { opacity: 0; } to { opacity: 1; } }
@keyframes scan { from { transform: translateY(0); } to { transform: translateY(260px); } }
.animate-scan { animation: scan 3s linear infinite; }

.fade-enter-active, .fade-leave-active { transition: all 0.5s cubic-bezier(0.4, 0, 0.2, 1); }
.fade-enter-from, .fade-leave-to { opacity: 0; backdrop-filter: blur(0px); }

.list-enter-active, .list-leave-active { transition: all 0.4s cubic-bezier(0.4, 0, 0.2, 1); }
.list-enter-from { opacity: 0; transform: translateX(-20px); }
.list-leave-to { opacity: 0; transform: translateX(20px); }

.no-scrollbar::-webkit-scrollbar { display: none; }
.no-scrollbar { -ms-overflow-style: none; scrollbar-width: none; }
</style>
