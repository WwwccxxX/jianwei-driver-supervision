const { request } = require('../../utils/request');
Page({
  data: { list: [], selected: null },
  async onShow() {
    const res = await request({ url: '/api/announcements' });
    this.setData({ list: res.list || [] });
  },
  async openDetail(e) {
    const item = e.currentTarget.dataset.item;
    this.setData({ selected: item });
    if (!item.isRead) {
      try { await request({ url: `/api/announcements/${item.id}/read`, method: 'POST' }); } catch (_) {}
    }
  },
  closeDetail() { this.setData({ selected: null }); },
});
