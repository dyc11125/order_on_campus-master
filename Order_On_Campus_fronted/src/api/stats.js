import request from './request'

export const statsApi = {
  window: (windowId, params) => request.get(`/stats/window/${windowId}`, { params }),
  overview: (params) => request.get('/stats/overview', { params }),
  dailyRevenue: (params) => request.get('/stats/daily-revenue', { params }),
}
