import { useEffect } from 'react'

// 개인정보 수집·이용 안내 (F-24). 회원가입의 "자세히 보기"와 첫 화면의 "개인정보 안내"에서 같은 화면을 연다.
// 페이지를 옮기지 않고 위에 덮어서 열어, 회원가입에 입력하던 값이 지워지지 않게 한다.
// 문구는 BE 담당(세빈)이 정리한 안내문 그대로다. 바꿀 때는 그쪽과 먼저 맞춘다.
const SECTIONS: { title: string; lines: string[] }[] = [
  {
    title: '모으는 정보',
    lines: [
      '회원가입: 이메일, 비밀번호(암호화해서 저장), 닉네임',
      '감각 프로필: 불편한 소재와 촉감, 나만의 기준 문장, 일상 영향 답변',
      '검사 기록: 검사한 상품 링크, 상품 이름과 소재, 검사 결과',
      '착용 후기: 별점, 불편 항목과 부위, 후기 글, 직접 입력한 내용',
      '로그인하지 않고 쓸 때는 이 기기를 구분하는 임의의 번호를 브라우저에 저장해요.',
      '캡처 사진은 분석에만 쓰고 저장하지 않아요.',
    ],
  },
  {
    title: '쓰는 곳',
    lines: [
      '내 감각에 맞춘 검사 결과와 착용 후기 기능 제공',
      '서비스 개선과 헐트 프라이즈 발표용 통계 (개인을 알아볼 수 없는 형태로만 사용해요)',
    ],
  },
  {
    title: 'AI 분석',
    lines: [
      '검사할 때 상품 정보, 상품 리뷰, 캡처 사진, 그리고 착용 후기에 직접 입력한 문장이 분석을 위해 OpenAI(미국)로 전달돼요.',
      'OpenAI는 이 정보를 AI 학습에 쓰지 않고, 악용 감시를 위해 최대 30일 보관한 뒤 삭제해요.',
      '직접 입력란에는 이름이나 건강 정보 같은 개인정보를 적지 말아 주세요.',
    ],
  },
  {
    title: '다른 사람에게 보이는 정보',
    lines: [
      '후기 공유를 켠 후기만 다른 사용자에게 보여요. 이때 닉네임, 별점, 후기 글, 불편 항목과 부위가 보여요.',
      '직접 입력한 내용, 이메일, 감각 프로필 내용은 보이지 않아요. 다만 내 감각 프로필이 보는 사람과 비슷한지 여부는 표시돼요.',
      '공유는 언제든 끌 수 있고, 검사 기록을 지우면 그 후기도 사라져요.',
    ],
  },
  {
    title: '보관 기간',
    lines: [
      '테스트가 끝난 뒤 2027년 2월 1일에 모든 정보를 삭제해요.',
      '그 전에 지우고 싶으면 아래 연락처로 알려 주세요. 바로 삭제해 드려요.',
    ],
  },
  {
    title: '동의하지 않을 권리',
    lines: ['동의하지 않을 수 있어요. 이 경우 회원가입은 할 수 없지만, "로그인 없이 둘러보기"로 검사 기능은 쓸 수 있어요.'],
  },
]

const CONTACT_EMAIL = 'qkrtpqls@swu.ac.kr'

export default function PrivacyNotice({ onClose }: { onClose: () => void }) {
  // 열려 있는 동안 뒤 화면이 같이 스크롤되지 않게 막고, Esc로 닫는다
  useEffect(() => {
    const prev = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', onKey)
    return () => {
      document.body.style.overflow = prev
      window.removeEventListener('keydown', onKey)
    }
  }, [onClose])

  return (
    <div className="privacy" role="dialog" aria-modal="true" aria-labelledby="privacy-title">
      <div className="topbar">
        <button type="button" className="back" aria-label="닫기" onClick={onClose}>‹</button>
        <span id="privacy-title">개인정보 수집·이용 안내</span>
      </div>
      <div className="privacy-body">
        <p className="privacy-lead">안다(Anda)는 헐트 프라이즈 대회를 위해 만든 시범 서비스예요. 테스트 기간 동안 아래와 같이 정보를 모으고 사용해요.</p>
        {SECTIONS.map((s) => (
          <section key={s.title}>
            <h2>{s.title}</h2>
            <ul>
              {s.lines.map((line) => <li key={line}>{line}</li>)}
            </ul>
          </section>
        ))}
        <section>
          <h2>문의</h2>
          <p>헐트 프라이즈 ISSWU팀 박세빈 · <a href={`mailto:${CONTACT_EMAIL}`}>{CONTACT_EMAIL}</a></p>
        </section>
        <button type="button" className="btn privacy-close" onClick={onClose}>확인</button>
      </div>
    </div>
  )
}
