const { request, mediaUrl } = require('../../utils/request');

Page({
  data: {
    list: [], selected: null, appealReason: '', attachmentName: '', searchDateMode: 'day', dateModeLabel: '单日', searchDate: '', riskFilter: 'all', riskLabel: '全部', showClear: false,
  },
  onShow() { this.loadViolations(); },
  async loadViolations() {
    const levelMap = { all: 'all', high: 'high', middle: 'medium' };
    const res = await request({ url: '/api/driver/violations', data: { date: this.data.searchDate, level: levelMap[this.data.riskFilter], scope: this.data.searchDateMode } });
    const list = (res.records || res.list || []).map(item => ({
      ...item,
      timeRange: item.endTime ? `${item.time} - ${item.endTime}` : item.time,
      attachments: item.attachments
        ? item.attachments.map(file => ({ ...file, url: mediaUrl(file.url) }))
        : (item.thumbnail ? [{ name: '违规截图', url: mediaUrl(item.thumbnail) }] : [])
    }));
    this.setData({ list, showClear: !!(this.data.searchDate || this.data.riskFilter !== 'all' || this.data.searchDateMode !== 'day') });
  },
  onDateModeChange(e) {
    const options = [{ value: 'day', label: '单日' }, { value: 'month', label: '全月' }];
    const selected = options[Number(e.detail.value)] || options[0];
    this.setData({ searchDateMode: selected.value, dateModeLabel: selected.label, searchDate: '' }, () => this.loadViolations());
  },
  onDateChange(e) { this.setData({ searchDate: e.detail.value }, () => this.loadViolations()); },
  onRiskChange(e) {
    const options = [{ value: 'all', label: '全部' }, { value: 'high', label: '高风险' }, { value: 'middle', label: '中风险' }];
    const selected = options[Number(e.detail.value)] || options[0];
    this.setData({ riskFilter: selected.value, riskLabel: selected.label }, () => this.loadViolations());
  },
  clearFilters() { this.setData({ searchDateMode: 'day', dateModeLabel: '单日', searchDate: '', riskFilter: 'all', riskLabel: '全部', showClear: false }, () => this.loadViolations()); },
  openDetail(e) { this.setData({ selected: e.currentTarget.dataset.item, attachmentName: '' }); },
  closeDetail() { this.setData({ selected: null, appealReason: '', attachmentName: '' }); },
  onReasonInput(e) { this.setData({ appealReason: e.detail.value }); },
  chooseAttachment() {
    wx.chooseMessageFile({
      count: 1,
      type: 'file',
      success: (res) => {
        const file = res.tempFiles?.[0];
        this.setData({ attachmentName: file?.name || '已添加附件' });
      }
    });
  },
  async submitAppeal() {
    if (!this.data.appealReason) return wx.showToast({ title: '请填写申诉理由', icon: 'none' });
    const violationId = String(this.data.selected.id).replace('VIO-', '');
    await request({ url: `/api/driver/violations/${violationId}/appeal`, method: 'POST', data: { reason: this.data.appealReason } });
    wx.showToast({ title: '申诉已提交', icon: 'success' });
    this.closeDetail();
  },
});
