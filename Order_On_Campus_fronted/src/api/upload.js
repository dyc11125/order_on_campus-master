import request from './request'

export const uploadApi = {
  async uploadImage(file) {
    const form = new FormData()
    form.append('file', file)
    const res = await request.post('/upload', form, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
    return res.data
  },

  async uploadImages(files) {
    return Promise.all(Array.from(files).map(f => this.uploadImage(f)))
  },
}
