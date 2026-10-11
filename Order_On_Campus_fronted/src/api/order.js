import request from './request'

export const orderApi = {
  list: (params) => request.get('/orders', { params }),
  detail: (id) => request.get(`/orders/${id}`),
  create: (data) => request.post('/orders', data),
  pay: (id, paymentMethod) => request.post(`/orders/${id}/pay`, { paymentMethod }),
  cancel: (id, reason) => request.post(`/orders/${id}/cancel`, { reason }),
  startPrepare: (id) => request.post(`/orders/${id}/start-prepare`),
  finish: (id) => request.post(`/orders/${id}/finish`),
  pickup: (id, pickupNo) => request.post(`/orders/${id}/pickup`, { pickupNo }),
  confirmPickup: (id, pickupNo) => request.post(`/orders/${id}/confirm-pickup`, { pickupNo }),
  remind: (id) => request.post(`/orders/${id}/remind`),
  pendingCount: () => request.get('/orders/pending-count'),
  /** 订单状态统计（不分页） */
  getStats: (params) => request.get('/orders/stats', { params }),
}
