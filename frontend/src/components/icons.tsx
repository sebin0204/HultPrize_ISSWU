// 와이어프레임의 아이콘을 단순화한 인라인 SVG
export function SearchIcon() {
  return (
    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#1f2024" strokeWidth="2" strokeLinecap="round" aria-hidden>
      <circle cx="11" cy="11" r="7" />
      <path d="M20 20l-4-4" />
    </svg>
  )
}

export function LinkIcon({ color = '#fff', size = 56 }: { color?: string; size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke={color} strokeWidth="1.8" strokeLinecap="round" aria-hidden>
      <path d="M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1" />
      <path d="M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1" />
    </svg>
  )
}

export function ImageIcon({ color = '#fff', size = 56 }: { color?: string; size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke={color} strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden>
      <rect x="3" y="4" width="18" height="16" rx="2" />
      <circle cx="9" cy="10" r="1.6" />
      <path d="M21 16l-5-5-8 8" />
    </svg>
  )
}

// 확인 중 화면의 단계 아이콘: 와이어(상품 링크로 11) 티셔츠 경로. done=흰색+파란 체크, on=흰→하늘 그라디언트, 나머지=회색 선
const SHIRT = 'M79.7431 415.497C80.0878 415.635 80.3691 415.896 80.5325 416.23C80.696 416.563 80.7301 416.945 80.6281 417.302L79.8976 419.855C79.7909 420.229 79.5428 420.548 79.2058 420.742C78.8688 420.937 78.4693 420.993 78.0916 420.899L76.5001 420.5V429.5C76.5001 429.898 76.3421 430.279 76.0608 430.561C75.7795 430.842 75.3979 431 75.0001 431H63.0001C62.6023 431 62.2208 430.842 61.9395 430.561C61.6581 430.279 61.5001 429.898 61.5001 429.5V420.5L59.9071 420.899C59.5295 420.993 59.1299 420.937 58.7929 420.742C58.4559 420.548 58.2078 420.229 58.1011 419.855L57.3721 417.302C57.2702 416.945 57.3042 416.563 57.4677 416.23C57.6312 415.896 57.9124 415.635 58.2571 415.497L64.5001 413C66.7501 416 71.2501 416 73.5001 413L79.7431 415.497Z'

export function StepShirtIcon({ state }: { state: 'done' | 'on' | 'todo' }) {
  return (
    <svg width="24" height="18" viewBox="57 413 24 18" fill="none" aria-hidden>
      <defs>
        <linearGradient id="step-shirt-on" x1="57" y1="413" x2="77.5" y2="431" gradientUnits="userSpaceOnUse">
          <stop stopColor="white" />
          <stop offset="1" stopColor="#8ECCFF" />
        </linearGradient>
        <clipPath id="step-shirt-clip"><path d={SHIRT} /></clipPath>
      </defs>
      {state === 'done' && (
        <>
          <path d={SHIRT} fill="white" />
          <path d="M65 423.889L67.1012 426.509C67.3026 426.76 67.6853 426.758 67.8843 426.505L73 420" stroke="#50B0FE" strokeWidth="1.5" strokeLinecap="round" />
        </>
      )}
      {state === 'on' && <path d={SHIRT} fill="url(#step-shirt-on)" />}
      {state === 'todo' && <path d={SHIRT} stroke="#E0E0E0" strokeWidth="2" clipPath="url(#step-shirt-clip)" />}
    </svg>
  )
}

// 링크 입력칸 아이콘: 와이어(상품 링크로 9) 경로
export function InputLinkIcon() {
  return (
    <svg width="20" height="20" viewBox="52 426 20 20" fill="none" stroke="#A8A8A8" strokeWidth="1.44" strokeLinecap="round" strokeLinejoin="round" aria-hidden>
      <path d="M63.5441 434.456C62.7247 433.638 61.614 433.178 60.4561 433.178C59.2981 433.178 58.1874 433.638 57.3681 434.456L54.2791 437.544C53.4599 438.363 52.9998 439.474 52.9998 440.633C52.9998 441.791 53.4599 442.902 54.2791 443.721C55.0982 444.54 56.2091 445.001 57.3676 445.001C58.526 445.001 59.6369 444.54 60.4561 443.721L62.0001 442.177" />
      <path d="M60.4561 437.544C61.2754 438.362 62.3861 438.822 63.5441 438.822C64.702 438.822 65.8127 438.362 66.6321 437.544L69.7211 434.456C70.5402 433.637 71.0004 432.526 71.0004 431.368C71.0004 430.209 70.5402 429.098 69.7211 428.279C68.9019 427.46 67.791 427 66.6326 427C65.4741 427 64.3632 427.46 63.5441 428.279L62.0001 429.823" />
    </svg>
  )
}

// 상단 뒤로 가기: 와이어 '<' 경로 (#777, 1.5)
export function BackIcon() {
  return (
    <svg width="12" height="16" viewBox="18 63 12 16" fill="none" aria-hidden>
      <path d="M27 65L21.8703 70.1297C21.3896 70.6104 21.3896 71.3896 21.8703 71.8703L27 77" stroke="#777777" strokeWidth="1.5" strokeLinecap="round" />
    </svg>
  )
}

// 하단 메뉴 아이콘 (2차 와이어). 지금 화면이면 채운 모양
// 하단 메뉴 아이콘: 2차 와이어(홈 시안 3, 후기) SVG의 경로를 그대로 쓰고 viewBox로 와이어 좌표를 잘라 낸다
export function NavHomeIcon({ active }: { active?: boolean }) {
  return (
    <svg width="24" height="24" viewBox="64 772 24 24" fill="none" aria-hidden>
      <path d="M67.0295 783.912L75.9295 775.07C75.9685 775.031 76.0315 775.031 76.0705 775.07L84.9705 783.912C84.9894 783.931 85 783.956 85 783.983V793.9C85 793.955 84.9552 794 84.9 794H79.475C79.4198 794 79.375 793.955 79.375 793.9V787.394C79.375 787.339 79.3302 787.294 79.275 787.294H72.725C72.6698 787.294 72.625 787.339 72.625 787.394V793.9C72.625 793.955 72.5802 794 72.525 794H67.1C67.0448 794 67 793.955 67 793.9V783.983C67 783.956 67.0106 783.931 67.0295 783.912Z" fill={active ? 'black' : 'none'} stroke="black" strokeWidth="1.5" />
    </svg>
  )
}

export function NavReviewIcon({ active }: { active?: boolean }) {
  return (
    <svg width="24" height="24" viewBox="143 772 24 24" fill="none" aria-hidden>
      <path d="M165 775.1V789.969C165 790.024 164.955 790.069 164.9 790.069H154.23C154.208 790.069 154.187 790.076 154.169 790.089L149.16 793.879C149.094 793.929 149 793.882 149 793.799V790.169C149 790.114 148.955 790.069 148.9 790.069H145.1C145.045 790.069 145 790.024 145 789.969V775.1C145 775.045 145.045 775 145.1 775H164.9C164.955 775 165 775.045 165 775.1Z" fill={active ? 'black' : 'none'} stroke="black" strokeWidth="1.5" />
      <path d="M149 780H161M149 784H161" stroke={active ? 'white' : 'black'} strokeWidth="1.5" />
    </svg>
  )
}

const HISTORY_DOC = 'M226 777.914C226 777.649 226.105 777.395 226.293 777.207L229.207 774.293C229.395 774.105 229.649 774 229.914 774L241 774C241.552 774 242 774.448 242 775V794C242 794.552 241.552 795 241 795H227C226.448 795 226 794.552 226 794V777.914Z'

export function NavHistoryIcon({ active }: { active?: boolean }) {
  // 와이어: 3px 선을 문서 모양 안쪽만 남겨(mask) 1.5px 안쪽 선으로 그림. 가운데 가로선은 흰 줄로 틈을 낸 뒤 그림
  return (
    <svg width="24" height="24" viewBox="222 772 24 24" fill="none" aria-hidden>
      <defs>
        <mask id="nav-history-mask" fill="white"><path d={HISTORY_DOC} /></mask>
      </defs>
      <path d={HISTORY_DOC} fill={active ? 'black' : 'none'} stroke="black" strokeWidth="3" strokeLinecap="round" mask="url(#nav-history-mask)" />
      <path d="M224 788H244M224 790H244" stroke="white" strokeWidth="1.5" />
      <path d="M225 789H243" stroke="black" strokeWidth="1.5" strokeLinecap="round" />
    </svg>
  )
}

export function NavMyIcon() {
  return (
    <svg width="24" height="24" viewBox="0 0 24 24" aria-hidden>
      <rect width="24" height="24" rx="12" fill="#848484" />
    </svg>
  )
}

// 홈 카드 아이콘: 와이어(홈 시안 3) 경로 그대로
export function HomeLinkArt() {
  return (
    <svg className="home-card-art" width="64" height="64" viewBox="110 308 64 64" fill="none" aria-hidden>
      <path d="M147.325 335.675C144.765 333.118 141.294 331.682 137.675 331.682C134.056 331.682 130.586 333.118 128.025 335.675L118.372 345.325C115.812 347.885 114.374 351.357 114.374 354.977C114.374 358.597 115.812 362.069 118.372 364.628C120.932 367.188 124.404 368.626 128.024 368.626C131.644 368.626 135.115 367.188 137.675 364.628L142.5 359.803" stroke="#DFF1FF" strokeWidth="4.5" strokeLinecap="round" strokeLinejoin="round" />
      <path d="M137.675 345.325C140.236 347.882 143.707 349.319 147.325 349.319C150.944 349.319 154.415 347.882 156.975 345.325L166.628 335.675C169.188 333.115 170.626 329.644 170.626 326.024C170.626 322.404 169.188 318.932 166.628 316.372C164.069 313.812 160.597 312.374 156.977 312.374C153.357 312.374 149.885 313.812 147.325 316.372L142.5 321.197" stroke="#DFF1FF" strokeWidth="4.5" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}

export function HomeImageArt() {
  return (
    <svg className="home-card-art" width="64" height="64" viewBox="294 309 64 64" fill="none" aria-hidden>
      <path d="M333.75 356.5L321.432 344.182C319.675 342.425 316.825 342.425 315.068 344.182L306.557 352.693C303.722 355.528 298.875 353.52 298.875 349.511V318.375C298.875 315.89 300.89 313.875 303.375 313.875H348.625C351.11 313.875 353.125 315.89 353.125 318.375V356.5M326 348.75L334.443 340.307C336.2 338.55 339.05 338.55 340.807 340.307L351.807 351.307C352.651 352.151 353.125 353.295 353.125 354.489V363.625C353.125 366.11 351.11 368.125 348.625 368.125H303.375C300.89 368.125 298.875 366.11 298.875 363.625V348.75" stroke="#FFF7CF" strokeWidth="4.5" strokeLinecap="round" strokeLinejoin="round" />
      <path d="M320.188 327.438C320.188 330.648 317.585 333.25 314.375 333.25C311.165 333.25 308.562 330.648 308.562 327.438C308.562 324.227 311.165 321.625 314.375 321.625C317.585 321.625 320.188 324.227 320.188 327.438Z" stroke="#FFF7CF" strokeWidth="4.5" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}

// 와이어 '검사 결과1-1' 북마크 (36,740 16x18, 검정 1.5)
export function BookmarkIcon() {
  return (
    <svg width="18" height="20" viewBox="35 783 18 20" fill="none" aria-hidden>
      <path d="M52 784.1V801.811C52 801.891 51.9101 801.939 51.8437 801.894L44.0563 796.59C44.0223 796.567 43.9777 796.567 43.9437 796.59L36.1563 801.894C36.0899 801.939 36 801.891 36 801.811V784.1C36 784.045 36.0448 784 36.1 784H51.9C51.9552 784 52 784.045 52 784.1Z" stroke="#000" strokeWidth="1.5" />
    </svg>
  )
}

// 와이어 결과지 항목 카드의 접기·펼치기 꺾쇠 (16x5.5, #A8A8A8 1.5)
export function ItemChevron({ up }: { up?: boolean }) {
  return (
    <svg className="item-chevron" width="18" height="8" viewBox="189 0 18 8" fill="none" aria-hidden>
      <path d={up ? 'M190 7L197.4 1.45C197.756 1.183 198.244 1.183 198.6 1.45L206 7' : 'M190 1L197.4 6.55C197.756 6.817 198.244 6.817 198.6 6.55L206 1'} stroke="#A8A8A8" strokeWidth="1.5" strokeLinecap="round" />
    </svg>
  )
}

export function ChevronIcon({ up }: { up?: boolean }) {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden
      style={{ transform: up ? 'rotate(180deg)' : undefined }}>
      <path d="M6 9l6 6 6-6" />
    </svg>
  )
}

// 와이어 후기 카드의 별 (13.2x12.6, 채움 #51B1FF / 빈 별 #E0E0E0, 간격 18.2)
const STAR_D = 'M50.1892 535.518L46.222 534.941L44.4486 531.346C44.4002 531.247 44.3205 531.168 44.222 531.119C43.9752 530.997 43.6752 531.099 43.5517 531.346L41.7783 534.941L37.8111 535.518C37.7017 535.533 37.6017 535.585 37.5252 535.663C37.4326 535.758 37.3816 535.886 37.3833 536.019C37.3851 536.151 37.4395 536.278 37.5345 536.371L40.4048 539.169L39.7267 543.121C39.7108 543.213 39.721 543.307 39.7561 543.394C39.7912 543.48 39.8498 543.555 39.9253 543.61C40.0007 543.664 40.0901 543.697 40.1831 543.704C40.2762 543.71 40.3692 543.691 40.4517 543.647L44.0002 541.782L47.5486 543.647C47.6455 543.699 47.758 543.716 47.8658 543.697C48.1377 543.65 48.3205 543.393 48.2736 543.121L47.5955 539.169L50.4658 536.371C50.5439 536.294 50.5955 536.194 50.6111 536.085C50.6533 535.811 50.4627 535.558 50.1892 535.518Z'
export function StarIcon({ on, size = 14 }: { on: boolean; size?: number }) {
  return (
    <svg width={size} height={(size * 13) / 14} viewBox="37 531 14 13" aria-hidden>
      <path d={STAR_D} fill={on ? '#51B1FF' : '#E0E0E0'} />
    </svg>
  )
}

// 와이어 '후기 쓰기'의 닫기 ✕ (10x10, #252525 1.65)
export function CloseIcon() {
  return (
    <svg width="14" height="14" viewBox="24.3 21.4 14 14" fill="none" aria-hidden>
      <path d="M26.4 23.4L36.5 33.5M36.2 23.4L26.1 33.5" stroke="#252525" strokeWidth="1.65" strokeLinecap="round" />
    </svg>
  )
}

// 와이어 '후기' 검색창 돋보기 (15x15, #606060 1.6)
export function WireSearchIcon() {
  return (
    <svg width="17" height="17" viewBox="339.2 104.8 17 17" fill="none" aria-hidden>
      <path d="M355.2 120.8L351.611 117.205M353.6 112.4C353.6 114.204 352.884 115.933 351.608 117.208C350.333 118.484 348.603 119.2 346.8 119.2C344.997 119.2 343.267 118.484 341.992 117.208C340.716 115.933 340 114.204 340 112.4C340 110.597 340.716 108.867 341.992 107.592C343.267 106.317 344.997 105.6 346.8 105.6C348.603 105.6 350.333 106.317 351.608 107.592C352.884 108.867 353.6 110.597 353.6 112.4Z" stroke="#606060" strokeWidth="1.6" strokeLinecap="round" />
    </svg>
  )
}

// 와이어 '후기' 필터 칩 꺾쇠 (12x5.5, #252525 1.5). 열리면 위로
export function FilterChevron({ up }: { up: boolean }) {
  return (
    <svg width="13.5" height="7" viewBox="85.25 190.25 13.5 7" fill="none" aria-hidden style={up ? undefined : { transform: 'rotate(180deg)' }}>
      <path d="M86 196.5L91.2929 191.207C91.6834 190.817 92.3166 190.817 92.7071 191.207L98 196.5" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" />
    </svg>
  )
}

// 와이어 '후기' 정렬 꺾쇠 (8.5x3.9, #777)
export function SortChevron() {
  return (
    <svg width="9.4" height="4.8" viewBox="357.9 396.8 9.4 4.8" fill="none" aria-hidden>
      <path d="M358.347 397.231L361.98 400.864C362.31 401.194 362.846 401.194 363.177 400.864L366.81 397.231" stroke="#777" strokeWidth="0.846" strokeLinecap="round" />
    </svg>
  )
}
