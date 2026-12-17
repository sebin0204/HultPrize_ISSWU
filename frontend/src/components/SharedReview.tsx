import { Link } from 'react-router-dom'
import type { Material, SharedReviewCard as Card, SharedReviewSummary } from '../api/types'
import { GARMENT_TYPE_LABEL, SHOP_LABEL, triggerLabel } from '../constants/codes'
import { displayProductName } from '../productName'
import { reviewDate } from '../reviewDate'
import { productReviewsLink, useInspectAgain } from '../sharedReview'
import { BodyPartChips, FeelingChip, ReviewStars } from './WearReviewSheet'

// F-26~F-29 공유 후기 화면 조각. 후기 탭 카드(②), 옷별 후기·결과지 미리보기의 짧은 줄(③·④), 요약 막대(③)

// 비율이 가장 큰 소재 하나 (예: '면 100%'). 비율이 없으면 처음 나온 소재 이름
function mainMaterial(materials: Material[]): string | null {
  if (materials.length === 0) return null
  const withPercent = materials.filter((m) => m.percent != null)
  if (withPercent.length === 0) return materials[0].label
  const top = withPercent.reduce((a, b) => ((b.percent ?? 0) > (a.percent ?? 0) ? b : a))
  return `${top.label} ${top.percent}%`
}

// 불편 항목(고른 것 + 직접 입력에서 분류된 것). 잘 입었어요는 초록 '잘 입음' 하나
function FeelingTags({ review }: { review: Pick<Card, 'feeling' | 'discomforts' | 'otherCode'> }) {
  if (review.feeling === 'COMFORTABLE' || (review.discomforts.length === 0 && !review.otherCode)) {
    return <FeelingChip feeling={review.feeling} />
  }
  const codes = [...new Set([...review.discomforts, ...(review.otherCode ? [review.otherCode] : [])])]
  return (
    <>
      {codes.map((c) => (
        <span key={c} className="review-chip">{triggerLabel(c)}</span>
      ))}
    </>
  )
}

function ReviewerLine({ review }: { review: Card }) {
  return (
    <div className="sr-who">
      <span className="sr-avatar" aria-hidden="true" />
      <b>{review.nickname}</b>
      {review.mine && <span className="sr-mine">내 후기</span>}
      <span className="caption">{reviewDate(review.createdAt)}</span>
      {review.similarSense && <span className="sr-similar">나와 비슷한 감각</span>}
    </div>
  )
}

// ② 후기 탭 카드: 작성자 → 옷(이름을 누르면 ③) → 별점·느낌 → 버튼 두 개
export function SharedReviewCard({ review }: { review: Card }) {
  const inspectAgain = useInspectAgain()
  const { product } = review
  const meta = [SHOP_LABEL[product.shop] ?? product.shop, GARMENT_TYPE_LABEL[product.garmentType ?? 'OTHER'], mainMaterial(product.materials)]
    .filter(Boolean)
    .join(' · ')
  return (
    <article className="sr-card">
      <ReviewerLine review={review} />
      <div className="sr-product">
        {product.imageUrl ? <img className="hist-thumb" src={product.imageUrl} alt="" /> : <div className="hist-thumb" />}
        <div>
          <Link className="sr-name" to={productReviewsLink(product.shop, product.productId)}>{displayProductName(product.name)}</Link>
          <span className="caption">{meta}</span>
          <span className="review-chips sr-tags">
            {review.rating != null && <ReviewStars rating={review.rating} />}
            <FeelingTags review={review} />
            <BodyPartChips bodyParts={review.bodyParts} />
          </span>
        </div>
      </div>
      <div className="sr-actions">
        <button type="button" className="btn small sr-inspect" onClick={() => inspectAgain(product.url)}>내 기준으로 검사하기</button>
        <a className="btn small outline" href={product.url} target="_blank" rel="noopener noreferrer">상품 보러 가기</a>
      </div>
    </article>
  )
}

// ③ 옷별 후기 목록·④ 결과지 미리보기의 짧은 줄 (같은 옷이라 상품 정보는 빼고 작성자·별점·느낌만)
export function SharedReviewRow({ review }: { review: Card }) {
  return (
    <div className="sr-row">
      <ReviewerLine review={review} />
      <span className="review-chips">
        {review.rating != null && <ReviewStars rating={review.rating} />}
        <FeelingTags review={review} />
        <BodyPartChips bodyParts={review.bodyParts} />
      </span>
    </div>
  )
}

// ③ 많이 나온 불편 항목 막대 + 잘 입음 막대. 막대 길이는 전체 후기 수 대비
export function SummaryBars({ summary }: { summary: SharedReviewSummary }) {
  const total = Math.max(summary.totalCount, 1)
  const rows = [
    ...summary.topDiscomforts.map((d) => ({ key: d.code, label: triggerLabel(d.code), count: d.count, good: false })),
    ...(summary.comfortableCount > 0 ? [{ key: 'COMFORTABLE', label: '잘 입음', count: summary.comfortableCount, good: true }] : []),
  ]
  if (rows.length === 0) return null
  return (
    <ul className="sr-bars">
      {rows.map((r) => (
        <li key={r.key}>
          <span>{r.label}</span>
          <span className="sr-bar" aria-hidden="true"><i className={r.good ? 'good' : ''} style={{ width: `${(r.count / total) * 100}%` }} /></span>
          <span className="sr-bar-count">{r.count}</span>
        </li>
      ))}
    </ul>
  )
}
