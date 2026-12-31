interface Props {
  title: string
  labels: string[]
  disabled?: boolean
  onPick: (index: number) => void
}

// 누르면 바로 검사가 시작되는 예시 버튼 (링크·캡처 검사 공용)
export default function ExampleButtons({ title, labels, disabled, onPick }: Props) {
  return (
    <div className="examples">
      <p>{title}</p>
      <div>
        {labels.map((label, i) => (
          <button key={label} type="button" disabled={disabled} onClick={() => onPick(i)}>{label}</button>
        ))}
      </div>
    </div>
  )
}
