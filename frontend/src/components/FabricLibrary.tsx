import { useCallback, useEffect, useRef, useState } from 'react'
import type { Material, MaterialCode } from '../api/types'
import { MATERIALS } from '../constants/codes'
import { FABRIC_PHOTO } from '../constants/fabrics'

interface FabricItem {
  code: MaterialCode
  label: string
  touch: string
  percent: number | null
}

function FabricCard({ item, onOpen }: { item: FabricItem; onOpen: () => void }) {
  // 사진 파일이 없거나 불러오지 못하면 빈 칸 대신 이름이 적힌 자리표시로 대체하고, 확대도 하지 않는다
  const [broken, setBroken] = useState(false)
  const { code, label, touch, percent } = item
  const name = `${label}${percent ? ` ${percent}%` : ''}`
  return (
    <div className="fabric-card">
      {broken ? (
        <div className="fabric-img fabric-empty">{label}</div>
      ) : (
        <button type="button" className="fabric-zoom-btn" onClick={onOpen} aria-label={`${label} 원단 사진 크게 보기`}>
          <img className="fabric-img" src={FABRIC_PHOTO[code]} alt={`${label} 원단 확대 사진`} loading="lazy" onError={() => setBroken(true)} />
          <span className="fabric-zoom-hint" aria-hidden="true">⤢</span>
        </button>
      )}
      <b>{name}</b>
      <span>{touch}</span>
    </div>
  )
}

// 원단 사진을 화면 가득 크게 보여 준다. 배경·닫기 버튼·Esc로 닫는다
function FabricViewer({ item, onClose }: { item: FabricItem; onClose: () => void }) {
  const closeRef = useRef<HTMLButtonElement>(null)
  useEffect(() => {
    closeRef.current?.focus()
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose() }
    window.addEventListener('keydown', onKey)
    // 열려 있는 동안 뒤 화면이 같이 스크롤되지 않게 막는다
    const prev = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      window.removeEventListener('keydown', onKey)
      document.body.style.overflow = prev
    }
  }, [onClose])

  return (
    <div className="fabric-viewer" role="dialog" aria-modal="true" aria-label={`${item.label} 원단 사진`} onClick={onClose}>
      <button ref={closeRef} type="button" className="fabric-viewer-close" onClick={onClose} aria-label="닫기">✕</button>
      {/* 사진과 설명을 눌러도 닫히지 않게 클릭이 배경으로 올라가지 않게 한다 */}
      <figure className="fabric-viewer-body" onClick={(e) => e.stopPropagation()}>
        <img src={FABRIC_PHOTO[item.code]} alt={`${item.label} 원단 확대 사진`} />
        <figcaption>
          <b>{item.label}{item.percent ? ` ${item.percent}%` : ''}</b>
          <span>{item.touch}</span>
        </figcaption>
      </figure>
    </div>
  )
}

// 결과 화면: 이 상품에서 찾은 소재가 실제로 어떤 원단인지 사진과 촉감 한 줄로 보여 준다.
// 비슷한 다른 상품을 추천하는 것이 아니라, 이 옷에 들어간 원단을 알아보는 용도다. 사진을 누르면 크게 볼 수 있다(오른쪽 아래 확대 표시).
export default function FabricLibrary({ materials }: { materials: Material[] }) {
  const [open, setOpen] = useState<FabricItem | null>(null)
  const close = useCallback(() => setOpen(null), [])
  const seen = new Set<string>()
  const items: FabricItem[] = materials.flatMap((m) => {
    // code가 null인 소재(면 등)는 원단 사진이 없으니 건너뛴다
    const info = m.code ? MATERIALS.find((x) => x.code === m.code) : undefined
    if (!m.code || !info || seen.has(m.code)) return []
    seen.add(m.code)
    return [{ code: info.code as MaterialCode, label: info.label, touch: info.touch, percent: m.percent }]
  })
  if (items.length === 0) return null

  return (
    <section className="fabrics">
      <h2 className="h2">이 옷에 들어간 원단 알아보기</h2>
      <p className="muted">사진으로 보면 어떤 느낌의 원단인지 알 수 있어요.</p>
      <div className="fabric-row">
        {items.map((item) => (
          <FabricCard key={item.code} item={item} onOpen={() => setOpen(item)} />
        ))}
      </div>
      {open && <FabricViewer item={open} onClose={close} />}
    </section>
  )
}
