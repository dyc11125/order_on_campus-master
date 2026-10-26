import request from './request'

/**
 * 支付接口（支付宝沙箱）
 *
 * 注意本项目的响应契约：request.js 的拦截器会把 SaResult 摊平后 resolve，
 * 并且**只有 401/403 才 reject**，业务失败（code != 200）照样 resolve。
 * 所以下面每个调用方都必须自己判 `res.code === 200`，不能只靠 try-catch。
 *
 * 超时为什么放宽到 20s（默认 10s）：
 * 这两个接口在后端都要**往外发一次真实的 HTTPS 请求**（alipay.trade.query / page.pay），
 * 而「发起支付」还要先 query 一次再 page.pay 一次，是两个来回。
 * 10s 在慢网络下有可能出现「后端其实成功了、前端却先超时报网络错误」——
 * 支付这种场景下，把用户误导成"没付成功"比多等 10 秒糟糕得多。
 */
const PAY_TIMEOUT = 20000

export const payApi = {
  /** 发起支付：返回收银台表单 HTML 字符串（res.data） */
  create: (orderId) => request.post(`/pay/alipay/${orderId}`, null, { timeout: PAY_TIMEOUT }),
  /** 主动查询支付结果：返回 PaySyncVO { orderId, orderNo, paid, orderStatus } */
  sync: (orderId) => request.post(`/pay/alipay/${orderId}/sync`, null, { timeout: PAY_TIMEOUT }),
}