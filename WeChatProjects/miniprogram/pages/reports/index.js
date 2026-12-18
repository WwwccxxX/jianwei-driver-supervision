const { request } = require('../../utils/request');

Page({
  data: { report: null, filter: 'all', reportList: [], allReportList: [] },
  async onShow() {
    const report = await request({ url: '/api/security-reports/overview' });
    const reportPage = await request({ url: '/api/driver/monthly-reports' });
    const allReportList = reportPage.records || reportPage.list || [];
    this.setData({ report, allReportList }, () => this.applyFilters());
  },
  setFilter(e) {
    const value = e.currentTarget.dataset.value;
    this.setData({ filter: value }, () => this.applyFilters());
  },
  applyFilters() {
    const { filter, allReportList } = this.data;
    const reportList = (allReportList || []).filter(item => {
      const date = String(item.reportMonth || item.date || '');
      if (filter === 'all') return true;
      if (filter === 'month') return /^\d{4}-\d{2}$/.test(date) || date.startsWith('2026-05');
      if (filter === 'year') return date.startsWith('2026');
      return true;
    });
    this.setData({ reportList });
  },
  openDetail(e) {
    const report = e.currentTarget.dataset.item;
    wx.navigateTo({ url: `/pages/report-detail/index?id=${report.id}` });
  },
});
