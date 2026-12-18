<script setup lang="ts">
import { ref, computed, watch, nextTick, onUnmounted, onMounted } from 'vue';
import { 
  User, Users, Search, Mail, Phone, MapPin, 
  ShieldCheck, AlertCircle, TrendingUp, TrendingDown,
  Calendar, Award, Briefcase, FileText, ChevronRight,
  MoreVertical, Star, ShieldAlert, CheckCircle2,
  AlertTriangle, CreditCard, Clock, Activity,
  Download, Printer, Share2, Plus, Edit3, Trash2,
  SkipBack, SkipForward, ChevronDown
} from 'lucide-vue-next';
import * as echarts from 'echarts';
import { useTheme } from '../../composables/useTheme';
import { createDriver, deleteDriver as deleteDriverApi, fetchDriverDetail, fetchDrivers, updateDriver, updateDriverStatus, type DriverProfile as ApiDriverProfile } from '../../api/driver';
import { fetchMonthlyReports, fetchMonthlyReportDetail } from '../../api/monthly-report';

const props = defineProps<{
  activeSubTab: string;
}>();

const emit = defineEmits(['update:activeSubTab']);

const { themeClasses, currentTheme } = useTheme();

// --- Types ---
interface DriverDocument {
  name: string;
  uploaded: boolean;
}

interface DriverViolation {
  id: string;
  time: string;
  type: string;
  riskLevel: '高风险' | '中风险' | '低风险';
}

interface Driver {
  id: string;
  name: string;
  employeeId: string;
  avatar: string;
  phone: string;
  email: string;
  entryDate: string;
  status: 'active' | 'suspended' | 'on-leave';
  enabled: boolean;
  isOnline: boolean;
  vehiclePlate: string;
  score: number;
  safetyRating: number;
  tags: string[];
  password: string;
  licenseType: string;
  lastMedicalCheck: string;
  lastLogin: string;
  totalTrips: number;
  totalViolations: number;
  gender: string;
  age: number;
  address: string;
  violations: DriverViolation[];
  docs: DriverDocument[];
  monthlyReports: string[];
}

const toStatus = (totalViolations: number): Driver['status'] => {
  if (totalViolations >= 10) return 'suspended';
  if (totalViolations >= 6) return 'on-leave';
  return 'active';
};

const toScore = (totalViolations: number) => Math.max(60, 100 - totalViolations * 4);
const toSafetyRating = (score: number) => Number(Math.min(5, Math.max(3, score / 20)).toFixed(1));
const defaultLastMedicalCheck = '2026-03-01';
const defaultLastLogin = '-';

const defaultDocs: DriverDocument[] = [
  { name: '身份证正面', uploaded: false },
  { name: '身份证反面', uploaded: false },
  { name: '驾驶员正页', uploaded: false },
  { name: '驾驶员副页', uploaded: false },
  { name: '健康证明', uploaded: false },
  { name: '岗位合约', uploaded: false }
];

const mapDriver = (item: ApiDriverProfile): Driver => ({
  id: String(item.id),
  name: item.name,
  employeeId: item.employeeId,
  avatar: item.avatar || 'https://api.dicebear.com/7.x/avataaars/svg?seed=placeholder',
  phone: item.phone,
  email: item.email,
  entryDate: item.entryDate,
  status: item.enabled ? toStatus(item.totalViolations) : 'suspended',
  enabled: item.enabled,
  isOnline: item.isOnline,
  vehiclePlate: item.vehiclePlate,
  score: toScore(item.totalViolations),
  safetyRating: toSafetyRating(toScore(item.totalViolations)),
  tags: item.tags?.length ? item.tags : ['待完善档案'],
  password: item.password || '',
  licenseType: item.licenseType,
  lastMedicalCheck: defaultLastMedicalCheck,
  lastLogin: item.lastLogin || defaultLastLogin,
  totalTrips: item.totalTrips,
  totalViolations: item.totalViolations,
  gender: item.gender,
  age: item.age,
  address: item.address,
  violations: item.violations ?? [],
  docs: item.docs?.length ? item.docs : defaultDocs,
  monthlyReports: item.monthlyReports ?? [],
});

// --- Data ---
const drivers = ref<Driver[]>([]);
const listLoading = ref(false);

const loadDriverList = async () => {
  listLoading.value = true;
  try {
    const data = await fetchDrivers({
      keyword: searchText.value || undefined,
      licenseType: licenseFilter.value === 'all' ? undefined : licenseFilter.value,
      page: currentPage.value,
      pageSize: pageSize.value,
    });
    drivers.value = data.list.map(mapDriver);
  } finally {
    listLoading.value = false;
  }
};

// --- State ---
const searchText = ref('');
const licenseFilter = ref('all');
const currentPage = ref(1);
const pageSize = ref(10);
const selectedDriverId = ref<string | null>(null);
const showDetail = ref(false);
const activeTab = ref<'info' | 'violations' | 'radar' | 'docs'>('info');
const selectedMonth = ref<string | null>(null);
const isEditing = ref(false);
const isAdding = ref(false);
const editForm = ref<Partial<Driver>>({});
const showReportView = ref(false);
const activeReportMonth = ref('');
const activeReportDetail = ref<any | null>(null);
const newDriverDraftId = ref<string | null>(null);

const avatarInput = ref<HTMLInputElement | null>(null);
const docInput = ref<HTMLInputElement | null>(null);
const currentDocTarget = ref('');

const handleAvatarClick = () => {
  if (isEditing.value || isAdding.value) {
    avatarInput.value?.click();
  }
};

const onAvatarFileChange = (e: Event) => {
  const file = (e.target as HTMLInputElement).files?.[0];
  if (file) {
    const reader = new FileReader();
    reader.onload = (event) => {
      editForm.value.avatar = event.target?.result as string;
    };
    reader.readAsDataURL(file);
  }
};

const onDocUpload = (docName: string) => {
  currentDocTarget.value = docName;
  docInput.value?.click();
};

const onDocFileChange = (e: Event) => {
  const file = (e.target as HTMLInputElement).files?.[0];
  if (file) {
    alert(`文件 "${file.name}" 已上传至 "${currentDocTarget.value}"`);
  }
};

const viewMonthlyReport = async (month: string) => {
  if (!selectedDriver.value) return;
  const reports = await fetchMonthlyReports({ driverId: Number(selectedDriver.value.id), page: 1, pageSize: 100 });
  const target = (reports.list || []).find((item: any) => item.reportMonth === month);
  if (!target) {
    alert('未找到对应月报');
    return;
  }
  const detail = await fetchMonthlyReportDetail(target.id);
  activeReportMonth.value = month;
  activeReportDetail.value = detail;
  showReportView.value = true;
};

// --- Delete confirmation state ---
const showDeleteConfirm = ref(false);
const driverToDelete = ref<string | null>(null);

// --- Analytics refs ---
const trendsChartRef = ref<HTMLElement | null>(null);
const licenseTypeChartRef = ref<HTMLElement | null>(null);
let trendsChart: echarts.ECharts | null = null;
let licenseTypeChart: echarts.ECharts | null = null;

const safetyChartRef = ref<HTMLElement | null>(null);
let safetyChart: echarts.ECharts | null = null;

const selectedDriver = computed(() => 
  drivers.value.find(d => d.id === selectedDriverId.value) || null
);

const analyticsStats = computed(() => ({
  total: drivers.value.length,
  monthlyNew: drivers.value.filter(d => {
    if (!d.entryDate) return false;
    const now = new Date();
    const monthKey = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`;
    return String(d.entryDate).startsWith(monthKey);
  }).length,
  licenseTypes: new Set(drivers.value.map(d => d.licenseType).filter(Boolean)).size,
  activeRate: drivers.value.length ? ((drivers.value.filter(d => d.isOnline).length / drivers.value.length) * 100).toFixed(1) : '0.0',
}));

const genderSeries = computed(() => ({
  total: drivers.value.map((_, idx) => idx + 1),
  male: drivers.value.reduce<number[]>((acc, driver) => {
    const last = acc.length ? acc[acc.length - 1] : 0;
    acc.push(last + (driver.gender === '男' ? 1 : 0));
    return acc;
  }, []),
  female: drivers.value.reduce<number[]>((acc, driver) => {
    const last = acc.length ? acc[acc.length - 1] : 0;
    acc.push(last + (driver.gender === '女' ? 1 : 0));
    return acc;
  }, []),
}));

const licensePieData = computed(() => {
  const bucket = new Map<string, number>();
  drivers.value.forEach((driver) => {
    bucket.set(driver.licenseType || '未知', (bucket.get(driver.licenseType || '未知') || 0) + 1);
  });
  return Array.from(bucket.entries()).map(([name, value]) => ({ name, value }));
});

const safetyTrendData = computed(() => {
  const list = [...drivers.value].sort((a, b) => (a.entryDate || '').localeCompare(b.entryDate || ''));
  return {
    years: list.map((item) => String(item.entryDate || '-').slice(0, 4) || '-'),
    violations: list.map((item) => item.totalViolations),
    scores: list.map((item) => item.score),
  };
});

const filteredDrivers = computed(() => drivers.value);

const totalPages = computed(() => Math.max(1, Math.ceil(filteredDrivers.value.length / pageSize.value)));
const paginatedDrivers = computed(() => filteredDrivers.value);

// --- Password Masking ---
const maskPassword = (pwd: string) => {
  if (!pwd) return '******';
  if (pwd.length <= 4) return '****';
  return pwd[0] + '****' + pwd[pwd.length - 1];
};

// --- Handlers ---
const exportDrivers = () => {
  // Logic to export drivers
  alert('驾驶员档案全量数据已准备导出...');
};
const openDetail = async (id: string) => {
  const detail = await fetchDriverDetail(Number(id));
  const mapped = mapDriver(detail);
  const index = drivers.value.findIndex(d => d.id === id);
  if (index !== -1) {
    drivers.value[index] = mapped;
  }
  selectedDriverId.value = id;
  showDetail.value = true;
  activeTab.value = 'info';
  isEditing.value = false;
  isAdding.value = false;
};

const closeDetail = () => {
  showReportView.value = false;
  activeReportDetail.value = null;
  selectedMonth.value = null;
  showDetail.value = false;
};

const startEditing = () => {
  if (selectedDriver.value) {
    editForm.value = { ...selectedDriver.value };
    isEditing.value = true;
  }
};

const startAdding = () => {
  const draftId = Date.now().toString();
  const draftDriver: Driver = {
    id: draftId,
    name: '新驾驶员',
    employeeId: 'EMP' + Math.floor(Math.random() * 10000),
    avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=placeholder',
    phone: '',
    email: '',
    entryDate: new Date().toISOString().split('T')[0],
    status: 'active',
    enabled: true,
    isOnline: false,
    vehiclePlate: '',
    score: 100,
    safetyRating: 5.0,
    tags: ['待审核'],
    password: Array.from(crypto.getRandomValues(new Uint8Array(10)), n => n.toString(16).padStart(2, '0')).join(''),
    licenseType: 'C1',
    lastMedicalCheck: '-',
    lastLogin: '-',
    totalTrips: 0,
    totalViolations: 0,
    gender: '男',
    age: 20,
    address: '',
    violations: [],
    docs: defaultDocs,
    monthlyReports: []
  };

  drivers.value.unshift(draftDriver);
  newDriverDraftId.value = draftId;
  selectedDriverId.value = draftId;
  isAdding.value = true;
  editForm.value = { ...draftDriver };
  showDetail.value = true;
  activeTab.value = 'info';
};

const saveDriver = async () => {
  const payload = {
    createdBy: 1,
    name: editForm.value.name,
    employeeId: editForm.value.employeeId,
    idCardNo: 'DEMO-' + editForm.value.employeeId,
    licenseNo: editForm.value.employeeId,
    licenseType: editForm.value.licenseType,
    gender: editForm.value.gender === '女' ? 2 : 1,
    birthDate: '1990-01-01',
    address: editForm.value.address,
    emergencyContact: '家属',
    emergencyPhone: editForm.value.phone,
    hireDate: editForm.value.entryDate,
    photoUrl: editForm.value.avatar,
    status: editForm.value.status === 'suspended' ? 0 : editForm.value.status === 'on-leave' ? 2 : 1,
    lastMedicalCheck: editForm.value.lastMedicalCheck === '-' ? null : editForm.value.lastMedicalCheck,
    email: editForm.value.email,
    phone: editForm.value.phone,
    avatarUrl: editForm.value.avatar,
    password: editForm.value.password || ''
  };
  if (isAdding.value) {
    const result = await createDriver(payload);
    newDriverDraftId.value = null;
    await loadDriverList();
    selectedDriverId.value = String(result.id);
    const detail = await fetchDriverDetail(result.id);
    const mapped = mapDriver(detail);
    const index = drivers.value.findIndex(d => d.id === String(result.id));
    if (index !== -1) {
      drivers.value[index] = mapped;
    }
  } else if (isEditing.value && editForm.value.id) {
    await updateDriver(Number(editForm.value.id), payload);
    await loadDriverList();
    selectedDriverId.value = String(editForm.value.id);
  }
  isEditing.value = false;
  isAdding.value = false;
};

const cancelEdit = () => {
  if (isAdding.value) {
    if (newDriverDraftId.value) {
      drivers.value = drivers.value.filter(d => d.id !== newDriverDraftId.value);
      newDriverDraftId.value = null;
    }
    showDetail.value = false;
    selectedDriverId.value = null;
    isAdding.value = false;
    editForm.value = {};
  } else {
    isEditing.value = false;
  }
};

watch(showDetail, (isOpen) => {
  if (!isOpen) {
    showReportView.value = false;
    selectedMonth.value = null;
  }
  if (!isOpen && isAdding.value && newDriverDraftId.value) {
    drivers.value = drivers.value.filter(d => d.id !== newDriverDraftId.value);
    newDriverDraftId.value = null;
    selectedDriverId.value = null;
    isAdding.value = false;
    editForm.value = {};
  }
});

const confirmDelete = (id: string) => {
  driverToDelete.value = id;
  showDeleteConfirm.value = true;
};

const deleteDriver = async () => {
  if (driverToDelete.value) {
    await deleteDriverApi(Number(driverToDelete.value));
    await loadDriverList();
    showDeleteConfirm.value = false;
    driverToDelete.value = null;
  }
};

const getStatusColor = (status: Driver['status']) => {
  switch (status) {
    case 'active': return 'text-emerald-500 bg-emerald-500/10 border-emerald-500/20';
    case 'suspended': return 'text-red-500 bg-red-500/10 border-red-500/20';
    case 'on-leave': return 'text-amber-500 bg-amber-500/10 border-amber-500/20';
    default: return 'text-slate-500 bg-slate-500/10 border-slate-500/20';
  }
};

const getStatusLabel = (status: Driver['status']) => {
  switch (status) {
    case 'active': return '启用';
    case 'suspended': return '禁用';
    case 'on-leave': return '请假';
    default: return '未知';
  }
};

const getScoreColor = (score: number) => {
  if (score >= 90) return 'text-emerald-500';
  if (score >= 80) return 'text-blue-500';
  if (score >= 60) return 'text-amber-500';
  return 'text-red-500';
};

// --- ECharts Logic ---
const initAnalyticsCharts = () => {
  if (trendsChartRef.value) {
    if (trendsChart) trendsChart.dispose();
    trendsChart = echarts.init(trendsChartRef.value);
    const isDark = currentTheme.value !== 'snow';
    trendsChart.setOption({
      tooltip: { trigger: 'axis' },
      legend: {
        data: ['总人数', '男性', '女性'],
        bottom: 0,
        textStyle: { color: isDark ? 'rgba(255,255,255,0.6)' : 'rgba(0,0,0,0.6)' }
      },
      grid: { left: '3%', right: '4%', bottom: '10%', containLabel: true },
      xAxis: { type: 'category', data: drivers.value.map((_, idx) => `驾驶员${idx + 1}`), axisLine: { lineStyle: { color: isDark ? 'rgba(255,255,255,0.1)' : 'rgba(0,0,0,0.1)' } } },
      yAxis: { type: 'value', splitLine: { lineStyle: { color: isDark ? 'rgba(255,255,255,0.05)' : 'rgba(0,0,0,0.05)' } } },
      series: [
        {
          name: '总人数',
          type: 'line',
          smooth: true,
          data: genderSeries.value.total,
          itemStyle: { color: '#3b82f6' },
          lineStyle: { width: 4 }
        },
        {
          name: '男性',
          type: 'line',
          smooth: true,
          data: genderSeries.value.male,
          itemStyle: { color: '#60a5fa' },
          lineStyle: { width: 2, type: 'dashed' }
        },
        {
          name: '女性',
          type: 'line',
          smooth: true,
          data: genderSeries.value.female,
          itemStyle: { color: '#ec4899' },
          lineStyle: { width: 2, type: 'dashed' }
        }
      ]
    });
  }

  if (licenseTypeChartRef.value) {
    if (licenseTypeChart) licenseTypeChart.dispose();
    licenseTypeChart = echarts.init(licenseTypeChartRef.value);
    licenseTypeChart.setOption({
      tooltip: { trigger: 'item' },
      series: [{
        name: '准驾车型',
        type: 'pie',
        radius: '70%',
        data: licensePieData.value.length ? licensePieData.value : [{ value: 1, name: '暂无数据' }],
        label: { show: true, formatter: '{b}: {d}%' },
        color: ['#3b82f6', '#10b981', '#f59e0b', '#ef4444']
      }]
    });
  }
};

const showStatusError = (error: unknown) => {
  window.alert(error instanceof Error ? error.message : '账号状态更新失败');
};
const toggleStatus = async (id: string) => {
  const index = drivers.value.findIndex(d => d.id === id);
  if (index === -1) return;
  const current = drivers.value[index];
  const nextEnabled = !current.enabled;
  await updateDriverStatus(Number(id), nextEnabled);
  const nextStatus = nextEnabled ? toStatus(current.totalViolations) : 'suspended';
  drivers.value[index] = { ...current, enabled: nextEnabled, status: nextStatus, isOnline: nextEnabled ? current.isOnline : false };
  if (selectedDriverId.value === id) {
    selectedDriverId.value = null;
    await nextTick();
    selectedDriverId.value = id;
  }
};

const initSafetyChart = () => {
  if (!safetyChartRef.value) return;
  if (safetyChart) safetyChart.dispose();
  
  safetyChart = echarts.init(safetyChartRef.value);
  const isDark = currentTheme.value !== 'snow';
  
  const years = safetyTrendData.value.years.length ? safetyTrendData.value.years : ['-'];
  const violations = safetyTrendData.value.violations.length ? safetyTrendData.value.violations : [0];
  const scores = safetyTrendData.value.scores.length ? safetyTrendData.value.scores : [0];

  const option = {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'cross' }
    },
    legend: {
      data: ['违规数', '安全评分'],
      bottom: 0,
      textStyle: { color: isDark ? 'rgba(255,255,255,0.6)' : 'rgba(0,0,0,0.6)' }
    },
    grid: {
      left: '3%',
      right: '4%',
      bottom: '15%',
      containLabel: true
    },
    xAxis: {
      type: 'category',
      data: years,
      axisLine: { lineStyle: { color: isDark ? 'rgba(255,255,255,0.1)' : 'rgba(0,0,0,0.1)' } }
    },
    yAxis: [
      {
        type: 'value',
        name: '违规数',
        min: 0,
        max: 15,
        splitLine: { lineStyle: { color: isDark ? 'rgba(255,255,255,0.05)' : 'rgba(0,0,0,0.05)' } }
      },
      {
        type: 'value',
        name: '评分',
        min: 0,
        max: 100,
        splitLine: { show: false }
      }
    ],
    series: [
      {
        name: '违规数',
        type: 'line',
        smooth: true,
        data: violations,
        itemStyle: { color: '#ef4444' },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(239, 68, 68, 0.2)' },
            { offset: 1, color: 'rgba(239, 68, 68, 0)' }
          ])
        }
      },
      {
        name: '安全评分',
        type: 'line',
        yAxisIndex: 1,
        smooth: true,
        data: scores,
        itemStyle: { color: '#3b82f6' },
        lineStyle: { width: 3 }
      }
    ]
  };
  
  safetyChart.setOption(option);
};

watch([searchText, licenseFilter, currentPage, pageSize], () => {
  loadDriverList().catch(() => undefined);
});

watch([activeTab, showDetail, () => props.activeSubTab], async () => {
  if (showDetail.value && activeTab.value === 'radar') {
    await nextTick();
    setTimeout(initSafetyChart, 100);
  }
  if (props.activeSubTab === 'all-drivers') {
    await nextTick();
    setTimeout(initAnalyticsCharts, 100);
  }
});

onMounted(async () => {
  await loadDriverList();
  if (props.activeSubTab === 'all-drivers') {
    await nextTick();
    setTimeout(initAnalyticsCharts, 100);
  }
});

onUnmounted(() => {
  safetyChart?.dispose();
  trendsChart?.dispose();
  licenseTypeChart?.dispose();
});

</script>

<template>
  <div class="h-full flex flex-col space-y-8 animate-fade-rise">
    
    <!-- Analysis View (Global Archives) -->
    <div v-if="activeSubTab === 'all-drivers'" class="flex-1 flex flex-col gap-8 animate-fade-in">
       <!-- Stats Grid -->
       <div class="grid grid-cols-1 md:grid-cols-4 gap-6">
          <div v-for="stat in [
            { label: '总驾驶员人数', value: analyticsStats.total, unit: '人', icon: User, color: 'text-blue-500' },
            { label: '本月新增人数', value: analyticsStats.monthlyNew, unit: '人', icon: Plus, color: 'text-emerald-500' },
            { label: '准驾车型数', value: analyticsStats.licenseTypes, unit: '种', icon: Activity, color: 'text-amber-500' },
            { label: '活跃运行占比', value: analyticsStats.activeRate, unit: '%', icon: TrendingUp, color: 'text-purple-500' }
          ]" :key="stat.label" :class="['pt-6 px-8 pb-8 rounded-3xl border shadow-sm relative overflow-hidden flex flex-col justify-between h-36 transition-all duration-500 hover:border-current group', themeClasses.surface, themeClasses.border]">
             <div class="relative z-10">
                <span class="text-[13px] font-black uppercase tracking-[0.1em] opacity-40">{{ stat.label }}</span>
                <div class="flex items-baseline gap-6 mt-4">
                   <div :class="['text-5xl font-black font-mono italic tracking-tight transition-transform group-hover:scale-105 duration-500', stat.color]">{{ stat.value }}</div>
                   <span class="text-base font-black opacity-30">{{ stat.unit }}</span>
                </div>
             </div>
             <!-- Decorative Background Pattern -->
             <div class="absolute -right-4 -bottom-4 opacity-[0.05] scale-150 rotate-12 transition-transform group-hover:rotate-0 duration-700" :class="stat.color">
                <component :is="stat.icon" :size="100" />
             </div>
          </div>
       </div>

       <!-- Charts Grid -->
       <div class="grid grid-cols-1 md:grid-cols-3 gap-8 flex-1 min-h-[500px]">
          <!-- Line Chart: Growth Trends -->
          <div :class="['md:col-span-2 p-10 rounded-[4rem] border shadow-sm flex flex-col', themeClasses.surface, themeClasses.border]">
             <div class="flex items-center justify-between mb-8">
                <h3 class="text-xl font-black tracking-tight">驾驶员人数增长趋势</h3>
                <div class="flex items-center gap-2 px-4 py-2 rounded-xl bg-black/5 text-[10px] font-black opacity-40">
                   <Clock :size="12" /> 近六个月数据
                </div>
             </div>
             <div ref="trendsChartRef" class="flex-1 w-full"></div>
          </div>

          <!-- Pie Chart Column -->
          <div :class="['p-10 rounded-[4rem] border shadow-sm flex flex-col', themeClasses.surface, themeClasses.border]">
             <h3 class="text-xl font-black tracking-tight mb-8">准驾车型构成</h3>
             <div ref="licenseTypeChartRef" class="flex-1 w-full"></div>
          </div>
       </div>
    </div>

    <!-- Management View (Driver Control) -->
    <template v-else>
    <!-- Search & Control Header (Mimicking Parameter Search Style) -->
<div :class="['p-2 rounded-[2.5rem] border shadow-2xl backdrop-blur-3xl transition-all', themeClasses.surface, themeClasses.border]">
       <div class="flex items-center gap-3">
          <!-- Main Search Group -->
          <div :class="['flex items-center gap-3 rounded-[2rem] px-6 py-3.5 border flex-1 group transition-all', 
             currentTheme === 'snow' ? 'bg-white border-slate-200 focus-within:ring-4 focus-within:ring-blue-500/10' : 'bg-black/10 border-white/5 focus-within:bg-blue-500/5 focus-within:border-blue-500/20']">
             <Search :size="18" class="opacity-20" />
             <input v-model="searchText" type="text" placeholder="搜索姓名、工号、车牌、手机号..." class="bg-transparent border-none text-[14px] font-bold flex-1 p-0 focus:ring-0 outline-none placeholder:opacity-20" />
          </div>

          <!-- License Filter Group -->
          <div :class="['flex items-center gap-2 rounded-[2rem] p-1 border h-full', 
             currentTheme === 'snow' ? 'bg-white border-slate-200' : 'bg-black/10 border-white/5']">
             <div class="flex items-center gap-2 px-5 py-2.5 hover:bg-blue-500/5 rounded-full transition-colors group">
                <Briefcase :size="16" class="opacity-30 group-hover:text-blue-500" />
                <select v-model="licenseFilter" class="bg-transparent border-none text-[13px] font-black p-0 focus:ring-0 outline-none cursor-pointer min-w-[120px] appearance-none text-center">
                   <option value="all">准驾车型 (全部)</option>
                   <option v-for="type in ['A1', 'A2', 'B1', 'B2', 'C1']" :key="type" :value="type">{{ type }}</option>
                </select>
             </div>
          </div>

          <!-- Small Online Stats -->
          <div :class="['px-6 py-3 rounded-[2rem] border flex items-center gap-3 shadow-sm', themeClasses.surface, themeClasses.border]">
             <div class="w-2.5 h-2.5 rounded-full bg-emerald-500 animate-pulse shadow-lg shadow-emerald-500/50"></div>
             <div>
                <p class="text-[9px] font-black opacity-30 uppercase tracking-[0.2em] leading-none mb-1">系统在线</p>
                <p class="text-xl font-mono font-black italic text-emerald-500 leading-none">{{ drivers.filter(d => d.isOnline).length }}</p>
             </div>
          </div>

          <!-- Action Buttons -->
          <div class="flex items-center gap-2 pr-2">
             <button @click="exportDrivers" :class="['p-4 rounded-full border transition-all text-blue-500', 
                currentTheme === 'snow' ? 'bg-slate-50 border-slate-200 hover:bg-white hover:border-blue-200' : 'bg-white/5 border-white/5 hover:bg-white/10']">
                <Download :size="20" />
             </button>
             <button @click="startAdding" class="px-8 py-3.5 bg-blue-600 text-white rounded-full font-black text-xs uppercase tracking-[0.2em] shadow-xl shadow-blue-600/20 hover:bg-blue-500 transition-all hover:scale-105 active:scale-95 outline-none flex items-center gap-2">
                <Plus :size="16" /> 新增驾驶员
             </button>
          </div>
       </div>
    </div>

    <!-- Management Table Area -->
    <div :class="['flex-1 rounded-[3.5rem] border overflow-hidden flex flex-col shadow-xl transition-all', themeClasses.surface, themeClasses.border]">
      <div class="flex-1 overflow-x-auto no-scrollbar">
        <table class="w-full text-left border-collapse">
          <thead>
            <tr class="bg-black/5 text-[11px] font-black uppercase tracking-widest opacity-40">
              <th class="px-8 py-8 text-center">状态识别</th>
              <th class="px-8 py-8 text-center">驾驶员档案</th>
              <th class="px-8 py-8 text-center">电话号码</th>
              <th class="px-8 py-8 text-center">当前驾车</th>
              <th class="px-8 py-8 text-center">准驾资格</th>
              <th class="px-8 py-8 text-center">当前状态</th>
              <th class="px-10 py-8 text-center">管控权限</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-black/5">
            <tr v-for="d in paginatedDrivers" :key="d.id" 
                :class="['group hover:bg-black/[0.02] transition-colors cursor-pointer', !d.enabled ? 'bg-black/[0.02] opacity-60' : '']" 
                @click="openDetail(d.id)">
              <!-- Status & ID -->
              <td class="px-8 py-7">
                <div class="flex items-center justify-center gap-4 text-current">
                  <div :class="['w-3 h-3 rounded-full', d.isOnline ? 'bg-emerald-500 animate-pulse shadow-lg shadow-emerald-500/50' : 'bg-slate-300']"></div>
                  <span class="text-[10px] font-mono font-bold opacity-30 group-hover:opacity-100 transition-opacity whitespace-nowrap">#{{ d.employeeId }}</span>
                </div>
              </td>
              
              <!-- Profile -->
              <td class="px-8 py-7 text-center">
                <div class="flex items-center justify-center gap-5 text-current">
                  <div class="w-14 h-14 rounded-2xl overflow-hidden bg-black/10 border border-black/5 shrink-0 shadow-lg shadow-black/5 group-hover:scale-105 transition-transform">
                    <img :src="d.avatar" class="w-full h-full object-cover" />
                  </div>
                  <div class="text-left">
                    <h4 class="text-base font-black group-hover:text-blue-600 transition-colors">{{ d.name }}</h4>
                    <p class="text-[10px] opacity-40 font-bold uppercase tracking-widest mt-1">{{ d.employeeId }}</p>
                  </div>
                </div>
              </td>

              <!-- Phone -->
              <td class="px-8 py-7 text-center">
                <span class="text-sm font-black font-mono opacity-60 tracking-tighter text-current">{{ d.phone }}</span>
              </td>

              <!-- Vehicle -->
              <td class="px-8 py-7 text-center">
                <div class="inline-flex items-center px-4 py-2 rounded-xl bg-blue-600/5 border border-blue-600/10 text-blue-600 gap-3">
                   <CreditCard :size="14" />
                   <span class="text-xs font-mono font-black italic">{{ d.vehiclePlate }}</span>
                </div>
              </td>

              <!-- License -->
              <td class="px-8 py-7 text-center">
                <span class="px-4 py-1.5 rounded-xl bg-black/5 text-[11px] font-black italic uppercase tracking-widest text-current">{{ d.licenseType }}</span>
              </td>

              <!-- Status Toggle Column -->
              <td class="px-8 py-7 text-center">
                <button @click.stop="toggleStatus(d.id).catch(showStatusError)" 
                  :class="['px-6 py-2 rounded-xl text-[11px] font-black border transition-all hover:scale-105 active:scale-95 shadow-sm', 
                    d.enabled ? 'bg-emerald-500/10 text-emerald-600 border-emerald-500/20 hover:bg-rose-500/10 hover:text-rose-600 hover:border-rose-500' : 'bg-rose-500/5 text-rose-600 border-rose-500/10 hover:bg-emerald-500/10 hover:text-emerald-600 hover:border-emerald-500']">
                  {{ d.enabled ? '启用' : '禁用' }}
                </button>
              </td>

              <!-- Actions -->
              <td class="px-10 py-7 text-center" @click.stop>
                <div class="flex items-center justify-center gap-3 text-current">
                  <button @click="openDetail(d.id)" class="p-3.5 rounded-2xl bg-blue-500/10 text-blue-500 hover:bg-blue-500 hover:text-white transition-all shadow-lg shadow-blue-500/0 hover:shadow-blue-500/20">
                    <Edit3 :size="18" />
                  </button>
                  <button @click="confirmDelete(d.id)" class="p-3.5 rounded-2xl bg-red-500/10 text-red-500 hover:bg-red-500 hover:text-white transition-all">
                    <Trash2 :size="18" />
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- Pagination (Migrated Style from SecurityReports.vue - Neutral Theme) -->
      <div class="px-12 py-8 border-t border-black/5 flex items-center justify-between">
        <div class="flex items-center gap-6">
          <p class="text-[12px] font-bold opacity-40 text-current">显示 {{ (currentPage - 1) * pageSize + 1 }} 至 {{ Math.min(currentPage * pageSize, filteredDrivers.length) }} 条，共 {{ filteredDrivers.length }} 条记录</p>
        </div>
        <div class="flex items-center gap-2">
            <button @click="currentPage > 1 && currentPage--" 
                    :disabled="currentPage === 1"
                    :class="['p-3 rounded-xl border transition-all', currentPage === 1 ? 'opacity-20 cursor-not-allowed border-black/5' : 'border-black/10 hover:bg-black/5 text-blue-600']">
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
                <span v-else-if="(p === 2 && currentPage > 4) || (p === totalPages - 1 && currentPage < totalPages - 3)" class="opacity-20 px-1 text-[10px]">...</span>
                </template>
            <button @click="currentPage < totalPages && currentPage++"
                    :disabled="currentPage === totalPages"
                    :class="['p-3 rounded-xl border transition-all', currentPage === totalPages ? 'opacity-20 cursor-not-allowed border-black/5' : 'border-black/10 hover:bg-black/5 text-blue-600']">
                <SkipForward :size="16" />
            </button>
        </div>
      </div>
    </div>
    </div>
    </template>

    <!-- Redesigned Detail Overlay (Compact / Page Style) -->
    <div v-if="showDetail && (selectedDriver || isAdding)" :class="['fixed inset-0 z-50 flex flex-col animate-fade-in transition-colors duration-500', themeClasses.bg, themeClasses.text]">
      
      <!-- Hidden File Inputs -->
      <input type="file" ref="avatarInput" class="hidden" accept="image/*" @change="onAvatarFileChange" />
      <input type="file" ref="docInput" class="hidden" @change="onDocFileChange" />

      <!-- Minimalist Header -->
      <div :class="['h-24 border-b flex items-center justify-between px-12 backdrop-blur-xl z-50 transition-colors duration-500', themeClasses.surface, themeClasses.border]">
         <div class="flex items-center gap-6">
            <button @click="closeDetail" :class="['p-4 rounded-2xl transition-all', themeClasses.item, 'hover:bg-black/10']">
               <ChevronRight :size="24" class="rotate-180" />
            </button>
            <div class="flex items-center gap-4">
               <div class="relative group cursor-pointer" @click="handleAvatarClick">
                 <img :src="isEditing || isAdding ? editForm.avatar : selectedDriver?.avatar" class="w-12 h-12 rounded-xl object-cover transition-all group-hover:opacity-50" />
                 <div v-if="isEditing || isAdding" class="absolute inset-0 flex items-center justify-center opacity-0 group-hover:opacity-100 transition-all">
                   <Plus :size="16" class="text-white" />
                 </div>
               </div>
               <div>
                  <h2 class="text-xl font-black leading-none">{{ (isEditing || isAdding) ? editForm.name || '新驾驶员' : selectedDriver?.name }}</h2>
                  <p class="text-[10px] font-mono opacity-40 uppercase tracking-widest mt-1">驾驶员详情档案 // #{{ (isEditing || isAdding) ? editForm.employeeId : selectedDriver?.employeeId }}</p>
               </div>
            </div>
         </div>
         <div class="flex items-center gap-4">
            <template v-if="showReportView">
               <button @click="showReportView = false" :class="['px-8 py-3.5 rounded-2xl border transition-all font-black text-xs uppercase tracking-widest', themeClasses.border, themeClasses.item]">返回档案</button>
            </template>
            <template v-else-if="isEditing || isAdding">
               <button @click="saveDriver" class="px-8 py-3.5 bg-blue-600 text-white rounded-2xl font-black text-xs uppercase tracking-widest shadow-lg shadow-blue-600/20">保存</button>
               <button @click="cancelEdit" :class="['px-8 py-3.5 rounded-2xl border transition-all font-black text-xs uppercase tracking-widest', themeClasses.border, themeClasses.item]">取消</button>
            </template>
            <template v-else>
               <button @click="startEditing" class="px-8 py-3.5 bg-blue-600 text-white rounded-2xl font-black text-xs uppercase tracking-widest shadow-lg shadow-blue-600/20">编辑</button>
               <button :class="['p-4 rounded-2xl border transition-all', themeClasses.border, themeClasses.item, 'hover:scale-105 active:scale-95']">
                  <Share2 :size="20" />
               </button>
            </template>
         </div>
      </div>

      <!-- Main Content Area -->
      <div v-if="showReportView" :class="['flex-1 overflow-y-auto no-scrollbar py-12', currentTheme === 'snow' ? 'bg-[#fafafa]' : 'bg-black/40']">
         <div :class="['max-w-[1000px] min-w-[700px] mx-auto shadow-2xl border min-h-[1200px] p-24 relative overflow-hidden transition-all duration-700 animate-fade-in', 
                       currentTheme === 'snow' ? 'bg-white border-slate-200 text-slate-900' : 'bg-slate-900 border-white/10 text-slate-100']">
            <div class="space-y-12">
               <div :class="['flex justify-between items-start border-b pb-12 mb-12', currentTheme === 'snow' ? 'border-slate-100' : 'border-white/5']">
                  <div class="flex gap-10">
                     <img :src="selectedDriver?.avatar" :class="['w-32 h-32 rounded-2xl object-cover shadow-xl border-4', currentTheme === 'snow' ? 'border-slate-50' : 'border-white/5']" />
                     <div class="space-y-4 text-left">
                        <h1 :class="['text-4xl font-bold tracking-tight', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']">{{ selectedDriver?.name }}</h1>
                        <div class="flex flex-wrap gap-3">
                           <span class="px-3 py-1 rounded bg-slate-900 text-white text-[10px] font-mono font-black uppercase tracking-widest">{{ selectedDriver?.employeeId }}</span>
                           <span :class="['px-3 py-1 rounded text-[10px] font-black uppercase tracking-widest border', 
                                         currentTheme === 'snow' ? 'bg-emerald-50 text-emerald-700 border-emerald-100' : 'bg-emerald-500/10 text-emerald-400 border-emerald-500/20']">报告月份：{{ activeReportMonth }}</span>
                           <span :class="['px-3 py-1 rounded text-[10px] font-black uppercase tracking-widest border', 
                                         currentTheme === 'snow' ? 'bg-blue-50 text-blue-700 border-blue-100' : 'bg-blue-500/10 text-blue-400 border-blue-500/20']">得分：{{ selectedDriver?.score }}%</span>
                        </div>
                        <p class="text-[11px] font-medium opacity-40 font-mono italic text-left">REPORT GENERATED AT: 2026-04-27 10:00</p>
                     </div>
                  </div>
               </div>
               
               <div class="space-y-16 text-[15px] leading-relaxed">
                  <section class="text-left">
                     <h2 :class="['text-xl font-bold mb-8 flex items-center gap-3', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']"><span class="text-blue-500 font-mono italic">#</span> 深度驾驶行为审计</h2>
                     <p class="opacity-80 mb-8">{{ activeReportDetail?.reportSummary || '本月驾驶行为总体平稳，系统已结合行程、安全评分与违规记录生成审计摘要。' }}</p>
                     <div class="grid grid-cols-3 gap-6 text-center">
                        <div v-for="(val, key) in {
                          '平均安全分': activeReportDetail?.avgSessionScore ?? '-',
                          '违规总数': (activeReportDetail?.totalViolations ?? 0) + ' 次',
                          '报告月份': activeReportDetail?.reportMonth || activeReportMonth
                        }" :key="key"
                              :class="['p-6 rounded-2xl border flex flex-col items-center gap-2', currentTheme === 'snow' ? 'bg-slate-50 border-slate-100' : 'bg-white/5 border-white/5' ]">
                           <span class="text-[10px] font-black opacity-40 uppercase tracking-widest">{{ key }}</span>
                           <span :class="['text-xl font-mono font-bold', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']">{{ val }}</span>
                        </div>
                     </div>
                  </section>

                  <section class="text-left">
                     <h2 :class="['text-xl font-bold mb-8 flex items-center gap-3', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']"><span class="text-blue-500 font-mono italic">##</span> 月报正文</h2>
                     <div :class="['p-6 rounded-2xl border whitespace-pre-wrap leading-8', currentTheme === 'snow' ? 'bg-white border-slate-100' : 'bg-white/5 border-white/5']">{{ activeReportDetail?.reportMarkdown || '当前月报暂无正文内容。' }}</div>
                  </section>
                  
                  <section :class="['opacity-20 border-t pt-12 flex justify-between items-center text-[10px] font-mono text-left', currentTheme === 'snow' ? 'border-slate-100' : 'border-white/5']">
                     <span>© 2026 Vision Intelligence Safety Systems</span>
                     <span>DOCUMENT ID: {{ selectedDriver?.employeeId }}-{{ activeReportMonth }}-SEC</span>
                  </section>
               </div>
            </div>
         </div>
      </div>

      <!-- Main Content Area -->
      <div v-else class="flex-1 overflow-y-auto no-scrollbar">
         <div class="max-w-[1400px] mx-auto p-12">
            <div class="grid grid-cols-1 xl:grid-cols-4 gap-12">
               <!-- Left Sidebar: Profile Summary -->
               <div class="space-y-8 h-full flex flex-col">
                  <div :class="['p-10 rounded-[3.5rem] border shadow-sm relative overflow-hidden', themeClasses.surface, themeClasses.border]">
                     <!-- Avatar Large -->
                     <div class="w-full aspect-square rounded-[2.5rem] overflow-hidden mb-8 shadow-2xl relative z-10 group cursor-pointer" @click="handleAvatarClick">
                        <img :src="(isEditing || isAdding) ? editForm.avatar : selectedDriver?.avatar" class="w-full h-full object-cover group-hover:scale-110 transition-transform duration-700" />
                        <div v-if="isEditing || isAdding" class="absolute inset-0 bg-black/40 flex flex-col items-center justify-center opacity-0 group-hover:opacity-100 transition-all">
                           <p class="text-white text-[10px] font-black uppercase tracking-tighter">更换头像</p>
                        </div>
                     </div>
                     <div class="space-y-6 relative z-10 text-center">
                        <div class="flex items-center justify-between">
                           <span v-if="!isEditing && !isAdding" :class="['px-6 py-2 rounded-2xl text-[10px] font-black uppercase tracking-widest', getStatusColor(selectedDriver?.status || 'active')]">{{ getStatusLabel(selectedDriver?.status || 'active') }}</span>
                           <span v-else class="text-[10px] font-black opacity-30 uppercase">状态编辑中</span>
                           <span class="text-2xl font-mono font-black italic text-blue-500">{{ (isEditing || isAdding) ? editForm.score : selectedDriver?.score }}</span>
                        </div>
                        <div class="h-2 w-full bg-black/5 rounded-full overflow-hidden">
                           <div class="h-full bg-blue-500" :style="{ width: ((isEditing || isAdding) ? editForm.score : selectedDriver?.score) + '%' }"></div>
                        </div>
                        <div class="space-y-4">
                           <p class="text-xs font-black opacity-30 uppercase tracking-[0.2em] mb-2">认证标签</p>
                           <div class="flex flex-wrap gap-2 justify-center">
                              <template v-if="!isEditing && !isAdding">
                                <span v-for="tag in selectedDriver?.tags" :key="tag" class="px-4 py-2 rounded-xl bg-black/5 text-[10px] font-black uppercase">{{ tag }}</span>
                              </template>
                              <template v-else>
                                <span v-for="(tag, idx) in editForm.tags" :key="tag" @click="editForm.tags?.splice(idx, 1)" class="px-4 py-2 rounded-xl bg-blue-500/10 text-blue-500 text-[10px] font-black uppercase cursor-pointer hover:bg-red-500/10 hover:text-red-500 transition-colors">{{ tag }} ×</span>
                                <button v-if="(editForm.tags?.length || 0) < 4" @click="editForm.tags?.push(['安全标兵', '金牌驾驶员', '资深老兵', '优秀员工'][Math.floor(Math.random() * 4)])" class="px-4 py-2 rounded-xl border border-dashed border-blue-400/40 text-blue-400 text-[10px] font-black uppercase hover:bg-blue-400/5">+</button>
                              </template>
                           </div>
                        </div>
                     </div>
                  </div>

                  <!-- Quick Stats Column -->
                  <div :class="['p-10 rounded-[3.5rem] border bg-black/5 flex flex-col gap-8 flex-1 justify-center', themeClasses.border]">
                     <div v-for="stat in [
                        { label: '准驾等级', value: (isEditing || isAdding) ? editForm.licenseType : selectedDriver?.licenseType, icon: CreditCard, color: 'text-blue-500' },
                        { label: '车牌号', value: (isEditing || isAdding) ? editForm.vehiclePlate : selectedDriver?.vehiclePlate, icon: Briefcase, color: 'text-emerald-500' },
                        { label: '工号', value: (isEditing || isAdding) ? editForm.employeeId : selectedDriver?.employeeId, icon: ShieldCheck, color: 'text-amber-500' }
                     ]" :key="stat.label" class="flex items-center gap-4">
                        <div :class="['p-3 rounded-xl bg-current opacity-10', stat.color]">
                           <component :is="stat.icon" :size="16" />
                        </div>
                        <div>
                           <p class="text-[9px] font-black opacity-30 uppercase tracking-widest mb-0.5">{{ stat.label }}</p>
                           <p class="font-bold tracking-tight">{{ stat.value }}</p>
                        </div>
                     </div>
                  </div>
               </div>

               <!-- Right Content: Tabs & Multi-view -->
               <div class="xl:col-span-3 flex flex-col gap-8 h-full">
                  <!-- Navigation -->
                  <div :class="['p-2 rounded-[2.5rem] border shadow-sm flex items-center overflow-x-auto no-scrollbar', themeClasses.surface, themeClasses.border]">
                     <button v-for="tab in [
                        { id: 'info', label: '基础信息', icon: User },
                        { id: 'violations', label: '违规历史', icon: ShieldAlert },
                        { id: 'radar', label: '安全画像', icon: Activity },
                        { id: 'docs', label: '电子档案', icon: FileText }
                     ]" :key="tab.id" @click="activeTab = tab.id as any"
                     :class="['flex-1 whitespace-nowrap flex items-center justify-center gap-3 py-4 px-6 rounded-[1.8rem] text-xs font-black uppercase tracking-widest transition-all', activeTab === tab.id ? 'bg-blue-600 text-white shadow-xl shadow-blue-600/20' : 'opacity-40 hover:opacity-100 text-current']">
                        <component :is="tab.icon" :size="16" />
                        {{ tab.label }}
                     </button>
                  </div>

                  <!-- View Panes -->
                  <div :class="['p-10 rounded-[4rem] border flex-1 h-full min-h-[600px]', themeClasses.surface, themeClasses.border]">
                     <!-- 1. Basic Info -->
                     <div v-if="activeTab === 'info'" class="flex flex-col gap-12 animate-fade-in h-full">
                        <div v-if="isEditing || isAdding" class="grid grid-cols-1 md:grid-cols-2 gap-y-8 gap-x-12">
                           <div v-for="field in [
                              { key: 'name', label: '姓名', type: 'text', icon: User },
                              { key: 'gender', label: '性别', type: 'select', options: ['男', '女'], icon: Users },
                              { key: 'age', label: '年龄', type: 'number', icon: Calendar },
                              { key: 'entryDate', label: '入职日期', type: 'date', icon: Clock },
                              { key: 'email', label: '电子邮箱', type: 'email', icon: Mail },
                              { key: 'phone', label: '联系电话', type: 'text', icon: Phone },
                              { key: 'address', label: '家庭住址', type: 'text', icon: MapPin },
                              { key: 'licenseType', label: '准驾车型', type: 'select', options: ['A1', 'A2', 'B1', 'B2', 'C1'], icon: CreditCard },
                              { key: 'vehiclePlate', label: '车牌号', type: 'text', icon: Briefcase },
                              { key: 'password', label: '密码', type: 'password', icon: ShieldCheck }
                           ]" :key="field.key" class="space-y-2 text-left">
                              <p class="text-[10px] font-black opacity-30 uppercase tracking-[0.2em]">{{ field.label }}</p>
                              <div :class="['relative flex items-center rounded-2xl border transition-all focus-within:ring-2 focus-within:ring-blue-500/20', 
                                 currentTheme === 'snow' ? 'bg-slate-50 border-slate-200' : 
                                 currentTheme === 'obsidian' ? 'bg-white/10 border-white/10' : 
                                 'bg-white/20 border-white/20']">
                                 <div class="pl-4 opacity-30">
                                    <component :is="field.icon" :size="16" />
                                 </div>
                                 <template v-if="field.type === 'select'">
                                    <select v-model="(editForm as any)[field.key]" class="w-full bg-transparent p-4 pr-10 text-sm font-black outline-none appearance-none cursor-pointer">
                                       <option v-for="opt in field.options" :key="opt" :value="opt" class="text-slate-900 bg-white">{{ opt }}</option>
                                    </select>
                                    <div class="absolute right-4 pointer-events-none opacity-30">
                                       <ChevronDown :size="14" />
                                    </div>
                                 </template>
                                 <template v-else>
                                    <input v-model="(editForm as any)[field.key]" :type="field.type" class="w-full bg-transparent p-4 text-sm font-black outline-none" />
                                 </template>
                              </div>
                           </div>
                        </div>
                        <div v-else class="grid grid-cols-1 md:grid-cols-2 gap-y-12 gap-x-12 h-full">
                           <div v-for="item in [
                              { label: '姓名', value: selectedDriver?.name },
                              { label: '性别', value: selectedDriver?.gender },
                              { label: '年龄', value: selectedDriver?.age + ' 岁' },
                              { label: '入职日期', value: selectedDriver?.entryDate },
                              { label: '电子邮箱', value: selectedDriver?.email },
                              { label: '联系电话', value: selectedDriver?.phone },
                              { label: '家庭住址', value: selectedDriver?.address },
                              { label: '密码', value: maskPassword(selectedDriver?.password || '') },
                              { label: '行程总数', value: selectedDriver?.totalTrips + ' 次' },
                              { label: '违规总数', value: selectedDriver?.totalViolations + ' 次' }
                           ]" :key="item.label" class="space-y-2 group">
                              <p class="text-[10px] font-black opacity-30 uppercase tracking-[0.2em]">{{ item.label }}</p>
                              <p class="text-xl font-black tracking-tight break-all">{{ item.value || '-' }}</p>
                              <div class="h-1 w-12 bg-blue-500/10 group-hover:bg-blue-500/40 transition-all rounded-full"></div>
                           </div>
                        </div>
                     </div>

                     <!-- 2. Violations -->
                     <div v-else-if="activeTab === 'violations'" class="animate-fade-in">
                        <div v-if="isAdding" class="flex flex-col items-center justify-center h-[500px] text-center space-y-4">
                           <div class="w-20 h-20 rounded-full bg-black/5 flex items-center justify-center opacity-20">
                              <ShieldAlert :size="40" />
                           </div>
                           <p class="text-sm font-black opacity-30 uppercase tracking-widest">暂无违规历史记录</p>
                           <p class="text-[10px] opacity-20">新驾驶员入职后，系统将自动开始同步行为轨迹</p>
                        </div>
                        <div v-else class="overflow-hidden rounded-[2.5rem] border" :class="themeClasses.border">
                           <div class="max-h-[500px] overflow-y-auto no-scrollbar scroll-smooth">
                              <table class="w-full text-left border-collapse">
                                 <thead class="sticky top-0 z-20" :class="themeClasses.surface">
                                    <tr class="bg-black/5 text-[10px] font-black uppercase tracking-widest opacity-40">
                                       <th class="px-8 py-5">时间</th>
                                       <th class="px-8 py-5">类型</th>
                                       <th class="px-8 py-5">风险评级</th>
                                       <th class="px-8 py-5 text-right">编号</th>
                                    </tr>
                                 </thead>
                                 <tbody class="divide-y divide-black/5">
                                    <tr v-for="violation in (selectedDriver?.violations || [])" :key="violation.id" class="hover:bg-black/5 transition-colors">
                                       <td class="px-8 py-6 font-mono text-[11px] opacity-60">{{ violation.time }}</td>
                                       <td class="px-8 py-6 text-sm font-black">{{ violation.type }}</td>
                                       <td class="px-8 py-6">
                                          <span :class="['px-3 py-1 rounded-full text-[9px] font-black border uppercase', 
                                             violation.riskLevel === '高风险' ? 'bg-red-500/10 text-red-500 border-red-500/20' : 
                                             violation.riskLevel === '中风险' ? 'bg-amber-500/10 text-amber-500 border-amber-500/20' : 
                                             'bg-blue-500/10 text-blue-500 border-blue-500/20']">
                                             {{ violation.riskLevel }}
                                          </span>
                                       </td>
                                       <td class="px-8 py-6 text-right font-mono text-[10px] opacity-30">{{ violation.id }}</td>
                                    </tr>
                                    <tr v-if="!(selectedDriver?.violations || []).length">
                                      <td colspan="4" class="px-8 py-10 text-center text-sm opacity-40">暂无真实违规记录</td>
                                    </tr>
                                 </tbody>
                              </table>
                           </div>
                        </div>
                     </div>

                     <!-- 3. Safety Trends Chart -->
                     <div v-else-if="activeTab === 'radar'" class="flex flex-col items-center animate-fade-in p-8 h-full">
                        <div v-if="isAdding" class="flex flex-col items-center justify-center h-[500px] text-center space-y-4">
                           <div class="w-20 h-20 rounded-full bg-blue-500/5 text-blue-500 flex items-center justify-center opacity-20">
                              <Activity :size="40" />
                           </div>
                           <p class="text-sm font-black opacity-30 uppercase tracking-widest">安全画像生成中</p>
                           <p class="text-[10px] opacity-20">档案建立后，AI 核心将基于初期驾驶数据进行行为建模</p>
                        </div>
                        <template v-else>
                           <div v-if="selectedMonth" class="w-full flex justify-between items-center mb-8 px-4">
                              <h3 class="text-xl font-black">驾驶员月度报告 - {{ selectedMonth }}</h3>
                              <button @click="selectedMonth = null" class="text-xs font-black text-blue-500 hover:underline">返回年度趋势</button>
                           </div>
                           <div ref="safetyChartRef" class="w-full h-[450px]"></div>
                        </template>
                     </div>

                     <!-- 4. Docs -->
                     <div v-else-if="activeTab === 'docs'" class="flex flex-col gap-10 animate-fade-in h-full">
                        <div class="grid grid-cols-1 md:grid-cols-2 gap-8">
                           <div v-for="d in (selectedDriver?.docs?.length ? selectedDriver.docs : defaultDocs)" :key="d.name" 
                                @click="(isEditing || isAdding) && onDocUpload(d.name)"
                                :class="['p-6 rounded-[2.5rem] border border-black/5 flex items-center justify-between hover:border-blue-500/40 transition-all group', (isEditing || isAdding) ? 'cursor-pointer hover:bg-black/5' : '']">
                              <div class="flex items-center gap-4">
                                 <div class="p-4 rounded-xl bg-blue-500/10 text-blue-500"><FileText :size="20" /></div>
                                 <div class="text-left">
                                    <span class="font-black opacity-60 text-sm group-hover:opacity-100 block">{{ d.name }}</span>
                                    <span v-if="!isAdding" class="text-[9px] font-bold opacity-50">{{ d.uploaded ? '已上传' : '待上传' }}</span>
                                    <span v-else class="text-[9px] font-bold text-blue-500 opacity-60">点击上传附件</span>
                                 </div>
                              </div>
                              <div class="flex items-center gap-2">
                                 <div v-if="!isAdding" class="p-2 rounded-lg hover:bg-black/5 cursor-pointer opacity-20 group-hover:opacity-100 transition-all text-blue-500">
                                    <Download :size="18" />
                                 </div>
                                 <div v-else class="p-2 rounded-lg bg-blue-500 text-white shadow-lg shadow-blue-500/20">
                                    <Plus :size="14" />
                                 </div>
                              </div>
                           </div>
                        </div>

                        <!-- Divider and Monthly Reports -->
                        <div v-if="!isAdding" class="mt-8 pt-8 border-t border-black/5">
                           <h4 class="text-[10px] font-black opacity-30 uppercase tracking-[0.2em] mb-6">每月安全自查报告</h4>
                           <div class="grid grid-cols-2 md:grid-cols-4 gap-4">
                              <div v-for="m in (selectedDriver?.monthlyReports || [])" :key="m" @click="viewMonthlyReport(m)" class="p-4 rounded-2xl bg-black/[0.02] border border-black/5 hover:border-blue-500/30 hover:bg-white transition-all cursor-pointer group">
                                 <div class="flex items-center justify-between mb-2">
                                    <span class="text-[10px] font-black opacity-40">{{ m }}</span>
                                    <ChevronRight :size="14" class="opacity-0 group-hover:opacity-100 -translate-x-2 group-hover:translate-x-0 transition-all text-blue-500" />
                                 </div>
                                 <p class="text-xs font-black">查看驾驶员月度报告</p>
                               </div>
                            </div>
                         </div>
                      </div>
                  </div>
               </div>
            </div>
         </div>
      </div>
    </div>

    <!-- Small Delete Confirmation Dialog -->
    <div v-if="showDeleteConfirm" class="fixed inset-0 z-[100] flex items-center justify-center bg-black/40 backdrop-blur-sm animate-fade-in">
       <div :class="['w-[360px] p-8 rounded-[2.5rem] border shadow-2xl animate-scale-up', themeClasses.surface, themeClasses.border]">
          <div class="flex flex-col items-center text-center space-y-6">
             <div class="w-16 h-16 rounded-full bg-red-500/10 text-red-500 flex items-center justify-center animate-bounce">
                <Trash2 :size="32" />
             </div>
             <div class="space-y-2">
                <h3 class="text-xl font-black tracking-tight">确定删除档案？</h3>
                <p class="text-sm font-medium opacity-40 leading-relaxed px-4">
                   此操作不可撤销，驾驶员的所有关联档案、违规历史及安全表现数据将从网格中永久同步移除。
                </p>
             </div>
             <div class="flex flex-col w-full gap-3 pt-4">
                <button @click="deleteDriver" class="w-full py-4 bg-red-600 text-white rounded-2xl font-black text-sm uppercase tracking-widest shadow-lg shadow-red-600/20 hover:bg-red-500 transition-all hover:scale-[1.02] active:scale-95"> 确认删除该档案 </button>
                <button @click="showDeleteConfirm = false" class="w-full py-4 bg-black/5 rounded-2xl font-black text-sm uppercase tracking-widest opacity-40 hover:opacity-100 hover:bg-black/10 transition-all"> 暂时保留 </button>
             </div>
          </div>
       </div>
    </div>

  </div>
</template>

<style scoped>
.animate-fade-rise { animation: fade-rise 0.8s cubic-bezier(0.23, 1, 0.32, 1) both; }
.animate-fade-in { animation: fadeIn 0.4s ease-out forwards; }
.animate-scale-up { animation: scaleUp 0.5s cubic-bezier(0.23, 1, 0.32, 1) both; }

@keyframes fade-rise { from { opacity: 0; transform: translateY(30px); } to { opacity: 1; transform: translateY(0); } }
@keyframes fadeIn { from { opacity: 0; } to { opacity: 1; } }
@keyframes scaleUp { from { opacity: 0; transform: scale(0.95); } to { opacity: 1; transform: scale(1); } }

.no-scrollbar::-webkit-scrollbar { display: none; }
.no-scrollbar { -ms-overflow-style: none; scrollbar-width: none; }

/* Custom text tracking and weight adjustments for specific areas */
h1, h2, h3, h4 {
  letter-spacing: -0.02em;
}

table tr td {
  vertical-align: middle;
}
</style>
