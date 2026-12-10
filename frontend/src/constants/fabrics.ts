// 소재 코드 → 원단 사진. 파일은 frontend/public/fabrics/ 에 있다(받는 방법과 출처는 그 폴더의 README.md).
// 결과 화면의 '이 옷에 들어간 원단 알아보기'가 상품에서 찾은 소재 코드 기준으로 보여 준다.
import type { MaterialCode } from '../api/types'

export const FABRIC_PHOTO: Record<MaterialCode, string> = {
  WOOL: '/fabrics/wool.jpg',
  LINEN: '/fabrics/linen.jpg',
  ACRYLIC: '/fabrics/acrylic.jpg',
  SPANDEX: '/fabrics/spandex.jpg',
  ANGORA: '/fabrics/angora.jpg',
  BRUSHED: '/fabrics/brushed.jpg',
  POLYESTER: '/fabrics/polyester.jpg',
  RAYON: '/fabrics/rayon.jpg',
  NYLON: '/fabrics/nylon.jpg',
}
