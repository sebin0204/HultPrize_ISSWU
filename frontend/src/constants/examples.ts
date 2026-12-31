// 캡처나 링크가 없는 사람이 바로 써 볼 수 있는 예시.
// 캡처는 직접 만든 가상 상품이라 사람 사진이나 실제 쇼핑몰 화면이 들어 있지 않다 (public/examples)
export const CAPTURE_EXAMPLES = [
  { label: '주의 예시', files: ['caution-1.png', 'caution-2.png', 'caution-3.png'] },
  { label: '안심 예시', files: ['safe-1.png', 'safe-2.png', 'safe-3.png'] },
]

export const LINK_EXAMPLES = [
  { label: '주의 예시', url: 'https://www.29cm.co.kr/products/2245061' },
  { label: '안심 예시', url: 'https://www.29cm.co.kr/products/3355094' },
]

export async function loadCaptureExample(files: string[]): Promise<File[]> {
  return Promise.all(
    files.map(async (name) => {
      const res = await fetch(`${import.meta.env.BASE_URL}examples/${name}`)
      if (!res.ok) throw new Error(`예시 캡처를 불러오지 못함: ${name}`)
      return new File([await res.blob()], name, { type: 'image/png' })
    }),
  )
}
