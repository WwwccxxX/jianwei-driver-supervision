const { request } = require('../../utils/request');

Page({
  data: { home: null },
  onShow() { this.loadData(); },
  async loadData() {
    const [home, announcements] = await Promise.all([
      request({ url: '/api/driver/home' }),
      request({ url: '/api/announcements?page=1&pageSize=3' })
    ]);
    this.setData({
      home: {
        ...home,
        newsSummary: home.newsSummary || '请根据实时监控提醒安全出车。',
        newsList: home.newsList || [],
        unreadAnnouncementCount: announcements.unreadCount || 0,
        announcementList: announcements.list || []
      }
    });
  },
  goAnnouncements() { wx.navigateTo({ url: '/pages/announcements/index' }); },
  async startDriving() {
    wx.navigateTo({ url: '/pages/monitor/index?autoStart=1' });
  },
});
