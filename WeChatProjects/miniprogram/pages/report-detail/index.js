const { request } = require('../../utils/request');

function markdownToNodes(markdown) {
  return String(markdown || '')
    .split('\n')
    .filter(Boolean)
    .map((line) => {
      if (line.startsWith('# ')) return { name: 'div', attrs: { class: 'md-h1' }, children: [{ type: 'text', text: line.slice(2) }] };
      if (line.startsWith('## ')) return { name: 'div', attrs: { class: 'md-h2' }, children: [{ type: 'text', text: line.slice(3) }] };
      if (line.startsWith('- ')) return { name: 'div', attrs: { class: 'md-li' }, children: [{ type: 'text', text: `• ${line.slice(2)}` }] };
      return { name: 'div', attrs: { class: 'md-p' }, children: [{ type: 'text', text: line }] };
    });
}

Page({
  data: { report: null, reportNodes: [] },
  async onLoad(query) {
    const report = await request({ url: `/api/driver/monthly-reports/${query.id}` });
    if (!report) {
      wx.showToast({ title: '报告不存在', icon: 'none' });
      setTimeout(() => wx.navigateBack({ delta: 1 }), 500);
      return;
    }
    this.setData({ report, reportNodes: markdownToNodes(report.reportMarkdown || '') });
  },
});
