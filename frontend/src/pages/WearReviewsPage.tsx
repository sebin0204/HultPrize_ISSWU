import { useCallback, useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'
import type { WearReviewListItem } from '../api/types'
import ErrorNotice from '../components/ErrorNotice'
import WearReviewSheet, { BodyPartChips, DiscomfortChips, FeelingChip, ReviewStars } from '../components/WearReviewSheet'
import { displayProductName } from '../productName'
import { reviewDate } from '../reviewDate'

type Tab = 'ALL' | 'UNCOMFORTABLE' | 'COMFORTABLE'

// 잘 입었어요(COMFORTABLE)면 잘 맞았던 옷, 불편했어요면 불편했던 옷 (api.md 1-9 FE 참고)
const isComfortable = (r: WearReviewListItem) => r.feeling === 'COMFORTABLE'

// F-17 내 착용 기록 전체 보기 (와이어프레임 B-2). 한 줄을 누르면 후기 상세 창(B-3)이 열린다
export default function WearReviewsPage() {
  const navigate = useNavigate()
  const [reviews, setReviews] = useState<WearReviewListItem[] | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [tab, setTab] = useState<Tab>('ALL')
  const [open, setOpen] = useState<WearReviewListItem | null>(null)
  const close = useCallback(() => setOpen(null), [])

  useEffect(() => {
    api.listWearReviews().then((res) => setReviews(res.reviews)).catch(setError)
  }, [])

  const all = reviews ?? []
  const counts = {
    ALL: all.length,
    UNCOMFORTABLE: all.filter((r) => !isComfortable(r)).length,
    COMFORTABLE: all.filter(isComfortable).length,
  }
  const shown = all.filter((r) => tab === 'ALL' || (tab === 'COMFORTABLE') === isComfortable(r))
  const tabs: [Tab, string][] = [['ALL', '전체'], ['UNCOMFORTABLE', '불편했던 옷'], ['COMFORTABLE', '잘 맞았던 옷']]

  return (
    <div>
      <div className="topbar left">
        <button type="button" className="back" aria-label="뒤로" onClick={() => navigate(-1)}>‹</button>
        내 착용 기록
      </div>

      <div className="page-pad" style={{ paddingTop: 12 }}>
        {error ? <ErrorNotice error={error} /> : reviews === null ? <p className="muted">불러오는 중…</p> : (
          <>
            <div className="pill-tabs" role="tablist">
              {tabs.map(([key, label]) => (
                <button key={key} type="button" role="tab" aria-selected={tab === key} className={tab === key ? 'on' : ''} onClick={() => setTab(key)}>
                  {label} {counts[key]}
                </button>
              ))}
            </div>

            {shown.length === 0 && (
              <p className="muted" style={{ marginTop: 24 }}>
                {all.length === 0 ? '아직 남긴 착용 후기가 없어요. 기록에서 산 옷에 후기를 남겨 보세요.' : '이 탭에 해당하는 후기가 없어요.'}
              </p>
            )}
            {shown.map((r) => (
              <button key={r.inspectionId} type="button" className="review-row" onClick={() => setOpen(r)}>
                {r.imageUrl ? <img className="hist-thumb" src={r.imageUrl} alt="" /> : <div className="hist-thumb" />}
                <span className="review-row-main">
                  <span className="review-row-head">
                    <b>{displayProductName(r.productName)}</b>
                    <span className="caption">{reviewDate(r.createdAt)}</span>
                  </span>
                  <span className="review-chips">
                    {r.rating != null && <ReviewStars rating={r.rating} />}
                    {/* 불편했어요는 고른 항목을, 항목 없이 직접 입력만 했으면 '불편했어요'를 보여 준다 */}
                    {r.discomforts.length > 0 ? <DiscomfortChips discomforts={r.discomforts} /> : <FeelingChip feeling={r.feeling} />}
                    <BodyPartChips bodyParts={r.bodyParts} />
                  </span>
                  {r.otherText && <span className="review-row-other">“{r.otherText}”</span>}
                </span>
              </button>
            ))}
          </>
        )}
      </div>

      {open && (
        <WearReviewSheet
          inspectionId={open.inspectionId}
          review={open}
          productName={open.productName}
          imageUrl={open.imageUrl}
          resultLink={`/result/${open.inspectionId}`}
          onClose={close}
          onSharedChange={(shared) =>
            setReviews((prev) => prev?.map((r) => (r.inspectionId === open.inspectionId ? { ...r, shared } : r)) ?? prev)
          }
        />
      )}
    </div>
  )
}
