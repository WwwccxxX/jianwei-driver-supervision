const { request, mediaUrl } = require('../../utils/request');

Page({
  data: {
    profile: null,
    editing: false,
    saving: false,
    changingPassword: false,
    passwordForm: { oldPassword: '', newPassword: '', confirmPassword: '' },
    form: { realName: '', phone: '', email: '', address: '' }
  },
  async onShow() { await this.loadProfile(); },
  async loadProfile() {
    const profile = await request({ url: '/api/driver/profile' });
    const docs = (profile.docs || []).map(item => ({ ...item, fileUrl: mediaUrl(item.fileUrl) || '' }));
    this.setData({
      profile: {
        ...profile,
        tags: profile.tags || [],
        documents: docs,
      },
      form: {
        realName: profile.name || '',
        phone: profile.phone || '',
        email: profile.email || '',
        address: profile.address || '',
      }
    });
  },
  toggleEdit() {
    if (this.data.editing) {
      this.saveProfile();
      return;
    }
    this.setData({ editing: true, changingPassword: false, passwordForm: { oldPassword: '', newPassword: '', confirmPassword: '' } });
  },
  togglePasswordEdit() {
    if (!this.data.editing) return;
    this.setData({ changingPassword: !this.data.changingPassword, passwordForm: { oldPassword: '', newPassword: '', confirmPassword: '' } });
  },
  onRealNameInput(e) { this.setData({ 'form.realName': e.detail.value }); },
  onPhoneInput(e) { this.setData({ 'form.phone': e.detail.value }); },
  onEmailInput(e) { this.setData({ 'form.email': e.detail.value }); },
  onAddressInput(e) { this.setData({ 'form.address': e.detail.value }); },
  onOldPasswordInput(e) { this.setData({ 'passwordForm.oldPassword': e.detail.value }); },
  onNewPasswordInput(e) { this.setData({ 'passwordForm.newPassword': e.detail.value }); },
  onConfirmPasswordInput(e) { this.setData({ 'passwordForm.confirmPassword': e.detail.value }); },
  async saveProfile() {
    const { realName, phone, email } = this.data.form;
    if (!realName.trim()) return wx.showToast({ title: '请输入姓名', icon: 'none' });
    if (phone && !/^1\d{10}$/.test(phone)) return wx.showToast({ title: '手机号格式不正确', icon: 'none' });
    if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) return wx.showToast({ title: '邮箱格式不正确', icon: 'none' });
    this.setData({ saving: true });
    try {
      await request({
        url: '/api/driver/profile',
        method: 'POST',
        data: {
          realName: this.data.form.realName,
          phone: this.data.form.phone,
          email: this.data.form.email,
          address: this.data.form.address,
        }
      });
      wx.showToast({ title: '保存成功', icon: 'success' });
      this.setData({ editing: false });
      await this.loadProfile();
    } catch (error) {
      wx.showToast({ title: error.message || '保存失败', icon: 'none' });
    } finally {
      this.setData({ saving: false });
    }
  },
  async changePassword() {
    const { oldPassword, newPassword, confirmPassword } = this.data.passwordForm;
    if (!oldPassword || !newPassword || !confirmPassword) return wx.showToast({ title: '请完整填写密码', icon: 'none' });
    if (newPassword.length < 6) return wx.showToast({ title: '新密码至少6位', icon: 'none' });
    if (newPassword !== confirmPassword) return wx.showToast({ title: '两次输入的新密码不一致', icon: 'none' });
    this.setData({ saving: true });
    try {
      await request({ url: '/api/auth/change-password', method: 'POST', data: { oldPassword, newPassword } });
      wx.showToast({ title: '密码修改成功', icon: 'success' });
      this.setData({ changingPassword: false, passwordForm: { oldPassword: '', newPassword: '', confirmPassword: '' } });
    } catch (error) {
      wx.showToast({ title: error.message || '修改失败', icon: 'none' });
    } finally {
      this.setData({ saving: false });
    }
  },
  uploadAvatar() { wx.showToast({ title: '头像上传待接入后端', icon: 'none' }); },
  handleLogout() {
    wx.showModal({
      title: '退出登录',
      content: '确认退出当前账号吗？',
      success: (res) => {
        if (!res.confirm) return;
        const app = getApp();
        app.clearAuth();
        wx.reLaunch({ url: '/pages/login/index' });
      }
    });
  },
});
