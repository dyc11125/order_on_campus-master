import request from './request'

export const cartApi = {
  list: () => request.get('/cart'),
  add: (data) => request.post('/cart', data),
  update: (id, data) => request.put(`/cart/${id}`, data),
  remove: (id) => request.delete(`/cart/${id}`),
  clear: () => request.delete('/cart'),
  batchRemove: (ids) => request.delete('/cart/batch', { data: { ids } }),
}
