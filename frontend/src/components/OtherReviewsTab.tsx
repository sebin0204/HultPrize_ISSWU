import { useEffect, useState } from 'react'
import { api } from '../api'
import type { ProductSharedReviews, SharedReviewCard as Card, ShopCode } from '../api/types'
import ErrorNotice from './ErrorNotice'
import { SharedReviewCard, SummaryBars } from './SharedReview'
import { summaryCounts } from '../sharedReview'

// 결과지 '타인 후기' 탭 (2차 와이어 '검사 결과1-1'). 그 상품의 공유 후기 전체를 20개씩 불러 이어 붙인다 (api.md 1-11).
// 와이어의 정렬(최근 검사한 순)과 '나와 불편 요소가 비슷한 사람만 보기'는 1-11에 해당 값이 없어 두지 않았다
export default function OtherReviewsTab({ shop, productId }: { shop: ShopCode; productId: number }) {
  const [data, setData] = useState<ProductSharedReviews | null>(null)
  const [reviews, setReviews] = useState<Card[]>([])
  const [loadingMore, setLoadingMore] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [hideIntro, setHideIntro] = useState(false)

  useEffect(() => {
    let stale = false
    api
      .listProductSharedReviews(shop, productId, 1)
      .then((res) => {
        if (stale) return
        setData(res)
        setReviews(res.reviews)
      })
      .catch((e) => {
        if (!stale) setError(e)
      })
    return () => {
      stale = true
    }
  }, [shop, productId])

  const loadMore = async () => {
    if (!data) return
    setLoadingMore(true)
    setError(null)
    try {
      const res = await api.listProductSharedReviews(shop, productId, data.page + 1)
      setData(res)
      setReviews((prev) => [...prev, ...res.reviews])
    } catch (e) {
      setError(e)
    } finally {
      setLoadingMore(false)
    }
  }
  const loading = loadingMore || (data === null && !error)
  const summary = data?.summary

  return (
    <div className="other-reviews">
      <ErrorNotice error={error} />
      {summary && <p className="or-count">총 {summary.totalCount}개</p>}
      {!hideIntro && (
        <div className="other-intro">
          <p>이 옷을 먼저 입어본<br />안다 사용자들이 남긴 후기에요</p>
          {/* 와이어의 ✕ (8.1px 선 두 개, #252525 1.32) */}
          <button type="button" aria-label="안내 닫기" onClick={() => setHideIntro(true)}>
            <svg width="10" height="10" viewBox="345.3 376.6 10 10" fill="none" aria-hidden>
              <path d="M354.49 377.373L346.373 385.491M354.253 385.491L346.136 377.374" stroke="#252525" strokeWidth="1.32" strokeLinecap="round" />
            </svg>
          </button>
        </div>
      )}
      {summary && summary.totalCount > 0 && (
        <section className="sr-summary">
          <p><b>안다 후기 {summary.totalCount}개</b> <span className="caption">· {summaryCounts(summary)}</span></p>
          <SummaryBars summary={summary} />
          {summary.similarCount != null && (
            <p className="caption">나와 비슷한 감각을 가진 사람 {summary.similarCount}명</p>
          )}
        </section>
      )}
      <div className="sr-list">
        {reviews.map((r) => <SharedReviewCard key={r.reviewId} review={r} showProduct={false} />)}
      </div>
      {!loading && !error && summary?.totalCount === 0 && <p className="empty">아직 공유된 후기가 없어요</p>}
      {loading && <p className="muted center">불러오는 중…</p>}
      {!loading && data?.hasNext && (
        <button type="button" className="btn outline" onClick={() => void loadMore()}>후기 더 보기</button>
      )}
    </div>
  )
}
