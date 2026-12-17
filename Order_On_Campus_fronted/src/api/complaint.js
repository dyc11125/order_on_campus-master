import request from './request'

export const complaintApi = {
  submit: (data) => request.post('/complaints', data),
  my: () => request.get('/complaints/my'),
  list: (params) => request.get('/complaints', { params }),
  handle: (id, data) => request.put(`/complaints/${id}/handle`, data),
}