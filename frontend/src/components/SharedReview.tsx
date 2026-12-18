import { useLayoutEffect, useRef, useState } from 'react'
import type { Material, SharedReviewCard as Card, SharedReviewSummary } from '../api/types'
import { GARMENT_TYPE_LABEL, WEAR_FEELING_LABEL, triggerLabel } from '../constants/codes'
import { displayProductName } from '../productName'
import { useInspectAgain } from '../sharedReview'
import { BodyPartChips, ReviewStars } from './WearReviewSheet'

// F-26~F-29 공유 후기 카드 (2차 와이어 '후기', '검사 결과1-1').
// 후기 공유 탭과 결과지 '타인 후기' 탭이 같은 카드를 쓴다 (docs/wireframe-v2-notes.md 4·7장).
// 결과지에서는 같은 옷이라 상품 줄을 뺀다(showProduct=false). 브랜드·가격은 데이터가 없어 넣지 않는다

// 비율이 가장 큰 소재 하나 (예: '면 100%'). 비율이 없으면 처음 나온 소재 이름
function mainMaterial(materials: Material[]): string | null {
  if (materials.length === 0) return null
  const withPercent = materials.filter((m) => m.percent != null)
  if (withPercent.length === 0) return materials[0].label
  const top = withPercent.reduce((a, b) => ((b.percent ?? 0) > (a.percent ?? 0) ? b : a))
  return `${top.label} ${top.percent}%`
}

// 불편 항목(고른 것 + 직접 입력에서 분류된 것)과 불편한 부위
function DiscomfortTags({ review }: { review: Card }) {
  const codes = [...new Set([...review.discomforts, ...(review.otherCode ? [review.otherCode] : [])])]
  if (codes.length === 0 && review.bodyParts.length === 0) return null
  return (
    <span className="review-chips">
      {codes.map((c) => <span key={c} className="review-chip">{triggerLabel(c)}</span>)}
      <BodyPartChips bodyParts={review.bodyParts} />
    </span>
  )
}

// 후기 글: 3줄까지 보이고, 넘치면 '더보기'로 펼친다
function ReviewContent({ text }: { text: string }) {
  const ref = useRef<HTMLParagraphElement>(null)
  const [open, setOpen] = useState(false)
  const [overflow, setOverflow] = useState(false)
  useLayoutEffect(() => {
    const el = ref.current
    if (el && !open) setOverflow(el.scrollHeight > el.clientHeight + 1)
  }, [text, open])
  return (
    <div className="sr-content">
      <p ref={ref} className={open ? '' : 'clamp'}>{text}</p>
      {overflow && !open && (
        <button type="button" className="link-btn" onClick={() => setOpen(true)}>더보기</button>
      )}
    </div>
  )
}

export function SharedReviewCard({ review, showProduct = true, variant }: { review: Card; showProduct?: boolean; variant?: 'interest' }) {
  const inspectAgain = useInspectAgain()
  const { product } = review
  // 와이어 카드의 '브랜드'·'가격' 자리는 데이터가 없어 비우고, 소재 한 줄만 둔다 (notes 7장)
  const meta = [GARMENT_TYPE_LABEL[product.garmentType ?? 'OTHER'], mainMaterial(product.materials)].filter(Boolean).join(' · ')
  const productButton = showProduct && (
    <button type="button" className="sr-product" aria-label={`${displayProductName(product.name)} 내 기준으로 검사하기`} onClick={() => inspectAgain(product.url)}>
      {product.imageUrl && <img className="sr-thumb" src={product.imageUrl} alt="" />}
      <span className="sr-product-text">
        <b className="sr-name">{displayProductName(product.name)}</b>
        {meta && <span className="sr-meta">{meta}</span>}
      </span>
    </button>
  )
  // 관심 후기 카드(와이어 '후기' 가로 카드): 느낌 → 옷 → 구분선 → 후기 글
  if (variant === 'interest') {
    return (
      <article className="sr-card interest-card">
        <ReviewWho review={review} />
        <b className="sr-feeling">{WEAR_FEELING_LABEL[review.feeling]}</b>
        {productButton}
        <hr className="sr-divider" />
        {review.content && <ReviewContent text={review.content} />}
      </article>
    )
  }
  return (
    <article className="sr-card">
      <ReviewWho review={review} />
      {/* 카드의 옷을 누르면 그 옷을 내 기준으로 검사해서 결과지로 간다 (wireframe-v2-notes 7장, api.md 1-2) */}
      {productButton}
      <b className="sr-feeling">{WEAR_FEELING_LABEL[review.feeling]}</b>
      {review.rating != null && <ReviewStars rating={review.rating} />}
      <DiscomfortTags review={review} />
      {review.content && <ReviewContent text={review.content} />}
    </article>
  )
}

// 많이 나온 불편 항목 막대 + 잘 입음 막대. 막대 길이는 전체 후기 수 대비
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

function ReviewWho({ review }: { review: Card }) {
  return (
    <div className="sr-who">
      <span className="sr-avatar" aria-hidden="true" />
      <div className="sr-who-text">
        <b>{review.nickname}{review.mine && <span className="sr-mine">내 후기</span>}</b>
        {review.similarSense && <span className="sr-similar">나와 비슷한 감각</span>}
      </div>
    </div>
  )
}
