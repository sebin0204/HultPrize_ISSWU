import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { api } from '../api'
import type { BodyPart, InspectionResult, ProfileSuggestion, TriggerCode, WearFeedback } from '../api/types'
import ErrorNotice from '../components/ErrorNotice'
import { BODY_PART_LABEL, BODY_PART_ORDER, WEAR_FEEDBACK_LABEL, WEAR_FEEDBACK_ORDER } from '../constants/codes'
import { displayProductName } from '../productName'

const MEMO_MAX = 500
const STARS = [1, 2, 3, 4, 5]

// F-17~F-19 착용 후기 (와이어프레임 '후기 작성' + 디자인 합의).
// 느낌 칩(필수) · 불편한 부위 칩 · 별점(선택) · 메모 1칸(선택, 500자). 사진과 4개 서술칸은 두지 않는다.
export default function ReviewPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const inspectionId = Number(id)
  const [inspection, setInspection] = useState<InspectionResult | null>(null)
  const [loadError, setLoadError] = useState<unknown>(null)

  const [feedbacks, setFeedbacks] = useState<Set<WearFeedback>>(new Set())
  // 부위: 'NONE'은 '없음'을 눈 것이고 빈 배열로 보낸다
  const [parts, setParts] = useState<Set<BodyPart>>(new Set())
  const [noPart, setNoPart] = useState(false)
  const [rating, setRating] = useState<number | null>(null)
  const [memo, setMemo] = useState('')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [suggestions, setSuggestions] = useState<ProfileSuggestion[] | null>(null)

  useEffect(() => {
    api.getInspection(inspectionId).then(setInspection).catch(setLoadError)
  }, [inspectionId])

  // '잘 입음'은 다른 느낌과 같이 고를 수 없다 (api.md 1-7)
  const toggleFeedback = (code: WearFeedback) =>
    setFeedbacks((prev) => {
      if (prev.has(code)) return new Set([...prev].filter((c) => c !== code))
      return code === 'COMFORTABLE' ? new Set<WearFeedback>(['COMFORTABLE']) : new Set([...[...prev].filter((c) => c !== 'COMFORTABLE'), code])
    })

  const togglePart = (code: BodyPart) => {
    setNoPart(false)
    setParts((prev) => {
      const next = new Set(prev)
      if (next.has(code)) next.delete(code)
      else next.add(code)
      return next
    })
  }

  const toggleNoPart = () => {
    setParts(new Set())
    setNoPart((v) => !v)
  }

  const submit = async () => {
    setSaving(true)
    setError(null)
    try {
      const trimmed = memo.trim()
      const res = await api.submitWearReview(inspectionId, {
        feedbacks: WEAR_FEEDBACK_ORDER.filter((c) => feedbacks.has(c)),
        bodyParts: BODY_PART_ORDER.filter((c) => parts.has(c)),
        ...(trimmed ? { memo: trimmed } : {}),
        ...(rating ? { rating } : {}),
      })
      // 추천할 기준이 없으면 팝업 없이 '기록했어요' 토스트만 띄운다 (디자인 합의 1번)
      if (res.profileSuggestions.length > 0) setSuggestions(res.profileSuggestions)
      else navigate('/history', { replace: true, state: { toast: '기록했어요' } })
    } catch (e) {
      // 같은 검사에 두 번째 후기를 보내면 서버 message("이미 후기를 남긴 검사예요")가 그대로 보인다
      setError(e)
    } finally {
      setSaving(false)
    }
  }

  const header = inspection && (
    <div className="rv-head">
      {inspection.product.imageUrl ? <img className="hist-thumb" src={inspection.product.imageUrl} alt="" /> : <div className="hist-thumb" />}
      <div>
        <b>{displayProductName(inspection.product.name)}</b>
        <p className="muted" style={{ margin: '4px 0 6px' }}>
          {inspection.product.materials.map((m) => (m.percent != null ? `${m.label} ${m.percent}%` : m.label)).join(' · ')}
        </p>
        <span className="badge caution">주의 {inspection.summary.cautionCount}</span>{' '}
        <span className="badge safe">안심 {inspection.summary.safeCount}</span>
      </div>
    </div>
  )

  return (
    <div style={{ flex: 1, display: 'flex', flexDirection: 'column' }}>
      <div className="topbar">
        <button type="button" className="back" aria-label="닫기" onClick={() => navigate(-1)}>×</button>
        후기 작성
      </div>

      <div className="page-pad" style={{ flex: 1, paddingTop: 12 }}>
        {loadError ? <ErrorNotice error={loadError} /> : header}

        <div className="stars" role="group" aria-label="별점 (선택)">
          {STARS.map((n) => (
            <button
              key={n}
              type="button"
              className={rating != null && n <= rating ? 'on' : ''}
              aria-label={`${n}점`}
              aria-pressed={rating === n}
              onClick={() => setRating(rating === n ? null : n)}
            >
              ★
            </button>
          ))}
        </div>

        <section className="group">
          <h2>입어 보니 어땠나요? <em className="req">필수</em></h2>
          <div className="chips">
            {WEAR_FEEDBACK_ORDER.map((code) => (
              <button key={code} type="button" className={`chip${feedbacks.has(code) ? ' on' : ''}`} aria-pressed={feedbacks.has(code)} onClick={() => toggleFeedback(code)}>
                {WEAR_FEEDBACK_LABEL[code]}
              </button>
            ))}
          </div>
        </section>

        <section className="group">
          <h2>불편한 부위</h2>
          <div className="chips">
            <button type="button" className={`chip${noPart ? ' on' : ''}`} aria-pressed={noPart} onClick={toggleNoPart}>없음</button>
            {BODY_PART_ORDER.map((code) => (
              <button key={code} type="button" className={`chip${parts.has(code) ? ' on' : ''}`} aria-pressed={parts.has(code)} onClick={() => togglePart(code)}>
                {BODY_PART_LABEL[code]}
              </button>
            ))}
          </div>
        </section>

        <section className="group">
          <h2>메모 (선택)</h2>
          <textarea
            className="note-input"
            style={{ marginTop: 0, minHeight: 110 }}
            value={memo}
            maxLength={MEMO_MAX}
            placeholder="예: 목 뒤가 따갑다고 함"
            aria-label="메모"
            onChange={(e) => setMemo(e.target.value)}
          />
          <div className="note-count">{memo.length}/{MEMO_MAX}</div>
        </section>

        <ErrorNotice error={error} />
      </div>

      <div className="bottom-bar">
        <button type="button" className="btn" disabled={feedbacks.size === 0 || saving} onClick={() => void submit()}>
          {saving ? '저장 중…' : '작성 완료'}
        </button>
      </div>

      {suggestions && <SuggestionSheet suggestions={suggestions} onClose={() => navigate('/history', { replace: true })} />}
    </div>
  )
}

// F-19 프로필 추가 제안 팝업. 수락하면 GET으로 받은 프로필에 항목만 합쳐서 모든 필드를 PUT으로 보낸다 (api.md 1-1)
function SuggestionSheet({ suggestions, onClose }: { suggestions: ProfileSuggestion[]; onClose: () => void }) {
  const [picked, setPicked] = useState<Set<TriggerCode>>(new Set(suggestions.map((s) => s.code)))
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<unknown>(null)

  const toggle = (code: TriggerCode) =>
    setPicked((prev) => {
      const next = new Set(prev)
      if (next.has(code)) next.delete(code)
      else next.add(code)
      return next
    })

  const add = async () => {
    setSaving(true)
    setError(null)
    try {
      const profile = await api.getProfile()
      const triggers = [...new Set([...profile.triggers, ...picked])]
      await api.saveProfile({ ...profile, triggers })
      onClose()
    } catch (e) {
      setError(e)
      setSaving(false)
    }
  }

  // "울을 내 기준에 추가할까요?" (디자인 합의 1번). 여러 개면 "울, 아크릴을 …"
  const title = `${withObjectParticle(suggestions.map((s) => s.label).join(', '))} 내 기준에 추가할까요?`

  return (
    <div className="sheet-backdrop" role="dialog" aria-modal="true" aria-label={title}>
      <div className="sheet">
        <h2 className="h2">{title}</h2>
        <p className="muted" style={{ marginTop: 6 }}>같은 불편이 여러 번 기록되어 제안해요.</p>
        <ul className="suggest-list">
          {suggestions.map((s) => (
            <li key={s.code}>
              <button type="button" className={`chip${picked.has(s.code) ? ' on' : ''}`} aria-pressed={picked.has(s.code)} onClick={() => toggle(s.code)}>
                {s.label}
              </button>
              <span className="muted">{s.reason}</span>
            </li>
          ))}
        </ul>
        <ErrorNotice error={error} />
        <div className="row">
          <button type="button" className="btn ghost" disabled={saving} onClick={onClose}>괜찮아요</button>
          <button type="button" className="btn" disabled={saving || picked.size === 0} onClick={() => void add()}>
            {saving ? '저장 중…' : '추가하기'}
          </button>
        </div>
      </div>
    </div>
  )
}

// 마지막 글자 받침에 따라 '을'/'를'을 붙인다. 한글이 아니면 '을(를)'
function withObjectParticle(word: string): string {
  const code = word.charCodeAt(word.length - 1) - 0xac00
  if (code < 0 || code > 11171) return `${word}을(를)`
  return `${word}${code % 28 === 0 ? '를' : '을'}`
}
