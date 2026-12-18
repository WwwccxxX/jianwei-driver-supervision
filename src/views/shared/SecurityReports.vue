<script setup lang="ts">
import { useAuth } from '../../composables/useAuth';
import { ref, onMounted, onUnmounted, nextTick, computed, watch, inject } from 'vue';
import { useRoute } from 'vue-router';
import { 
  FileBarChart, FileText, Bell, TrendingUp, Users, 
  ChevronRight, ArrowLeft, Download, Printer, Share2, 
  Search, CheckCircle2, LayoutDashboard, Clock, ShieldCheck,
  Calendar, Info, AlertCircle, AlertTriangle, Sparkles, FileSearch,
  Filter, Eye, FilterX, SkipBack, SkipForward
} from 'lucide-vue-next';
import JSZip from 'jszip';
import { marked } from 'marked';
import { jsPDF } from 'jspdf';
import html2canvas from 'html2canvas';
import * as echarts from 'echarts';
import { useTheme } from '../../composables/useTheme';
import { fetchLatestFleetReport, fetchSecurityReportOverview, regenerateFleetReport, type FleetReportData } from '../../api/security-report';
import { fetchMonthlyReports, fetchMonthlyReportDetail, publishSingleReport, fetchAllDriversForPublish } from '../../api/monthly-report';
import { fetchDriverMyReports, markDriverReportRead } from '../../api/driver';

const { themeClasses, currentTheme } = useTheme();

// --- 接收来自父级 Layout 的状态控制 ---
const props = defineProps<{
  activeSubTab?: 'hub' | 'archives' | 'fleet' | 'monthly';
}>();

const route = useRoute();
const isDriver = computed(() => route.path.startsWith('/driver'));
const currentDriverName = useAuth().currentUser.value?.realName || '驾驶员';

const emit = defineEmits(['update:activeSubTab', 'open-announcements']);

const globalSelectedDriver = inject<any>('globalSelectedDriver');

// --- 核心导航状态 ---
const internalActiveSubTab = ref<'hub' | 'archives' | 'fleet' | 'monthly'>('hub');
const selectedArchives = ref<string[]>([]);
const isAllSelected = computed(() => {
  return selectedArchives.value.length > 0 && selectedArchives.value.length === driverArchives.value.length;
});
const toggleSelectAll = () => {
  if (isAllSelected.value) {
    selectedArchives.value = [];
  } else {
    selectedArchives.value = driverArchives.value.map(a => a.id);
  }
};
const toggleSelect = (id: string) => {
  const index = selectedArchives.value.indexOf(id);
  if (index > -1) {
    selectedArchives.value.splice(index, 1);
  } else {
    selectedArchives.value.push(id);
  }
};

const selectedDriverInArchive = ref<any>(null);
const monthlyReportTitle = computed(() => {
  if (!selectedDriverInArchive.value) return '月度安全报告';
  return `${selectedDriverInArchive.value.reportMonth || '本月'} 综合安全审计报告`;
});

// Force specific driver for drivers
const currentDriverArchive = computed(() => {
  const target = driverArchives.value.find(a => a.name === currentDriverName);
  if (target) return target;
  // Fallback with mock data
  return {
    id: 'REP-001',
    name: currentDriverName,
    score: 95,
    level: '安全',
    risk: '低风险',
    date: '2026-04-28 10:00',
    avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Felix',
    summary: '驾驶习惯优秀，本月各项指标表现优越。建议继续保持。'
  };
});

// --- 局部控制状态 ---
const hubTrendRange = ref<'week' | 'month' | 'year'>('week'); // 报告中枢的镜像图表切换
const fleetReportType = ref<'day' | 'week' | 'month' | 'year'>('month'); // 车队详细报告的时间类型
const isGeneratingReport = ref(false);
const isPublishingMonthlyReports = ref(false);
const isExportingPdfs = ref(false);
const isSharing = ref(false);
const modelOptions = ['GLM-4.7-Flash', 'deepseek-v4-pro', 'kimi-k2-thinking', 'qwen-plus'];
const selectedModel = ref('GLM-4.7-Flash');
const fleetReport = ref<FleetReportData | null>(null);

// --- 模拟统计数据 ---
const hubStats = ref({
  published: 0,
  unread: 0
});

const unreadDrivers = ref<any[]>([]);

// --- 档案库数据与过滤逻辑 ---
const archiveSearchQuery = ref('');
const archiveMonth = ref('');
const archiveLevel = ref('all');
const archiveCurrentPage = ref(1);
const archivePageSize = ref(10);
const driverArchives = ref<any[]>([]);
const archiveMonthOptions = computed(() => Array.from(new Set(driverArchives.value.map(item => item.reportMonth).filter(Boolean))).sort().reverse());
const currentReportMonth = () => {
  const now = new Date();
  now.setMonth(now.getMonth() - 1, 1);
  return `${now.getFullYear()}.${String(now.getMonth() + 1).padStart(2, '0')}`;
};
const currentMonthReportCount = computed(() => {
  const month = currentReportMonth();
  return driverArchives.value.filter(item => item.reportMonth === month).length;
});
const decorateInsightCards = (html: string) => {
  if (!html) return '';
  return html.replace(/<blockquote>([\s\S]*?)<\/blockquote>/g, (match, inner) => {
    const text = inner.replace(/<[^>]+>/g, '').replace(/&nbsp;/g, ' ').trim();
    let variant = 'info';
    if (/优势|亮点|优点|表现优秀|正面表现|✅/.test(text)) variant = 'good';
    else if (/待改进|建议改进|不足|短板|⚠️/.test(text)) variant = 'warn';
    else if (/风险|预警|隐患|高危|警示|❗|🚨/.test(text)) variant = 'danger';
    return `<blockquote class="insight-card insight-card--${variant}">${inner}</blockquote>`;
  });
};

const monthlyMarkdownHtml = computed(() => {
  const raw = selectedDriverInArchive.value?.reportMarkdown || selectedDriverInArchive.value?.fullReport || '';
  return raw ? decorateInsightCards(marked.parse(raw) as string) : '';
});

// 同步父级状态
watch(() => props.activeSubTab, async (newVal) => {
  if (newVal && newVal !== internalActiveSubTab.value) {
    internalActiveSubTab.value = newVal;
    if (newVal === 'hub') nextTick(() => initMirrorChart());
    
    if (newVal === 'archives') {
      await loadArchives();
      selectedDriverInArchive.value = null;
      if (globalSelectedDriver?.value) {
        const driver = globalSelectedDriver.value;
        const existingArchive = driverArchives.value.find(a => a.name === driver.name);
        selectedDriverInArchive.value = existingArchive || {
          id: `REP-${driver.employeeId || 'NEW'}`,
          name: driver.name,
          score: driver.score ?? 95,
          level: (driver.score ?? 95) >= 90 ? '安全' : '中风险',
          date: new Date().toISOString().split('T')[0] + ' 10:00',
          avatar: driver.avatar
        };
      }
    }

    if (isDriver.value && newVal === 'monthly') {
      await loadArchives();
      selectedDriverInArchive.value = currentDriverArchive.value;
    }
  }
}, { immediate: true });

watch(internalActiveSubTab, async (newVal) => {
  if (isDriver.value && newVal === 'monthly') {
     await loadArchives();
     selectedDriverInArchive.value = currentDriverArchive.value;
  }
});

const filteredArchives = computed(() => {
  return driverArchives.value.filter(a => {
    // If driver role, strictly filter by their name first
    if (isDriver.value && a.name !== currentDriverName) return false;

    const matchesSearch = !archiveSearchQuery.value || a.name.includes(archiveSearchQuery.value) || a.id.includes(archiveSearchQuery.value) || (a.employeeId || '').includes(archiveSearchQuery.value);
    const matchesMonth = !archiveMonth.value || (a.reportMonth || '').replace('.', '-').startsWith(archiveMonth.value);
    const matchesLevel = archiveLevel.value === 'all' || 
                        (archiveLevel.value === 'safe' && a.level === '安全') ||
                        (archiveLevel.value === 'medium' && a.level === '中风险') ||
                        (archiveLevel.value === 'high' && a.level === '高风险');
    return matchesSearch && matchesMonth && matchesLevel;
  });
});

const paginatedArchives = computed(() => {
  const start = (archiveCurrentPage.value - 1) * archivePageSize.value;
  return filteredArchives.value.slice(start, start + archivePageSize.value);
});

const totalArchivePages = computed(() => Math.ceil(filteredArchives.value.length / archivePageSize.value));

watch([archiveSearchQuery, archiveMonth, archiveLevel, archivePageSize], () => {
  archiveCurrentPage.value = 1;
});

const loadArchives = async () => {
  const data = isDriver.value
    ? await fetchDriverMyReports({ page: 1, pageSize: 100 })
    : await fetchMonthlyReports({ page: 1, pageSize: 100 });
  driverArchives.value = (data?.list || []).map(mapArchiveItem);
};

const mapArchiveItem = (item: any) => {
  const score = Number(item.avgSessionScore ?? 90);
  const level = score >= 90 ? '安全' : (score >= 70 ? '中风险' : '高风险');
  return {
    id: `REP-${String(item.id).padStart(3, '0')}`,
    rawId: item.id,
    employeeId: item.employeeId || item.driverId,
    name: item.driverName || (isDriver.value ? currentDriverName : `驾驶员${item.driverId}`),
    score,
    level,
    risk: item.totalViolations > 0 ? `共 ${item.totalViolations} 条违规` : '无显著风险',
    publishMonth: formatReportMonthLabel(item.reportMonth),
    viewedTime: formatViewedTime(item.readTime || item.reportMonth),
    date: item.readTime || `${item.reportMonth || '-'} 月报`,
    avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=' + (item.driverId || item.id),
    summary: item.totalViolations > 0 ? `本月累计识别 ${item.totalViolations} 条违规行为。` : '本月驾驶表现整体稳定。',
    reportMarkdown: item.reportMarkdown,
    pdfUrl: item.pdfUrl,
    readStatus: item.readStatus || 0,
    readTime: item.readTime,
    totalViolations: item.totalViolations || 0,
    reportMonth: item.reportMonth,
  };
};

const openArchiveDetail = async (archive: any) => {
  if (isDriver.value) {
    if (!archive.readStatus && archive.rawId) {
      try {
        await markDriverReportRead(archive.rawId);
        archive.readStatus = 1;
        archive.readTime = new Date().toISOString().slice(0, 19).replace('T', ' ');
        archive.viewedTime = archive.readTime;
        archive.date = archive.readTime;
      } catch (error) {
        console.warn('Mark report read failed:', error);
      }
    }
    selectedDriverInArchive.value = archive;
    return;
  }
  const detail = await fetchMonthlyReportDetail(archive.rawId);
  selectedDriverInArchive.value = mapArchiveItem(detail);
};

const publishMonthlyReports = async () => {
  if (isPublishingMonthlyReports.value) return;
  
  const reportMonth = currentReportMonth();

  isPublishingMonthlyReports.value = true;
  try {
    // 1. 先获取所有驾驶员
    const allDrivers = await fetchAllDriversForPublish();
    if (!allDrivers || allDrivers.length === 0) {
      alert('当前管理员下暂无驾驶员，无法发布。');
      return;
    }

    let successCount = 0;
    // 2. 逐一发布
    for (const driver of allDrivers) {
      try {
        await publishSingleReport(driver.id, reportMonth, selectedModel.value);
        successCount++;
      } catch (err: any) {
        console.error(`[BatchPublish] failed for driverId=${driver.id}:`, err);
      }
    }

    selectedDriverInArchive.value = null;
    const summary = `${reportMonth} 月报发布完成，成功 ${successCount} 份，失败 ${allDrivers.length - successCount} 份。`;
    try {
      await Promise.all([loadArchives(), loadOverview()]);
      alert(summary);
    } catch {
      alert(summary + '列表刷新失败，请重新加载。');
    }
  } catch (error: any) {
    console.error('Batch publish error:', error);
    alert('发布流程启动失败，请检查网络或登录状态。');
  } finally {
    isPublishingMonthlyReports.value = false;
  }
};

const loadFleetReport = async () => {
  console.log('[FleetReport][UI] load latest start', { rangeType: fleetReportType.value });
  fleetReport.value = await fetchLatestFleetReport(fleetReportType.value);
  console.log('[FleetReport][UI] load latest result', fleetReport.value);
  if (fleetReport.value?.modelName) {
    selectedModel.value = fleetReport.value.modelName;
  }
};

const parseReportPayload = (value?: string) => {
  if (!value) return null;
  try {
    return JSON.parse(value);
  } catch {
    return null;
  }
};

const formatReportMonthLabel = (reportMonth?: string, dateTime?: string) => {
  if (reportMonth) return reportMonth;
  if (!dateTime) return '-';
  return dateTime.slice(0, 7).replace('-', '.');
};

const formatViewedTime = (dateTime?: string) => {
  if (!dateTime || /^\d{4}\.\d{2}$/.test(dateTime)) return '-';
  return dateTime;
};

const generatedFleetReport = computed(() => {
  return {
    title: fleetReport.value?.reportTitle || '车队安全审计报告',
    date: fleetReport.value?.reportDate || new Date().toISOString().split('T')[0],
    modelName: fleetReport.value?.modelName || selectedModel.value,
    riskLevel: fleetReport.value?.riskLevel || '中风险',
    score: fleetReport.value?.reportScore ?? '88.5',
    totalDrivers: fleetReport.value?.totalDrivers || 0,
    totalViolations: fleetReport.value?.totalViolations || 0,
    fullReport: fleetReport.value?.reportMarkdown || '暂无完整报告内容。'
  };
});
const fleetMarkdownHtml = computed(() => {
  if (!generatedFleetReport.value.fullReport) return '';
  let html = marked.parse(generatedFleetReport.value.fullReport) as string;
  html = html.replace(/<h1[^>]*>\s*车队安全审计报告\s*<\/h1>/i, '');
  return decorateInsightCards(html);
});

const mirrorChartRef = ref<HTMLElement | null>(null);
let mirrorChart: echarts.ECharts | null = null;

const initMirrorChart = () => {
  if (!mirrorChartRef.value) return;
  mirrorChart?.dispose();
  mirrorChart = echarts.init(mirrorChartRef.value);
  
  const labels = hubTrendRange.value === 'week' ? ['周一', '周二', '周三', '周四', '周五', '周六', '周日'] :
                 hubTrendRange.value === 'month' ? ['W1', 'W2', 'W3', 'W4'] : ['Q1', 'Q2', 'Q3', 'Q4'];
  
  const data = hubTrendRange.value === 'week' ? [82, 85, 84, 88, 86, 89, 87] :
               hubTrendRange.value === 'month' ? [83, 87, 85, 88] : [81, 84, 88, 89];

  mirrorChart.setOption({
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    tooltip: { trigger: 'axis', backgroundColor: 'rgba(255,255,255,0.9)', borderRadius: 12 },
    xAxis: { type: 'category', data: labels, axisLine: { show: false }, axisTick: { show: false } },
    yAxis: { type: 'value', min: 70, max: 100, splitLine: { lineStyle: { type: 'dashed', opacity: 0.1 } } },
    series: [{
      name: '车队合规率',
      type: 'line',
      smooth: true,
      data: data,
      color: '#3b82f6',
      symbolSize: 8,
      areaStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: 'rgba(59, 130, 246, 0.2)' },
          { offset: 1, color: 'rgba(59, 130, 246, 0)' }
        ])
      },
      lineStyle: { width: 4 }
    }]
  });
};

const fleetInitialized = ref(false);

const switchTab = (tab: 'hub' | 'archives' | 'fleet') => {
  internalActiveSubTab.value = tab;
  emit('update:activeSubTab', tab);
  selectedDriverInArchive.value = null;
  if (tab === 'hub') nextTick(() => initMirrorChart());
};

const handleFleetTypeChange = async (type: any) => {
  if (fleetReportType.value === type) return;
  console.log('[FleetReport][UI] range type change', { from: fleetReportType.value, to: type });
  fleetReportType.value = type;
  await ensureFleetReportLoaded(true);
};

const generateReport = async () => {
  if (isGeneratingReport.value) return;
  isGeneratingReport.value = true;
  try {
    console.log('[FleetReport][UI] regenerate start', { rangeType: fleetReportType.value, modelName: selectedModel.value });
    fleetReport.value = await regenerateFleetReport({ modelName: selectedModel.value, rangeType: fleetReportType.value });
    console.log('[FleetReport][UI] regenerate result', fleetReport.value);
    fleetInitialized.value = true;
  } finally {
    isGeneratingReport.value = false;
  }
};

const ensureFleetReportLoaded = async (forceGenerate = false) => {
  if (isGeneratingReport.value) return;
  console.log('[FleetReport][UI] ensure load', { forceGenerate, rangeType: fleetReportType.value, initialized: fleetInitialized.value });
  if (forceGenerate) {
    await generateReport();
    return;
  }
  const latest = await fetchLatestFleetReport(fleetReportType.value);
  console.log('[FleetReport][UI] latest for range', { rangeType: fleetReportType.value, latest });
  if (latest) {
    fleetReport.value = latest;
    if (latest.modelName) selectedModel.value = latest.modelName;
    fleetInitialized.value = true;
    return;
  }
  await generateReport();
};

const downloadBlob = (blob: Blob, filename: string) => {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
};

const renderArchivePdf = async (archive: any) => {
  const wrapper = document.createElement('div');
  wrapper.style.position = 'fixed';
  wrapper.style.left = '-99999px';
  wrapper.style.top = '0';
  wrapper.style.width = '1120px';
  wrapper.style.background = '#ffffff';
  wrapper.style.zIndex = '-1';

  const markdownHtml = archive.reportMarkdown ? decorateInsightCards(marked.parse(archive.reportMarkdown) as string) : '<p>暂无报告内容。</p>';
  wrapper.innerHTML = `
    <div style="background:#ffffff;color:#0f172a;padding:48px 56px;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',sans-serif;">
      <div style="padding-bottom:16px;display:flex;justify-content:space-between;gap:40px;align-items:flex-start;">
        <div style="flex:1;padding-top:16px;">
          <h1 style="margin:0;font-size:48px;line-height:1;font-weight:900;letter-spacing:-0.04em;">${archive.name}</h1>
          <div style="margin-top:20px;display:flex;gap:12px;flex-wrap:wrap;">
            <span style="padding:6px 14px;background:#0f172a;color:#fff;font-size:10px;font-weight:900;letter-spacing:0.2em;">${archive.id}</span>
            <span style="padding:6px 14px;border:1px solid #e2e8f0;background:#f8fafc;color:#475569;font-size:10px;font-weight:900;letter-spacing:0.2em;">风险：${archive.level}</span>
            <span style="padding:6px 14px;border:1px solid #e2e8f0;background:#f8fafc;color:#475569;font-size:10px;font-weight:900;letter-spacing:0.2em;">违规 ${archive.totalViolations || 0} 条</span>
          </div>
        </div>
        <div style="text-align:right;padding-top:8px;min-width:180px;">
          <p style="margin:0;font-size:11px;font-weight:900;letter-spacing:0.3em;opacity:0.35;">综合评分</p>
          <div style="margin-top:16px;font-size:72px;line-height:1;font-weight:900;font-style:italic;letter-spacing:-0.05em;color:${archive.score >= 90 ? '#10b981' : archive.score >= 70 ? '#f59e0b' : '#ef4444'};">${archive.score}</div>
        </div>
      </div>
      <div style="padding:8px 0 0; font-size:15px; line-height:1.9; color:#475569;">
        <div class="pdf-prose">${markdownHtml}</div>
      </div>
    </div>
  `;

  document.body.appendChild(wrapper);
  try {
    const safeTitle = `${archive.name}_${archive.reportMonth || '月报'}`.replace(/[\\/:*?"<>|]/g, '-');
    const canvas = await html2canvas(wrapper, {
      scale: 2,
      useCORS: true,
      backgroundColor: '#ffffff',
      logging: false,
      windowWidth: wrapper.scrollWidth,
      windowHeight: wrapper.scrollHeight
    });

    const pdf = new jsPDF('p', 'mm', 'a4');
    const pageWidth = pdf.internal.pageSize.getWidth();
    const pageHeight = pdf.internal.pageSize.getHeight();
    const margin = 10;
    const contentWidth = pageWidth - margin * 2;
    const contentHeight = pageHeight - margin * 2;
    const imgWidth = contentWidth;
    const imgHeight = (canvas.height * imgWidth) / canvas.width;

    let remainingHeight = imgHeight;
    let positionY = margin;
    const imageData = canvas.toDataURL('image/png');

    pdf.addImage(imageData, 'PNG', margin, positionY, imgWidth, imgHeight, undefined, 'FAST');
    remainingHeight -= contentHeight;

    while (remainingHeight > 0) {
      positionY = remainingHeight - imgHeight + margin;
      pdf.addPage();
      pdf.addImage(imageData, 'PNG', margin, positionY, imgWidth, imgHeight, undefined, 'FAST');
      remainingHeight -= contentHeight;
    }

    return {
      blob: pdf.output('blob'),
      filename: `${safeTitle}.pdf`
    };
  } finally {
    document.body.removeChild(wrapper);
  }
};

const exportSelectedArchives = async () => {
  const selected = driverArchives.value.filter(item => selectedArchives.value.includes(item.id));
  if (!selected.length) {
    alert('请先选择要导出的驾驶员报告。');
    return;
  }
  isExportingPdfs.value = true;
  try {
    if (selected.length === 1) {
      const archive = selected[0];
      const detail = archive.reportMarkdown ? archive : (isDriver.value ? archive : mapArchiveItem(await fetchMonthlyReportDetail(archive.rawId)));
      const { blob, filename } = await renderArchivePdf(detail);
      downloadBlob(blob, filename);
      return;
    }

    const zip = new JSZip();
    for (const archive of selected) {
      const detail = archive.reportMarkdown ? archive : (isDriver.value ? archive : mapArchiveItem(await fetchMonthlyReportDetail(archive.rawId)));
      const { blob, filename } = await renderArchivePdf(detail);
      zip.file(filename, blob);
    }
    const zipBlob = await zip.generateAsync({ type: 'blob' });
    downloadBlob(zipBlob, `驾驶员月报批量导出_${new Date().toISOString().split('T')[0]}.zip`);
  } catch (error) {
    console.error('Batch ZIP export failed:', error);
    alert('批量导出失败，请稍后重试。');
  } finally {
    isExportingPdfs.value = false;
  }
};

const exportReport = async (title: string) => {
  if (isExportingPdfs.value) return;
  if (selectedDriverInArchive.value) {
    isExportingPdfs.value = true;
    try {
      const detail = selectedDriverInArchive.value.reportMarkdown
        ? selectedDriverInArchive.value
        : mapArchiveItem(await fetchMonthlyReportDetail(selectedDriverInArchive.value.rawId));
      const { blob, filename } = await renderArchivePdf(detail);
      downloadBlob(blob, filename);
    } catch (error) {
      console.error('Driver report PDF export failed:', error);
      alert('PDF 导出失败，请稍后重试。');
    } finally {
      isExportingPdfs.value = false;
    }
    return;
  }

  const printableRoot = document.querySelector('.report-print-root') as HTMLElement | null;
  if (!printableRoot) {
    alert('未找到可导出的报告内容。');
    return;
  }

  try {
    const safeTitle = title.replace(/[\\/:*?"<>|]/g, '-');
    const canvas = await html2canvas(printableRoot, {
      scale: 2,
      useCORS: true,
      backgroundColor: '#ffffff',
      logging: false,
      windowWidth: printableRoot.scrollWidth,
      windowHeight: printableRoot.scrollHeight
    });

    const pdf = new jsPDF('p', 'mm', 'a4');
    const pageWidth = pdf.internal.pageSize.getWidth();
    const pageHeight = pdf.internal.pageSize.getHeight();
    const margin = 10;
    const contentWidth = pageWidth - margin * 2;
    const contentHeight = pageHeight - margin * 2;
    const imgWidth = contentWidth;
    const imgHeight = (canvas.height * imgWidth) / canvas.width;

    let remainingHeight = imgHeight;
    let positionY = margin;
    const imageData = canvas.toDataURL('image/png');

    pdf.addImage(imageData, 'PNG', margin, positionY, imgWidth, imgHeight, undefined, 'FAST');
    remainingHeight -= contentHeight;

    while (remainingHeight > 0) {
      positionY = remainingHeight - imgHeight + margin;
      pdf.addPage();
      pdf.addImage(imageData, 'PNG', margin, positionY, imgWidth, imgHeight, undefined, 'FAST');
      remainingHeight -= contentHeight;
    }

    pdf.save(`${safeTitle}_${new Date().toISOString().split('T')[0]}.pdf`);
  } catch (error) {
    console.error('PDF export failed:', error);
    alert('PDF 导出失败，请稍后重试。');
  }
};

const printReport = () => {
  window.print();
};

const shareReport = async (title: string) => {
  if (isSharing.value) return;
  if (navigator.share) {
    try {
      isSharing.value = true;
      await navigator.share({
        title: title,
        text: `安全审计报告: ${title} - 由 Vision Intelligence AI 系统生成`,
        url: window.location.href
      });
    } catch (error: any) {
      if (error.name !== 'AbortError' && !error.message.includes('cancellation')) {
        console.error('Share failed:', error);
      }
    } finally {
      isSharing.value = false;
    }
  } else {
    try {
      await navigator.clipboard.writeText(window.location.href);
      alert('报告链接已复制到剪贴板，可进行分享。');
    } catch (err) {
      console.error('Clipboard failed:', err);
    }
  }
};

const loadOverview = async () => {
  const overview = await fetchSecurityReportOverview();
  hubStats.value = { published: overview.published, unread: overview.unread };
  unreadDrivers.value = overview.unreadDrivers;
};

onMounted(async () => {
  await loadOverview();
  await loadArchives();
  if (internalActiveSubTab.value === 'fleet') {
    await ensureFleetReportLoaded(false);
  } else {
    await loadFleetReport();
  }
  if (internalActiveSubTab.value === 'hub') initMirrorChart();
  window.addEventListener('resize', () => mirrorChart?.resize());
});

watch(() => props.activeSubTab, async (tab) => {
  internalActiveSubTab.value = tab;
  if (tab === 'hub') {
    nextTick(() => initMirrorChart());
    return;
  }
  if (tab === 'fleet') {
    await ensureFleetReportLoaded(false);
  }
});

onUnmounted(() => mirrorChart?.dispose());
</script>

<template>
  <div class="h-full flex flex-col space-y-8 animate-fade-in">
    
    <!-- 1. 报告中枢主体 -->
    <div v-if="internalActiveSubTab === 'hub'" class="flex-1 space-y-8 animate-fade-in">
       <!-- 数据概览 -->
       <div class="grid grid-cols-1 md:grid-cols-4 gap-6">
          <div v-for="stat in [
            { label: '已发布智能报告总量', value: hubStats.published, unit: '份', icon: FileText, color: 'text-slate-900', type: 'default' },
            { label: '未处理人数', value: hubStats.unread, unit: '人', icon: Users, color: 'text-amber-500', type: 'default' },
            { label: '上月报告数', value: currentMonthReportCount, unit: '份', icon: Calendar, color: 'text-blue-500', type: 'publish' },
            { label: '当前模型', value: selectedModel, unit: '', icon: TrendingUp, color: 'text-emerald-500', type: 'model' }
          ]" :key="stat.label" :class="['pt-6 px-8 pb-8 rounded-3xl border relative overflow-hidden shadow-sm flex flex-col justify-between h-36 transition-all duration-500 hover:border-current group', themeClasses.surface, themeClasses.border]">
             <div class="relative z-10" :class="stat.color">
                <span class="text-[13px] font-black uppercase tracking-[0.1em] opacity-40">{{ stat.label }}</span>
                <div v-if="stat.type === 'model'" class="mt-4 relative z-20">
                   <div :class="[
                     'inline-flex items-center min-w-[220px] rounded-[1.15rem] border px-4 py-3 transition-all duration-500 shadow-sm backdrop-blur-md',
                     currentTheme === 'snow'
                       ? 'bg-white/90 border-slate-200 hover:border-emerald-300 shadow-slate-200/60'
                       : currentTheme === 'obsidian'
                       ? 'bg-slate-900/65 border-white/12 hover:border-blue-400/45 shadow-black/30'
                       : 'bg-blue-950/35 border-blue-300/20 hover:border-cyan-300/45 shadow-blue-950/20'
                   ]">
                      <select v-model="selectedModel" :class="[
                        'w-full text-[15px] font-black outline-none border-none cursor-pointer pr-8 appearance-none transition-colors',
                        currentTheme === 'snow'
                          ? 'bg-transparent text-slate-900'
                          : currentTheme === 'obsidian'
                          ? 'bg-slate-900 text-slate-100'
                          : 'bg-slate-950 text-blue-50'
                      ]">
                         <option v-for="model in modelOptions" :key="model" :value="model">{{ model }}</option>
                      </select>
                      <div :class="['pointer-events-none ml-3', currentTheme === 'snow' ? 'opacity-50 text-slate-500' : currentTheme === 'obsidian' ? 'opacity-70 text-slate-300' : 'opacity-80 text-cyan-200']">
                         <ChevronRight :size="16" class="rotate-90" />
                      </div>
                   </div>
                </div>
                <div v-else class="mt-4 flex items-end justify-between gap-4">
                   <div class="flex items-baseline gap-6">
                   <div class="text-5xl font-black font-mono italic tracking-tight transition-transform group-hover:scale-105 duration-500">{{ stat.value }}</div>
                   <span class="text-base font-black opacity-30">{{ stat.unit }}</span>
                </div>
                   <button
                     v-if="stat.type === 'publish' && !isDriver"
                     @click="publishMonthlyReports"
                     :disabled="isPublishingMonthlyReports"
                     class="rounded-2xl px-4 py-2 text-sm font-black text-white shadow-lg transition-all hover:scale-[1.03] disabled:cursor-not-allowed disabled:opacity-60"
                     :class="isPublishingMonthlyReports ? 'bg-slate-400' : 'bg-blue-600 hover:bg-blue-500'"
                   >
                     {{ isPublishingMonthlyReports ? '发布中...' : '发布' }}
                   </button>
             </div>
             </div>
             <div class="absolute -right-4 -bottom-4 opacity-[0.05] scale-150 rotate-12 transition-transform group-hover:rotate-0 duration-700" :class="stat.color">
                <component :is="stat.icon" :size="100" />
             </div>
          </div>
       </div>

       <!-- 核心看板 -->
       <div class="grid grid-cols-12 gap-8">
          <div class="col-span-12 lg:col-span-9">
             <div :class="['p-10 rounded-[3rem] border shadow-sm relative h-[600px] flex flex-col', themeClasses.surface, themeClasses.border]">
                <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-6 mb-8 shrink-0">
                   <h3 class="text-xl font-black tracking-tight">车队合规性波动镜像</h3>
                   <div class="flex p-1 rounded-2xl bg-black/5" :class="themeClasses.border">
                      <button v-for="t in [
                        {id: 'week', label: 'WEEK'}, {id: 'month', label: 'MONTH'}, {id: 'year', label: 'YEAR'}
                      ]" :key="t.id"
                      @click="hubTrendRange = t.id as any; initMirrorChart()"
                      :class="['px-6 py-2 rounded-xl text-[9px] font-black transition-all', 
                        hubTrendRange === t.id ? 'bg-white shadow-lg text-blue-600' : 'opacity-40']">
                        {{ t.label }}
                      </button>
                   </div>
                </div>
                <div ref="mirrorChartRef" class="w-full flex-1 min-h-0"></div>
             </div>
          </div>
          <!-- 未查看人员名单 -->
          <div class="col-span-12 lg:col-span-3">
             <div :class="['p-10 rounded-[3rem] border border-blue-600/10 h-[600px] flex flex-col', themeClasses.surface, themeClasses.border]">
                <h3 class="text-xl font-black tracking-tight mb-8 shrink-0">未查看报告人员</h3>
                <div class="flex-1 space-y-3 overflow-y-auto no-scrollbar pr-1">
                   <div v-for="driver in unreadDrivers" :key="driver.id" 
                      class="p-4 rounded-2xl bg-black/[0.02] border border-transparent hover:border-blue-600/20 flex items-center gap-4 group transition-all cursor-pointer">
                      <div class="relative shrink-0">
                         <img :src="driver.avatar" class="w-11 h-11 rounded-xl object-cover shadow-lg grayscale group-hover:grayscale-0 transition-all duration-500 border border-black/5" />
                         <div class="absolute -top-1 -right-1 w-2.5 h-2.5 bg-rose-500 rounded-full border-2 border-white"></div>
                      </div>
                      <div class="overflow-hidden">
                         <div class="text-xs font-black truncate">{{ driver.name }}</div>
                         <div class="text-[9px] font-mono opacity-30 mt-0.5 tracking-tight">{{ driver.id }}</div>
                      </div>
                   </div>
                </div>
             </div>
          </div>
       </div>
    </div>

    <!-- 2. 驾驶员安全档案库主体 -->
    <div v-else-if="internalActiveSubTab === 'archives' || internalActiveSubTab === 'monthly'" class="flex-1 space-y-8 animate-fade-in h-auto">
       <div v-if="!selectedDriverInArchive" class="space-y-8 h-auto">
          <!-- 档案搜索与高级过滤栏 -->
          <div :class="['p-1.5 rounded-[2.5rem] border shadow-2xl backdrop-blur-3xl transition-all', themeClasses.surface, themeClasses.border]">
             <div class="flex items-center gap-2">
                <div :class="['flex items-center gap-3 rounded-[2rem] px-5 py-3 border flex-1 group transition-all', 
                   currentTheme === 'snow' ? 'bg-white border-slate-200 focus-within:ring-4 focus-within:ring-emerald-500/10' : 'bg-black/10 border-white/5 focus-within:bg-emerald-500/5 focus-within:border-emerald-500/20']">
                   <div class="p-1 px-2 rounded-lg bg-emerald-500/10 text-emerald-500">
                      <Search :size="16" />
                   </div>
                   <input v-model="archiveSearchQuery" type="text" placeholder="搜索驾驶员姓名 / 工号" class="bg-transparent border-none text-[13px] font-bold flex-1 p-0 focus:ring-0 outline-none placeholder:opacity-30" />
                </div>
                <div :class="['flex items-center gap-0.5 rounded-[2rem] p-1 border', 
                   currentTheme === 'snow' ? 'bg-white border-slate-200' : 'bg-black/10 border-white/5']">
                   <div :class="['flex items-center gap-2 px-4 py-2 rounded-full transition-colors border', archiveMonth ? 'border-emerald-300/40 bg-emerald-500/5' : 'border-transparent hover:bg-emerald-500/5']">
                      <Calendar :size="14" class="opacity-30" :class="archiveMonth ? 'text-emerald-500 opacity-100' : ''" />
                      <select v-model="archiveMonth" :class="['bg-transparent border-none text-[12px] font-black min-w-[120px] text-center outline-none focus:ring-0 cursor-pointer appearance-none', currentTheme === 'snow' ? 'text-slate-700' : 'text-slate-100']">
                         <option value="">全部月份</option>
                         <option v-for="month in archiveMonthOptions" :key="month" :value="month.replace('.', '-')">{{ month }}</option>
                      </select>
                      <button v-if="archiveMonth" @click.stop="archiveMonth = ''" class="w-5 h-5 rounded-full bg-emerald-500/10 text-emerald-600 text-[10px] font-black hover:bg-emerald-500/20 transition-all">×</button>
                   </div>
                   <div class="w-px h-4 bg-current opacity-5 mx-1"></div>
                   <div class="flex items-center gap-2 px-4 py-2 hover:bg-emerald-500/5 rounded-full transition-colors group">
                      <ShieldCheck :size="14" class="opacity-30 group-hover:text-emerald-400" />
                      <select v-model="archiveLevel" class="bg-transparent border-none text-[12px] font-black p-0 focus:ring-0 outline-none cursor-pointer min-w-[100px] appearance-none text-center">
                         <option value="all">安全等级 (全部)</option>
                         <option value="safe">安全 (绿)</option>
                         <option value="medium">中风险 (黄)</option>
                         <option value="high">严重风险 (红)</option>
                      </select>
                   </div>
                </div>
                <div class="flex items-center gap-1.5 ml-2 pr-1">
                   <button @click="archiveSearchQuery = ''; archiveMonth = ''; archiveLevel = 'all'" 
                      :class="['p-3.5 rounded-full border transition-all', 
                         currentTheme === 'snow' ? 'bg-slate-50 border-slate-200 text-slate-400 hover:text-emerald-600 hover:bg-white hover:border-emerald-200' : 'bg-white/5 border border-white/5 text-white/20 hover:bg-white/10 hover:text-white']">
                      <FilterX :size="18" />
                   </button>
                   <button @click="exportSelectedArchives" :disabled="isExportingPdfs" class="px-8 py-3.5 bg-emerald-600 text-white rounded-full font-black text-xs uppercase tracking-[0.2em] shadow-xl shadow-emerald-600/20 hover:bg-emerald-500 transition-all hover:scale-105 active:scale-95 outline-none disabled:opacity-60 disabled:cursor-not-allowed disabled:hover:scale-100">
                      {{ isExportingPdfs ? '导出中...' : '批量导出' }}
                   </button>
                </div>
             </div>
          </div>

          <!-- 档案矩阵列表 -->
          <div :class="['border rounded-[2.5rem] overflow-hidden backdrop-blur-sm', themeClasses.surface, themeClasses.border]">
             <div class="overflow-x-auto">
                <table class="w-full text-left border-collapse">
                   <thead>
                      <tr class="bg-emerald-500/[0.03] text-[13px] font-black uppercase tracking-[0.2em] text-emerald-600/60">
                         <th class="px-8 py-7 border-b border-white/5">
                            <div @click="toggleSelectAll" class="w-5 h-5 rounded border-2 border-emerald-500/30 flex items-center justify-center cursor-pointer hover:border-emerald-500 transition-all">
                               <div v-if="isAllSelected" class="w-2.5 h-2.5 bg-emerald-500 rounded-sm"></div>
                            </div>
                         </th>
                         <th class="px-8 py-7 border-b border-white/5 text-center">发布时间</th>
                         <th class="px-8 py-7 border-b border-white/5 text-center">驾驶员档案主体</th>
                         <th class="px-8 py-7 border-b border-white/5 text-center">综合安全得分</th>
                         <th class="px-8 py-7 border-b border-white/5 text-center">系统研判等级</th>
                         <th class="px-8 py-7 border-b border-white/5 text-center">查看时间</th>
                         <th class="px-8 py-7 border-b border-white/5 text-center">档案溯源</th>
                      </tr>
                   </thead>
                   <tbody class="divide-y border-white/5" :class="themeClasses.border">
                      <tr v-for="archive in paginatedArchives" :key="archive.id" 
                         class="group hover:bg-emerald-500/[0.06] cursor-pointer transition-all duration-300"
                         @click="openArchiveDetail(archive)">
                         <td class="px-8 py-7" @click.stop="toggleSelect(archive.id)">
                            <div class="w-5 h-5 rounded border-2 border-emerald-500/20 group-hover:border-emerald-500/40 flex items-center justify-center transition-all" :class="selectedArchives.includes(archive.id) ? 'border-emerald-500 bg-emerald-500/10' : ''">
                               <div v-if="selectedArchives.includes(archive.id)" class="w-2.5 h-2.5 bg-emerald-500 rounded-sm"></div>
                            </div>
                         </td>
                         <td class="px-8 py-7 text-center">
                            <span class="text-[15px] font-mono font-black text-emerald-600/60 group-hover:text-emerald-500 transition-colors">{{ archive.publishMonth }}</span>
                         </td>
                         <td class="px-8 py-7 text-center">
                            <div class="flex items-center justify-center gap-4">
                               <img :src="archive.avatar" class="w-12 h-12 rounded-2xl object-cover shadow-lg group-hover:rotate-3 transition-all grayscale group-hover:grayscale-0" />
                               <div class="text-left">
                                  <div class="text-base font-black tracking-tight">{{ archive.name }}</div>
                               </div>
                            </div>
                         </td>
                         <td class="px-8 py-7 text-center">
                            <span class="text-2xl font-mono font-black italic drop-shadow-sm" :class="archive.score >= 90 ? 'text-emerald-500' : (archive.score >= 70 ? 'text-amber-500' : 'text-rose-500')">
                               {{ archive.score }}
                            </span>
                         </td>
                         <td class="px-8 py-7 text-center">
                            <span :class="['px-5 py-2 rounded-full text-[11px] font-black tracking-widest border border-current shadow-sm',
                               archive.level === '安全' ? 'bg-emerald-500/5 text-emerald-600 border-emerald-500/10' : (archive.level === '中风险' ? 'bg-amber-500/5 text-amber-600 border-amber-500/10' : 'bg-rose-500/5 text-rose-600 border-rose-500/10')]">
                               {{ archive.level }}
                            </span>
                         </td>
                         <td class="px-8 py-7 text-center">
                            <div v-if="archive.id === 'REP-004'" class="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-rose-500/10 text-rose-500 text-[11px] font-black animate-pulse">
                               <AlertCircle :size="12" /> 未读
                            </div>
                            <span v-else class="text-[11px] font-bold opacity-30">{{ archive.viewedTime }}</span>
                         </td>
                         <td class="px-8 py-7 text-center">
                            <div class="flex items-center justify-center">
                               <button class="w-12 h-12 rounded-xl bg-emerald-500/5 border border-emerald-500/10 flex items-center justify-center text-emerald-500/40 group-hover:bg-emerald-600 group-hover:text-white group-hover:border-emerald-600 transition-all duration-500 shadow-md transform group-hover:rotate-6">
                                  <Eye :size="20" />
                                </button>
                            </div>
                         </td>
                      </tr>
                   </tbody>
                </table>
             </div>

             <!-- Pagination Footer -->
             <div class="px-12 py-8 border-t border-white/5 flex items-center justify-between">
                <p class="text-[12px] font-bold opacity-40 text-current">显示 {{ (archiveCurrentPage - 1) * archivePageSize + 1 }} 至 {{ Math.min(archiveCurrentPage * archivePageSize, filteredArchives.length) }} 条，共 {{ filteredArchives.length }} 条记录</p>
                <div class="flex items-center gap-2">
                   <button @click="archiveCurrentPage > 1 && archiveCurrentPage--" :disabled="archiveCurrentPage === 1" :class="['p-3 rounded-xl border transition-all', archiveCurrentPage === 1 ? 'opacity-20 cursor-not-allowed border-white/5' : 'border-white/10 hover:bg-white/10 text-blue-600']">
                      <SkipBack :size="16" />
                   </button>
                   <div class="flex items-center gap-1.5 mx-2">
                      <template v-for="p in totalArchivePages" :key="p">
                        <button v-if="Math.abs(p - archiveCurrentPage) < 3 || p === 1 || p === totalArchivePages" @click="archiveCurrentPage = p" :class="['w-10 h-10 rounded-xl text-[12px] font-black border transition-all', archiveCurrentPage === p ? 'bg-blue-600 border-blue-600 text-white shadow-lg' : 'border-black/5 opacity-40']">{{ p }}</button>
                        <span v-else-if="(p === 2 && archiveCurrentPage > 4) || (p === totalArchivePages - 1 && archiveCurrentPage < totalArchivePages - 3)" class="text-white/20 px-1">...</span>
                      </template>
                   </div>
                   <button @click="archiveCurrentPage < totalArchivePages && archiveCurrentPage++" :disabled="archiveCurrentPage === totalArchivePages" :class="['p-3 rounded-xl border transition-all', archiveCurrentPage === totalArchivePages ? 'opacity-20 cursor-not-allowed border-white/5' : 'border-white/10 hover:bg-white/10 text-blue-600']">
                      <SkipForward :size="16" />
                   </button>
                </div>
             </div>
          </div>
       </div>

       <!-- 档案详情 -->
       <div v-else class="flex-1 flex flex-col h-full overflow-hidden animate-fade-in relative pb-10">
          <div v-if="internalActiveSubTab !== 'monthly'" class="flex items-center justify-between px-6 py-4 border-b shrink-0 bg-white/50 backdrop-blur-md" :class="themeClasses.border">
             <div class="flex items-center gap-4">
                <button @click="selectedDriverInArchive = null" class="p-2 rounded-xl hover:bg-black/5 transition-all text-emerald-600">
                   <ArrowLeft :size="20" />
                </button>
                <div class="h-4 w-px bg-current opacity-10"></div>
                <div class="flex flex-col">
                   <span class="text-[10px] font-black opacity-30 uppercase tracking-widest">正在查看存档</span>
                   <span class="text-xs font-bold">{{ selectedDriverInArchive.name }} 的安全档案</span>
                </div>
             </div>
             <div class="flex items-center gap-3">
                <button @click="printReport" class="p-2 rounded-lg hover:bg-black/5 opacity-40 hover:opacity-100 transition-all text-black"><Printer :size="16" /></button>
                <button @click="shareReport(selectedDriverInArchive.name + ' 安全档案')" class="p-2 rounded-lg hover:bg-black/5 opacity-40 hover:opacity-100 transition-all text-black"><Share2 :size="16" /></button>
                <button @click="exportReport(selectedDriverInArchive.name + ' 安全档案')" :disabled="isExportingPdfs" class="px-5 py-2 bg-emerald-600 text-white rounded-lg text-[11px] font-black uppercase hover:scale-105 active:scale-95 transition-all shadow-lg border border-white/10 disabled:opacity-60 disabled:cursor-not-allowed disabled:hover:scale-100">{{ isExportingPdfs ? '导出中...' : '导出 PDF' }}</button>
             </div>
          </div>
          <div v-else class="flex items-center justify-between px-6 py-4 border-b shrink-0 bg-white/50 backdrop-blur-md" :class="themeClasses.border">
             <div class="flex items-center gap-4">
                <div class="p-2 rounded-xl bg-blue-500/10 text-blue-600">
                   <Calendar :size="20" />
                </div>
                <div class="h-4 w-px bg-current opacity-10"></div>
                <div class="flex flex-col">
                   <span class="text-[10px] font-black opacity-30 uppercase tracking-widest">月度安全报告</span>
                   <span class="text-xs font-bold">{{ monthlyReportTitle }}</span>
                </div>
             </div>
             <div class="flex items-center gap-3">
                <button @click="printReport" class="p-2 rounded-lg hover:bg-black/5 opacity-40 hover:opacity-100 transition-all text-black"><Printer :size="16" /></button>
                <button @click="shareReport(monthlyReportTitle)" class="p-2 rounded-lg hover:bg-black/5 opacity-40 hover:opacity-100 transition-all text-black"><Share2 :size="16" /></button>
                <button @click="exportReport(monthlyReportTitle)" :disabled="isExportingPdfs" :class="['px-5 py-2 text-white rounded-lg text-[11px] font-black uppercase hover:scale-105 active:scale-95 transition-all shadow-lg border border-white/10 disabled:opacity-60 disabled:cursor-not-allowed disabled:hover:scale-100', currentTheme === 'snow' ? 'bg-sky-700' : 'bg-blue-500']">{{ isExportingPdfs ? '导出中...' : '导出报告' }}</button>
             </div>
          </div>
          <div :class="['flex-1 overflow-y-auto no-scrollbar py-0', currentTheme === 'snow' ? 'bg-white' : 'bg-slate-900']">
             <div :class="['max-w-[1240px] mx-auto px-0']">
                <div class="report-print-root monthly-report-shell" :class="['shadow-2xl min-h-[1200px] relative overflow-hidden transition-all duration-700', currentTheme === 'snow' ? 'bg-white text-slate-900' : 'bg-slate-900 text-slate-100']">
                   <div class="relative px-16 py-8 md:px-20 md:py-8">
                      <div class="space-y-10">
                         <div :class="['pb-4', currentTheme === 'snow' ? 'border-slate-200/60' : 'border-white/8']">
                            <div class="flex justify-between items-start gap-10">
                               <div class="flex gap-8 items-start min-w-0 flex-1">
                                  <img :src="selectedDriverInArchive.avatar" :class="['w-28 h-28 rounded-[2rem] object-cover shadow-xl border-4', currentTheme === 'snow' ? 'border-white' : 'border-white/10']" />
                                  <div class="space-y-5 min-w-0 flex-1 pt-4">
                                     <div class="space-y-3">
                                        <h1 :class="['text-5xl font-black tracking-[-0.04em] leading-none text-left', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']">{{ selectedDriverInArchive.name }}</h1>
                                     </div>
                            <div class="flex flex-wrap gap-3">
                                        <span class="px-3.5 py-1.5 rounded-full bg-slate-900 text-white text-[10px] font-mono font-black uppercase tracking-[0.2em] shadow-sm">{{ selectedDriverInArchive.id }}</span>
                                        <span :class="['px-3.5 py-1.5 rounded-full text-[10px] font-black uppercase tracking-[0.2em] border shadow-sm', selectedDriverInArchive.level === '安全' ? 'bg-emerald-50 text-emerald-700 border-emerald-100' : selectedDriverInArchive.level === '中风险' ? 'bg-amber-50 text-amber-700 border-amber-100' : 'bg-rose-50 text-rose-700 border-rose-100']">风险：{{ selectedDriverInArchive.level }}</span>
                                        <span :class="['px-3.5 py-1.5 rounded-full text-[10px] font-black uppercase tracking-[0.2em] border', currentTheme === 'snow' ? 'bg-slate-100 text-slate-500 border-slate-200' : 'bg-white/5 text-white/50 border-white/10']">违规 {{ selectedDriverInArchive.totalViolations || 0 }} 条</span>
                            </div>
                         </div>
                      </div>
                               <div class="shrink-0 text-right pt-2">
                                  <p class="text-[11px] font-black uppercase tracking-[0.3em] opacity-35">综合评分</p>
                                  <div :class="['mt-4 text-7xl font-black italic tracking-[-0.05em] leading-none', selectedDriverInArchive.score >= 90 ? 'text-emerald-500' : selectedDriverInArchive.score >= 70 ? 'text-amber-500' : 'text-rose-500']">{{ selectedDriverInArchive.score }}</div>
                   </div>
                            </div>
                         </div>

                         <div :class="['px-8 py-2 md:px-14 md:py-3', currentTheme === 'snow' ? 'bg-white' : 'bg-slate-900/72']">
                            <div class="flex-1 leading-relaxed text-[15px]">
                               <section class="animate-fade-in-up">
                                  <div v-if="monthlyMarkdownHtml" 
                                       :class="[
                                         'prose prose-slate max-w-none leading-9 text-[17px] monthly-prose', 
                                         currentTheme === 'snow' 
                                           ? 'prose-headings:text-slate-900 prose-headings:font-black prose-p:text-slate-600 prose-li:text-slate-600 prose-strong:text-slate-900' 
                                           : 'prose-invert prose-headings:text-white prose-headings:font-black prose-p:text-slate-300 prose-li:text-slate-300 prose-strong:text-white'
                                       ]" 
                                       v-html="monthlyMarkdownHtml"></div>
                                  <div v-else :class="['px-10 py-24 text-center opacity-60 flex flex-col items-center gap-8', currentTheme === 'snow' ? 'bg-white' : 'bg-black/40']">
                                     <div class="w-24 h-24 bg-sky-500/8 flex items-center justify-center">
                                        <FileSearch :size="40" class="opacity-20" />
                                     </div>
                                     <div class="space-y-3">
                                        <p class="text-base font-black tracking-[0.2em] uppercase">深度研报生成中</p>
                                        <p class="text-[12px] opacity-40 max-w-md mx-auto">当前数据库中暂无该月报正文。请通过“发布”功能，让 AI 为您解析海量驾驶行为数据，构建多维度的安全风险画像。</p>
                            </div>
                         </div>
                      </section>
                            </div>
                         </div>
                      </div>
                   </div>
                </div>
             </div>
          </div>
       </div>
    </div>

    <!-- 3. 车队详细报告主体 -->
    <div v-else-if="internalActiveSubTab === 'fleet'" class="flex-1 flex flex-col h-full overflow-hidden animate-fade-in relative pb-10">
       <div class="flex items-center justify-between px-6 py-4 border-b shrink-0 bg-white/50 backdrop-blur-md" :class="themeClasses.border">
          <div class="flex gap-1 p-1 bg-black/5">
             <button v-for="t in [{id: 'day', label: '今日'}, {id: 'week', label: '本周'}, {id: 'month', label: '月度'}, {id: 'year', label: '年度'}]" :key="t.id" @click="handleFleetTypeChange(t.id as any)" :class="['px-5 py-1.5 text-[11px] font-black transition-all italic tracking-wider', fleetReportType === t.id ? 'bg-white shadow-sm text-rose-600' : 'opacity-40']">{{ t.label }}</button>
          </div>
          <div class="flex items-center gap-3">
             <div class="hidden md:flex items-center gap-2 px-3 py-2 bg-rose-500/5 border border-rose-500/10 text-rose-600">
                <Sparkles :size="14" />
                <span class="text-[10px] font-black uppercase tracking-[0.2em]">{{ selectedModel }}</span>
          </div>
             <button @click="printReport" class="p-2 rounded-lg hover:bg-black/5 opacity-40 hover:opacity-100 transition-all text-black"><Printer :size="16" /></button>
             <button @click="shareReport(generatedFleetReport.title)" class="p-2 rounded-lg hover:bg-black/5 opacity-40 hover:opacity-100 transition-all text-black"><Share2 :size="16" /></button>
             <button @click="generateReport" :class="['px-4 py-2 rounded-xl text-[11px] font-black tracking-[0.12em] transition-all shadow-sm border', currentTheme === 'snow' ? 'bg-white text-slate-900 border-slate-200 hover:border-sky-300 hover:text-sky-700' : 'bg-white/8 text-white border-white/12 hover:border-blue-300/45 hover:bg-white/12']">重新生成审计</button>
       </div>
          </div>
       <div :class="['flex-1 overflow-y-auto no-scrollbar py-0', currentTheme === 'snow' ? 'bg-white' : 'bg-slate-900']">
          <div v-if="isGeneratingReport" :class="['absolute inset-0 z-50 flex flex-col items-center justify-center space-y-8 animate-fade-in', currentTheme === 'snow' ? 'bg-white/95' : 'bg-slate-900/95']">
             <div class="w-16 h-16 border-2 border-rose-500/20 border-t-rose-600 animate-spin"></div>
             <p class="text-xs font-black uppercase tracking-[0.3em] text-rose-600">正在使用 {{ selectedModel }} 重组行为数据...</p>
                      </div>
          <div class="max-w-[1240px] mx-auto px-0">
             <div class="report-print-root" :class="['shadow-2xl min-h-[1200px] relative overflow-hidden transition-all duration-700', currentTheme === 'snow' ? 'bg-white text-slate-900' : 'bg-slate-900 text-slate-100']">
                <div class="relative px-16 py-6 md:px-20 md:py-6">
                   <div class="space-y-1">
                      <div :class="['pb-2', currentTheme === 'snow' ? 'border-slate-200/60' : 'border-white/8']">
                         <div class="flex justify-between items-start gap-10">
                            <div class="space-y-5 min-w-0 flex-1 pt-4">
                               <div class="space-y-3">
                                  <h1 :class="['text-5xl font-black tracking-[-0.04em] leading-none text-left', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']">车队安全报告</h1>
                   </div>
                               <div class="flex flex-wrap gap-3">
                                  <span class="px-3.5 py-1.5 rounded-full bg-slate-900 text-white text-[10px] font-mono font-black uppercase tracking-[0.2em] shadow-sm">{{ fleetReportType.toUpperCase() }}</span>
                                  <span :class="['px-3.5 py-1.5 rounded-full text-[10px] font-black uppercase tracking-[0.2em] border shadow-sm', generatedFleetReport.riskLevel === '低风险' ? 'bg-emerald-50 text-emerald-700 border-emerald-100' : generatedFleetReport.riskLevel === '中风险' ? 'bg-amber-50 text-amber-700 border-amber-100' : 'bg-rose-50 text-rose-700 border-rose-100']">风险：{{ generatedFleetReport.riskLevel }}</span>
                                  <span :class="['px-3.5 py-1.5 rounded-full text-[10px] font-black uppercase tracking-[0.2em] border', currentTheme === 'snow' ? 'bg-slate-100 text-slate-500 border-slate-200' : 'bg-white/5 text-white/50 border-white/10']">违规 {{ generatedFleetReport.totalViolations || 0 }} 条</span>
                                  <span :class="['px-3.5 py-1.5 rounded-full text-[10px] font-black uppercase tracking-[0.2em] border', currentTheme === 'snow' ? 'bg-slate-100 text-slate-500 border-slate-200' : 'bg-white/5 text-white/50 border-white/10']">覆盖 {{ generatedFleetReport.totalDrivers || 0 }} 人</span>
                </div>
                            </div>
                            <div class="shrink-0 text-right pt-2">
                               <p class="text-[11px] font-black uppercase tracking-[0.3em] opacity-35">综合评分</p>
                               <div :class="['mt-4 text-7xl font-black italic tracking-[-0.05em] leading-none', Number(generatedFleetReport.score) >= 90 ? 'text-emerald-500' : Number(generatedFleetReport.score) >= 70 ? 'text-amber-500' : 'text-rose-500']">{{ generatedFleetReport.score }}</div>
                            </div>
                         </div>
                      </div>

                      <div :class="['px-8 py-2 md:px-14 md:py-3', currentTheme === 'snow' ? 'bg-white' : 'bg-slate-900/72']">
                         <div class="flex-1 leading-relaxed text-[15px]">
                            <section class="animate-fade-in-up">
                               <div v-if="fleetMarkdownHtml" 
                                    :class="[
                                      'prose prose-slate max-w-none leading-9 text-[17px] monthly-prose',
                                      currentTheme === 'snow'
                                        ? 'prose-headings:text-slate-900 prose-headings:font-black prose-p:text-slate-600 prose-li:text-slate-600 prose-strong:text-slate-900'
                                        : 'prose-invert prose-headings:text-white prose-headings:font-black prose-p:text-slate-300 prose-li:text-slate-300 prose-strong:text-white'
                                    ]"
                                    v-html="fleetMarkdownHtml"></div>
                               <div v-else :class="['px-10 py-24 text-center opacity-60 flex flex-col items-center gap-8', currentTheme === 'snow' ? 'bg-white' : 'bg-black/40']">
                                  <div class="w-24 h-24 bg-sky-500/8 flex items-center justify-center">
                                     <FileSearch :size="40" class="opacity-20" />
                                  </div>
                                  <div class="space-y-3">
                                     <p class="text-base font-black tracking-[0.2em] uppercase">车队研报生成中</p>
                                     <p class="text-[12px] opacity-40 max-w-md mx-auto">当前数据库中暂无该范围的车队报告正文。请通过“重新生成审计”功能，让 AI 基于当前时间范围构建车队风险画像。</p>
                         </div>
                      </div>
                   </section>
                         </div>
                      </div>
                   </div>
                </div>
             </div>
          </div>
       </div>
    </div>
  </div>
</template>

<style scoped>
.animate-fade-in {
  animation: fadeIn 0.8s cubic-bezier(0.16, 1, 0.3, 1) forwards;
}

.animate-fade-in-up {
  animation: fadeInUp 0.9s cubic-bezier(0.16, 1, 0.3, 1) forwards;
}

@keyframes fadeIn {
  from { opacity: 0; transform: translateY(30px) scale(0.98); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}

@keyframes fadeInUp {
  from { opacity: 0; transform: translateY(24px); }
  to { opacity: 1; transform: translateY(0); }
}

.no-scrollbar::-webkit-scrollbar {
  display: none;
}

:deep(.prose h1) {
  font-size: 2.6rem;
  line-height: 1.12;
  font-weight: 900;
  letter-spacing: -0.04em;
  margin-top: 0;
  margin-bottom: 1.8rem;
}

:deep(.prose h2) {
  font-size: 1.55rem;
  line-height: 1.35;
  font-weight: 850;
  margin-top: 3rem;
  margin-bottom: 1.1rem;
  padding-left: 1rem;
  border-left: 4px solid rgb(14 116 144 / 0.72);
}

:deep(.prose-invert h2) {
  border-left-color: rgb(96 165 250 / 0.95);
}

:deep(.prose h3) {
  font-size: 1.2rem;
  line-height: 1.55;
  font-weight: 800;
  margin-top: 2.1rem;
  margin-bottom: 0.9rem;
}

:deep(.prose p) {
  margin-top: 1rem;
  margin-bottom: 1rem;
  line-height: 2.05;
}

:deep(.prose ul),
:deep(.prose ol) {
  margin-top: 1rem;
  margin-bottom: 1rem;
  padding-left: 1.5rem;
}

:deep(.prose li) {
  margin-top: 0.45rem;
  margin-bottom: 0.45rem;
  line-height: 1.95;
}

:deep(.prose strong) {
  font-weight: 800;
}

:deep(.monthly-prose blockquote) {
  border-left: none;
}

:deep(.monthly-prose .insight-card) {
  border-left: none;
  padding: 1.2rem 1.4rem;
  border-radius: 1.25rem;
  font-style: normal;
  box-shadow: inset 0 0 0 1px rgb(148 163 184 / 0.12), 0 10px 30px rgb(15 23 42 / 0.04);
}

:deep(.monthly-prose .insight-card--info) {
  background: linear-gradient(180deg, rgb(248 250 252 / 0.96), rgb(241 245 249 / 0.92));
}

:deep(.monthly-prose .insight-card--good) {
  background: linear-gradient(180deg, rgb(236 253 245 / 0.98), rgb(220 252 231 / 0.96));
  box-shadow: inset 0 0 0 1px rgb(16 185 129 / 0.16), 0 10px 30px rgb(16 185 129 / 0.06);
}

:deep(.monthly-prose .insight-card--warn) {
  background: linear-gradient(180deg, rgb(255 251 235 / 0.98), rgb(254 243 199 / 0.96));
  box-shadow: inset 0 0 0 1px rgb(245 158 11 / 0.16), 0 10px 30px rgb(245 158 11 / 0.06);
}

:deep(.monthly-prose .insight-card--danger) {
  background: linear-gradient(180deg, rgb(254 242 242 / 0.98), rgb(254 226 226 / 0.96));
  box-shadow: inset 0 0 0 1px rgb(239 68 68 / 0.16), 0 10px 30px rgb(239 68 68 / 0.06);
}

:deep(.prose blockquote) {
  border-left: none;
  background: linear-gradient(180deg, rgb(248 250 252 / 0.96), rgb(241 245 249 / 0.92));
  padding: 1.2rem 1.4rem;
  border-radius: 1.25rem;
  font-style: normal;
  box-shadow: inset 0 0 0 1px rgb(148 163 184 / 0.12), 0 10px 30px rgb(15 23 42 / 0.04);
}

:deep(.monthly-prose.prose-invert .insight-card--info) {
  background: linear-gradient(180deg, rgb(30 41 59 / 0.82), rgb(15 23 42 / 0.86));
  box-shadow: inset 0 0 0 1px rgb(148 163 184 / 0.14), 0 10px 30px rgb(0 0 0 / 0.14);
}

:deep(.monthly-prose.prose-invert .insight-card--good) {
  background: linear-gradient(180deg, rgb(6 78 59 / 0.42), rgb(20 83 45 / 0.34));
  box-shadow: inset 0 0 0 1px rgb(16 185 129 / 0.22), 0 10px 30px rgb(16 185 129 / 0.06);
}

:deep(.monthly-prose.prose-invert .insight-card--warn) {
  background: linear-gradient(180deg, rgb(120 53 15 / 0.36), rgb(113 63 18 / 0.3));
  box-shadow: inset 0 0 0 1px rgb(245 158 11 / 0.22), 0 10px 30px rgb(245 158 11 / 0.05);
}

:deep(.monthly-prose.prose-invert .insight-card--danger) {
  background: linear-gradient(180deg, rgb(127 29 29 / 0.34), rgb(127 29 29 / 0.26));
  box-shadow: inset 0 0 0 1px rgb(239 68 68 / 0.22), 0 10px 30px rgb(239 68 68 / 0.05);
}

:deep(.prose blockquote p:first-child) {
  margin-top: 0;
}

:deep(.prose blockquote p:last-child) {
  margin-bottom: 0;
}

:deep(.prose hr) {
  margin-top: 2.5rem;
  margin-bottom: 2.5rem;
  opacity: 0.3;
}

:deep(.monthly-prose table) {
  width: 100%;
  border-collapse: collapse;
  margin: 1.5rem 0;
}

:deep(.monthly-prose thead tr) {
  border-bottom: 1px solid rgb(148 163 184 / 0.25);
}

:deep(.monthly-prose tbody tr) {
  border-bottom: 1px solid rgb(148 163 184 / 0.12);
}

:deep(.monthly-prose th),
:deep(.monthly-prose td) {
  text-align: left;
  padding: 0.8rem 0.65rem;
}

:deep(.monthly-prose code) {
  border-radius: 0.5rem;
  padding: 0.15rem 0.45rem;
  font-size: 0.92em;
  background: rgb(148 163 184 / 0.12);
}
</style>
