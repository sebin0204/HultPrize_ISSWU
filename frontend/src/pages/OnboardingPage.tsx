import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'
import type { TriggerCode } from '../api/types'
import ErrorNotice from '../components/ErrorNotice'
import { DISCOMFORT_GROUPS, MATERIALS, triggerLabel } from '../constants/codes'
import { markOnboarded } from '../onboarding'

// F-01~F-03 온보딩. 와이어프레임 5단계 중 현재 데이터(triggers)로 저장되는 앞 2단계만 만들었다.
// 3~5단계(나만의 기준 입력, 신체 정보, 일상 영향)는 프로필 저장 항목이 정해진 뒤에 추가한다.
const TOTAL_STEPS = 2

export default function OnboardingPage() {
  const navigate = useNavigate()
  const [step, setStep] = useState(0)
  const [selected, setSelected] = useState<Set<TriggerCode>>(new Set())
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<unknown>(null)

  const toggle = (code: TriggerCode) =>
    setSelected((prev) => {
      const next = new Set(prev)
      if (next.has(code)) next.delete(code)
      else next.add(code)
      return next
    })

  // 건너뛰기 = 빈 프로필로 저장 (api.md 1-1)
  const finish = async (triggers: TriggerCode[]) => {
    setSaving(true)
    setError(null)
    try {
      await api.saveProfile({ triggers })
      markOnboarded()
      navigate('/', { replace: true })
    } catch (e) {
      setError(e)
      setSaving(false)
    }
  }

  return (
    <div style={{ flex: 1, display: 'flex', flexDirection: 'column' }}>
      <div className="topbar" style={{ height: 'auto', paddingTop: 20 }}>
        {step > 0 && (
          <button type="button" className="back" style={{ top: 8 }} aria-label="뒤로" onClick={() => setStep(step - 1)}>‹</button>
        )}
        <div className="steps" style={{ padding: 0 }}>
          {Array.from({ length: TOTAL_STEPS }, (_, i) => <i key={i} className={i <= step ? 'on' : ''} />)}
        </div>
        <button type="button" className="link-underline" style={{ position: 'absolute', right: 20, top: 16 }} disabled={saving} onClick={() => void finish([])}>
          건너뛰기
        </button>
      </div>

      <div className="page-pad" style={{ flex: 1, paddingTop: 20 }}>
        {step === 0 ? (
          <>
            <h1 className="h1">불편한 소재를<br />모두 선택해주세요</h1>
            <div className="material-grid" style={{ marginTop: 32 }}>
              {MATERIALS.map((m) => (
                <button key={m.code} type="button" className={`material-card${selected.has(m.code) ? ' on' : ''}`} aria-pressed={selected.has(m.code)} onClick={() => toggle(m.code)}>
                  <b>{m.label}</b>
                  <span>{m.touch}</span>
                </button>
              ))}
            </div>
          </>
        ) : (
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
        <ErrorNotice error={error} />
      </div>

      <div className="bottom-bar">
        {step < TOTAL_STEPS - 1 ? (
          <button type="button" className="btn" onClick={() => setStep(step + 1)}>다 골랐어요</button>
        ) : (
          <button type="button" className="btn" disabled={saving} onClick={() => void finish([...selected])}>
            {saving ? '저장 중…' : '다 골랐어요'}
          </button>
        )}
      </div>
    </div>
  )
}
