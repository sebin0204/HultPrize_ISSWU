import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'
import type { TriggerCode } from '../api/types'
import ErrorNotice from '../components/ErrorNotice'
import { DISCOMFORT_GROUPS, MATERIALS, triggerLabel } from '../constants/codes'
import { markOnboarded } from '../onboarding'

// F-01~F-03 온보딩 4단계 (디자인팀 합의): 소재 → 불편한 부분 → 나만의 기준(자유 입력) → 일상 영향(1~5).
// 신체 정보 단계는 두지 않는다. 프로필 PUT은 전체 교체라 triggers, customNote, dailyImpact를 모두 보낸다 (api.md 1-1).
const TOTAL_STEPS = 4
const NOTE_MAX = 200
// 일상 영향 1~5와 문장 (위에서부터 영향이 큰 순)
const IMPACT_OPTIONS: [number, string][] = [
  [5, '불편함 때문에 일상 활동에 어려움을 겪어요.'],
  [4, '불편함 때문에 입을 수 있는 옷이 제한적이에요.'],
  [3, '불편한 옷은 오래 입지 않거나 잠깐 입고 갈아입어요.'],
  [2, '가끔 불편함을 느끼지만, 그대로 입고 생활해요.'],
  [1, '옷을 입을 때 불편함을 거의 느끼지 않아요.'],
]

export default function OnboardingPage() {
  const navigate = useNavigate()
  const [step, setStep] = useState(0)
  const [selected, setSelected] = useState<Set<TriggerCode>>(new Set())
  const [note, setNote] = useState('')
  const [impact, setImpact] = useState<number | null>(null)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<unknown>(null)

  const toggle = (code: TriggerCode) =>
    setSelected((prev) => {
      const next = new Set(prev)
      if (next.has(code)) next.delete(code)
      else next.add(code)
      return next
    })

  const finish = async (profile: { triggers: TriggerCode[]; customNote: string | null; dailyImpact: number | null }) => {
    setSaving(true)
    setError(null)
    try {
      await api.saveProfile(profile)
      markOnboarded()
      navigate('/', { replace: true })
    } catch (e) {
      setError(e)
      setSaving(false)
    }
  }

  // 마지막 단계의 완료. 입력하지 않은 값은 null로 보낸다
  const finishWithAnswers = (dailyImpact: number | null) =>
    finish({ triggers: [...selected], customNote: note.trim() || null, dailyImpact })

  // 앞 두 단계(소재·불편한 부분)의 건너뛰기 = 빈 프로필로 저장하고 끝냄 (api.md 1-1).
  // 3·4단계는 이미 고른 항목이 있으므로 그 단계만 건너뛴다
  const skip = () => {
    if (step === 2) setStep(3)
    else if (step === 3) void finishWithAnswers(null)
    else void finish({ triggers: [], customNote: null, dailyImpact: null })
  }

  return (
    <div className="onboarding">
      <div className="ob-top">
        {step > 0 && (
          <button type="button" className="ob-back" aria-label="뒤로" onClick={() => setStep(step - 1)}>
            <svg width="7.5" height="14" viewBox="20.6 64 7.5 14" fill="none" aria-hidden>
              <path d="M27 65L21.8703 70.1297C21.3896 70.6104 21.3896 71.3896 21.8703 71.8703L27 77" stroke="#777" strokeWidth="1.5" strokeLinecap="round" />
            </svg>
          </button>
        )}
        <div className="steps">
          {Array.from({ length: TOTAL_STEPS }, (_, i) => <i key={i} className={i <= step ? 'on' : ''} />)}
        </div>
        <button type="button" className="ob-skip" disabled={saving} onClick={skip}>
          건너뛰기
        </button>
      </div>

      <div className="ob-body">
        {step === 0 && (
          <>
            <h1 className="h1">불편한 소재를 모두 선택해주세요</h1>
            <div className="material-grid">
              {MATERIALS.map((m) => (
                <button key={m.code} type="button" className={`material-card${selected.has(m.code) ? ' on' : ''}`} aria-pressed={selected.has(m.code)} onClick={() => toggle(m.code)}>
                  <b>{m.label}</b>
                  <span>{m.touch}</span>
                </button>
              ))}
            </div>
          </>
        )}
        {step === 1 && (
          <>
            <h1 className="h1">특히 불편함을 느끼는 부분을<br />모두 알려주세요</h1>
            {DISCOMFORT_GROUPS.map((group) => (
              <section key={group.title} className="group">
                <h2>{group.title}</h2>
                <div className="chips">
                  {group.codes.map((code) => (
                    <button key={code} type="button" className={`chip${selected.has(code) ? ' on' : ''}`} aria-pressed={selected.has(code)} onClick={() => toggle(code)}>
                      {triggerLabel(code)}
                    </button>
                  ))}
                </div>
              </section>
            ))}
          </>
        )}
        {step === 2 && (
          <>
            <h1 className="h1">나만의 중요한 기준이<br />있다면 알려주세요</h1>
            {/* 적은 내용은 검사에 바로 반영되지 않고 다음 업데이트(코드 추가)에 참고한다 (디자인 합의 2번) */}
            <p className="ob-note">목록에 없는 불편함이 있다면 알려 주세요. 다음 업데이트에 참고할게요.</p>
            <textarea
              className="note-input"
              value={note}
              maxLength={NOTE_MAX}
              placeholder="기장이 엉덩이를 덮어야 해요."
              aria-label="나만의 불편 기준"
              onChange={(e) => setNote(e.target.value)}
            />
            <div className="note-count">{note.length}/{NOTE_MAX}</div>
          </>
        )}
        {step === 3 && (
          <>
            <h1 className="h1">옷의 소재나 착용감이<br />일상에 얼마나 영향을 주나요?</h1>
            {/* 2차 와이어 '온보딩 5': 문장 5개. 위에서부터 5(영향 큼) → 1(거의 없음). 저장 값은 1~5 그대로 (api.md 1-1) */}
            <div className="impact-list" role="radiogroup" aria-label="일상 영향">
              {IMPACT_OPTIONS.map(([level, text]) => (
                <button
                  key={level}
                  type="button"
                  role="radio"
                  className={impact === level ? 'on' : ''}
                  aria-checked={impact === level}
                  onClick={() => setImpact(impact === level ? null : level)}
                >
                  {text}
                </button>
              ))}
            </div>
          </>
        )}
        <ErrorNotice error={error} />
      </div>

      <div className="ob-foot">
        {step < TOTAL_STEPS - 1 ? (
          <button type="button" className="btn" onClick={() => setStep(step + 1)}>
            {step === 2 ? '다음으로' : '다 골랐어요'}
          </button>
        ) : (
          <button type="button" className="btn" disabled={saving} onClick={() => void finishWithAnswers(impact)}>
            {saving ? '저장 중…' : '선택 완료'}
          </button>
        )}
      </div>
    </div>
  )
}
