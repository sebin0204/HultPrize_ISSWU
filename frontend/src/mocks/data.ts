import type { HistoryItem, InspectionResult, SharedReviewCard, WearReviewResponse } from '../api/types'

// docs/api.md 1-4, 1-5, 1-7의 예시 JSON을 그대로 옮긴 mock 데이터 (실제 분석 결과가 아님)
const NOT_FOUND_STRUCTURE = '상품 정보와 리뷰에서 관련 내용을 찾지 못했어요'
export const mockInspection: InspectionResult = {
  inspectionId: 12,
  source: 'URL',
  createdAt: '2026-12-10T14:30:00',
  product: {
    name: '울 혼방 라운드 니트',
    url: 'https://example.com/product/123',
    imageUrl: null,
    shopName: '29CM',
    // 면은 codes.md에 없는 소재라 code가 null이다
    materials: [
      { code: 'WOOL', label: '울', percent: 30 },
      { code: 'ACRYLIC', label: '아크릴', percent: 60 },
      { code: null, label: '면', percent: 10 },
    ],
  },
  summary: { basis: 'PROFILE', safeCount: 4, cautionCount: 3, unknownCount: 1, reviewCount: 100 },
  items: [
    {
      code: 'NECK_TAG',
      label: '제품 태그',
      verdict: 'CAUTION',
      evidences: [{ source: 'REVIEW', text: '목 뒤 태그가 따가워서 잘랐어요' }],
      note: null,
      relatedAxis: null,
    },
    {
      code: 'WOOL',
      label: '울',
      verdict: 'CAUTION',
      evidences: [
        { source: 'PRODUCT', text: '울 30%' },
        { source: 'REVIEW', text: '입으면 목이 까슬해요' },
      ],
      note: null,
      relatedAxis: null,
    },
    // 프로필에 없지만 내 기준 축(까슬거림 4점)에서 탐지돼 더해진 관련 주의 (api.md 1-4 예시)
    {
      code: 'ROUGH_TEXTURE',
      label: '거친 소재',
      verdict: 'CAUTION',
      evidences: [{ source: 'REVIEW', text: '원단이 좀 거칠어요' }],
      note: null,
      relatedAxis: 'ROUGHNESS',
    },
    { code: 'WAIST_BAND', label: '허리 고무줄', verdict: 'SAFE', evidences: [], note: NOT_FOUND_STRUCTURE, relatedAxis: null },
    { code: 'CUFF_TIGHT', label: '소매 조임', verdict: 'SAFE', evidences: [], note: NOT_FOUND_STRUCTURE, relatedAxis: null },
    { code: 'BACK_PRINT', label: '프린트 뒷면', verdict: 'SAFE', evidences: [], note: NOT_FOUND_STRUCTURE, relatedAxis: null },
    { code: 'STATIC', label: '정전기 나는 소재', verdict: 'SAFE', evidences: [], note: '리뷰에서 관련 언급을 찾지 못했어요', relatedAxis: null },
    // 확인 불가(api.md 1-4) 화면을 시험하려고 넣은 항목
    { code: 'PATCH_TRIM', label: '자수·와펜·레이스', verdict: 'UNKNOWN', evidences: [], note: '캡처에서 관련 내용을 찾지 못했어요', relatedAxis: null },
  ],
  axisScores: { ROUGHNESS: 4, PRESSURE: 1, WEIGHT: 2, SEAM: 1, TAG: 3, HEAT: 2 },
  highlightAxes: ['ROUGHNESS', 'PRESSURE', 'TAG', 'HEAT'],
  purchased: false,
  wearReview: null,
  // 공유 후기 요약은 mockApi가 mockSharedReviews로 채운다
  sharedReviews: null,
}

export const mockHistory: HistoryItem[] = [
  { inspectionId: 12, productName: '울 혼방 라운드 니트', imageUrl: null, safeCount: 3, cautionCount: 2, unknownCount: 0, purchased: true, wearReviewed: false, createdAt: '2026-12-10T14:30:00' },
  { inspectionId: 11, productName: '코튼 맨투맨', imageUrl: null, safeCount: 4, cautionCount: 1, unknownCount: 0, purchased: true, wearReviewed: false, createdAt: '2026-12-09T11:02:00' },
  { inspectionId: 10, productName: '기모 조거 팬츠', imageUrl: null, safeCount: 2, cautionCount: 3, unknownCount: 0, purchased: false, wearReviewed: false, createdAt: '2026-12-08T20:15:00' },
  { inspectionId: 9, productName: '린넨 셔츠', imageUrl: null, safeCount: 5, cautionCount: 0, unknownCount: 0, purchased: true, wearReviewed: true, createdAt: '2026-12-07T09:40:00' },
]

export const mockSuggestions: WearReviewResponse = {
  profileSuggestions: [
    { code: 'ACRYLIC', label: '아크릴', reason: '아크릴이 들어간 옷에서 불편 기록이 3번 있었어요' },
    { code: 'NECK_TAG', label: '제품 태그', reason: "'제품 태그' 때문에 불편했던 기록이 3번 있었어요" },
  ],
}

// 후기 탭(api.md 1-10) 목업. 다른 사람들이 공유한 후기 (최신순)
const KNIT = {
  shop: '29CM', productId: 2245061, name: '울 혼방 라운드 니트', url: 'https://www.29cm.co.kr/products/2245061',
  imageUrl: null, garmentType: 'TOP' as const,
  materials: [{ code: 'ACRYLIC' as const, label: '아크릴', percent: 60 }, { code: 'WOOL' as const, label: '울', percent: 30 }, { code: null, label: '면', percent: 10 }],
}
const TEE = {
  shop: '29CM', productId: 3355094, name: '9oz USA Cotton Tubular Tee', url: 'https://www.29cm.co.kr/products/3355094',
  imageUrl: null, garmentType: null,
  materials: [{ code: null, label: '면', percent: 100 }],
}
const PANTS = {
  shop: '29CM', productId: 3445861, name: 'Vertical banding pants', url: 'https://www.29cm.co.kr/products/3445861',
  imageUrl: null, garmentType: 'BOTTOM' as const,
  materials: [{ code: 'POLYESTER' as const, label: '폴리에스터', percent: 95 }, { code: 'SPANDEX' as const, label: '스판덱스', percent: 5 }],
}
export const mockSharedReviews: SharedReviewCard[] = [
  { reviewId: 31, content: '세탁해도 부드럽고 목 늘어남도 없어요. 하루 종일 입어도 편했어요.', nickname: '보들보들', mine: false, similarSense: true, rating: 5, feeling: 'COMFORTABLE', discomforts: [], otherCode: null, bodyParts: [], createdAt: '2026-12-12T20:10:00', product: TEE },
  { reviewId: 30, content: '목 부분이 까슬해서 오래 입기 힘들었어요. 안에 티를 받쳐 입어야 할 것 같아요. 소매 끝도 조금 조여서 손목이 답답했고, 세탁 후에는 더 뻣뻣해졌어요.', nickname: '가을타는중', mine: false, similarSense: true, rating: 2, feeling: 'UNCOMFORTABLE', discomforts: ['PRICKLY_TEXTURE', 'NECK_TIGHT'], otherCode: null, bodyParts: ['NECK'], createdAt: '2026-12-11T09:30:00', product: KNIT },
  { reviewId: 29, content: '허리 밴딩이 편해요.', nickname: '민감피부', mine: false, similarSense: false, rating: 4, feeling: 'COMFORTABLE', discomforts: [], otherCode: null, bodyParts: [], createdAt: '2026-12-10T13:00:00', product: PANTS },
  { reviewId: 28, content: null, nickname: '포근한하루', mine: false, similarSense: true, rating: 1, feeling: 'UNCOMFORTABLE', discomforts: ['PRICKLY_TEXTURE'], otherCode: 'NECK_TAG', bodyParts: ['NECK', 'ARM'], createdAt: '2026-12-09T18:45:00', product: KNIT },
  { reviewId: 27, content: null, nickname: '잠옷러버', mine: false, similarSense: false, rating: null, feeling: 'COMFORTABLE', discomforts: [], otherCode: null, bodyParts: [], createdAt: '2026-12-07T08:15:00', product: KNIT },
]
