import request from './request'

export const dishApi = {
  list: (params) => request.get('/dishes', { params }),
  /** 菜品统计（不分页） */
  getStats: (params) => request.get('/dishes/stats', { params }),
  create: (data) => request.post('/dishes', data),
  update: (id, data) => request.put(`/dishes/${id}`, data),
  remove: (id) => request.delete(`/dishes/${id}`),
  // 后端要的是 query 参数 stockCount（DishesController#updateStockCount 用 @RequestParam 接），
  // 不是请求体——传法与 canteen.js 的 assignAdmin 一致。
  updateStock: (id, stockCount) => request.patch(`/dishes/${id}/stock`, null, { params: { stockCount } }),
}
