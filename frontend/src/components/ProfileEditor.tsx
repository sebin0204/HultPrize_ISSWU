import { useEffect, useState } from 'react'
import { api } from '../api'
import type { Profile, TriggerCode } from '../api/types'
import { DISCOMFORT_GROUPS, MATERIALS, TRIGGERS, type TriggerInfo } from '../constants/codes'
import ErrorNotice from './ErrorNotice'

// 온보딩(F-01~F-03)과 마이페이지(F-04)가 함께 쓰는 프로필 체크 화면.
// 한 화면에 '싫은 소재'(카드, 촉감 한 줄 포함)와 온보딩 '불편한 부분' 4개 묶음(칩), 다중 선택.
// 프로필 PUT은 전체 교체라, GET으로 받은 값(나만의 기준, 일상 영향)은 그대로 두고 triggers만 바꿔서 보낸다 (api.md 1-1).
interface Props {
  submitLabel: string
  allowSkip?: boolean
  onDone: () => void
}

// 소재는 온보딩과 같은 카드(촉감 한 줄 포함), 구조·부위는 칩으로 보여 준다
function Section({ title, items, selected, onToggle, asCards }: {
  title: string
  items: TriggerInfo[]
  selected: Set<TriggerCode>
  onToggle: (code: TriggerCode) => void
  asCards: boolean
}) {
  return (
    <section className="group">
      <h2 className="h2" style={{ marginBottom: 12 }}>{title}</h2>
      {asCards ? (
        <div className="material-grid">
          {items.map((item) => (
            <button
              key={item.code}
              type="button"
              className={`material-card${selected.has(item.code) ? ' on' : ''}`}
              aria-pressed={selected.has(item.code)}
              onClick={() => onToggle(item.code)}
            >
              <b>{item.label}</b>
              <span>{item.touch}</span>
            </button>
          ))}
        </div>
      ) : (
        <div className="chips">
          {items.map((item) => (
            <button
              key={item.code}
              type="button"
              className={`chip${selected.has(item.code) ? ' on' : ''}`}
              aria-pressed={selected.has(item.code)}
              onClick={() => onToggle(item.code)}
            >
              {item.label}
            </button>
          ))}
        </div>
      )}
    </section>
  )
}

export default function ProfileEditor({ submitLabel, allowSkip, onDone }: Props) {
  const [selected, setSelected] = useState<Set<TriggerCode>>(new Set())
  const [loaded, setLoaded] = useState<Profile | null>(null)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<unknown>(null)

  useEffect(() => {
    api.getProfile()
      .then((p) => {
        setLoaded(p)
        setSelected(new Set(p.triggers))
      })
      .catch(setError)
      .finally(() => setLoading(false))
  }, [])

  const toggle = (code: TriggerCode) =>
    setSelected((prev) => {
      const next = new Set(prev)
      if (next.has(code)) next.delete(code)
      else next.add(code)
      return next
    })

  const save = async (triggers: TriggerCode[]) => {
    setSaving(true)
    setError(null)
    try {
      await api.saveProfile({ customNote: null, dailyImpact: null, ...loaded, triggers })
      onDone()
    } catch (e) {
      setError(e)
    } finally {
      setSaving(false)
    }
  }

  if (loading) return <p className="muted">불러오는 중…</p>

  return (
    <div>
      <Section title="싫은 소재" items={MATERIALS} selected={selected} onToggle={toggle} asCards />
      {DISCOMFORT_GROUPS.map((group) => (
        <Section
          key={group.title}
          title={group.title}
          items={group.codes.map((code) => TRIGGERS.find((t) => t.code === code)).filter((t): t is TriggerInfo => !!t)}
          selected={selected}
          onToggle={toggle}
          asCards={false}
        />
      ))}
      <ErrorNotice error={error} />
      <div className="row">
        {/* 건너뛰기 = 빈 프로필로 저장 (api.md 1-1) */}
        {allowSkip && (
          <button type="button" className="btn ghost" disabled={saving} onClick={() => save([])}>
            건너뛰기
          </button>
        )}
        <button type="button" className="btn" disabled={saving} onClick={() => save([...selected])}>
          {saving ? '저장 중…' : submitLabel}
        </button>
      </div>
    </div>
  )
}
