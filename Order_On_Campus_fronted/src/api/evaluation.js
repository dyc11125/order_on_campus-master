import request from './request'

export const evaluationApi = {
  list: (params) => request.get('/evaluations', { params }),
  create: (data) => request.post('/evaluations', data),
  reply: (id, reply) => request.post(`/evaluations/${id}/reply`, { reply }),
  myList: (params) => request.get('/evaluations/my', { params }),
  myOrders: (windowId) => request.get('/evaluations/my-orders', { params: { windowId } }),
  getByOrder: (orderId) => request.get(`/evaluations/order/${orderId}`),
}
