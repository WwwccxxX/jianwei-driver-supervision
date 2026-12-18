const DEFAULT_BASE_URL = require('../config').baseUrl.replace(/\/+$/, '');

// 微信原生页面没有网页的同源根路径，只对项目本地媒体补全地址。
function mediaUrl(path) {
  if (typeof path !== 'string' || !/^\/(uploads|evidence|playback)\//.test(path)) return path;
  return (getApp()?.globalData?.baseUrl || DEFAULT_BASE_URL) + path;
}

function request({ url, method = 'GET', data = {} }) {
  const app = getApp();
  const baseUrl = app?.globalData?.baseUrl || DEFAULT_BASE_URL;
  const isAuthLogin = url === '/api/auth/login';
  return new Promise((resolve, reject) => {
    wx.request({
      url: `${baseUrl}${url}`,
      method,
      data,
      header: {
        'Content-Type': 'application/json',
        Authorization: !isAuthLogin && app.globalData?.token ? `Bearer ${app.globalData.token}` : '',
      },
      success(res) {
        const body = res.data || {};
        if (res.statusCode >= 200 && res.statusCode < 300 && body.code === 200) {
          resolve(body.data);
          return;
        }
        reject(new Error(body.message || '请求失败'));
      },
      fail() {
        reject(new Error('无法连接后端，请检查服务地址与合法域名设置'));
      },
    });
  });
}

module.exports = { request, mediaUrl, BASE_URL: DEFAULT_BASE_URL };
