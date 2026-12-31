import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { api } from '../api'
import AnalyzingScreen from '../components/AnalyzingScreen'
import ErrorNotice from '../components/ErrorNotice'
import ExampleButtons from '../components/ExampleButtons'
import Hangers from '../components/Hangers'
import { BackIcon, InputLinkIcon } from '../components/icons'
import { LINK_EXAMPLES } from '../constants/examples'
import { useInspectRun } from '../useInspectRun'

// 실제 소요 시간이 2.5~54초로 달라서 '10초 정도' 같은 시간 안내 문구는 두지 않는다 (디자인 합의)
// 둘째 줄은 리뷰 개수 없이 (docs/wireframe-v2-notes.md 3장)
const STEPS = ['상품 정보 읽기', '상품 리뷰에서 감각 표현 찾는 중', '내 프로필과 비교']

// F-06 상품 링크로 검사하기 (2차 와이어 '링크 9·11·12')
// 후기 탭의 '내 기준으로 검사하기'는 state로 링크를 넘겨 바로 검사를 시작한다 (api.md 1-10 FE 참고)
export default function LinkInspectPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const passed = location.state as { url?: string; autoStart?: boolean } | null
  const { phase, activeStep, slow, error, start, cancel } = useInspectRun()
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
  // 이미 링크가 있으면 고쳐 쓸 수 있게 바로 직접 입력으로 바꾼다.
  const pasteFromClipboard = async () => {
    if (url) return setManual(true)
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
        slow={slow}
        done={phase === 'done'}
        onCancel={cancel}
      />
    )
  }

  // 와이어처럼 버튼은 늘 파란색. 링크가 비어 있으면 누를 때 직접 입력칸을 연다
  const submit = () => {
    if (!url.trim()) {
      setManual(true)
      return
    }
    void start((signal) => api.inspectByUrl(url.trim(), signal))
  }

  return (
    <div className="inspect-page">
      <div className="topbar">
        <button type="button" className="back" aria-label="뒤로" onClick={() => navigate(-1)}><BackIcon /></button>
        상품 링크로 검사하기
      </div>
      <Hangers current={0} />
      {manual ? (
        <input
          className="link-box"
          type="url"
          inputMode="url"
          autoFocus
          placeholder="https://"
          aria-label="상품 링크"
          value={url}
          onChange={(e) => setUrl(e.target.value)}
        />
      ) : (
        <button type="button" className="link-box" onClick={() => void pasteFromClipboard()}>
          <InputLinkIcon />
          <span>{url || '클릭하면 링크가 붙여넣어져요'}</span>
        </button>
      )}
      {/* 오류가 나면 오류 문구가 같은 안내를 하므로 겹치지 않게 숨긴다 */}
      {!error && (
        <p className="link-hint">
          지금은 <b>29CM 링크</b>만 검사할 수 있어요.<br />
          다른 쇼핑몰 옷은 <Link to="/inspect/capture">캡처로 검사하기</Link>
        </p>
      )}
      {/* 지원하지 않는 쇼핑몰은 UNSUPPORTED_SHOP 오류 문구가 캡처 검사로 안내한다 */}
      <div style={{ padding: '0 34px' }}><ErrorNotice error={error} /></div>
      <ExampleButtons
        title="링크가 없다면 예시로 해 보세요"
        labels={LINK_EXAMPLES.map((e) => e.label)}
        onPick={(i) => {
          const example = LINK_EXAMPLES[i].url
          setUrl(example)
          void start((signal) => api.inspectByUrl(example, signal))
        }}
      />
      <button type="button" className="inspect-cta" onClick={submit}>
        상품 정보 확인하기
      </button>
    </div>
  )
}
