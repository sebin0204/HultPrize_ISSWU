// 착용 후기 날짜 '12월 11일'. 날짜를 읽지 못하면 빈 문자열
export function reviewDate(createdAt: string): string {
  const d = new Date(createdAt)
  return Number.isNaN(d.getTime()) ? '' : `${d.getMonth() + 1}월 ${d.getDate()}일`
}
