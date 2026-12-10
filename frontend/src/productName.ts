// 캡처 검사에서 상품명을 못 읽고 사용자가 이름도 입력하지 않으면 서버가 name을 null(또는 빈 문자열)로 준다.
// 화면에 빈 제목이 나오지 않도록 대체 문구를 쓴다.
export const UNKNOWN_PRODUCT_NAME = '이름을 확인하지 못한 상품'

export function displayProductName(name: string | null | undefined): string {
  return name?.trim() || UNKNOWN_PRODUCT_NAME
}
