import request from './request'

export const canteenApi = {
  list: (params) => request.get('/canteens', { params }),
  all: () => request.get('/canteens/all'),
  detail: (id) => request.get(`/canteens/${id}`),
  create: (data) => request.post('/canteens', data),
  update: (id, data) => request.put(`/canteens/${id}`, data),
  remove: (id) => request.delete(`/canteens/${id}`),
  assignAdmin: (id, adminId) => request.put(`/canteens/${id}/assign-admin`, { adminId }),
}

export const userApi = {
  list: (params) => request.get('/users', { params }),
}

export const windowApi = {
  list: (params) => request.get('/windows/all', { params }),
  trust: (id) => request.get(`/windows/${id}/trust`),
  create: (data) => request.post('/windows', data),
  update: (id, data) => request.put(`/windows/${id}`, data),
  remove: (id) => request.delete(`/windows/${id}`),
  assignAdmin: (id, adminId) => request.put(`/windows/${id}/assign-admin`, null, { params: { adminId } }),
}
