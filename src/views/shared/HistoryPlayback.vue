<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted, nextTick, watch, inject } from 'vue';
import { useRoute } from 'vue-router';
import { fetchAdminHistoryPlayback, fetchAdminHistoryPlaybackDetail, fetchDriverTrips } from '../../api/driver';
import {
  History, Search, Filter, Calendar, Clock, AlertCircle, 
  ChevronRight, Play, Pause, SkipBack, SkipForward,
  Maximize2, Download, Share2, FileDown, Eye,
  Activity, Gauge, ShieldAlert, CheckCircle2,
  AlertTriangle, MoreVertical, FastForward, Rewind,
  Camera, FileBarChart, FilterX, ArrowLeft,
  User, Box, Wind, Cloud, MapPin, ClipboardList,
  Navigation, Scan, Truck, Users, Volume2, VolumeX,
  Maximize, RotateCcw
} from 'lucide-vue-next';
import * as echarts from 'echarts';
import { useTheme } from '../../composables/useTheme';

const props = defineProps<{
  activeSubTab: string;
}>();

const route = useRoute();
const isDriver = computed(() => route.path.startsWith('/driver'));
const isAdmin = computed(() => route.path.startsWith('/admin'));
const currentDriverName = ref('');
const fallbackThumbnail = '/picture/login.jpg';

const emit = defineEmits(['update:activeSubTab']);
const { themeClasses, currentTheme, themes } = useTheme();

// --- Types ---
interface DrivingRecord {
  id: string;
  sessionId?: string | number;
  driver: string;
  plate: string;
  startTime: string;
  endTime: string;
  duration: string;
  distance: string;
  avgScore: number;
  violationCount: number;
  thumbnail: string;
  route: string;
  videoUrl?: string;
  vodMatched?: boolean;
  vodSource?: string;
  logs?: LogEntry[];
}

interface LogEntry {
  id: string;
  time: string;
  type: 'danger' | 'warn' | 'info';
  msg: string;
  startOffsetSeconds?: number | null;
  endOffsetSeconds?: number | null;
}

// --- Records ---
const formatDuration = (durationSeconds?: number | null) => {
  const total = Math.max(0, Number(durationSeconds || 0));
  const hours = Math.floor(total / 3600).toString().padStart(2, '0');
  const minutes = Math.floor((total % 3600) / 60).toString().padStart(2, '0');
  const seconds = Math.floor(total % 60).toString().padStart(2, '0');
  return `${hours}:${minutes}:${seconds}`;
};

const createMockRecords = () => Array.from({ length: 30 }).map((_, i) => ({
  id: `TRIP-20260421-${100 + i}`,
  driver: '示例驾驶员' + (1 + i % 6),
  plate: 'DEMO-CAR-' + i,
  startTime: `2026-04-21 ${(8 + (i % 4)).toString().padStart(2, '0')}:00:00`,
  endTime: `2026-04-21 ${(9 + (i % 4)).toString().padStart(2, '0')}:30:15`,
  duration: '01:30:15',
  distance: `${(15 + Math.random() * 50).toFixed(1)}km`,
  avgScore: i % 7 === 0 ? Math.floor(45 + Math.random() * 25) : Math.floor(82 + Math.random() * 18),
  violationCount: i % 7 === 0 ? Math.floor(3 + Math.random() * 5) : Math.floor(Math.random() * 2),
  thumbnail: fallbackThumbnail,
  route: i % 2 === 0 ? '物流配送 A 线' : '长途运输 B 线',
}));

const mapTripToRecord = (item: any): DrivingRecord => ({
  // 展示和检索使用业务行程号，回放详情接口仍使用数据库中的行程主键。
  id: item?.tripId ? String(item.tripId) : `TRIP-${item?.id ?? Date.now()}`,
  sessionId: item?.id,
  driver: item?.driverName || currentDriverName.value || '驾驶员',
  plate: item?.vehiclePlate || item?.plate || '未绑定车辆',
  startTime: item?.startTime || '-',
  endTime: item?.endTime || '-',
  duration: item?.duration || formatDuration(item?.videoDurationSeconds),
  distance: '—',
  avgScore: Number(item?.avgScore ?? item?.tripScore ?? item?.score ?? 100),
  violationCount: Number(item?.violationCount || item?.violations || 0),
  thumbnail: fallbackThumbnail,
  route: item?.summary || '历史行程回放',
  videoUrl: item?.videoUrl || item?.playbackUrl || undefined,
  vodMatched: Boolean(item?.vodMatched),
  vodSource: item?.vodSource || undefined,
  logs: Array.isArray(item?.logs)
    ? item.logs.map((log: any, index: number) => ({
        id: String(log?.id || `log-${index}`),
        time: typeof log?.startOffsetSeconds === 'number' ? formatDuration(log.startOffsetSeconds) : String(log?.time || '00:00:00').split(' ').pop() || '00:00:00',
        type: log?.type === 'danger' || log?.type === 'warn' ? log.type : 'info',
        msg: log?.msg || '异常驾驶行为',
        startOffsetSeconds: typeof log?.startOffsetSeconds === 'number' ? log.startOffsetSeconds : null,
        endOffsetSeconds: typeof log?.endOffsetSeconds === 'number' ? log.endOffsetSeconds : null,
      }))
    : [],
});

const records = ref<DrivingRecord[]>(isDriver.value || isAdmin.value ? [] : createMockRecords());

// --- State ---
const searchText = ref('');
const searchPlate = ref('');
const filterDriver = ref('all');
const searchDangerLevel = ref('all');
const searchDate = ref('');
const searchStartTime = ref('00:00');
const searchEndTime = ref('23:59');
const isPlayingMode = ref(false);
const activeRecord = ref<DrivingRecord | null>(null);

// Pagination
const currentPage = ref(1);
const pageSize = ref(10);
const totalPages = computed(() => Math.ceil(filteredRecords.value.length / pageSize.value));

// Playback Specific State
const isPlaying = ref(false);
const playbackSpeed = ref(1);
const progress = ref(0);
const logs = ref<LogEntry[]>([]);
const isMuted = ref(false);
const currentDetection = ref<string | null>(null);
const isFullscreen = ref(false);
const isZoomed = ref(false);

const playbackVideoRef = ref<HTMLVideoElement | null>(null);
const zoomVideoRef = ref<HTMLVideoElement | null>(null);
const videoDurationSeconds = ref(0);
const currentVideoSeconds = ref(0);
const currentWallClockSeconds = ref(0);

const getActiveVideo = () => zoomVideoRef.value || playbackVideoRef.value;

const toggleFullscreen = async () => {
  const currentTime = getActiveVideo()?.currentTime || 0;
  const wasPlaying = Boolean(getActiveVideo() && !getActiveVideo()!.paused);
  isZoomed.value = !isZoomed.value;
  await nextTick();
  const nextVideo = getActiveVideo();
  if (nextVideo) {
    nextVideo.currentTime = currentTime;
    nextVideo.playbackRate = playbackSpeed.value;
    nextVideo.muted = isMuted.value;
    if (wasPlaying) {
      await nextVideo.play().catch(() => undefined);
    }
  }
};

const speak = (text: string) => {
  if (isMuted.value) return;
  const utterance = new SpeechSynthesisUtterance(text);
  utterance.lang = 'zh-CN';
  window.speechSynthesis.speak(utterance);
};

const parseClockToSeconds = (clock?: string) => {
  if (!clock) return 0;
  const [h = '0', m = '0', s = '0'] = clock.split(':');
  return Number(h || 0) * 3600 + Number(m || 0) * 60 + Number(s || 0);
};

const currentPlaybackTime = computed(() => formatDuration(currentWallClockSeconds.value));

const currentVideoTime = computed(() => formatDuration(currentVideoSeconds.value));
const currentVideoDuration = computed(() => {
  if (videoDurationSeconds.value > 0) {
    return formatDuration(Math.floor(videoDurationSeconds.value));
  }
  return activeRecord.value?.duration || '00:00:00';
});

const currentStatus = ref({ level: 'normal', text: '安全驾驶中' });
const scorePeriod = ref('月'); // '日' | '周' | '月'
const trendPeriod = ref('月'); // '月' | '年'
const leaderboardSort = ref('score'); // 'score' | 'violation'

const excellenceRecords = computed(() => records.value.filter(r => r.avgScore >= 95).slice(0, 3));
const riskRecords = computed(() => {
  return [...records.value]
    .filter(r => r.avgScore < 75)
    .sort((a, b) => a.avgScore - b.avgScore)
    .slice(0, 3);
});

// --- Filtering ---
const filteredRecords = computed(() => {
  return records.value.filter(r => {
    if (isDriver.value && currentDriverName.value && r.driver !== currentDriverName.value) return false;

    const matchText = !searchText.value || r.driver.includes(searchText.value) || r.id.includes(searchText.value);
    const matchPlate = !searchPlate.value || r.plate.includes(searchPlate.value);
    const matchDriver = filterDriver.value === 'all' || r.driver === filterDriver.value;
    
    // Logic for danger level tiers
    const matchDanger = searchDangerLevel.value === 'all' || 
                       (searchDangerLevel.value === 'safe' && r.avgScore >= 95) ||
                       (searchDangerLevel.value === 'minor' && r.avgScore >= 90 && r.avgScore < 95) ||
                       (searchDangerLevel.value === 'moderate' && r.avgScore >= 75 && r.avgScore < 90) ||
                       (searchDangerLevel.value === 'serious' && r.avgScore < 75);
    
    // Time range logic
    const recordTime = r.startTime.split(' ')[1].substring(0, 5); // HH:mm
    const matchTime = recordTime >= searchStartTime.value && recordTime <= searchEndTime.value;
    
    // Date matching logic
    const recordDate = r.startTime.split(' ')[0];
    const matchDate = !searchDate.value || recordDate === searchDate.value;
    
    return matchText && matchPlate && matchDriver && matchDanger && matchTime && matchDate;
  });
});

// Watch filters to reset pagination
watch([searchText, searchPlate, searchDangerLevel, searchStartTime, searchEndTime, searchDate], () => {
  currentPage.value = 1;
});

const paginatedRecords = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value;
  return filteredRecords.value.slice(start, start + pageSize.value);
});

const syncPlaybackProgress = () => {
  const video = getActiveVideo();
  if (!video || !Number.isFinite(video.duration) || video.duration <= 0) {
    progress.value = 0;
    videoDurationSeconds.value = 0;
    currentVideoSeconds.value = 0;
    currentWallClockSeconds.value = activeRecord.value ? parseClockToSeconds(activeRecord.value.startTime.split(' ')[1] || '00:00:00') : 0;
    return;
  }
  const currentSeconds = Math.floor(video.currentTime || 0);
  currentVideoSeconds.value = currentSeconds;
  currentWallClockSeconds.value = (activeRecord.value ? parseClockToSeconds(activeRecord.value.startTime.split(' ')[1] || '00:00:00') : 0) + currentSeconds;
  videoDurationSeconds.value = video.duration;
  progress.value = (video.currentTime / video.duration) * 100;
};

const handleVideoLoadedMetadata = () => {
  syncPlaybackProgress();
};

const handleVideoTimeUpdate = () => {
  syncPlaybackProgress();
  const video = playbackVideoRef.value || zoomVideoRef.value;
  const currentSecondsIntoRecord = video ? video.currentTime : 0;

  logs.value.forEach(log => {
    const logSeconds = typeof log.startOffsetSeconds === 'number'
      ? log.startOffsetSeconds
      : log.time.split(':').map(Number).reduce((acc, v, i) => acc + v * Math.pow(60, 2 - i), 0);

    if (Math.abs(currentSecondsIntoRecord - logSeconds) < 0.5 && (log.type === 'danger' || log.type === 'warn')) {
      if (currentDetection.value !== log.msg) {
        currentDetection.value = log.msg;
        currentStatus.value = { level: log.type === 'danger' ? 'high' : 'warn', text: log.msg };
        speak(`历史告警：检测到${log.msg}`);
        setTimeout(() => {
          if (currentDetection.value === log.msg) {
            currentDetection.value = null;
            currentStatus.value = { level: 'normal', text: '安全驾驶中' };
          }
        }, 3000);
      }
    }
  });
};

const handleVideoPlay = () => {
  isPlaying.value = true;
};

const handleVideoPause = () => {
  isPlaying.value = false;
};

const seekToProgress = (nextProgress: number) => {
  const video = playbackVideoRef.value || zoomVideoRef.value;
  progress.value = Math.max(0, Math.min(100, nextProgress));
  if (!video || !Number.isFinite(video.duration) || video.duration <= 0) return;
  video.currentTime = (progress.value / 100) * video.duration;
};

const handleProgressBarClick = (event: MouseEvent) => {
  const rect = (event.currentTarget as HTMLElement).getBoundingClientRect();
  const nextProgress = ((event.clientX - rect.left) / rect.width) * 100;
  seekToProgress(nextProgress);
};

watch(playbackSpeed, (speed) => {
  const video = playbackVideoRef.value || zoomVideoRef.value;
  if (video) video.playbackRate = speed;
});

watch(isMuted, (muted) => {
  const video = playbackVideoRef.value || zoomVideoRef.value;
  if (video) video.muted = muted;
});

const startPlayback = async (record: DrivingRecord) => {
  activeRecord.value = record;
  isPlayingMode.value = true;
  isPlaying.value = false;
  progress.value = 0;
  currentVideoSeconds.value = 0;
  currentWallClockSeconds.value = parseClockToSeconds(record.startTime.split(' ')[1] || '00:00:00');
  currentDetection.value = null;
  currentStatus.value = { level: 'normal', text: '安全驾驶中' };
  logs.value = Array.isArray(record.logs) ? record.logs : [];

  if (isAdmin.value && !record.videoUrl) {
    try {
      const detail = await fetchAdminHistoryPlaybackDetail(record.sessionId ?? record.id);
      const hydratedRecord = mapTripToRecord(detail);
      activeRecord.value = hydratedRecord;
      logs.value = Array.isArray(hydratedRecord.logs) ? hydratedRecord.logs : [];
      const targetIndex = records.value.findIndex((item) => item.id === record.id);
      if (targetIndex >= 0) {
        records.value.splice(targetIndex, 1, hydratedRecord);
      }
    } catch {
      // keep list data when detail fetch fails
    }
  }

  nextTick(() => {
    // Other initializations if needed
  });
};

const stopPlayback = () => {
  isPlayingMode.value = false;
  activeRecord.value = null;
  logs.value = [];
  currentDetection.value = null;
  if (chartInstance) chartInstance.dispose();
  if (heatmapInstance) heatmapInstance.dispose();
};

const hasPlaybackVideo = computed(() => Boolean(activeRecord.value?.videoUrl));

const togglePlay = async () => {
  const video = getActiveVideo();
  if (!hasPlaybackVideo.value || !video) return;
  if (video.paused) {
    await video.play();
  } else {
    video.pause();
  }
};

const resetPlayback = () => {
  currentDetection.value = null;
  currentStatus.value = { level: 'normal', text: '安全驾驶中' };
  const video = getActiveVideo();
  if (video) {
    video.pause();
    video.currentTime = 0;
  }
  progress.value = 0;
  currentVideoSeconds.value = 0;
  currentWallClockSeconds.value = activeRecord.value ? parseClockToSeconds(activeRecord.value.startTime.split(' ')[1] || '00:00:00') : 0;
  isPlaying.value = false;
};

const downloadVideo = () => {
  if (!activeRecord.value?.videoUrl) return;
  window.open(activeRecord.value.videoUrl, '_blank', 'noopener,noreferrer');
};

// --- ECharts Logic ---
const chartRef = ref<HTMLElement | null>(null);
const heatmapRef = ref<HTMLElement | null>(null);
const trendChartRef = ref<HTMLElement | null>(null);
const scoreDistChartRef = ref<HTMLElement | null>(null);
const leaderboardChartRef = ref<HTMLElement | null>(null);

let chartInstance: echarts.ECharts | null = null;
let heatmapInstance: echarts.ECharts | null = null;
let trendChartInstance: echarts.ECharts | null = null;
let scoreDistChartInstance: echarts.ECharts | null = null;
let leaderboardChartInstance: echarts.ECharts | null = null;

const initDashboardCharts = async () => {
  await nextTick();
  const isLight = currentTheme.value === 'snow';
  const labelColor = isLight ? '#475569' : 'rgba(255,255,255,0.4)';
  const gridColor = isLight ? 'rgba(0,0,0,0.05)' : 'rgba(255,255,255,0.05)';

  // 1. Trend Line Chart
  if (trendChartRef.value) {
    if (trendChartInstance) trendChartInstance.dispose();
    trendChartInstance = echarts.init(trendChartRef.value);
    
    const xAxisData = trendPeriod.value === '年' 
      ? ['1月', '2月', '3月', '4月', '5月', '6月', '7月', '8月', '9月', '10月', '11月', '12月']
      : Array.from({length: 30}, (_, i) => `${i+1}日`);
    
    const seriesData = trendPeriod.value === '年'
      ? [1200, 1500, 1400, 1800, 2100, 1900, 2400, 2200, 2600, 2800, 2500, 3000]
      : Array.from({length: 30}, () => Math.floor(80 + Math.random() * 40));

    trendChartInstance.setOption({
      tooltip: { trigger: 'axis', backgroundColor: 'rgba(0,0,0,0.8)', textStyle: { color: '#fff' } },
      grid: { top: 30, bottom: 40, left: 50, right: 20 },
      xAxis: { type: 'category', data: xAxisData, axisLabel: { color: labelColor, interval: trendPeriod.value === '月' ? 4 : 0 }, axisLine: { lineStyle: { color: gridColor } } },
      yAxis: { type: 'value', axisLabel: { color: labelColor }, splitLine: { lineStyle: { color: gridColor, type: 'dashed' } } },
      series: [{ 
        name: '行程数',
        data: seriesData,
        type: 'line', 
        smooth: true, 
        areaStyle: { opacity: 0.1, color: new echarts.graphic.LinearGradient(0,0,0,1,[{offset: 0, color: '#3b82f6'}, {offset: 1, color: 'transparent'}]) }, 
        itemStyle: { color: '#3b82f6' } 
      }]
    });
  }

    // 2. Safety Score Line Chart (Replaces Histogram)
    if (scoreDistChartRef.value) {
      if (scoreDistChartInstance) scoreDistChartInstance.dispose();
      scoreDistChartInstance = echarts.init(scoreDistChartRef.value);
      
      const xAxisData = scorePeriod.value === '年' 
        ? ['1月','2月','3月','4月','5月','6月','7月','8月','9月','10月','11月','12月']
        : Array.from({length: 12}, (_, i) => `${i+1}日`);

      const seriesData = xAxisData.map(() => Math.floor(85 + Math.random() * 10));

      scoreDistChartInstance.setOption({
        tooltip: {
          trigger: 'axis',
          backgroundColor: 'rgba(0,0,0,0.8)',
          textStyle: { color: '#fff', fontSize: 10 }
        },
        grid: { top: 30, bottom: 40, left: 50, right: 20 },
        xAxis: { type: 'category', data: xAxisData, axisLabel: { color: labelColor, fontSize: 10 }, axisLine: { lineStyle: { color: gridColor } } },
        yAxis: { type: 'value', min: 0, max: 100, axisLabel: { color: labelColor, fontSize: 10 }, splitLine: { lineStyle: { color: gridColor, type: 'dashed' } } },
        series: [{
          name: '安全评分',
          data: seriesData,
          type: 'line',
          smooth: true,
          symbolSize: 6,
          areaStyle: {
            opacity: 0.1,
            color: new echarts.graphic.LinearGradient(0,0,0,1,[{offset: 0, color: '#10b981'}, {offset: 1, color: 'transparent'}])
          },
          itemStyle: { color: '#10b981' }
        }]
      });
    }

    // 3. Driver Safety Leaderboard
    if (leaderboardChartRef.value) {
      if (leaderboardChartInstance) leaderboardChartInstance.dispose();
      leaderboardChartInstance = echarts.init(leaderboardChartRef.value);
      
      const scoreDrivers = ['示例甲','示例乙','示例丙','示例丁','示例戊'].reverse();
      const violationDrivers = ['示例甲','示例乙','示例丙','示例丁','示例戊'].reverse();
      
      const drivers = leaderboardSort.value === 'score' ? scoreDrivers : violationDrivers;
      const data = leaderboardSort.value === 'score' 
        ? [98, 95, 92, 88, 85].reverse()
        : [15, 12, 8, 5, 2].reverse(); 

      leaderboardChartInstance.setOption({
        grid: { top: 10, bottom: 20, left: 60, right: 60 },
        xAxis: { type: 'value', show: false },
        yAxis: { type: 'category', data: drivers, axisLabel: { color: labelColor, fontWeight: 'bold' }, axisLine: { show: false }, axisTick: { show: false } },
        series: [{
          type: 'bar',
          data: data,
          barWidth: 14,
          itemStyle: { 
            color: leaderboardSort.value === 'score' ? '#10b981' : '#ef4444', 
            borderRadius: 10 
          },
          label: { 
            show: true, 
            position: 'right', 
            color: labelColor, 
            fontWeight: 'black', 
            formatter: (p: any) => leaderboardSort.value === 'score' ? `${p.value}分` : `${p.value}次违规`
          }
        }]
      });
    }
};

const initChart = () => {
  if (!chartRef.value) return;
  chartInstance = echarts.init(chartRef.value);
  const isLight = currentTheme.value === 'snow';
  const labelColor = isLight ? '#475569' : 'rgba(255,255,255,0.4)';
  const gridColor = isLight ? 'rgba(0,0,0,0.05)' : 'rgba(255,255,255,0.05)';

  chartInstance.setOption({
    grid: { top: 10, bottom: 25, left: 30, right: 10 },
    xAxis: { 
      type: 'category', 
      data: Array.from({length: 20}, (_, i) => `${i}m`),
      axisLabel: { color: labelColor, fontSize: 8 },
      axisLine: { lineStyle: { color: gridColor } }
    },
    yAxis: { 
      type: 'value', 
      min: -2, max: 2,
      splitLine: { lineStyle: { color: gridColor, type: 'dashed' } },
      axisLabel: { color: labelColor, fontSize: 8 }
    },
    series: [{
      type: 'bar',
      data: Array.from({length: 20}, () => Math.random() * 2 - 1),
      itemStyle: { color: (p: any) => p.value > 0 ? '#10b981' : '#ef4444' }
    }]
  });
};

const initHeatmap = () => {
  if (!heatmapRef.value) return;
  heatmapInstance = echarts.init(heatmapRef.value);
  const data = [];
  for (let i = 0; i < 10; i++) {
    for (let j = 0; j < 6; j++) {
      data.push([i, j, Math.random() * 10]);
    }
  }
  heatmapInstance.setOption({
    grid: { top: 0, bottom: 0, left: 0, right: 0 },
    xAxis: { type: 'category', show: false },
    yAxis: { type: 'category', show: false },
    visualMap: { show: false, min: 0, max: 10, inRange: { color: ['transparent', 'rgba(59,130,246,0.1)', 'rgba(59,130,246,0.5)'] } },
    series: [{ type: 'heatmap', data: data }]
  });
};

const loadHistoryRecords = async () => {
  if (isDriver.value) {
    try {
      const trips = await fetchDriverTrips({ date: searchDate.value || undefined, risk: searchDangerLevel.value === 'all' ? undefined : searchDangerLevel.value });
      const history = Array.isArray(trips?.history) ? trips.history : [];
      const mappedRecords = history.map(mapTripToRecord);
      records.value = mappedRecords;
      currentDriverName.value = mappedRecords[0]?.driver || '';
    } catch {
      records.value = [];
      currentDriverName.value = '';
    }
    return;
  }

  if (isAdmin.value) {
    try {
      const history = await fetchAdminHistoryPlayback({ date: searchDate.value || undefined, risk: searchDangerLevel.value === 'all' ? undefined : searchDangerLevel.value });
      records.value = Array.isArray(history) ? history.map(mapTripToRecord) : [];
      currentDriverName.value = '';
    } catch {
      records.value = [];
    }
    return;
  }

  records.value = createMockRecords();
};

onMounted(() => {
  void loadHistoryRecords();
  if (props.activeSubTab === 'playback' && !isPlayingMode.value) {
    initDashboardCharts();
  }
  window.addEventListener('resize', () => {
    chartInstance?.resize();
    heatmapInstance?.resize();
    trendChartInstance?.resize();
    scoreDistChartInstance?.resize();
    leaderboardChartInstance?.resize();
  });
});

watch(() => props.activeSubTab, (newTab) => {
  if (newTab === 'playback' && !isPlayingMode.value) {
    initDashboardCharts();
  }
});

watch([scorePeriod, trendPeriod, leaderboardSort], () => {
  if (props.activeSubTab === 'playback' && !isPlayingMode.value) {
    initDashboardCharts();
  }
});

onUnmounted(() => {
  if (chartInstance) chartInstance.dispose();
  if (heatmapInstance) heatmapInstance.dispose();
});

watch(currentTheme, () => {
  if (isPlayingMode.value) {
    nextTick(() => { initChart(); initHeatmap(); });
  }
});

const totalDurationSeconds = computed(() => {
  if (!activeRecord.value) return 0;
  const parts = activeRecord.value.duration.split(':').map(Number);
  return parts[0] * 3600 + parts[1] * 60 + parts[2];
});

const seekToSeconds = async (seconds: number, shouldPlay = false) => {
  const video = getActiveVideo();
  if (!video) return;
  const safeSeconds = Math.max(0, seconds);
  video.currentTime = safeSeconds;
  syncPlaybackProgress();
  if (shouldPlay) {
    await video.play().catch(() => undefined);
  }
};

const jumpToLog = async (log: LogEntry) => {
  if (!activeRecord.value) return;
  const logSeconds = typeof log.startOffsetSeconds === 'number'
    ? log.startOffsetSeconds
    : log.time.split(':').map(Number).reduce((acc, v, i) => acc + v * Math.pow(60, 2 - i), 0);
  await seekToSeconds(logSeconds, true);
};


</script>

<template>
  <div class="h-full">
    <!-- Records Overview (playback sub-tab) or Detailed Matrix (search sub-tab) -->
    <div v-if="!isPlayingMode" class="animate-fade-rise space-y-8 pb-10">
      <!-- I. Core KPI Metric Cards (Redesigned into Two Rows for Better Hierarchy) -->
      <div v-if="activeSubTab === 'playback'" class="flex flex-col items-center gap-6 pb-6 max-w-7xl mx-auto w-full">
        <!-- Row 1: Volume & Activity Metrics -->
        <div class="grid grid-cols-1 md:grid-cols-3 gap-6 w-full">
          <div v-for="(kpi, i) in [
            { label: '行程总数', val: '1,284', grow: '+8.4%', unit: '份', color: 'text-blue-500', icon: History },
            { label: '累计行驶时长', val: '4,520.5', grow: '预期增长 +2.1%', unit: '小时', color: 'text-indigo-500', icon: Clock },
            { label: '违规总数', val: '432', grow: '严重违规 28 次', unit: '件', color: 'text-red-500', icon: ShieldAlert },
          ]" :key="i" :class="['pt-6 px-8 pb-8 rounded-3xl border shadow-sm relative overflow-hidden group flex flex-col justify-between h-36 transition-all duration-500 hover:border-current', themeClasses.surface, themeClasses.border]">
             <div class="relative z-10">
                <p class="text-[13px] font-black uppercase tracking-[0.1em] opacity-40 mb-1 leading-none">{{ kpi.label }}</p>
                <div class="flex items-baseline gap-6 mt-4">
                   <span class="text-5xl font-black font-mono italic tracking-tight tabular-nums transition-transform group-hover:scale-105 duration-500" :class="kpi.color">{{ kpi.val }}</span>
                   <span class="text-base font-black opacity-30">{{ kpi.unit }}</span>
                </div>
             </div>
             
             <div :class="['text-[10px] font-black px-4 py-1.5 rounded-xl bg-current/10 border border-current/5 relative z-10 w-fit', kpi.color]">
                {{ kpi.grow }}
             </div>

             <!-- Decorative Background Icon -->
             <div class="absolute -right-4 -bottom-4 opacity-[0.05] scale-150 rotate-12 transition-transform group-hover:rotate-0 duration-700" :class="kpi.color">
                <component :is="kpi.icon" :size="100" />
             </div>
          </div>
        </div>

        <!-- Row 2: Quality & Excellence Metrics -->
        <div class="grid grid-cols-1 md:grid-cols-3 gap-6 w-full">
          <div v-for="(kpi, i) in [
            { label: '平均安全评分', val: '92.4', grow: '表现稳健', unit: '分', color: 'text-emerald-500', icon: Activity, hasFilter: true },
            { label: '高危行驶行程', val: '12', grow: '需重点关注', unit: '份', color: 'text-orange-500', icon: AlertTriangle, alert: true },
            { label: '标杆优秀行程', val: '982', grow: '优秀率 76.4%', unit: '份', color: 'text-emerald-400', icon: CheckCircle2 },
          ]" :key="i" :class="['pt-6 px-8 pb-8 rounded-3xl border shadow-sm relative overflow-hidden group flex flex-col justify-between h-36 transition-all duration-500 hover:border-current', themeClasses.surface, themeClasses.border, kpi.alert ? 'bg-orange-500/5' : '']">
             <!-- Period filter for Avg Score -->
             <div v-if="kpi.hasFilter" class="absolute top-6 right-6 flex gap-1 p-1 bg-black/10 rounded-xl z-20">
                <button v-for="p in ['日','月','年']" :key="p" @click.stop="scorePeriod = p" :class="['px-3 py-1 rounded-lg text-[9px] font-black transition-all', scorePeriod === p ? 'bg-emerald-500 text-white shadow-lg shadow-emerald-500/20' : 'opacity-30 hover:opacity-100']">{{ p }}</button>
             </div>

             <div class="relative z-10">
                <p class="text-[13px] font-black uppercase tracking-[0.1em] opacity-40 mb-1 leading-none">{{ kpi.label }}</p>
                <div class="flex items-baseline gap-6 mt-4">
                   <span class="text-5xl font-black font-mono italic tracking-tight tabular-nums transition-transform group-hover:scale-105 duration-500" :class="kpi.color">{{ kpi.val }}</span>
                   <span class="text-base font-black opacity-30">{{ kpi.unit }}</span>
                </div>
             </div>
             
             <div v-if="!kpi.hasFilter" :class="['text-[10px] font-black px-4 py-1.5 rounded-xl bg-current/10 border border-current/5 relative z-10 w-fit', kpi.color]">
                {{ kpi.grow }}
             </div>

             <!-- Decorative Background Icon -->
             <div class="absolute -right-4 -bottom-4 opacity-[0.05] scale-150 rotate-12 transition-transform group-hover:rotate-0 duration-700" :class="kpi.color">
                <component :is="kpi.icon" :size="100" />
             </div>
          </div>
        </div>
      </div>

      <!-- II. Distribution & Driver Leaderboard -->
      <div v-if="activeSubTab === 'playback'" class="grid grid-cols-1 xl:grid-cols-2 gap-8 max-w-7xl mx-auto w-full">
         <!-- Safety Score Distribution -->
         <div :class="['p-10 rounded-[3rem] border flex flex-col', themeClasses.surface, themeClasses.border]">
            <div class="flex items-center justify-between mb-8">
               <h3 class="text-xl font-black uppercase tracking-tight">历史安全评分趋势</h3>
               <div class="flex p-1 bg-black/20 rounded-xl border border-white/5">
                  <button v-for="p in ['日','月','年']" :key="p" @click="scorePeriod = p" :class="['px-5 py-2 text-[10px] font-bold rounded-lg transition-all', scorePeriod === p ? 'bg-emerald-600 text-white' : 'opacity-30']">{{ p }}</button>
               </div>
            </div>
            <div ref="scoreDistChartRef" class="flex-1 min-h-[320px]"></div>
         </div>

         <!-- Driver Rating Table (Leaderboard) -->
         <div :class="['p-10 rounded-[3rem] border flex flex-col', themeClasses.surface, themeClasses.border]">
            <div class="flex items-center justify-between mb-8">
               <h3 class="text-xl font-black uppercase tracking-tight">驾驶员表现领跑榜</h3>
               <div class="flex bg-black/20 p-1 rounded-lg border border-white/5">
                  <button @click="leaderboardSort = 'score'" :class="['px-5 py-2 text-[10px] font-bold rounded-lg transition-all', leaderboardSort === 'score' ? 'bg-emerald-600 text-white' : 'opacity-20']">评分</button>
                  <button @click="leaderboardSort = 'violation'" :class="['px-5 py-2 text-[10px] font-bold rounded-lg transition-all', leaderboardSort === 'violation' ? 'bg-red-600 text-white' : 'opacity-20']">违规</button>
               </div>
            </div>
            <div ref="leaderboardChartRef" class="flex-1 min-h-[320px]"></div>
         </div>
      </div>

      <!-- III. Trends Row -->
      <div v-if="activeSubTab === 'playback' && !isDriver" class="max-w-7xl mx-auto w-full">
         <div :class="['p-10 rounded-[3rem] border flex flex-col', themeClasses.surface, themeClasses.border]">
            <div class="flex items-center justify-between mb-8">
               <h3 class="text-xl font-black uppercase tracking-tight">行车记录趋势分析</h3>
               <div class="flex p-1 bg-black/20 rounded-xl border border-white/5">
                  <button v-for="t in ['月','年']" :key="t" @click="trendPeriod = t" :class="['px-8 py-2 text-[10px] font-bold rounded-lg transition-all', trendPeriod === t ? 'bg-blue-600 text-white' : 'opacity-30']">{{ t }}</button>
               </div>
            </div>
            <div ref="trendChartRef" class="flex-1 min-h-[350px]"></div>
         </div>
      </div>

      <!-- IV. Specialized Navigation: High/Low Score Direct Shortcuts -->
      <div v-if="activeSubTab === 'playback' && !isDriver" class="max-w-7xl mx-auto w-full grid grid-cols-1 xl:grid-cols-2 gap-12 pt-8 pb-20">
         <!-- Excellence Records -->
         <div class="space-y-6">
            <div class="flex items-center justify-between px-4">
               <h4 class="text-xl font-black uppercase tracking-tight">标杆驾驶优秀行程</h4>
               <button @click="emit('update:activeSubTab', 'search')" class="text-[10px] font-black opacity-30 hover:opacity-100 transition-all uppercase tracking-[0.4em]">查看全部标杆行程 →</button>
            </div>
            <div class="grid grid-cols-1 gap-4">
               <div v-for="record in excellenceRecords" :key="record.id" @click="startPlayback(record)" :class="['p-6 rounded-[2.5rem] border group cursor-pointer transition-all hover:translate-x-2 border-emerald-500/10 relative', themeClasses.surface]">
                  <div class="absolute top-6 right-8 text-2xl font-mono font-black italic text-emerald-500 drop-shadow-sm group-hover:scale-110 transition-transform">{{ record.avgScore }}%</div>
                  <div class="flex items-center gap-6">
                     <div class="w-16 h-16 rounded-2xl overflow-hidden shrink-0 border border-emerald-500/10 p-0.5">
                        <img :src="record.thumbnail" class="w-full h-full object-cover rounded-[1rem] opacity-60 group-hover:opacity-100 transition-all" />
                     </div>
                     <div class="flex-1">
                        <div class="flex flex-col mb-1">
                           <h5 class="text-lg font-black tracking-tight">
                              {{ record.driver }}
                              <span class="text-[10px] font-mono opacity-40 ml-2 px-2 py-0.5 bg-black/5 rounded-md">{{ record.plate }}</span>
                           </h5>
                        </div>
                        <div class="flex items-center gap-4 text-[10px] font-black opacity-30 uppercase tracking-[0.15em] leading-none">
                           <span>{{ record.startTime.split(' ')[1] }}</span>
                           <div class="w-1 h-1 bg-current rounded-full opacity-20"></div>
                           <span>时长 {{ record.duration }}</span>
                        </div>
                     </div>
                  </div>
               </div>
            </div>
         </div>

         <!-- Risk Records -->
         <div class="space-y-6">
            <div class="flex items-center justify-between px-4">
               <h4 class="text-xl font-black uppercase tracking-tight">风险监控高危回放</h4>
               <button @click="emit('update:activeSubTab', 'search')" class="text-[10px] font-black opacity-30 hover:opacity-100 transition-all uppercase tracking-[0.4em]">调取完整档案 →</button>
            </div>
            <div class="grid grid-cols-1 gap-4">
               <div v-for="record in riskRecords" :key="record.id" @click="startPlayback(record)" :class="['p-6 rounded-[2.5rem] border group cursor-pointer transition-all hover:translate-x-2 border-red-500/10 relative', themeClasses.surface]">
                  <div class="absolute top-6 right-8 text-2xl font-mono font-black italic text-red-500 drop-shadow-sm group-hover:scale-110 transition-transform">{{ record.avgScore }}%</div>
                  <div class="flex items-center gap-6">
                     <div class="w-16 h-16 rounded-2xl overflow-hidden shrink-0 border border-red-500/10 p-0.5">
                        <img :src="record.thumbnail" class="w-full h-full object-cover rounded-[1rem] opacity-60 group-hover:opacity-100 transition-all" />
                     </div>
                     <div class="flex-1">
                        <div class="flex flex-col mb-1">
                           <h5 class="text-lg font-black tracking-tight">
                              {{ record.driver }}
                              <span class="text-[10px] font-mono opacity-40 ml-2 px-2 py-0.5 bg-black/5 rounded-md">{{ record.plate }}</span>
                           </h5>
                        </div>
                        <div class="flex items-center gap-4 text-[10px] font-black opacity-30 uppercase tracking-[0.15em] leading-none">
                           <span>{{ record.startTime.split(' ')[1] }}</span>
                           <div class="w-1 h-1 bg-current rounded-full opacity-20"></div>
                           <span>时长 {{ record.duration }}</span>
                        </div>
                     </div>
                  </div>
               </div>
            </div>
         </div>
      </div>

      <!-- V. Advanced Search Panel -->
      <div v-if="activeSubTab === 'search'" class="space-y-6">
         <div :class="['p-1.5 rounded-[2.5rem] border shadow-2xl backdrop-blur-3xl transition-all', themeClasses.surface, themeClasses.border]">
            <div class="flex flex-wrap items-center gap-2">
               <!-- Main Identity Search -->
               <div :class="['flex items-center gap-3 rounded-[2rem] px-5 py-3 border flex-1 group transition-all', 
                  currentTheme === 'snow' ? 'bg-white border-slate-200 focus-within:ring-4 focus-within:ring-blue-500/10' : 'bg-black/10 border-white/5 focus-within:bg-blue-500/5 focus-within:border-blue-500/20']">
                  <div class="p-1 px-2 rounded-lg bg-blue-500/10 text-blue-500">
                     <Search :size="16" class="animate-pulse" />
                  </div>
                  <input v-model="searchText" type="text" :placeholder="isDriver ? '检索行程流水号' : '驾驶员姓名 / 行程流水号'" class="bg-transparent border-none text-[13px] font-bold flex-1 p-0 focus:ring-0 outline-none placeholder:opacity-30" />
               </div>

               <!-- Integrated Meta Filters (Single Line Cluster) -->
               <div :class="['flex items-center gap-0.5 rounded-[2rem] p-1 border', 
                  currentTheme === 'snow' ? 'bg-white border-slate-200' : 'bg-black/10 border-white/5']">
                  <!-- Plate Number -->
                  <div class="flex items-center gap-2 px-4 py-2 hover:bg-blue-500/5 rounded-full transition-colors group">
                     <Navigation :size="14" class="opacity-30 group-hover:text-blue-400" />
                     <input v-model="searchPlate" type="text" placeholder="车牌号" class="bg-transparent border-none text-[12px] font-black w-20 p-0 focus:ring-0 outline-none placeholder:opacity-20 uppercase" />
                  </div>
                  <div class="w-px h-4 bg-current opacity-5 mx-1"></div>
                  
                  <!-- Danger Tier Selector -->
                  <div class="flex items-center gap-2 px-4 py-2 hover:bg-red-500/5 rounded-full transition-colors group">
                     <ShieldAlert :size="14" class="opacity-30 group-hover:text-red-400" />
                     <select v-model="searchDangerLevel" class="bg-transparent border-none text-[12px] font-black p-0 focus:ring-0 outline-none cursor-pointer min-w-[80px]">
                        <option value="all">危险等级 (全部)</option>
                        <option value="safe">正常 (绿)</option>
                        <option value="minor">轻度 (黄)</option>
                        <option value="moderate">中度 (橙)</option>
                        <option value="serious">严重 (红)</option>
                     </select>
                  </div>
                  <div class="w-px h-4 bg-current opacity-5 mx-1"></div>
                  
                  <!-- Date Trigger -->
                  <div class="relative group/date flex items-center gap-2 px-4 py-2 hover:bg-emerald-500/5 rounded-full transition-colors cursor-pointer">
                     <Calendar :size="14" class="opacity-30 group-hover/date:text-emerald-400" />
                     <span class="text-[12px] font-black min-w-[80px] text-center">{{ searchDate }}</span>
                     <input v-model="searchDate" type="date" class="absolute inset-0 opacity-0 cursor-pointer outline-none focus:ring-0" />
                  </div>
                  <div class="w-px h-4 bg-current opacity-5 mx-1"></div>

                  <!-- Time Range -->
                  <div class="flex items-center gap-3 px-5 py-2 hover:bg-purple-500/5 rounded-full transition-colors group">
                     <Clock :size="14" class="opacity-30 group-hover:text-purple-400 transition-colors" />
                     <div class="flex items-center gap-1">
                        <input v-model="searchStartTime" type="time" class="bg-transparent border-none text-[12px] font-black p-0 focus:ring-0 outline-none cursor-pointer" />
                        <span class="text-[10px] opacity-20 font-black">-</span>
                        <input v-model="searchEndTime" type="time" class="bg-transparent border-none text-[12px] font-black p-0 focus:ring-0 outline-none cursor-pointer" />
                     </div>
                  </div>
               </div>

               <!-- Search Execution -->
               <div class="flex items-center gap-1.5 ml-2 pr-1">
                  <button @click="searchText = ''; searchPlate = ''; searchDangerLevel = 'all'; searchStartTime = '00:00'; searchEndTime = '23:59'; searchDate = '';" 
                          :class="['p-3.5 rounded-full border transition-all outline-none focus:ring-0', 
                             currentTheme === 'snow' ? 'bg-slate-50 border-slate-200 text-slate-400 hover:text-blue-600 hover:bg-white hover:border-blue-200' : 'bg-white/5 border border-white/5 text-white/20 hover:bg-white/10 hover:text-white']">
                     <FilterX :size="18" />
                  </button>
                  <button @click="loadHistoryRecords" class="px-8 py-3.5 bg-blue-600 text-white rounded-full font-black text-xs uppercase tracking-[0.2em] shadow-xl shadow-blue-600/20 hover:bg-blue-500 transition-all hover:scale-105 active:scale-95 outline-none focus:ring-0 border-none">
                     检索记录
                  </button>
               </div>
            </div>
         </div>

         <!-- Result Data Table -->
         <div :class="['border rounded-[2.5rem] overflow-hidden backdrop-blur-sm', themeClasses.surface, themeClasses.border]">
            <div class="overflow-x-auto">
               <table class="w-full text-left border-collapse">
                  <thead>
                     <tr class="bg-blue-500/[0.03] text-[13px] font-black uppercase tracking-[0.2em] text-blue-500/60 transition-colors">
                        <th class="px-8 py-7 text-center border-b border-white/5 whitespace-nowrap">具体日期</th>
                        <th class="px-8 py-7 text-center border-b border-white/5 whitespace-nowrap">驾驶员姓名</th>
                        <th class="px-8 py-7 text-center border-b border-white/5 whitespace-nowrap">关联车辆 / 车牌</th>
                        <th class="px-8 py-7 text-center border-b border-white/5 whitespace-nowrap">运行时间轴</th>
                        <th class="px-8 py-7 text-center border-b border-white/5 whitespace-nowrap">综合安全分析</th>
                        <th class="px-8 py-7 text-center border-b border-white/5 whitespace-nowrap">违规预警</th>
                        <th class="px-8 py-7 text-center border-b border-white/5 whitespace-nowrap">详情</th>
                     </tr>
                  </thead>
                  <tbody class="divide-y border-white/5" :class="themeClasses.border">
                      <tr v-for="r in paginatedRecords" :key="r.id" class="group hover:bg-blue-500/[0.06] cursor-pointer transition-all duration-300" @click="startPlayback(r)">
                        <td class="px-8 py-7 text-center whitespace-nowrap">
                           <div class="flex flex-col items-center">
                              <span class="text-[15px] font-mono font-black tracking-tight text-blue-500/60 group-hover:text-blue-500 transition-colors">{{ r.startTime.split(' ')[0] }}</span>
                              <span class="text-[9px] font-mono opacity-30 mt-1 uppercase tracking-widest leading-none">TRIP #{{ r.id.split('-').pop() }}</span>
                           </div>
                        </td>
                        <td class="px-8 py-7 text-center whitespace-nowrap">
                           <span class="font-bold text-[18px] tracking-tight group-hover:scale-105 transition-transform inline-block">{{ r.driver }}</span>
                        </td>
                        <td class="px-8 py-7 text-center whitespace-nowrap">
                           <div class="flex flex-col items-center leading-tight">
                              <span class="text-base font-black tracking-wider">{{ r.plate }}</span>
                              <span class="text-[11px] opacity-40 font-mono tracking-[0.2em] leading-none mt-2.5 uppercase">ID-{{ r.id.split('-').pop() }}</span>
                           </div>
                        </td>
                        <td class="px-8 py-7">
                           <div class="flex items-center justify-center gap-6">
                              <div class="flex flex-col items-end min-w-[60px]">
                                 <span class="text-[15px] font-mono font-black text-blue-500/50">{{ r.startTime.split(' ')[1].substring(0, 5) }}</span>
                                 <span class="text-[10px] font-black opacity-30 mt-1.5 uppercase tracking-widest leading-none">Start</span>
                              </div>
                              <div class="flex-1 max-w-[150px] relative flex flex-col items-center justify-center">
                                 <span class="text-[11px] font-black text-blue-500 mb-3 leading-none bg-blue-500/5 px-2.5 py-1 rounded-full border border-blue-500/10">{{ r.duration }}</span>
                                 <div class="w-full h-px bg-blue-500/10 relative overflow-visible">
                                    <div class="absolute inset-x-0 -top-px bg-blue-500/40 h-0.5 rounded-full"></div>
                                    <div class="absolute -left-1 -top-1 w-2.5 h-2.5 bg-blue-500/20 rounded-full border border-blue-500/30 blur-[1px]"></div>
                                    <div class="absolute -right-1 -top-1 w-2.5 h-2.5 bg-blue-500/20 rounded-full border border-blue-500/30 blur-[1px]"></div>
                                 </div>
                              </div>
                              <div class="flex flex-col items-start min-w-[60px]">
                                 <span class="text-[15px] font-mono font-black text-blue-500/50">{{ r.endTime.split(' ')[1].substring(0, 5) }}</span>
                                 <span class="text-[10px] font-black opacity-30 mt-1.5 uppercase tracking-widest leading-none">End</span>
                              </div>
                           </div>
                        </td>
                        <td class="px-8 py-7 text-center">
                           <div class="flex flex-col items-center gap-2.5">
                              <span :class="['font-mono font-black text-[17px] leading-none drop-shadow-sm', 
                                 r.avgScore >= 95 ? 'text-emerald-500' : (r.avgScore >= 90 ? 'text-yellow-400' : (r.avgScore >= 75 ? 'text-orange-400' : 'text-red-500'))
                              ]">{{ r.avgScore }}%</span>
                              <span :class="['text-[11px] font-black px-3.5 py-1.5 rounded-full tracking-[0.1em] leading-none border shadow-sm', 
                                 r.avgScore >= 95 ? 'bg-emerald-500/5 text-emerald-500 border-emerald-500/20' : 
                                 (r.avgScore >= 90 ? 'bg-yellow-400/5 text-yellow-400 border-yellow-400/20' : 
                                 (r.avgScore >= 75 ? 'bg-orange-500/5 text-orange-500 border-orange-500/20' : 
                                 'bg-red-500/5 text-red-500 border-red-500/10'))
                              ]">
                                 {{ r.avgScore >= 95 ? '正常 / 安全' : (r.avgScore >= 90 ? '轻度驾驶偏差' : (r.avgScore >= 75 ? '中度违规可能' : '严重 / 高危状态')) }}
                              </span>
                           </div>
                        </td>
                        <td class="px-8 py-7 text-center">
                           <div v-if="r.violationCount > 0" class="inline-flex items-center gap-2.5 px-4 py-2.5 rounded-full bg-red-500/5 border border-red-500/10 text-red-500 shadow-inner">
                              <AlertTriangle :size="14" />
                              <span class="text-[13px] font-black tracking-tight whitespace-nowrap">{{ r.violationCount }} 异常</span>
                           </div>
                           <span v-else class="text-[11px] font-medium opacity-20 tracking-[0.3em] uppercase italic">无违规记录</span>
                        </td>
                        <td class="px-8 py-7 text-center">
                           <button class="w-12 h-12 rounded-xl bg-blue-500/5 border border-blue-500/10 flex items-center justify-center text-blue-500/40 group-hover:bg-blue-600 group-hover:text-white group-hover:border-blue-600 transition-all duration-500 shadow-md transform group-hover:rotate-6">
                              <Eye :size="20" />
                           </button>
                        </td>
                     </tr>
                  </tbody>
               </table>
            </div>

          <!-- Enhanced Pagination Footer (Unified Style) -->
          <div class="px-12 py-8 border-t border-white/5 flex items-center justify-between">
            <div class="flex items-center gap-6">
              <p class="text-[12px] font-bold opacity-40 text-current">显示 {{ (currentPage - 1) * pageSize + 1 }} 至 {{ Math.min(currentPage * pageSize, filteredRecords.length) }} 条，共 {{ filteredRecords.length }} 条记录</p>
            </div>
            <div class="flex items-center gap-2">
                <button @click="currentPage > 1 && currentPage--" 
                        :disabled="currentPage === 1"
                        :class="['p-3 rounded-xl border transition-all', currentPage === 1 ? 'opacity-20 cursor-not-allowed border-white/5' : 'border-white/10 hover:bg-white/10 hover:text-white text-blue-600']">
                    <SkipBack :size="16" />
                </button>
                
                <div class="flex items-center gap-1.5 mx-2">
                    <template v-for="p in totalPages" :key="p">
                    <button v-if="Math.abs(p - currentPage) < 3 || p === 1 || p === totalPages"
                            @click="currentPage = p"
                            :class="['w-10 h-10 rounded-xl text-[12px] font-black transition-all border', 
                                currentPage === p ? 'bg-blue-600 border-blue-600 text-white shadow-lg shadow-blue-600/20' : 'border-black/5 hover:border-black/20 text-current opacity-40 hover:opacity-100']">
                        {{ p }}
                    </button>
                    <span v-else-if="(p === 2 && currentPage > 4) || (p === totalPages - 1 && currentPage < totalPages - 3)" class="text-white/20 px-1 text-[10px]">...</span>
                    </template>
                </div>

                <button @click="currentPage < totalPages && currentPage++"
                        :disabled="currentPage === totalPages"
                        :class="['p-3 rounded-xl border transition-all', currentPage === totalPages ? 'opacity-20 cursor-not-allowed border-white/5' : 'border-white/10 hover:bg-white/10 hover:text-white text-blue-600']">
                    <SkipForward :size="16" />
                </button>
            </div>
          </div>
         </div>
    </div>
  </div>

    <!-- Playback HUD View (Matching IndividualMonitor UI) -->
    <div v-if="isPlayingMode" :class="['fixed inset-0 z-[100] flex flex-col p-6 gap-6 overflow-hidden animate-fade-in font-sans transition-colors duration-700', themeClasses.bg]">
       <!-- HUD Header -->
       <header :class="['flex justify-between items-center backdrop-blur-xl p-2 px-8 rounded-3xl shadow-2xl border relative z-[100] group transition-all duration-700', 
           themeClasses.surface, 
           themeClasses.border,
           activeRecord && activeRecord.avgScore >= 95 ? 'border-emerald-500/20 shadow-emerald-500/10' : (activeRecord && activeRecord.avgScore < 75 ? 'border-red-500/20 shadow-red-500/10' : 'border-white/5')
       ]">
           <div :class="['absolute inset-0 bg-gradient-to-r opacity-10 group-hover:opacity-20 transition-opacity duration-700 pointer-events-none rounded-3xl',
              activeRecord && activeRecord.avgScore >= 95 ? 'from-emerald-500 to-transparent' : (activeRecord && activeRecord.avgScore < 75 ? 'from-red-500 to-transparent' : 'from-blue-500 to-transparent')
           ]" />
           
           <div class="flex items-center gap-6 relative z-10 w-[30%]">
              <button 
                 @click="stopPlayback"
                 class="w-10 h-10 flex items-center justify-center rounded-xl border border-white/10 hover:bg-white/5 transition-all group/back"
              >
                 <ArrowLeft :size="20" class="group-hover:-translate-x-1 transition-transform" />
              </button>
              <div class="flex flex-col">
                 <h2 class="text-xl font-black italic tracking-tighter uppercase flex items-center gap-3">
                    {{ activeRecord?.driver }}
                    <span :class="['text-[9px] font-black italic px-2 py-0.5 rounded-lg border uppercase tracking-widest',
                       activeRecord?.avgScore && activeRecord.avgScore >= 95 ? 'bg-emerald-500/10 text-emerald-500 border-emerald-500/20' : (activeRecord?.avgScore && activeRecord.avgScore < 75 ? 'bg-red-500/10 text-red-500 border-red-500/20' : 'bg-blue-600/10 text-blue-500 border-blue-600/20')
                    ]">历史档案</span>
                 </h2>
                 <p class="text-[9px] font-mono opacity-40 uppercase tracking-[0.2em] mt-1">{{ activeRecord?.plate }} | 行程 #{{ activeRecord?.id.split('-').pop() }}</p>
              </div>
           </div>
  
           <div class="absolute left-1/2 -translate-x-1/2 flex flex-col items-center">
              <span class="text-[9px] font-mono opacity-30 uppercase tracking-[0.4em] mb-0 ml-1">同步实况时间</span>
              <span class="text-4xl font-mono font-black text-blue-500 tabular-nums italic tracking-tighter">{{ currentPlaybackTime }}</span>
           </div>
  
           <div class="flex items-center gap-8 min-w-[30%] justify-end relative z-10">
              <div class="text-right">
                 <p class="text-[9px] font-black opacity-30 uppercase tracking-[0.2em]">录制期间索引</p>
                 <p class="text-[13px] font-mono font-bold">{{ activeRecord?.startTime.split(' ')[1] }} <span class="opacity-20 mx-1">→</span> {{ activeRecord?.endTime.split(' ')[1] }}</p>
              </div>
              
              <!-- Action Cluster -->
              <div class="flex items-center gap-2 bg-black/20 p-1 rounded-xl border border-white/5 backdrop-blur-md">
                 <button 
                   @click="isMuted = !isMuted"
                   class="w-9 h-9 flex items-center justify-center rounded-lg hover:bg-white/5 transition-all text-white/40 hover:text-white"
                 >
                   <VolumeX v-if="isMuted" class="w-4 h-4 text-red-400" />
                   <Volume2 v-else class="w-4 h-4" />
                 </button>
                 <button @click="downloadVideo" class="w-9 h-9 flex items-center justify-center rounded-lg hover:bg-white/5 transition-all text-white/40 hover:text-white">
                   <Download :size="16" />
                 </button>
              </div>
           </div>
       </header>

        <!-- HUD Content: [Left: Flexible Video | Right: 380px Info] -->
        <main class="flex-1 flex gap-6 overflow-hidden">
           <!-- Left: Big Video Field -->
           <section :class="['flex-1 p-2 rounded-[3.5rem] border border-white/10 relative overflow-hidden bg-black group transition-all duration-700', isFullscreen ? 'fixed inset-0 z-[200] rounded-none m-0 p-0 overflow-hidden' : '']">
              <div class="w-full h-full rounded-[3rem] overflow-hidden relative" :class="{ 'rounded-none shadow-none': isFullscreen }">
                 <template v-if="hasPlaybackVideo">
                    <video ref="playbackVideoRef" :src="activeRecord?.videoUrl" class="w-full h-full object-cover" playsinline preload="metadata" :muted="isMuted" @loadedmetadata="handleVideoLoadedMetadata" @timeupdate="handleVideoTimeUpdate" @play="handleVideoPlay" @pause="handleVideoPause" />
                 </template>
                 <template v-else>
                    <img :src="activeRecord?.thumbnail" class="w-full h-full object-cover opacity-60 grayscale group-hover:grayscale-0 transition-all duration-1000" />
                    <div class="absolute inset-0 flex items-center justify-center z-10">
                       <div class="px-6 py-4 rounded-2xl bg-black/65 border border-white/10 text-center backdrop-blur-xl">
                          <p class="text-sm font-bold text-white/90">未匹配到 VOD 回放地址</p>
                          <p class="mt-2 text-[11px] text-white/50">当前只拿到了历史记录，未拿到可播放视频链接</p>
                       </div>
                    </div>
                 </template>
                 
                 <!-- HUD Overlays -->
                 <div class="absolute inset-0 p-12 pointer-events-none flex flex-col justify-between z-20">
                    <div class="flex justify-between items-start">
                       <div class="hidden"></div>
 
                       <div class="flex items-center gap-4 pointer-events-auto">
                         <button @click="toggleFullscreen" class="w-12 h-12 rounded-2xl bg-black/40 border border-white/10 flex items-center justify-center hover:bg-white/15 transition-all">
                            <Maximize v-if="!isFullscreen" :size="20" />
                            <X v-else :size="20" />
                         </button>
                       </div>
                    </div>
 
                    <div class="flex justify-between items-end">
                       <div class="flex flex-col gap-4">
                       </div>
 
                       <div class="flex flex-col items-end gap-4 overflow-visible">
                         <Transition name="fade">
                           <div v-if="currentDetection" class="border-2 border-red-500/80 p-5 bg-black/80 backdrop-blur-3xl rounded-2xl shadow-[0_0_50px_rgba(239,68,68,0.3)] w-72 h-auto flex flex-col items-start text-left pointer-events-none border-r-8 relative overflow-hidden">
                             <div class="absolute top-0 left-0 w-full h-1 bg-red-500 animate-scan"></div>
                             <span class="text-[8px] text-red-500 font-black tracking-[0.2em] mb-1 uppercase italic bg-red-500/10 px-2 py-0.5 rounded-md">HIGH_RISK_ALERT</span>
                             <h2 class="text-3xl font-black tracking-tighter text-red-500 mb-4 leading-none">{{ currentDetection }}</h2>
                             <div class="w-full pt-3 border-t border-red-500/20 flex items-center justify-between">
                               <span class="text-[9px] text-red-500/70 font-black tracking-widest uppercase italic font-mono">Confidence: 94.2%</span>
                               <div class="flex gap-1.5">
                                  <div v-for="i in 3" :key="i" class="w-2 h-4 bg-red-500/30 rounded-sm" />
                               </div>
                             </div>
                           </div>
                         </Transition>
                       </div>
                    </div>
                 </div>

                <!-- Integrated Compact Video Controls -->
                <div class="absolute inset-x-12 bottom-12 z-30 transition-all duration-500 opacity-0 group-hover:opacity-100 flex justify-center pointer-events-none">
                   <div :class="['bg-[#0f172a]/95 backdrop-blur-3xl border border-white/10 rounded-[2.5rem] p-4 shadow-2xl flex items-center gap-6 pointer-events-auto', isFullscreen ? 'mb-12' : '']">
                      <!-- Play/Pause Controls -->
                      <div class="flex items-center gap-3">
                         <button @click.stop="resetPlayback" class="w-10 h-10 rounded-xl bg-white/5 border border-white/10 flex items-center justify-center hover:bg-white/10 transition-all text-white/60 hover:text-white" title="重置播放">
                            <RotateCcw :size="18" />
                         </button>
                         <button @click.stop="togglePlay" class="w-12 h-12 bg-white text-black rounded-2xl flex items-center justify-center hover:scale-105 active:scale-95 transition-all shadow-2xl shadow-indigo-500/20 relative group/play">
                            <div class="absolute inset-0 rounded-2xl bg-indigo-500 blur-lg opacity-0 group-hover/play:opacity-30 transition-opacity"></div>
                            <Play v-if="!isPlaying" :size="20" fill="currentColor" class="ml-1 relative z-10" />
                            <Pause v-else :size="20" fill="currentColor" class="relative z-10" />
                         </button>
                      </div>

                      <!-- Progress Slider -->
                      <div class="w-[400px] space-y-2">
                         <div class="flex justify-between items-center text-[9px] font-mono text-white/50 uppercase tracking-widest">
                            <span>{{ currentVideoTime }}</span>
                            <span>{{ currentVideoDuration }}</span>
                         </div>
                         <div @click="handleProgressBarClick" 
                            class="relative h-1.5 bg-white/10 rounded-full cursor-pointer group/progress overflow-visible">
                            <div class="absolute inset-y-0 left-0 bg-blue-500 rounded-full transition-all duration-300" :style="{ width: progress + '%' }"></div>
                            
                            <!-- Violation Markers on Slider -->
                            <div v-for="log in logs.filter(l => l.type !== 'info')" :key="log.id" 
                               class="absolute top-1/2 -translate-y-1/2 w-2 h-2 rounded-full hover:scale-150 transition-transform cursor-pointer z-20 -ml-1 border border-white/40"
                               :class="log.type === 'danger' ? 'bg-red-500 shadow-[0_0_12px_rgba(239,68,68,0.9)]' : 'bg-orange-500 shadow-[0_0_12px_rgba(249,115,22,0.7)]'"
                               :style="{ left: (( (log.time.split(':').map(Number).reduce((acc, v, i) => acc + v * Math.pow(60, 2-i), 0)) / (totalDurationSeconds || 1) ) * 100) + '%' }"
                               @click.stop="jumpToLog(log)"
                               :title="log.msg">
                            </div>

                            <div class="absolute inset-y-0 left-0 bg-white/10 group-hover/progress:w-full transition-all duration-700 pointer-events-none rounded-full"></div>
                         </div>
                      </div>

                      <!-- Speed Selector (Compact) -->
                      <div class="flex bg-black/40 p-1 rounded-xl border border-white/5">
                         <button v-for="s in [1, 2, 8, 16]" :key="s" @click.stop="playbackSpeed = s" :class="['px-4 py-2 text-[11px] font-black rounded-lg transition-all min-w-[42px]', playbackSpeed === s ? 'bg-indigo-600 text-white shadow-lg shadow-indigo-600/40 opacity-100' : 'text-white/40 hover:text-white']">
                           {{ s }}X
                         </button>
                      </div>
                   </div>
                </div>

                <!-- Scanline Layer -->
                <div class="absolute inset-0 pointer-events-none opacity-20 bg-[linear-gradient(rgba(18,16,16,0)_50%,rgba(0,0,0,0.25)_50%),linear-gradient(90deg,rgba(255,0,0,0.06),rgba(0,255,0,0.02),rgba(0,0,255,0.06))] bg-[length:100%_4px,4px_100%] z-40"></div>
             </div>
          </section>

          <!-- Right: Info & Violations -->
          <aside class="w-[380px] flex flex-col gap-6">
             <!-- Score Card -->
             <div :class="['p-8 rounded-[3rem] border flex flex-col relative overflow-hidden group', themeClasses.surface, themeClasses.border]">
                <div class="relative z-10 flex items-center justify-between">
                   <div class="flex items-center gap-3">
                      <span class="text-[10px] font-black opacity-30 uppercase tracking-[0.2em]">行程综合评分</span>
                   </div>
                   
                   <div class="flex items-baseline gap-2">
                      <span :class="['text-5xl font-black font-mono italic tracking-tighter', 
                         activeRecord!.avgScore >= 90 ? 'text-emerald-500' : (activeRecord!.avgScore >= 70 ? 'text-orange-500' : 'text-red-500')
                      ]">{{ activeRecord?.avgScore }}</span>
                      <span class="text-[10px] font-black opacity-20 uppercase tracking-widest italic">分</span>
                   </div>
                </div>
             </div>

             <!-- Violations History -->
             <div :class="['flex-1 p-6 rounded-[3rem] border flex flex-col overflow-hidden', themeClasses.surface, themeClasses.border]">
                <div class="px-4 py-4 border-b border-white/5 flex justify-between items-center mb-6">
                   <div class="flex items-center gap-3">
                      <div class="w-2.5 h-2.5 rounded-full bg-red-500 animate-ping" />
                      <h3 :class="['text-[11px] font-black uppercase tracking-[0.2em]', themeClasses.text]">行驶行为历史日志</h3>
                   </div>
                   <span class="text-[9px] font-mono opacity-20 tracking-widest">{{ logs.filter(l => l.type !== 'info').length }} 项记录</span>
                </div>
                
                <div class="flex-1 overflow-y-auto no-scrollbar space-y-3 px-2 pb-10">
                   <div v-for="log in logs.filter(l => l.type !== 'info')" :key="log.id" 
                      class="p-4 bg-white/5 rounded-2xl border border-white/10 group hover:bg-white/15 transition-all cursor-pointer"
                      @click="jumpToLog(log)">
                      <div class="flex justify-between items-start mb-2">
                         <span class="text-[9px] font-mono opacity-40">{{ log.time }}</span>
                         <div :class="['px-2 py-0.5 rounded-md text-[7px] font-black uppercase tracking-widest shadow-sm', 
                            log.type === 'danger' ? 'bg-red-500 text-white shadow-red-500/20' : 'bg-orange-500 text-white shadow-orange-500/20']">
                            {{ log.type === 'danger' ? '严重违规' : '轻微违规' }}
                         </div>
                      </div>
                      <p :class="['text-[11px] font-bold leading-relaxed transition-all group-hover:px-1', 
                         log.type === 'danger' ? 'text-red-400' : 'text-orange-400']">{{ log.msg }}</p>
                   </div>
                   <div v-if="logs.filter(l => l.type !== 'info').length === 0" class="h-full flex flex-col items-center justify-center text-slate-800 gap-4 opacity-30 mt-10">
                      <ShieldAlert :size="32" class="animate-pulse" />
                      <p class="text-[9px] font-black uppercase tracking-[0.4em]">暂无违规记录</p>
                   </div>
                </div>
             </div>
          </aside>
       </main>
    </div>

     <!-- Enhanced Zoom Modal (History Version) -->
     <Transition name="fade">
        <div v-if="isZoomed" class="fixed inset-0 z-[200] bg-[#020617]/98 backdrop-blur-3xl flex items-center justify-center p-12" @click="isZoomed = false">
          <button class="absolute top-10 right-10 w-14 h-14 flex items-center justify-center bg-white/5 hover:bg-white/10 rounded-2xl text-white/40 border border-white/10 transition-all z-50">
            <X class="w-6 h-6" />
          </button>
          
          <div class="w-full max-w-7xl aspect-video bg-black rounded-[3rem] overflow-hidden border border-white/10 shadow-[0_0_100px_rgba(0,0,0,0.8)] relative" @click.stop>
            <template v-if="hasPlaybackVideo">
              <video ref="zoomVideoRef" :src="activeRecord?.videoUrl" class="w-full h-full object-contain" playsinline preload="metadata" :muted="isMuted" @loadedmetadata="handleVideoLoadedMetadata" @timeupdate="handleVideoTimeUpdate" @play="handleVideoPlay" @pause="handleVideoPause" />
            </template>
            <template v-else>
              <img :src="activeRecord?.thumbnail" class="w-full h-full object-contain" />
            </template>
            
            <div class="absolute inset-x-12 bottom-12 flex flex-col gap-4 pointer-events-none z-40">
               <Transition name="fade">
                 <div v-if="currentDetection" class="border-2 border-red-500 p-6 bg-black/80 backdrop-blur-3xl rounded-3xl shadow-[0_0_50px_rgba(239,68,68,0.3)] w-72 h-auto flex flex-col items-start border-l-8">
                    <span class="text-[10px] text-red-500 font-black tracking-widest mb-1 uppercase">驾驶违规警告 (历史档案)</span>
                    <h2 class="text-4xl font-black tracking-tighter text-red-500 mb-4 leading-none">{{ currentDetection }}</h2>
                    <div class="w-full pt-4 border-t border-red-500/20">
                       <span class="text-[10px] text-red-500/70 font-bold uppercase tracking-widest font-mono">Archive Confidence: 94.2%</span>
                    </div>
                 </div>
               </Transition>
               <div class="bg-black/60 backdrop-blur-xl border border-white/10 px-8 py-4 rounded-3xl w-fit">
                  <span class="text-xs font-mono text-blue-500 uppercase tracking-[0.3em] font-black italic">{{ activeRecord?.driver }} / {{ activeRecord?.plate }} 行程编号 #{{ activeRecord?.id.split('-').pop() }} (全屏回放)</span>
               </div>
            </div>
          </div>
        </div>
     </Transition>
  </div>
</template>

<style scoped>
.font-display { font-family: 'Instrument Serif', serif; }
.animate-fade-rise { animation: fade-rise 0.8s cubic-bezier(0.23, 1, 0.32, 1) both; }
@keyframes fade-rise { from { opacity: 0; transform: translateY(15px); } to { opacity: 1; transform: translateY(0); } }
.ls-1 { letter-spacing: 0.1em; }

select {
  -webkit-appearance: none;
  background-image: url("data:image/svg+xml;charset=UTF-8,%3csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none' stroke='white' stroke-width='2' stroke-linecap='round' stroke-linejoin='round'%3e%3cpolyline points='6 9 12 15 18 9'%3e%3c/polyline%3e%3c/svg%3e");
  background-repeat: no-repeat;
  background-position: right 1.25rem center;
  background-size: 1rem;
  padding-right: 3rem;
}
.no-scrollbar::-webkit-scrollbar { display: none; }
</style>
