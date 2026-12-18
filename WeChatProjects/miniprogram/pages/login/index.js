Page({
  data: { employeeId: '', password: '', loading: false },
  onEmployeeInput(e) { this.setData({ employeeId: e.detail.value }); },
  onPasswordInput(e) { this.setData({ password: e.detail.value }); },
  async onLogin() {
    this.setData({ loading: true });
    const app = getApp();
    app.clearAuth();
    try {
      const { request } = require('../../utils/request');
      const res = await request({ url: '/api/auth/login', method: 'POST', data: { account: this.data.employeeId, password: this.data.password } });
      app.setToken(res.token);
      app.setDriverProfile(res.userInfo || null);
      wx.switchTab({ url: '/pages/home/index' });
    } catch (error) {
      app.clearAuth();
      wx.showToast({ title: error.message || '登录失败', icon: 'none' });
    } finally {
      this.setData({ loading: false });
    }
  },
});
