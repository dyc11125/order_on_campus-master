import request from './request'

export const seckillApi = {
  /** 活动列表（游客可访问，remaining 实时取自 Redis） */
  list: (params) => request.get('/seckill/activities', { params }),
  create: (data) => request.post('/seckill/activities', data),
  update: (id, data) => request.put(`/seckill/activities/${id}`, data),
  disable: (id) => request.post(`/seckill/activities/${id}/disable`),
  /** 删除活动（仅「已停用/已结束」可删，历史订单保留） */
  remove: (id) => request.delete(`/seckill/activities/${id}`),
  /** 手动预热（演示/压测用，正常由后端定时任务预热） */
  preheat: (id) => request.post(`/seckill/activities/${id}/preheat`),
  /** 抢购（学生） */
  seckill: (id, data) => request.post(`/seckill/activities/${id}/seckill`, data || {}),
}
