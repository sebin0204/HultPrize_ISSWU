import type { HistoryItem, InspectionResult, WearReviewResponse } from '../api/types'

// docs/api.md 1-4, 1-5, 1-7의 예시 JSON을 그대로 옮긴 mock 데이터 (실제 분석 결과가 아님)
export const mockInspection: InspectionResult = {
  inspectionId: 12,
  source: 'URL',
  createdAt: '2026-12-10T14:30:00',
  product: {
    name: '울 혼방 라운드 니트',
    url: 'https://example.com/product/123',
    imageUrl: null,
    materials: [
      { code: 'WOOL', label: '울', percent: 30 },
      { code: 'ACRYLIC', label: '아크릴', percent: 70 },
    ],
  },
  summary: { basis: 'PROFILE', safeCount: 3, cautionCount: 2 },
  items: [
    {
      code: 'NECK_TAG',
      label: '목 뒤 태그',
      verdict: 'CAUTION',
      evidences: [{ source: 'REVIEW', text: '목 뒤 태그가 따가워서 잘랐어요' }],
    },
    {
      code: 'WOOL',
      label: '울',
      verdict: 'CAUTION',
      evidences: [
        { source: 'PRODUCT', text: '울 30%' },
        { source: 'REVIEW', text: '입으면 목이 까슬해요' },
      ],
    },
    { code: 'WAIST_BAND', label: '허리 고무줄', verdict: 'SAFE', evidences: [] },
    { code: 'CUFF_TIGHT', label: '소매 조임', verdict: 'SAFE', evidences: [] },
    { code: 'BACK_PRINT', label: '프린트 뒷면', verdict: 'SAFE', evidences: [] },
  ],
  axisScores: { ROUGHNESS: 4, PRESSURE: 1, WEIGHT: 2, SEAM: 1, TAG: 3, HEAT: 2 },
  highlightAxes: ['ROUGHNESS', 'PRESSURE', 'TAG', 'HEAT'],
  purchased: false,
}

export const mockHistory: HistoryItem[] = [
  { inspectionId: 12, productName: '울 혼방 라운드 니트', imageUrl: null, safeCount: 3, cautionCount: 2, purchased: true, wearReviewed: false, createdAt: '2026-12-10T14:30:00' },
  { inspectionId: 11, productName: '코튼 맨투맨', imageUrl: null, safeCount: 4, cautionCount: 1, purchased: true, wearReviewed: false, createdAt: '2026-12-09T11:02:00' },
  { inspectionId: 10, productName: '기모 조거 팬츠', imageUrl: null, safeCount: 2, cautionCount: 3, purchased: false, wearReviewed: false, createdAt: '2026-12-08T20:15:00' },
  { inspectionId: 9, productName: '린넨 셔츠', imageUrl: null, safeCount: 5, cautionCount: 0, purchased: true, wearReviewed: true, createdAt: '2026-12-07T09:40:00' },
]

export const mockSuggestions: WearReviewResponse = {
  profileSuggestions: [
    { code: 'ACRYLIC', label: '아크릴', reason: '아크릴이 들어간 옷에서 불편 기록이 3번 있었어요' },
  ],
}
