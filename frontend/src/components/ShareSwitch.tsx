// F-25 '다른 사람에게 공유하기' 스위치 (와이어프레임 ①). 후기 작성 화면 맨 아래와 후기 상세 창에서 같이 쓴다.
// 공유는 로그인 사용자의 링크 검사 후기만 켤 수 있다 (api.md 1-7). 못 켜면 스위치를 끄고 이유를 보여 준다

interface Props {
  checked: boolean
  // 켤 수 없는 이유. 있으면 스위치를 쓸 수 없다 (이미 켜져 있으면 끄는 것은 된다)
  blockedReason: string | null
  // 켜졌을 때 '○○으로 공개돼요'에 쓸 지금 닉네임. 모르면 문구를 숨긴다
  nickname: string | null
  busy?: boolean
  onChange: (next: boolean) => void
}

export const SHARE_BLOCKED_GUEST = '로그인하면 공유할 수 있어요'
export const SHARE_BLOCKED_CAPTURE = '캡처로 검사한 옷은 공유할 수 없어요'

export default function ShareSwitch({ checked, blockedReason, nickname, busy = false, onChange }: Props) {
  // 이미 공유 중이면 조건이 바뀌었어도 끌 수는 있게 한다 (끄는 것은 언제든 가능, api.md 1-7)
  const disabled = busy || (Boolean(blockedReason) && !checked)
  return (
    <section className={`share-box${disabled && !busy ? ' disabled' : ''}`}>
      <label className="share-head">
        <b>다른 사람에게 공유하기</b>
        <input
          type="checkbox"
          role="switch"
          aria-label="다른 사람에게 공유하기"
          className="switch"
          checked={checked}
          disabled={disabled}
          aria-describedby="share-help"
          onChange={(e) => onChange(e.target.checked)}
        />
      </label>
      <div id="share-help">
        {blockedReason && !checked ? (
          <p className="share-blocked">{blockedReason}</p>
        ) : (
          <>
            <p>닉네임, 별점, 느낌, 불편한 부위가 커뮤니티와 이 옷 결과지에 공개돼요. 메모와 직접 입력한 내용은 공개되지 않아요.</p>
            <p>내 감각 프로필이 보는 사람과 비슷한지 여부가 표시돼요.</p>
            {checked && nickname && <p className="share-as">'{nickname}'{withParticle(nickname)} 공개돼요</p>}
          </>
        )}
      </div>
    </section>
  )
}

// 으로/로: 받침이 없거나 ㄹ 받침이면 '로'. 한글이 아니면 '(으)로'
function withParticle(word: string): string {
  const code = word.charCodeAt(word.length - 1) - 0xac00
  if (code < 0 || code > 11171) return '(으)로'
  const jong = code % 28
  return jong === 0 || jong === 8 ? '로' : '으로'
}
