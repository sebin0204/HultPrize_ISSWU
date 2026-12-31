// 캡처를 올리기 전에 줄인다 (F-05). 원본 여러 장이 겹치면 서버 메모리가 모자랄 수 있다.
// 긴 변이 아니라 가로를 기준으로 줄인다. 세로로 긴 스크롤 캡처의 글자가 너무 작아지지 않게 하기 위함이다.
const MAX_WIDTH = 1280
const JPEG_QUALITY = 0.85
// 브라우저 캔버스 한도 (iOS Safari: 넓이 16,777,216px, 한 변 16,384px)
const MAX_AREA = 16_000_000
const MAX_SIDE = 16_000

// api.md 1-3: 최대 5장, 장당 8MB, PNG/JPEG/WEBP. 문구는 백엔드(CaptureImages)와 같게 둔다
export const MAX_IMAGES = 5
export const MAX_IMAGE_BYTES = 8 * 1024 * 1024
export const IMAGE_TYPES = ['image/png', 'image/jpeg', 'image/webp']
export const COUNT_MESSAGE = '캡처는 1~5장까지 올릴 수 있어요.'
const TOO_LARGE_MESSAGE = '캡처 한 장은 8MB 이하로 올려 주세요.'
const FORMAT_MESSAGE = 'PNG, JPEG, WEBP 이미지만 올릴 수 있어요.'

// 화면에 그대로 보여 줄 문구를 담은 에러
export class CaptureImageError extends Error {}

function loadImage(file: Blob): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file)
    const img = new Image()
    img.onload = () => {
      URL.revokeObjectURL(url)
      resolve(img)
    }
    img.onerror = () => {
      URL.revokeObjectURL(url)
      reject(new CaptureImageError(FORMAT_MESSAGE))
    }
    img.src = url
  })
}

async function shrink(file: File): Promise<File> {
  const img = await loadImage(file)
  const { naturalWidth: w, naturalHeight: h } = img
  const scale = Math.min(1, MAX_WIDTH / w, MAX_SIDE / h, Math.sqrt(MAX_AREA / (w * h)))
  const canvas = document.createElement('canvas')
  canvas.width = Math.max(1, Math.floor(w * scale))
  canvas.height = Math.max(1, Math.floor(h * scale))
  const ctx = canvas.getContext('2d')
  if (!ctx) return file
  // JPEG에는 투명이 없어 투명한 부분이 검게 나오지 않도록 흰색을 깐다
  ctx.fillStyle = '#fff'
  ctx.fillRect(0, 0, canvas.width, canvas.height)
  ctx.imageSmoothingQuality = 'high'
  ctx.drawImage(img, 0, 0, canvas.width, canvas.height)
  const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, 'image/jpeg', JPEG_QUALITY))
  canvas.width = canvas.height = 0 // 큰 캔버스 메모리를 바로 돌려준다
  // 줄일 필요가 없던 작은 사진은 원본이 더 작으면 원본을 쓴다
  if (!blob || (scale === 1 && blob.size >= file.size)) return file
  return new File([blob], file.name.replace(/\.\w+$/, '') + '.jpg', { type: 'image/jpeg' })
}

// 형식 확인 → 줄이기 → 용량 확인. 큰 원본도 줄이면 올릴 수 있어서 용량은 줄인 뒤에 본다
export async function prepareCapture(file: File): Promise<File> {
  if (!IMAGE_TYPES.includes(file.type)) throw new CaptureImageError(FORMAT_MESSAGE)
  const ready = await shrink(file)
  if (ready.size > MAX_IMAGE_BYTES) throw new CaptureImageError(TOO_LARGE_MESSAGE)
  return ready
}
