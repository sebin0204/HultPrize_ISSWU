import { useState } from 'react'
import type { Material } from '../api/types'
import { MATERIALS } from '../constants/codes'
import { FABRIC_PHOTO } from '../constants/fabrics'

function FabricCard({ code, label, touch, percent }: { code: Material['code']; label: string; touch: string; percent?: number }) {
  // 사진 파일이 없거나 불러오지 못하면 빈 칸 대신 이름이 적힌 자리표시로 대체한다
  const [broken, setBroken] = useState(false)
  return (
    <div className="fabric-card">
      {broken ? (
        <div className="fabric-img fabric-empty">{label}</div>
      ) : (
        <img className="fabric-img" src={FABRIC_PHOTO[code]} alt={`${label} 원단 확대 사진`} loading="lazy" onError={() => setBroken(true)} />
      )}
      <b>{label}{percent ? ` ${percent}%` : ''}</b>
      <span>{touch}</span>
    </div>
  )
}

// 결과 화면: 이 상품에서 찾은 소재가 실제로 어떤 원단인지 사진과 촉감 한 줄로 보여 준다.
// 비슷한 다른 상품을 추천하는 것이 아니라, 이 옷에 들어간 원단을 알아보는 용도다.
export default function FabricLibrary({ materials }: { materials: Material[] }) {
  const seen = new Set<string>()
  const items = materials.flatMap((m) => {
    const info = MATERIALS.find((x) => x.code === m.code)
    if (!info || seen.has(m.code)) return []
    seen.add(m.code)
    return [{ info, percent: m.percent }]
  })
  if (items.length === 0) return null

  return (
    <section className="fabrics">
      <h2 className="h2">이 옷에 들어간 원단 알아보기</h2>
      <p className="muted">사진으로 보면 어떤 느낌의 원단인지 알 수 있어요.</p>
      <div className="fabric-row">
        {items.map(({ info, percent }) => (
          <FabricCard key={info.code} code={info.code as Material['code']} label={info.label} touch={info.touch} percent={percent} />
        ))}
      </div>
    </section>
  )
}
