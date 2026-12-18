const { request } = require('../../utils/request');

Page({
  data: { tripId: '', playback: null },
  async onLoad(options) {
    const tripId = options.tripId || '';
    const trips = await request({ url: '/api/driver/trips' });
    const target = (trips.history || []).find(item => item.id === tripId) || null;
    this.setData({
      tripId,
      playback: target ? {
        tripId: target.id,
        startTime: target.startTime,
        endTime: target.endTime,
        durationText: target.durationText,
        score: target.score,
        violations: target.violations,
        clips: []
      } : null
    });
  },
});
