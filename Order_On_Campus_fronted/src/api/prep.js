import request from './request'

export const prepApi = {
  suggestion: (params) => request.get('/prep/suggestion', { params }),
}