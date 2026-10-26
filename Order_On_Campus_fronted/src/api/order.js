import request from './request'

export const orderApi = {
  list: (params) => request.get('/orders', { params }),
  detail: (id) => request.get(`/orders/${id}`),
  create: (data) => request.post('/orders', data),
  // 注：这里原来有个 pay(id, paymentMethod) → POST /orders/{id}/pay。
  // 那个接口是「调用方说付了就付了」——收到请求就把订单置成已支付，全程没有任何网关参与，
  // 任何登录用户都能把自己的订单零成本刷成已支付。已随支付改造**删除**（不是"保留+加鉴权"，
  // 留一个能改订单状态的接口无论怎么鉴权都是多余攻击面）。
  // 前端三个支付入口现在统一走 @/utils/alipay 的 startAlipayPay：跳支付宝收银台真付款。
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
