Page({
  data: { url: '' },
  onLoad() {
    // H5 使用自己的登录会话，页面地址不携带小程序登录凭据。
    const { webBaseUrl } = getApp().globalData;
    this.setData({ url: `${webBaseUrl}/h5/monitor` });
  }
});
