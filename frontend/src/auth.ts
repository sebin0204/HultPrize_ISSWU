import { resetGuestId, setToken } from './api/client'
import { clearOnboarded, markOnboarded } from './onboarding'

// 가입·로그인 성공: 토큰을 저장한다. 계정에는 프로필이 있으므로 온보딩을 다시 띄우지 않는다.
// 가입이면 지금 게스트가 계정에 이어 붙었으므로 (api.md 0-2) 게스트 UUID도 새로 만든다
export function startSession(token: string, { signedUp }: { signedUp: boolean }): void {
  setToken(token)
  markOnboarded()
  if (signedUp) resetGuestId()
}

// 로그아웃 API는 없다. 토큰을 지우고 새 게스트 UUID로 시작한다 (api.md 0-2)
export function endSession(): void {
  setToken(null)
  resetGuestId()
  clearOnboarded()
}
