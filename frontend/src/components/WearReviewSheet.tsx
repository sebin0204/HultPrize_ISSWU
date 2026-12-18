import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import { getToken } from '../api/client'
import type { BodyPart, DiscomfortCode, WearFeeling, WearReview } from '../api/types'
import { BODY_PART_LABEL, WEAR_FEELING_LABEL, triggerLabel } from '../constants/codes'
import { displayProductName } from '../productName'
import { reviewDate } from '../reviewDate'
import ErrorNotice from './ErrorNotice'
import ShareSwitch, { SHARE_BLOCKED_CAPTURE, SHARE_BLOCKED_GUEST } from './ShareSwitch'
import { StarIcon } from './icons'

// 착용 후기 상세 창 (와이어프레임 B-3). 내 착용 기록의 한 줄, 결과지의 '후기 보기'에서 같이 쓴다.
// 결과지에서 열면 이미 그 옷의 결과지라 '이 옷 결과지 보기'를 숨긴다 (resultLink 없음)
// 맨 아래에서 공유를 켜고 끈다 (api.md 1-7 PUT .../wear-review/shared). shareable이 false면 켜지 못한다

export function ReviewStars({ rating }: { rating: number }) {
  return (
    <span className="review-stars" role="img" aria-label={`만족도 ${rating}점 (5점 만점)`}>
      {[1, 2, 3, 4, 5].map((n) => <StarIcon key={n} on={n <= rating} />)}
    </span>
  )
}

// 잘 입었어요는 초록, 불편했어요는 노랑
export function FeelingChip({ feeling }: { feeling: WearFeeling }) {
  return <span className={`review-chip${feeling === 'COMFORTABLE' ? ' good' : ''}`}>{WEAR_FEELING_LABEL[feeling]}</span>
}

// 고른 불편 항목 (codes.md 4-2)
export function DiscomfortChips({ discomforts }: { discomforts: DiscomfortCode[] }) {
  return (
    <>
      {discomforts.map((c) => (
        <span key={c} className="review-chip">{triggerLabel(c)}</span>
      ))}
    </>
  )
}

export function BodyPartChips({ bodyParts }: { bodyParts: BodyPart[] }) {
  return (
    <>
      {bodyParts.map((p) => (
        <span key={p} className="review-chip">{BODY_PART_LABEL[p]}</span>
      ))}
    </>
  )
}

interface Props {
  inspectionId: number
  review: WearReview
  productName: string | null
  imageUrl: string | null
  // 있으면 '이 옷 결과지 보기' 버튼을 보여 준다
  resultLink?: string
  onClose: () => void
  // 공유를 켜고 끈 뒤 목록·결과지의 값도 맞추도록 알린다
  onSharedChange?: (shared: boolean) => void
}

export default function WearReviewSheet({ inspectionId, review, productName, imageUrl, resultLink, onClose, onSharedChange }: Props) {
  const closeRef = useRef<HTMLButtonElement>(null)
  const loggedIn = getToken() !== null
  // 서버가 아직 shared를 주지 않으면 꺼진 것으로 본다
  const [shared, setShared] = useState(Boolean(review.shared))
  const [saving, setSaving] = useState(false)
  const [shareError, setShareError] = useState<unknown>(null)
  const [nickname, setNickname] = useState<string | null>(null)
  const shareBlocked = review.shareable ? null : loggedIn ? SHARE_BLOCKED_CAPTURE : SHARE_BLOCKED_GUEST

  useEffect(() => {
    if (loggedIn) api.getMe().then((me) => setNickname(me.nickname)).catch(() => setNickname(null))
  }, [loggedIn])

  const toggleShare = async (next: boolean) => {
    setSaving(true)
    setShareError(null)
    try {
      const res = await api.setWearReviewShared(inspectionId, next)
      setShared(res.shared)
      onSharedChange?.(res.shared)
    } catch (e) {
      setShareError(e)
    } finally {
      setSaving(false)
    }
  }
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
          <div><dt>느낌</dt><dd className="review-chips"><FeelingChip feeling={review.feeling} /></dd></div>
          {review.discomforts.length > 0 && (
            <div><dt>불편한 점</dt><dd className="review-chips"><DiscomfortChips discomforts={review.discomforts} /></dd></div>
          )}
          {parts.length > 0 && (
            <div><dt>부위</dt><dd className="review-chips"><BodyPartChips bodyParts={parts} /></dd></div>
          )}
        </dl>
        {review.otherText && (
          <>
            <p className="sheet-label">직접 입력</p>
            <p className="sheet-memo">{review.otherText}</p>
            {/* AI 분류(otherCode)는 없을 수 있다. 있을 때만 한 줄 붙인다 (api.md 1-7) */}
            {review.otherCode && <p className="caption sheet-other-code">AI 분류: {triggerLabel(review.otherCode)}</p>}
          </>
        )}
        {/* 후기 글(content)은 공유를 켜면 다른 사람에게도 보인다 (api.md 1-7) */}
        {review.content && (
          <>
            <p className="sheet-label">후기</p>
            <p className="sheet-memo">{review.content}</p>
          </>
        )}

        <ShareSwitch checked={shared} blockedReason={shareBlocked} nickname={nickname} busy={saving} onChange={(next) => void toggleShare(next)} />
        <ErrorNotice error={shareError} />

        <div className="sheet-actions">
          <button ref={closeRef} type="button" className="btn outline" onClick={onClose}>닫기</button>
          {resultLink && <Link to={resultLink} className="btn">이 옷 결과지 보기</Link>}
        </div>
      </div>
    </div>
  )
}
