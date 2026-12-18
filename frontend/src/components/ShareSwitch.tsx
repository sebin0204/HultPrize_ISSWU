import { useState } from 'react'

// F-25 후기 공유 스위치 (2차 와이어 '후기 쓰기 p'). 후기 작성 화면 맨 아래와 후기 상세 창에서 같이 쓴다.
// 공유는 로그인 사용자의 링크 검사 후기만 켤 수 있다 (api.md 1-7). 못 켜면 스위치를 끄고 이유를 보여 준다.
// 처음 켤 때는 "'{닉네임}'으로 공개돼요" 안내 팝업을 띄운다 (wireframe-v2-notes 5장, spec.md F-25)

interface Props {
  checked: boolean
  // 켤 수 없는 이유. 있으면 스위치를 쓸 수 없다 (이미 켜져 있으면 끄는 것은 된다)
  blockedReason: string | null
  // 처음 켤 때 팝업에 쓸 지금 닉네임. 모르면 팝업 없이 켠다
  nickname: string | null
  busy?: boolean
  onChange: (next: boolean) => void
}

export const SHARE_BLOCKED_GUEST = '로그인하면 공유할 수 있어요'
export const SHARE_BLOCKED_CAPTURE = '캡처로 검사한 옷은 공유할 수 없어요'

export default function ShareSwitch({ checked, blockedReason, nickname, busy = false, onChange }: Props) {
  // 이미 공유 중이면 조건이 바뀌었어도 끌 수는 있게 한다 (끄는 것은 언제든 가능, api.md 1-7)
  const disabled = busy || (Boolean(blockedReason) && !checked)
  const [noticeShown, setNoticeShown] = useState(false)
  const [notice, setNotice] = useState(false)

  const toggle = (next: boolean) => {
    if (next && !noticeShown && nickname) {
      setNoticeShown(true)
      setNotice(true)
    }
    onChange(next)
  }

  return (
    <section className={`share-box${disabled && !busy ? ' disabled' : ''}`}>
      <label className="share-head">
        <b>후기를 공유할까요?</b>
        <input
          type="checkbox"
          role="switch"
          aria-label="후기 공유하기"
          className="switch"
          checked={checked}
          disabled={disabled}
          aria-describedby="share-help"
          onChange={(e) => toggle(e.target.checked)}
        />
      </label>
      <div id="share-help">
        {blockedReason && !checked ? (
          <p className="share-blocked">{blockedReason}</p>
        ) : (
          <>
            <p>나의 닉네임, 별점, 후기, 불편 항목과 부위가 공유돼요. 직접 입력한 내용은 공유되지 않아요.</p>
            <p>내 감각 프로필이 보는 사람과 비슷한지 여부가 표시돼요</p>
          </>
        )}
      </div>
      {notice && nickname && (
        <div className="sheet-backdrop" role="dialog" aria-modal="true" aria-label="공개 안내" onClick={() => setNotice(false)}>
          <div className="share-notice" onClick={(e) => e.stopPropagation()}>
            <p><b>'{nickname}'{withParticle(nickname)} 공개돼요</b></p>
            <p className="caption">닉네임은 마이페이지에서 바꿀 수 있어요.</p>
            <button type="button" className="btn" autoFocus onClick={() => setNotice(false)}>확인</button>
          </div>
        </div>
      )}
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
