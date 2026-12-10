// 온보딩을 마쳤는지(또는 건너뛰었는지)를 이 브라우저에 기억해 두고, 첫 방문 때만 온보딩으로 보낸다.
const KEY = 'itchless.onboarded'

export function isOnboarded(): boolean {
  try {
    return localStorage.getItem(KEY) === '1'
  } catch {
    return false
  }
}

export function markOnboarded(): void {
  try {
    localStorage.setItem(KEY, '1')
  } catch {
    // 저장소를 못 쓰는 환경이면 다음 방문 때 온보딩이 다시 뜰 뿐이다
  }
}

// 로그아웃하면 새 게스트로 시작하므로 온보딩도 다시 하게 한다
export function clearOnboarded(): void {
  try {
    localStorage.removeItem(KEY)
  } catch {
    // 무시
  }
}
