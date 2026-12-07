import { apiFetch } from './client'
import type { Api } from './index'

// 실제 백엔드 호출. docs/api.md 1장의 경로와 같다.
export const realApi: Api = {
  getProfile: () => apiFetch('/api/profile'),
  saveProfile: (profile) =>
    apiFetch('/api/profile', { method: 'PUT', body: JSON.stringify(profile) }),
  inspectByUrl: (url) =>
    apiFetch('/api/inspections', { method: 'POST', body: JSON.stringify({ url }) }),
  inspectByCapture: (images, productName) => {
    const form = new FormData()
    images.forEach((file) => form.append('images', file))
    if (productName) form.append('productName', productName)
    return apiFetch('/api/inspections/capture', { method: 'POST', body: form })
  },
  getInspection: (id) => apiFetch(`/api/inspections/${id}`),
  listInspections: () => apiFetch('/api/inspections'),
  markPurchased: (id) => apiFetch(`/api/inspections/${id}/purchase`, { method: 'POST' }),
  submitWearReview: (id, review) =>
    apiFetch(`/api/inspections/${id}/wear-review`, {
      method: 'POST',
      body: JSON.stringify(review),
    }),
}
