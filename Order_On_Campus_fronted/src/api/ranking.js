import request from './request'

export const rankingApi = {
  // scope=global | canteen；canteen 时必传 canteenId；periodKey 不传取本周
  list: (params) => request.get('/rankings', { params }),
}