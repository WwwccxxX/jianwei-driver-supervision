<template>
  <div v-if="home" class="page-home">
    <div class="hero">
      <div class="hero-top">
        <div class="hero-chip">驾驶员工作台</div>
        <button class="hero-action" @click="goMonitor">开始驾驶</button>
      </div>
      <div class="hero-score-line">
        <div class="hero-score">{{ home.safetyScore }}</div>
        <div class="hero-score-note">安全评分 · {{ home.currentTripStatus }}</div>
      </div>
      <div class="hero-metrics">
        <div class="metric metric-wide"><div class="metric-value">{{ home.todayDriveMinutes }}</div><div class="metric-label">今日驾驶(min)</div></div>
        <div class="metric metric-wide"><div class="metric-value">{{ home.currentTripStatus }}</div><div class="metric-label">驾驶状态</div></div>
        <div class="metric metric-wide"><div class="metric-value">{{ home.todayTripCount }}</div><div class="metric-label">今日行程数</div></div>
      </div>
    </div>
    
    <div class="quick-grid">
      <RouterLink class="quick-card" to="/h5/trips"><div class="quick-title">行程记录</div><div class="quick-desc">查看历史出车与回放</div></RouterLink>
      <RouterLink class="quick-card" to="/h5/violations"><div class="quick-title">违规记录</div><div class="quick-desc">处理违规与发起申诉</div></RouterLink>
      <RouterLink class="quick-card" to="/h5/reports"><div class="quick-title">安全报告</div><div class="quick-desc">浏览本月与年度报告</div></RouterLink>
      <RouterLink class="quick-card" to="/h5/profile"><div class="quick-title">个人中心</div><div class="quick-desc">管理资料与证件</div></RouterLink>
    </div>

    <div class="news-block card-block">
      <div class="block-head"><div class="block-title">新闻动态</div></div>
      <div class="news-summary">{{ home.newsSummary || '请根据实时监控提醒安全出车。' }}</div>
      <div v-if="!home.newsList?.length" class="news-item">
        <div class="news-title">当前暂无更多动态</div>
        <div class="news-meta">请关注下方公告</div>
      </div>
      <div v-for="item in home.newsList || []" :key="item.id" class="news-item">
        <div class="news-title">{{ item.title }}</div>
        <div class="news-meta">{{ item.source }} · {{ item.time }}</div>
      </div>
    </div>

    <div class="notice-block card-block">
      <div class="block-head">
        <div class="block-title">公告</div>
        <RouterLink class="notice-link" to="/h5/announcements">查看全部</RouterLink>
      </div>
      <div class="notice-unread">未读 {{ home.unreadAnnouncementCount || 0 }}</div>
      <RouterLink v-if="!home.announcementList?.length" class="notice-item" to="/h5/announcements">
        <div class="notice-title-row"><div class="notice-title">暂无公告</div></div>
        <div class="notice-content">当前没有可展示的公告，点击可进入公告页刷新查看。</div>
      </RouterLink>
      <RouterLink v-for="item in home.announcementList || []" :key="item.id" class="notice-item" to="/h5/announcements">
        <div class="notice-title-row"><div class="notice-title">{{ item.title }}</div><div v-if="!item.isRead" class="unread-dot"></div></div>
        <div class="notice-meta">{{ item.date }}</div>
        <div class="notice-content">{{ item.content }}</div>
      </RouterLink>
    </div>

  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { fetchAnnouncements, fetchDriverHome, type DriverHomeData } from '@/src/api/h5-driver';

const home = ref<DriverHomeData | null>(null);
const router = useRouter();

const goMonitor = async () => {
  try {
    await router.push('/h5/monitor');
  } catch (error) {
    window.alert(error instanceof Error ? error.message : '跳转实时监控失败');
  }
};

onMounted(async () => {
  const [homeData, announcements] = await Promise.all([fetchDriverHome(), fetchAnnouncements()]);
  home.value = {
    ...homeData,
    newsSummary: homeData.newsSummary || '请根据实时监控提醒安全出车。',
    newsList: homeData.newsList || [],
    unreadAnnouncementCount: (announcements.list || []).filter((item) => !item.isRead).length,
    announcementList: announcements.list || [],
  };
});
</script>

<style scoped src="./styles/home.css"></style>
