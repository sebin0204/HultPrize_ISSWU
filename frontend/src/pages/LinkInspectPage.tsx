import { useEffect, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { api } from '../api'
import AnalyzingScreen from '../components/AnalyzingScreen'
import ErrorNotice from '../components/ErrorNotice'
import Hangers from '../components/Hangers'
import { LinkIcon } from '../components/icons'
import { useInspectRun } from '../useInspectRun'

// 실제 소요 시간이 2.5~54초로 달라서 '10초 정도' 같은 시간 안내 문구는 두지 않는다 (디자인 합의)
const STEPS = ['상품 정보 확인 중', '리뷰 분석 중', '내 프로필과 비교 중']

// F-06 상품 링크로 자세히보기 (와이어프레임 '상품 링크로 자세히보기 1~3')
// 후기 탭의 '내 기준으로 검사하기'는 state로 링크를 넘겨 바로 검사를 시작한다 (api.md 1-10 FE 참고)
export default function LinkInspectPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const passed = location.state as { url?: string; autoStart?: boolean } | null
  const { phase, activeStep, error, start, cancel } = useInspectRun()
  const [url, setUrl] = useState(passed?.url ?? '')
  const [manual, setManual] = useState(Boolean(passed?.url))

  useEffect(() => {
    if (!passed?.autoStart || !passed.url) return
    const target = passed.url
    // 뒤로 왔다가 다시 들어와도 또 시작하지 않게 autoStart를 지운다.
    // (개발 모드에서 화면이 두 번 붙으면 첫 요청은 정리 단계에서 취소되고 두 번째 요청이 이어 간다)
    navigate(location.pathname, { replace: true, state: { url: target } })
    void start((signal) => api.inspectByUrl(target, signal))
  }, [passed, navigate, location.pathname, start])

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
        {/* 지원하지 않는 쇼핑몰은 UNSUPPORTED_SHOP 오류 문구가 캡처 검사로 안내한다 */}
        <ErrorNotice error={error} />
      </div>
      <div className="bottom-bar">
        <button type="button" className="btn" disabled={!url.trim()} onClick={() => void start((signal) => api.inspectByUrl(url.trim(), signal))}>
          상품 정보 확인하기
        </button>
      </div>
    </div>
  )
}
