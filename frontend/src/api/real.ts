import { apiFetch } from './client'
import type { Api } from './index'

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
  signup: (request) =>
    apiFetch('/api/auth/signup', { method: 'POST', body: JSON.stringify(request), authRequest: true }),
  login: (request) =>
    apiFetch('/api/auth/login', { method: 'POST', body: JSON.stringify(request), authRequest: true }),
  getMe: () => apiFetch('/api/me'),
}
