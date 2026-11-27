import request from '@/utils/request'

export default {
  list() {
    return request.get('/subscriptions')
  },
  detect(data) {
    return request.post('/subscriptions/detect', data)
  },
  create(data) {
    return request.post('/subscriptions', data)
  },
  get(id) {
    return request.get(`/subscriptions/${id}`)
  },
  refresh(id) {
    return request.post(`/subscriptions/${id}/refresh`)
  },
  remove(id) {
    return request.delete(`/subscriptions/${id}`)
  },
  items(id, params) {
    return request.get(`/subscriptions/${id}/items`, { params })
  },
  item(id, itemId) {
    return request.get(`/subscriptions/${id}/items/${itemId}`)
  },
  itemByPath(id, path) {
    return request.get(`/subscriptions/${id}/items/by-path`, { params: { path } })
  },
  markRead(id, itemId) {
    return request.put(`/subscriptions/${id}/items/${itemId}/read`)
  },
  markAllRead(id) {
    return request.put(`/subscriptions/${id}/read-all`)
  },
  tree(id) {
    return request.get(`/subscriptions/${id}/tree`)
  },
  search(id, q) {
    return request.get(`/subscriptions/${id}/search`, { params: { q } })
  }
}
