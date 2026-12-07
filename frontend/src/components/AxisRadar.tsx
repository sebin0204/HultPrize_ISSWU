import { PolarAngleAxis, PolarGrid, PolarRadiusAxis, Radar, RadarChart, ResponsiveContainer } from 'recharts'
import type { AxisCode } from '../api/types'
import { AXIS_LABEL, AXIS_ORDER } from '../constants/codes'

// 육각형(레이더) 차트 (F-13). 점수는 0~5 정수.
// highlightAxes(F-14)는 와이어프레임이 나오면 축 강조 방식을 정해 반영한다.
export default function AxisRadar({ scores }: { scores: Record<AxisCode, number> }) {
  const data = AXIS_ORDER.map((axis) => ({ axis: AXIS_LABEL[axis], score: scores[axis] ?? 0 }))
  return (
    <ResponsiveContainer width="100%" height={260}>
      <RadarChart data={data}>
        <PolarGrid />
        <PolarAngleAxis dataKey="axis" />
        <PolarRadiusAxis angle={90} domain={[0, 5]} tickCount={6} />
        <Radar dataKey="score" stroke="#1d4a48" fill="#1d4a48" fillOpacity={0.35} />
      </RadarChart>
    </ResponsiveContainer>
  )
}
