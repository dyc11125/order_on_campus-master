import request from './request'

export const platformApi = {
  recalcScores: () => request.post('/windows/scores/recalc'),
  rebuildRanking: (date) => request.post('/rankings/rebuild', null, { params: { date } }),
}