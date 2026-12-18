function speakViolation(text, key) {
  const app = getApp();
  if (!app.globalData.ttsEnabled || !text) return;
  if (app.globalData.lastBroadcastKey === key) return;
  app.globalData.lastBroadcastKey = key;
  wx.showToast({ title: text, icon: 'none', duration: 2200 });
}

module.exports = { speakViolation };
