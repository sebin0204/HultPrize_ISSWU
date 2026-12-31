import { Link } from 'react-router-dom'
import { ApiError } from '../api/client'
import { ERROR_FALLBACK } from '../constants/codes'

// 링크 검사 실패(UNSUPPORTED_SHOP, CRAWL_FAILED)는 캡처 검사로 안내한다 (frontend/AGENTS.md)
export default function ErrorNotice({ error }: { error: unknown }) {
  if (!error) return null
  const code = error instanceof ApiError ? error.code : 'NETWORK'
  const shopName = error instanceof ApiError && code === 'UNSUPPORTED_SHOP' ? error.shopName : undefined
  // 이름을 아는 쇼핑몰이면 이름을 넣어 안내하고, 나머지는 서버 문구를 그대로 보여 준다 (api.md 1-2)
  const message = shopName
    ? `${shopName} 링크는 아직 검사할 수 없어요. 상세페이지를 캡처해서 검사해 주세요.`
    : error instanceof ApiError ? error.message : ERROR_FALLBACK.NETWORK
  const needCapture = code === 'UNSUPPORTED_SHOP' || code === 'CRAWL_FAILED'
  return (
    <div className="error" role="alert">
      {message}
      {needCapture && <Link className="error-capture" to="/inspect/capture">캡처로 검사하기</Link>}
    </div>
  )
}
