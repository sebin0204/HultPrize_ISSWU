import Hangers from './Hangers'
import { ShirtIcon } from './icons'

interface Props {
  title: string
  note?: string
  labels?: string[]
  steps: string[]
  activeStep: number
  done?: boolean
  doneTitle?: string
  onCancel: () => void
}

// 검사 요청 중 화면(와이어프레임 '상품 링크로 자세히보기 2·3'). 옷걸이 3칸은 입력 → 확인 중 → 완료를 뜻한다.
export default function AnalyzingScreen({ title, note, labels, steps, activeStep, done, doneTitle, onCancel }: Props) {
  return (
    <div className={`analyzing${done ? ' done' : ''}`} role="status" aria-live="polite">
      <div className="topbar" />
      <Hangers current={done ? 2 : 1} labels={labels} />
      <div className="analyzing-body">
        {done ? (
          <h1>{doneTitle ?? '상품 정보를\n모두 분석했어요'}</h1>
        ) : (
          <>
            <h1>{title}</h1>
            {note && <p>{note}</p>}
            <ul className="progress-list">
              {steps.map((text, i) => (
                <li key={text} className={i < activeStep ? 'done' : i === activeStep ? 'on' : ''}>
                  <ShirtIcon filled={i <= activeStep} />
                  {text}
                </li>
              ))}
            </ul>
          </>
        )}
      </div>
      <div className="bottom-bar">
        {!done && (
          <button type="button" className="btn gray" onClick={onCancel}>
            취소
          </button>
        )}
      </div>
    </div>
  )
}
