import analyzedBg from '../assets/wire/analyzed-bg.svg'
import analyzedClothes from '../assets/wire/analyzed-clothes.svg'
import analyzingBg from '../assets/wire/analyzing-bg.svg'
import Hangers from './Hangers'
import { StepShirtIcon } from './icons'

interface Props {
  title: string
  labels?: string[]
  steps: string[]
  activeStep: number
  slow?: boolean
  done?: boolean
  doneTitle?: string
  onCancel: () => void
}

// 검사 요청 중 화면(2차 와이어 '상품 링크로 11·12'). 배경·옷 그림은 와이어 벡터를 그대로 쓴다 (assets/wire)
export default function AnalyzingScreen({ title, labels, steps, activeStep, slow, done, doneTitle, onCancel }: Props) {
  return (
    <div
      className={`analyzing${done ? ' done' : ''}`}
      style={{ backgroundImage: `url("${done ? analyzedBg : analyzingBg}")` }}
      role="status"
      aria-live="polite"
    >
      <Hangers current={done ? 2 : 1} labels={labels} variant="dark" />
      {done ? (
        <>
          <h1 className="analyzing-title">{doneTitle ?? '상품 정보를\n모두 분석했어요'}</h1>
          <img className="analyzed-clothes" src={analyzedClothes} alt="" />
        </>
      ) : (
        <>
          <h1 className="analyzing-title">{title}</h1>
          <p className="analyzing-sub">{slow ? '글이 많아 조금 더 걸리고 있어요' : '1분 정도 걸릴 수 있어요'}</p>
          <ul className="progress-list">
            {steps.map((text, i) => {
              const state = i < activeStep ? 'done' : i === activeStep ? 'on' : 'todo'
              return (
                <li key={text} className={state}>
                  <StepShirtIcon state={state} />
                  <span>{text}</span>
                </li>
              )
            })}
          </ul>
          <button type="button" className="analyzing-cancel" onClick={onCancel}>
            취소
          </button>
        </>
      )}
    </div>
  )
}
