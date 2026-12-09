import { Link } from 'react-router-dom'
import { ApiError } from '../api/client'
import { ERROR_FALLBACK } from '../constants/codes'

// 링크 검사 실패(UNSUPPORTED_SHOP, CRAWL_FAILED)는 캡처 검사로 안내한다 (frontend/AGENTS.md)
export default function ErrorNotice({ error }: { error: unknown }) {
  if (!error) return null
  const code = error instanceof ApiError ? error.code : 'NETWORK'
  const message = error instanceof ApiError ? error.message : ERROR_FALLBACK.NETWORK
  const needCapture = code === 'UNSUPPORTED_SHOP' || code === 'CRAWL_FAILED'
  return (
    <p className="error" role="alert">
      {message}{' '}
      {needCapture && <Link to="/inspect#capture">캡처로 검사하기</Link>}
    </p>
  )
}
