const { request } = require('../../utils/request');

let pollTimer = null;

function formatAlert(alert) {
  if (!alert) return null;
  return Object.assign({}, alert, {
    type: alert.type || '实时提醒',
    voiceText: alert.voiceText || alert.content || '请注意安全驾驶',
    level: alert.level || '提示',
    time: alert.time || alert.startTime || '',
  });
}

Page({
  data: {
    running: false,
    showAlertModal: false,
    cameraAuthorized: false,
    cameraError: '',
    actionLoading: false,
    uploadTip: '小程序原生 camera 仅用于本地预览，当前页面只保留原生监控 UI，并通过真实接口刷新行程与违规数据。',
    safetyScore: '--',
    durationMinutes: 0,
    currentAlert: null,
    violations: [],
  },

  onLoad(query) {
    if (query.autoStart === '1') {
      this.autoStart = true;
    }
  },

  onShow() {
    this.ensureCameraPermission();
    this.loadMonitor();
    this.startPolling();
  },

  onHide() {
    this.stopPolling();
  },

  onUnload() {
    this.stopPolling();
  },

  async ensureCameraPermission() {
    try {
      const settings = await new Promise((resolve, reject) => wx.getSetting({ success: resolve, fail: reject }));
      const authorized = !!settings.authSetting['scope.camera'];
      this.setData({ cameraAuthorized: authorized, cameraError: authorized ? '' : '请授权摄像头后开始实时监控' });
    } catch (error) {
      this.setData({ cameraAuthorized: false, cameraError: '摄像头权限检测失败' });
    }
  },

  requestCameraPermission() {
    wx.authorize({
      scope: 'scope.camera',
      success: () => this.setData({ cameraAuthorized: true, cameraError: '' }),
      fail: () => wx.openSetting({ success: () => this.ensureCameraPermission() })
    });
  },

  startPolling() {
    if (pollTimer) return;
    pollTimer = setInterval(() => this.loadMonitor(), 10000);
  },

  stopPolling() {
    if (!pollTimer) return;
    clearInterval(pollTimer);
    pollTimer = null;
  },

  async loadMonitor() {
    try {
      const res = await request({ url: '/api/driver/monitor/current' });
      const currentAlert = formatAlert(res.currentAlert);
      const hasNewAlert = currentAlert && (!this.data.currentAlert || this.data.currentAlert.id !== currentAlert.id);
      this.setData({
        running: res.tripStatus === 'running',
        safetyScore: res.safetyScore === undefined || res.safetyScore === null ? '--' : res.safetyScore,
        durationMinutes: res.durationMinutes || 0,
        currentAlert,
        violations: (res.violations || []).map(formatAlert),
        showAlertModal: !!hasNewAlert,
      });
      if (this.autoStart && res.tripStatus !== 'running') {
        this.autoStart = false;
        await this.startDriving();
      }
    } catch (error) {
      wx.showToast({ title: error.message || '加载监控状态失败', icon: 'none' });
    }
  },

  async startDriving() {
    if (this.data.actionLoading || this.data.running) return;
    if (!this.data.cameraAuthorized) {
      this.requestCameraPermission();
      return;
    }
    this.setData({ actionLoading: true });
    try {
      await request({ url: '/api/driver/trips/start', method: 'POST' });
      wx.showToast({ title: '行程已开始', icon: 'success' });
      await this.loadMonitor();
    } catch (error) {
      wx.showToast({ title: error.message || '开始驾驶失败', icon: 'none' });
    } finally {
      this.setData({ actionLoading: false });
    }
  },

  async endDriving() {
    if (this.data.actionLoading) return;
    this.setData({ actionLoading: true });
    try {
      await request({ url: '/api/driver/trips/end', method: 'POST' });
      wx.showToast({ title: '已结束行程', icon: 'success' });
      await this.loadMonitor();
    } catch (error) {
      wx.showToast({ title: error.message || '结束驾驶失败', icon: 'none' });
    } finally {
      this.setData({ actionLoading: false });
    }
  },

  closeAlertModal() {
    this.setData({ showAlertModal: false });
  },
});
