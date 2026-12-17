import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { api } from '../api'
import type { ProductSharedReviews, SharedReviewCard as Card } from '../api/types'
import ErrorNotice from '../components/ErrorNotice'
import { SharedReviewRow, SummaryBars } from '../components/SharedReview'
import { summaryCounts, useInspectAgain } from '../sharedReview'
import { GARMENT_TYPE_LABEL, SHOP_LABEL } from '../constants/codes'
import { displayProductName } from '../productName'

// F-27 옷별 후기 모아 보기 (와이어프레임 ③). 후기 탭 카드의 옷 이름이나 결과지의 '모두 보기'에서 들어온다 (api.md 1-11)
export default function ProductReviewsPage() {
  const navigate = useNavigate()
  const inspectAgain = useInspectAgain()
  const { shop = '', productId = '' } = useParams()
  const id = Number(productId)
  const [data, setData] = useState<ProductSharedReviews | null>(null)
  const [reviews, setReviews] = useState<Card[]>([])
  const [loadingMore, setLoadingMore] = useState(false)
  const [error, setError] = useState<unknown>(null)

  useEffect(() => {
    let stale = false
    api
      .listProductSharedReviews(shop, id, 1)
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
  }, [shop, id])

  const loadMore = async () => {
    if (!data) return
    setLoadingMore(true)
    setError(null)
    try {
      const res = await api.listProductSharedReviews(shop, id, data.page + 1)
      setData(res)
      setReviews((prev) => [...prev, ...res.reviews])
    } catch (e) {
      setError(e)
    } finally {
      setLoadingMore(false)
    }
  }
  const loading = loadingMore || (data === null && !error)

  // 상품 정보는 후기 카드에 같이 온다. 공유 후기가 없으면 상품 정보도 없다
  const product = reviews[0]?.product ?? null
  const summary = data?.summary
  const meta = product
    ? [SHOP_LABEL[product.shop] ?? product.shop, GARMENT_TYPE_LABEL[product.garmentType ?? 'OTHER'],
      product.materials.map((m) => (m.percent != null ? `${m.label} ${m.percent}%` : m.label)).join(' ')]
        .filter(Boolean)
        .join(' · ')
    : ''

  return (
    <div>
      <div className="topbar left">
        <button type="button" className="back" aria-label="뒤로" onClick={() => navigate(-1)}>‹</button>
        이 옷 후기
      </div>
      <div className="product-reviews">
        <ErrorNotice error={error} />
        {product && (
          <div className="sr-product">
            {product.imageUrl ? <img className="hist-thumb" src={product.imageUrl} alt="" /> : <div className="hist-thumb" />}
            <div>
              <b className="sr-name">{displayProductName(product.name)}</b>
              <span className="caption">{meta}</span>
            </div>
          </div>
        )}

        {summary && summary.totalCount > 0 && (
          <section className="sr-summary">
            <p><b>Itchless 후기 {summary.totalCount}개</b> <span className="caption">· {summaryCounts(summary)}</span></p>
            <SummaryBars summary={summary} />
            {summary.similarCount != null && (
              <p className="caption">나와 비슷한 감각을 가진 사람 {summary.similarCount}명</p>
            )}
          </section>
        )}

        {product && (
          <div className="sr-actions">
            <button type="button" className="btn small sr-inspect" onClick={() => inspectAgain(product.url)}>내 기준으로 검사하기</button>
            <a className="btn small outline" href={product.url} target="_blank" rel="noopener noreferrer">상품 보러 가기</a>
          </div>
        )}

        <div className="sr-rows">
          {reviews.map((r) => <SharedReviewRow key={r.reviewId} review={r} />)}
        </div>
        {!loading && !error && summary?.totalCount === 0 && <p className="empty">아직 공유된 후기가 없어요</p>}
        {loading && <p className="muted center">불러오는 중…</p>}
        {!loading && data?.hasNext && (
          <button type="button" className="btn outline" onClick={() => void loadMore()}>후기 더 보기</button>
        )}
        <p className="sr-note caption">옷 종류는 AI가 상품 이름을 보고 자동으로 분류해요.</p>
      </div>
    </div>
  )
}
