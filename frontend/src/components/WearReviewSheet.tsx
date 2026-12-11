import { useEffect, useRef } from 'react'
import { Link } from 'react-router-dom'
import type { BodyPart, WearFeedback, WearReview } from '../api/types'
import { BODY_PART_LABEL, WEAR_FEEDBACK_LABEL } from '../constants/codes'
import { displayProductName } from '../productName'
import { reviewDate } from '../reviewDate'

// 착용 후기 상세 창 (와이어프레임 B-3). 내 착용 기록의 한 줄, 결과지의 '후기 보기'에서 같이 쓴다.
// 결과지에서 열면 이미 그 옷의 결과지라 '이 옷 결과지 보기'를 숨긴다 (resultLink 없음)

export function ReviewStars({ rating }: { rating: number }) {
  return (
    <span className="review-stars" role="img" aria-label={`만족도 ${rating}점 (5점 만점)`}>
      {'★'.repeat(rating)}<span>{'★'.repeat(5 - rating)}</span>
    </span>
  )
}

// 잘 입음은 초록, 불편 느낌은 노랑으로 구분한다
export function FeedbackChips({ feedbacks }: { feedbacks: WearFeedback[] }) {
  return (
    <>
      {feedbacks.map((f) => (
        <span key={f} className={`review-chip${f === 'COMFORTABLE' ? ' good' : ''}`}>{WEAR_FEEDBACK_LABEL[f]}</span>
      ))}
    </>
  )
}

// OTHER는 코드만 있고 화면에는 두지 않는다 (후기 작성 화면과 같음)
export function BodyPartChips({ bodyParts }: { bodyParts: BodyPart[] }) {
  return (
    <>
      {bodyParts.filter((p) => p !== 'OTHER').map((p) => (
        <span key={p} className="review-chip">{BODY_PART_LABEL[p]}</span>
      ))}
    </>
  )
}

interface Props {
  review: WearReview
  productName: string | null
  imageUrl: string | null
  // 있으면 '이 옷 결과지 보기' 버튼을 보여 준다
  resultLink?: string
  onClose: () => void
}

export default function WearReviewSheet({ review, productName, imageUrl, resultLink, onClose }: Props) {
  const closeRef = useRef<HTMLButtonElement>(null)
  const parts = review.bodyParts.filter((p) => p !== 'OTHER')
  const date = reviewDate(review.createdAt)

  // 열려 있는 동안 뒤 화면이 스크롤되지 않게 하고, Esc로 닫는다
  useEffect(() => {
    closeRef.current?.focus()
    const prev = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose() }
    window.addEventListener('keydown', onKey)
    return () => {
      document.body.style.overflow = prev
      window.removeEventListener('keydown', onKey)
    }
  }, [onClose])

  return (
    <div className="sheet-backdrop" onClick={onClose}>
      <div className="sheet" role="dialog" aria-modal="true" aria-label="착용 후기" onClick={(e) => e.stopPropagation()}>
        <i className="sheet-handle" aria-hidden="true" />
        <div className="sheet-product">
          {imageUrl ? <img className="hist-thumb" src={imageUrl} alt="" /> : <div className="hist-thumb" />}
          <div>
            <b>{displayProductName(productName)}</b>
            {date && <span className="caption">{date} 착용 후기</span>}
          </div>
        </div>

        <dl className="sheet-rows">
          {review.rating != null && (
            <div><dt>만족도</dt><dd><ReviewStars rating={review.rating} /></dd></div>
          )}
          <div><dt>느낌</dt><dd className="review-chips"><FeedbackChips feedbacks={review.feedbacks} /></dd></div>
          {parts.length > 0 && (
            <div><dt>부위</dt><dd className="review-chips"><BodyPartChips bodyParts={parts} /></dd></div>
          )}
        </dl>
        {review.memo && (
          <>
            <p className="sheet-label">메모</p>
            <p className="sheet-memo">{review.memo}</p>
          </>
        )}

        <div className="sheet-actions">
          <button ref={closeRef} type="button" className="btn outline" onClick={onClose}>닫기</button>
          {resultLink && <Link to={resultLink} className="btn">이 옷 결과지 보기</Link>}
        </div>
      </div>
    </div>
  )
}
