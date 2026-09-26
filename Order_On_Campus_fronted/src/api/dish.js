import request from './request'

export const dishApi = {
  list: (params) => request.get('/dishes', { params }),
  /** 菜品统计（不分页） */
  getStats: (params) => request.get('/dishes/stats', { params }),
  create: (data) => request.post('/dishes', data),
  update: (id, data) => request.put(`/dishes/${id}`, data),
  remove: (id) => request.delete(`/dishes/${id}`),
  updateStock: (id, stock) => request.patch(`/dishes/${id}/stock`, { stock }),
}
