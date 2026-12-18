import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { api } from '../api'
import { getToken } from '../api/client'
import type { BodyPart, DiscomfortCode, InspectionResult, ProfileSuggestion, TriggerCode, WearFeeling } from '../api/types'
import ErrorNotice from '../components/ErrorNotice'
import ShareSwitch, { SHARE_BLOCKED_CAPTURE, SHARE_BLOCKED_GUEST } from '../components/ShareSwitch'
import { CloseIcon, StarIcon } from '../components/icons'
import {
  BODY_PART_LABEL, BODY_PART_ORDER, WEAR_DISCOMFORT_GROUPS, WEAR_DISCOMFORT_ORDER, WEAR_FEELING_LABEL, triggerLabel,
} from '../constants/codes'
import { displayProductName } from '../productName'

const CONTENT_MAX = 500
const OTHER_MAX = 100
const STARS = [1, 2, 3, 4, 5]
const FEELINGS: WearFeeling[] = ['COMFORTABLE', 'UNCOMFORTABLE']

// F-17~F-19 착용 후기 (2차 와이어 '후기 쓰기 n·p·p-1'). 별점은 맨 위, 후기 글은 그 아래.
// 잘 입었어요 / 불편했어요 → 불편했어요면 상자에 불편한 부위, 불편 항목 4묶음, 맨 아래 직접 입력이 펼쳐진다.
// 후기 글(content)은 둘 다 있다. 사진 칸은 두지 않는다 (wireframe-v2-notes 5장).
// 맨 아래 공유 스위치(기본 꺼짐)는 로그인 + 링크 검사일 때만 켤 수 있다 (api.md 1-7).
// 불편했어요는 항목이나 직접 입력 중 하나가 있어야 보낼 수 있다 (api.md 1-7)
export default function ReviewPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const inspectionId = Number(id)
  const [inspection, setInspection] = useState<InspectionResult | null>(null)
  const [loadError, setLoadError] = useState<unknown>(null)

  const [feeling, setFeeling] = useState<WearFeeling | null>(null)
  const [discomforts, setDiscomforts] = useState<Set<DiscomfortCode>>(new Set())
  const [otherText, setOtherText] = useState('')
  const [parts, setParts] = useState<Set<BodyPart>>(new Set())
  const [rating, setRating] = useState<number | null>(null)
  const [content, setContent] = useState('')
  const [shared, setShared] = useState(false)
  const [nickname, setNickname] = useState<string | null>(null)
  const loggedIn = getToken() !== null
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [suggestions, setSuggestions] = useState<ProfileSuggestion[] | null>(null)

  useEffect(() => {
    api.getInspection(inspectionId).then(setInspection).catch(setLoadError)
  }, [inspectionId])

  // 공유를 켜면 '○○으로 공개돼요'에 지금 닉네임을 보여 준다
  useEffect(() => {
    if (loggedIn) api.getMe().then((me) => setNickname(me.nickname)).catch(() => setNickname(null))
  }, [loggedIn])

  const shareBlocked = !loggedIn ? SHARE_BLOCKED_GUEST : inspection?.source === 'CAPTURE' ? SHARE_BLOCKED_CAPTURE : null

  const toggleDiscomfort = (code: DiscomfortCode) => setDiscomforts((prev) => toggled(prev, code))
  const togglePart = (code: BodyPart) => setParts((prev) => toggled(prev, code))

  const uncomfortable = feeling === 'UNCOMFORTABLE'
  const other = otherText.trim()
  const missingDetail = uncomfortable && discomforts.size === 0 && !other

  const submit = async () => {
    if (!feeling || missingDetail) return
    setSaving(true)
    setError(null)
    try {
      const trimmedContent = content.trim()
      // 잘 입었어요는 불편 항목·직접 입력·부위를 보내면 400이라, 골라 둔 값이 있어도 보내지 않는다 (api.md 1-7)
      const res = await api.submitWearReview(inspectionId, {
        feeling,
        ...(uncomfortable
          ? {
              discomforts: WEAR_DISCOMFORT_ORDER.filter((c) => discomforts.has(c)),
              ...(other ? { otherText: other } : {}),
              bodyParts: BODY_PART_ORDER.filter((c) => parts.has(c)),
            }
          : {}),
        ...(trimmedContent ? { content: trimmedContent } : {}),
        ...(rating ? { rating } : {}),
        ...(shared && !shareBlocked ? { shared: true } : {}),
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
      <div className="rv-info">
        <b>{displayProductName(inspection.product.name)}</b>
        <p className="rv-mat">
          {inspection.product.materials.map((m) => (m.percent != null ? `${m.label} ${m.percent}%` : m.label)).join(' · ')}
        </p>
        <span className="rv-badges">
          <span className="badge caution">주의 {inspection.summary.cautionCount}</span>
          <span className="badge safe">안심 {inspection.summary.safeCount}</span>
          {inspection.summary.unknownCount > 0 && <span className="badge unknown">확인 불가 {inspection.summary.unknownCount}</span>}
        </span>
      </div>
    </div>
  )

  return (
    <div className="review-page" style={{ flex: 1, display: 'flex', flexDirection: 'column' }}>
      <div className="topbar">
        <button type="button" className="back" aria-label="닫기" onClick={() => navigate(-1)}><CloseIcon /></button>
        후기 작성
      </div>

      <div className="rv-body">
        {loadError ? <ErrorNotice error={loadError} /> : header}

        <div className="stars" role="group" aria-label="만족도 (선택)">
          {STARS.map((n) => (
            <button
              key={n}
              type="button"
              className={rating != null && n <= rating ? 'on' : ''}
              aria-label={`${n}점`}
              aria-pressed={rating === n}
              onClick={() => setRating(rating === n ? null : n)}
            >
              <StarIcon on={rating != null && n <= rating} size={23.8} />
            </button>
          ))}
        </div>

        <section className="rv-feeling">
          <h2 className="sr-only">입어 보니 어땠나요?</h2>
          <div className="feeling-btns" role="radiogroup" aria-label="입어 보니 어땠나요?">
            {FEELINGS.map((f) => (
              <button
                key={f}
                type="button"
                role="radio"
                aria-checked={feeling === f}
                className={`feeling-btn${f === 'COMFORTABLE' ? ' good' : ' bad'}${feeling === f ? ' on' : ''}`}
                onClick={() => setFeeling(f)}
              >
                {WEAR_FEELING_LABEL[f]}
              </button>
            ))}
          </div>
        </section>

        {uncomfortable && (
          <section className="rv-card discomfort-box">
            <h2 className="rv-label">불편한 부위를 알려주세요</h2>
            <div className="chips">
              {BODY_PART_ORDER.map((code) => (
                <button key={code} type="button" className={`chip${parts.has(code) ? ' on' : ''}`} aria-pressed={parts.has(code)} onClick={() => togglePart(code)}>
                  {BODY_PART_LABEL[code]}
                </button>
              ))}
            </div>
            {/* 묶음은 codes.md 4-2 그대로(촉감·옷 구조·무게·열감·압박감), 제목은 와이어의 질문 말투 */}
            {WEAR_DISCOMFORT_GROUPS.map((g) => (
              <div key={g.title} className="discomfort-group">
                <h3 className="rv-label">{DISCOMFORT_GROUP_QUESTION[g.title] ?? g.title}</h3>
                <div className="chips">
                  {g.codes.map((code) => (
                    <button key={code} type="button" className={`chip${discomforts.has(code) ? ' on' : ''}`} aria-pressed={discomforts.has(code)} onClick={() => toggleDiscomfort(code)}>
                      {triggerLabel(code)}
                    </button>
                  ))}
                </div>
              </div>
            ))}
            {/* 직접 입력은 상자 맨 아래에 하나 (otherText, 100자, 공유되지 않음) */}
            <div className="rv-other">
              <textarea
                id="other-text"
                className="note-input other-input"
                value={otherText}
                maxLength={OTHER_MAX}
                placeholder="직접 입력"
                aria-label="그 외 불편했던 점 직접 입력"
                aria-describedby="other-help"
                onChange={(e) => setOtherText(e.target.value)}
              />
              <div className="other-foot">
                <p id="other-help" className="other-help">
                  입력한 내용은 항목 분류를 위해 AI에 전달돼요. 이름이나 건강 정보 같은 개인정보는 적지 말아 주세요.
                </p>
                <span className="note-count">{otherText.length}/{OTHER_MAX}</span>
              </div>
            </div>
          </section>
        )}

        {/* 후기 글: 잘 입었어요 / 불편했어요 둘 다. 공유를 켜면 다른 사람에게 보인다 */}
        {feeling && (
          <section className="rv-card content-box">
            <h2 className="rv-label">후기</h2>
            <textarea
              className="note-input rv-content"
              value={content}
              maxLength={CONTENT_MAX}
              placeholder="직접 입력"
              aria-label="후기"
              onChange={(e) => setContent(e.target.value)}
            />
          </section>
        )}

        <ShareSwitch checked={shared && !shareBlocked} blockedReason={shareBlocked} nickname={nickname} onChange={setShared} />

        <ErrorNotice error={error} />
      </div>

      <div className="rv-foot">
        {missingDetail && (
          <p className="form-hint" role="status">
            어떤 점이 불편했는지 하나 이상 골라 주세요. 딱 맞는 게 없으면 직접 입력에 적어 주세요.
          </p>
        )}
        <button type="button" className="btn" disabled={!feeling || missingDetail || saving} onClick={() => void submit()}>
          {saving ? '저장 중…' : '작성 완료'}
        </button>
      </div>

      {suggestions && <SuggestionSheet suggestions={suggestions} onClose={() => navigate('/history', { replace: true })} />}
    </div>
  )
}

// 와이어의 묶음 제목 말투("소재 촉감은 어땠나요?")에 codes.md 4-2 묶음 이름을 넣는다
const DISCOMFORT_GROUP_QUESTION: Record<string, string> = {
  '촉감': '촉감은 어땠나요?',
  '옷 구조': '옷 구조 중 불편한 것은?',
  '무게·열감': '무게·열감은 어땠나요?',
  '압박감': '압박감은 어땠나요?',
}

function toggled<T>(prev: Set<T>, value: T): Set<T> {
  const next = new Set(prev)
  if (next.has(value)) next.delete(value)
  else next.add(value)
  return next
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

  // 와이어: 파란 한 줄(reason) + "아크릴을 불편 요소에 추가할까요?" + 세로 버튼 두 개. 여러 개면 칩으로 고른다
  const single = suggestions.length === 1
  const title = `${withObjectParticle(suggestions.map((s) => s.label).join(', '))} 불편 요소에 추가할까요?`

  return (
    <div className="sheet-backdrop" role="dialog" aria-modal="true" aria-label={title}>
      <div className="sheet suggest-sheet">
        {single && <p className="suggest-reason">{suggestions[0].reason}</p>}
        <h2 className="suggest-title">{title}</h2>
        {!single && (
          <ul className="suggest-list">
            {suggestions.map((s) => (
              <li key={s.code}>
                <button type="button" className={`chip${picked.has(s.code) ? ' on' : ''}`} aria-pressed={picked.has(s.code)} onClick={() => toggle(s.code)}>
                  {s.label}
                </button>
                <span className="suggest-reason">{s.reason}</span>
              </li>
            ))}
          </ul>
        )}
        <ErrorNotice error={error} />
        <div className="suggest-actions">
          <button type="button" className="btn" disabled={saving || picked.size === 0} onClick={() => void add()}>
            {saving ? '저장 중…' : '추가할래요'}
          </button>
          <button type="button" className="btn gray" disabled={saving} onClick={onClose}>아니요, 추가하지 않을래요</button>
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
