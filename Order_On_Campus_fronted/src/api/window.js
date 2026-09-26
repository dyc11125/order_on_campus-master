import request from './request'

export const windowApi = {
  /** 获取当前管理员管理的窗口列表 */
  getMyWindows() {
    return request.get('/windows/my')
  },
  /** 按食堂ID查询窗口 */
  getByCanteen(canteenId) {
    return request.get('/windows/all', { params: { canteenId } })
  },
}
