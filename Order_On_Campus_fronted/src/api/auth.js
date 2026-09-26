import request from './request'

export const authApi = {
  // ========== 认证相关（SecurityController: /api/v1/auth） ==========
  login: data => request.post('/auth/login', data),
  register: data => request.post('/auth/register', data),
  logout: () => request.post('/auth/logout'),
  getMe: () => request.get('/auth/me'),
  updateMyProfile: (data) => request.put('/auth/users', data),       // 自己修改个人信息
  changeMyPassword: (data) => request.put('/auth/users/password', data), // 自己修改密码

  // ========== 用户管理（UserController: /api/v1/users） ==========
  listUsers: (params) => request.get('/users', { params }),
  updateUser: (id, data) => request.put(`/users/${id}`, data),
}
