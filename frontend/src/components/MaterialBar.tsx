import type { Material } from '../api/types'

// 막대에 쓰는 색. 소재 수가 많아도 돌려 쓴다.
const COLORS = ['#51b1ff', '#ffd400', '#ff9335', '#459067', '#bee2ff', '#a8a8a8']

// 소재 구성 (api.md 1-4). 비율을 아는 소재만 막대에 그리고, 비율이 null인 소재는 아래에 '비율 정보 없음'으로 따로 적는다.
// code가 null인 소재(면 등)도 label로 그대로 보여 준다.
export default function MaterialBar({ materials }: { materials: Material[] }) {
  if (materials.length === 0) return null
  const withPercent = materials.filter((m): m is Material & { percent: number } => m.percent != null && m.percent > 0)
  const withoutPercent = materials.filter((m) => m.percent == null)
  return (
    <section className="materials">
      <h2 className="h2">소재 구성</h2>
      {withPercent.length > 0 && (
        <>
          <div className="mat-bar" role="img" aria-label={withPercent.map((m) => `${m.label} ${m.percent}%`).join(', ')}>
            {withPercent.map((m, i) => (
              <span key={`${m.label}-${i}`} style={{ flex: m.percent, background: COLORS[i % COLORS.length] }} />
            ))}
          </div>
          <ul className="mat-legend">
            {withPercent.map((m, i) => (
              <li key={`${m.label}-${i}`}>
                <i style={{ background: COLORS[i % COLORS.length] }} />
                {m.label} {m.percent}%
              </li>
            ))}
          </ul>
        </>
      )}
      {withoutPercent.length > 0 && (
        <p className="muted">
          {withoutPercent.map((m) => m.label).join(', ')} · 비율 정보 없음
        </p>
      )}
    </section>
  )
}
