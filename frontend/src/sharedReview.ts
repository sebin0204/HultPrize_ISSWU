import { useNavigate } from 'react-router-dom'
import type { SharedReviewSummary, ShopCode } from './api/types'

// 공유 후기 화면들이 같이 쓰는 도우미 (컴포넌트는 components/SharedReview.tsx)

export function productReviewsLink(shop: ShopCode, productId: number): string {
  return `/reviews/product/${encodeURIComponent(shop)}/${productId}`
}

// '내 기준으로 검사하기': 카드의 상품 링크로 링크 검사(api.md 1-2)를 바로 시작한다
export function useInspectAgain() {
  const navigate = useNavigate()
  return (url: string) => navigate('/inspect/link', { state: { url, autoStart: true } })
}

// '잘 입음 1 · 불편 2'
export function summaryCounts(summary: SharedReviewSummary): string {
  return `잘 입음 ${summary.comfortableCount} · 불편 ${summary.uncomfortableCount}`
}
