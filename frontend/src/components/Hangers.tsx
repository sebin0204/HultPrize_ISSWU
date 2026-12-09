import { HangerIcon } from './icons'

const LABELS = ['링크 입력', '확인중', '확인 완료!']

// 검사 진행 3단계를 옷걸이 3칸으로 보여 준다. current = 지금 단계(0~2)
export default function Hangers({ current, labels = LABELS }: { current: number; labels?: string[] }) {
  return (
    <div className="hangers">
      {labels.map((label, i) => (
        <div key={label} className={`hanger${i === current ? ' on' : ''}`}>
          <HangerIcon />
          <span className="tag">{label}</span>
        </div>
      ))}
    </div>
  )
}
