import { apiFetch } from './client'
import type { Api } from './index'
import type { SharedReviewsQuery } from './types'

// 후기 탭 필터 → 쿼리 문자열 (api.md 1-10). 안 고른 필터는 보내지 않는다
function sharedReviewsQuery(q: SharedReviewsQuery): string {
  const params = new URLSearchParams({ page: String(q.page) })
  if (q.similar) params.set('similar', 'true')
  if (q.comfortable) params.set('comfortable', 'true')
  if (q.garmentType?.length) params.set('garmentType', q.garmentType.join(','))
  if (q.material?.length) params.set('material', q.material.join(','))
  if (q.excludeMyMaterials) params.set('excludeMyMaterials', 'true')
  if (q.minRating) params.set('minRating', String(q.minRating))
  return params.toString()
}

// 실제 백엔드 호출. docs/api.md 1장의 경로와 같다.
export const realApi: Api = {
  getProfile: () => apiFetch('/api/profile'),
  saveProfile: (profile) =>
    apiFetch('/api/profile', { method: 'PUT', body: JSON.stringify(profile) }),
  inspectByUrl: (url, signal) =>
    apiFetch('/api/inspections', { method: 'POST', body: JSON.stringify({ url }), signal }),
  inspectByCapture: (images, productName, signal) => {
    const form = new FormData()
    images.forEach((file) => form.append('images', file))
    if (productName) form.append('productName', productName)
    return apiFetch('/api/inspections/capture', { method: 'POST', body: form, signal })
  },
  getInspection: (id) => apiFetch(`/api/inspections/${id}`),
  listInspections: () => apiFetch('/api/inspections'),
  markPurchased: (id) => apiFetch(`/api/inspections/${id}/purchase`, { method: 'POST' }),
  deleteInspection: (id) => apiFetch(`/api/inspections/${id}`, { method: 'DELETE' }),
  submitWearReview: (id, review) =>
    apiFetch(`/api/inspections/${id}/wear-review`, {
      method: 'POST',
      body: JSON.stringify(review),
    }),
  listWearReviews: () => apiFetch('/api/wear-reviews'),
  setWearReviewShared: (id, shared) =>
    apiFetch(`/api/inspections/${id}/wear-review/shared`, { method: 'PUT', body: JSON.stringify({ shared }) }),
  listSharedReviews: (query) => apiFetch(`/api/shared-reviews?${sharedReviewsQuery(query)}`),
  listProductSharedReviews: (shop, productId, page) =>
    apiFetch(`/api/products/${encodeURIComponent(shop)}/${productId}/shared-reviews?page=${page}`),
  signup: (request) =>
    apiFetch('/api/auth/signup', { method: 'POST', body: JSON.stringify(request), authRequest: true }),
  login: (request) =>
    apiFetch('/api/auth/login', { method: 'POST', body: JSON.stringify(request), authRequest: true }),
  getMe: () => apiFetch('/api/me'),
  updateNickname: (nickname) => apiFetch('/api/me', { method: 'PUT', body: JSON.stringify({ nickname }) }),
}
