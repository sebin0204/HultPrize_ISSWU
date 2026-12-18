import { useId } from 'react'

const LABELS = ['링크 입력', '검사중', '검사 완료!']

// 옷걸이 경로: 2차 와이어(상품 링크로 9~12) 첫째 옷걸이를 그대로 쓰고 110px씩 옮긴다
const HANGER =
  'M77.3119 133.736L43.6578 151.111C42.7264 151.592 43.0684 153 44.1166 153H125.883C126.932 153 127.274 151.592 126.342 151.111L88.2016 131.419C85.7985 130.178 84.2889 127.7 84.2889 124.995C84.2889 124.173 84.6395 123.389 85.253 122.84L89.2801 119.239C93.0894 115.832 93.0894 109.87 89.2801 106.464C86.3472 103.841 81.9656 103.503 78.8401 105.893C78.0365 106.508 77.3606 107.06 77.0085 107.426C76.7661 107.677 76.5112 107.963 76.2566 108.263'
// 쪽지 앞면 (오른쪽 위만 각진 모양)
const TAG = 'M50 152C50 150.343 51.3431 149 53 149H112V177C112 178.657 110.657 180 109 180H53C51.3431 180 50 178.657 50 177V152Z'

// 검사 진행 3단계를 옷걸이 3칸으로 보여 준다. current = 지금 단계(0~2)
// light = 입력 화면(흰 바탕), dark = 확인 중·완료 화면(파란 바탕)
export default function Hangers({ current, labels = LABELS, variant = 'light' }: { current: number; labels?: string[]; variant?: 'light' | 'dark' }) {
  const gid = `hanger-strip-${useId().replace(/:/g, '')}`
  const dark = variant === 'dark'
  const dx = 110 * current
  return (
    <svg className="hangers" width="390" height="95" viewBox="0 100 390 95" fill="none" role="img" aria-label={`${current + 1}단계 ${labels[current]}`}>
      <defs>
        <linearGradient id={gid} x1="16" y1="112" x2="374" y2="112" gradientUnits="userSpaceOnUse">
          <stop stopColor="#F6F6F6" stopOpacity="0" />
          <stop offset="0.177885" stopColor={dark ? '#AAD9FF' : '#F6F6F6'} />
          <stop offset="0.817308" stopColor={dark ? '#AAD9FF' : '#F6F6F6'} />
          <stop offset="1" stopColor="#F6F6F6" stopOpacity="0" />
        </linearGradient>
      </defs>
      <rect x="16" y="109" width="358" height="6" rx="3" fill={`url(#${gid})`} />
      {labels.map((label, i) => (
        <path
          key={label}
          d={HANGER}
          transform={`translate(${110 * i} 0)`}
          strokeWidth="2"
          strokeLinecap="round"
          stroke={i === current ? (dark ? '#FFEE9D' : '#5EB1F5') : '#E0E0E0'}
          opacity={dark && i !== current ? 0.8 : 1}
        />
      ))}
      <g transform={`translate(${dx} 0)`}>
        {dark ? (
          <>
            <rect x="58.5" y="149.5" width="61" height="42" rx="2.5" fill="#FFDC2F" stroke="#FFEE9D" />
            <path d={TAG} transform="translate(0.5 0.5) scale(1)" fill="#FFEE9D" stroke="#FFEE9D" />
          </>
        ) : (
          <>
            <rect x="58" y="149" width="62" height="43" rx="3" fill="#FFDC2F" />
            <path d={TAG} fill="#FFEE9D" />
          </>
        )}
        <text x="80.5" y="169.3" textAnchor="middle" className="hanger-tag">{labels[current]}</text>
      </g>
    </svg>
  )
}
