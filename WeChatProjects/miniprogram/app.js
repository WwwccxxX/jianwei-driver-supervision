const config = require('./config');

App({
  onLaunch() {
    const token = wx.getStorageSync('token') || '';
    const driver = wx.getStorageSync('driverProfile') || null;
    this.globalData = {
      baseUrl: config.baseUrl.replace(/\/+$/, ''),
      webBaseUrl: config.webBaseUrl.replace(/\/+$/, ''),
      token,
      driver,
      ttsEnabled: true,
      lastBroadcastKey: '',
    };
  },

  setToken(token) {
    this.globalData.token = token || '';
    if (token) wx.setStorageSync('token', token);
    else wx.removeStorageSync('token');
  },

  setDriverProfile(profile) {
    this.globalData.driver = profile || null;
    if (profile) wx.setStorageSync('driverProfile', profile);
    else wx.removeStorageSync('driverProfile');
  },

  clearAuth() {
    this.setToken('');
    this.setDriverProfile(null);
  },
});
