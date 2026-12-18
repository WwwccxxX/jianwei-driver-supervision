const { request } = require('../../utils/request');

const defaultHistory = [
  { id: 'TRIP2026050801', startTime: '2026-05-08 08:30', endTime: '2026-05-08 10:05', status: '已结束', durationText: '1小时35分钟', score: 96, violations: 0, canPlayback: true },
  { id: 'TRIP2026050703', startTime: '2026-05-07 14:10', endTime: '2026-05-07 15:00', status: '已结束', durationText: '50分钟', score: 88, violations: 1, canPlayback: true }
];

Page({
  data: { activeTrip: null, history: defaultHistory, typeFilter: 'all', searchDate: '', riskLabel: '全部', showClear: false },
  onShow() { this.loadTrips(); },
  async loadTrips() {
    const res = await request({ url: '/api/driver/trips', data: { date: this.data.searchDate, risk: this.data.typeFilter } });
    this.setData({ activeTrip: res.activeTrip, history: res.history || defaultHistory, showClear: !!(this.data.searchDate || this.data.typeFilter !== 'all') });
  },
  onDateChange(e) { this.setData({ searchDate: e.detail.value }, () => this.loadTrips()); },
  onRiskChange(e) {
    const options = [{ value: 'all', label: '全部' }, { value: 'safe', label: '安全行程' }, { value: 'risk', label: '风险行程' }];
    const selected = options[Number(e.detail.value)] || options[0];
    this.setData({ typeFilter: selected.value, riskLabel: selected.label }, () => this.loadTrips());
  },
  clearFilters() { this.setData({ typeFilter: 'all', searchDate: '', riskLabel: '全部', showClear: false }, () => this.loadTrips()); },
  openPlayback(e) {
    const trip = e.currentTarget.dataset.item;
    wx.navigateTo({ url: `/pages/playback/index?tripId=${trip.id}` });
  },
});
