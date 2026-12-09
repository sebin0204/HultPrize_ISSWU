import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'
import AnalyzingScreen from '../components/AnalyzingScreen'
import ErrorNotice from '../components/ErrorNotice'
import Hangers from '../components/Hangers'
import { LinkIcon } from '../components/icons'
import { useInspectRun } from '../useInspectRun'

// "10초 정도"는 와이어프레임 문구. 실제로는 2.5~54초라 디자인팀·세빈 님과 확인 필요.
const ESTIMATE_NOTE = '10초 정도 소요돼요'
const STEPS = ['상품 정보 읽기', '상품 리뷰에서 감각 표현 찾는중', '내 프로필과 비교']

// F-06 상품 링크로 자세히보기 (와이어프레임 '상품 링크로 자세히보기 1~3')
export default function LinkInspectPage() {
  const navigate = useNavigate()
  const { phase, activeStep, error, start, cancel } = useInspectRun()
  const [url, setUrl] = useState('')
  const [manual, setManual] = useState(false)

  // 필드를 누르면 클립보드의 링크를 붙여 넣는다. 읽을 수 없으면 직접 입력으로 바꾼다.
  const pasteFromClipboard = async () => {
    try {
      const text = (await navigator.clipboard.readText()).trim()
      if (/^https?:\/\//.test(text)) return setUrl(text)
    } catch {
      // 권한이 없거나 지원하지 않는 브라우저
    }
    setManual(true)
  }

  if (phase !== 'input') {
    return (
      <AnalyzingScreen
        title="상품 정보를 확인하고 있어요"
        note={ESTIMATE_NOTE}
        steps={STEPS}
        activeStep={activeStep}
        done={phase === 'done'}
        onCancel={cancel}
      />
    )
  }

  return (
    <div style={{ flex: 1, display: 'flex', flexDirection: 'column' }}>
      <div className="topbar">
        <button type="button" className="back" aria-label="뒤로" onClick={() => navigate(-1)}>‹</button>
        상품 링크로 자세히보기
      </div>
      <Hangers current={0} />
      <div style={{ flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'center', padding: '0 20px' }}>
        {manual ? (
          <input
            className="field"
            type="url"
            inputMode="url"
            autoFocus
            placeholder="https://"
            value={url}
            onChange={(e) => setUrl(e.target.value)}
          />
        ) : (
          <button type="button" className="field" onClick={() => void pasteFromClipboard()}>
            <LinkIcon color="#a8a8a8" size={20} />
            {url || '클릭하면 링크가 붙여넣어져요'}
          </button>
        )}
        {!manual && (
          <div style={{ textAlign: 'center', marginTop: 14 }}>
            <button type="button" className="link-underline" onClick={() => setManual(true)}>직접 입력</button>
          </div>
        )}
        <ErrorNotice error={error} />
        <p className="muted" style={{ textAlign: 'center' }}>지원 쇼핑몰: 29CM (그 밖의 쇼핑몰은 캡처로 검사해 주세요)</p>
      </div>
      <div className="bottom-bar">
        <button type="button" className="btn" disabled={!url.trim()} onClick={() => void start((signal) => api.inspectByUrl(url.trim(), signal))}>
          상품 정보 확인하기
        </button>
      </div>
    </div>
  )
}
