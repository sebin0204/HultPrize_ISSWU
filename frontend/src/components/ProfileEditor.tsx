import { useEffect, useState } from 'react'
import { api } from '../api'
import type { TriggerCode } from '../api/types'
import { MATERIALS, STRUCTURES, type TriggerInfo } from '../constants/codes'
import ErrorNotice from './ErrorNotice'

// 온보딩(F-01~F-03)과 마이페이지(F-04)가 함께 쓰는 프로필 체크 화면.
// 한 화면에 '싫은 소재' / '싫은 구조·부위' 두 섹션, 칩 다중 선택, 소재 칩 아래 촉감 설명 한 줄.
interface Props {
  submitLabel: string
  allowSkip?: boolean
  onDone: () => void
}

function Section({ title, items, selected, onToggle, showTouch }: {
  title: string
  items: TriggerInfo[]
  selected: Set<TriggerCode>
  onToggle: (code: TriggerCode) => void
  showTouch: boolean
}) {
  return (
    <section>
      <h2>{title}</h2>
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
      {showTouch && (
        <ul className="touch-list muted">
          {items.map((item) => (
            <li key={item.code}>
              <b>{item.label}</b> {item.touch}
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

export default function ProfileEditor({ submitLabel, allowSkip, onDone }: Props) {
  const [selected, setSelected] = useState<Set<TriggerCode>>(new Set())
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<unknown>(null)

  useEffect(() => {
    api.getProfile()
      .then((p) => setSelected(new Set(p.triggers)))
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
      await api.saveProfile({ triggers })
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
      <Section title="싫은 소재" items={MATERIALS} selected={selected} onToggle={toggle} showTouch />
      <Section title="싫은 구조·부위" items={STRUCTURES} selected={selected} onToggle={toggle} showTouch={false} />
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
