import type { AxisCode } from '../api/types'
import { AXIS_LABEL, AXIS_ORDER } from '../constants/codes'

const CELLS = 5
// 이 점수 이상이면 빨간색 (BE의 DEFAULT 판정 기준과 같은 3점, api.md 1-4)
const WARN_FROM = 3

// 점수 라벨 (api.md 1-4 FE 참고, docs #89): 0점 / 1~2점 / 3~5점(빨강)
function scoreLabel(score: number): string {
  if (score === 0) return '언급이 없어요'
  return score >= WARN_FROM ? '불편할 수 있어요' : '조금 언급돼요'
}

// 6개 감각 축 게이지 (F-13). 점수 0~5를 5칸으로 보여 주고, 3점 이상은 빨간색으로 칠한다.
// highlightAxes(F-14)는 내 프로필과 관련된 축이라는 작은 표시로 알려 준다.
export default function AxisGauge({ scores, highlightAxes }: { scores: Record<AxisCode, number>; highlightAxes: AxisCode[] }) {
  return (
    <ul className="gauges">
      {AXIS_ORDER.map((axis) => {
        const score = Math.max(0, Math.min(CELLS, Math.round(scores[axis] ?? 0)))
        const warn = score >= WARN_FROM
        return (
          <li key={axis} className="gauge">
            <span className="gauge-name">
              {AXIS_LABEL[axis]}
              {highlightAxes.includes(axis) && <em className="gauge-mine">내 기준</em>}
            </span>
            <span className="gauge-cells" role="img" aria-label={`${AXIS_LABEL[axis]} ${score}점 (5점 만점)`}>
              {Array.from({ length: CELLS }, (_, i) => <i key={i} className={i < score ? (warn ? 'on warn' : 'on') : ''} />)}
            </span>
            <span className={`gauge-label${warn ? ' warn' : ''}`}>{scoreLabel(score)}</span>
          </li>
        )
      })}
    </ul>
  )
}
