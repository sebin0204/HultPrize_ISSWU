import { mockApi } from '../mocks/mockApi'
import { USE_MOCK } from './client'
import { realApi } from './real'
import type {
  AuthResponse, AuthUser, HistoryItem, InspectionResult, LoginRequest, ProductSharedReviews, Profile, ShopCode,
  SharedReviewsPage, SharedReviewsQuery, SignupRequest, WearReviewListItem, WearReviewRequest, WearReviewResponse,
} from './types'

// 화면은 항상 이 api 객체만 쓴다. mock/실제 전환은 VITE_USE_MOCK 하나로 한다.
export interface Api {
  getProfile(): Promise<Profile>
  saveProfile(profile: Profile): Promise<Profile>
  inspectByUrl(url: string, signal?: AbortSignal): Promise<InspectionResult>
  inspectByCapture(images: File[], productName?: string, signal?: AbortSignal): Promise<InspectionResult>
  getInspection(id: number): Promise<InspectionResult>
  listInspections(): Promise<{ inspections: HistoryItem[] }>
  markPurchased(id: number): Promise<void>
  deleteInspection(id: number): Promise<void>
  submitWearReview(id: number, review: WearReviewRequest): Promise<WearReviewResponse>
  listWearReviews(): Promise<{ reviews: WearReviewListItem[] }>
  setWearReviewShared(id: number, shared: boolean): Promise<{ shared: boolean }>
  listSharedReviews(query: SharedReviewsQuery): Promise<SharedReviewsPage>
  listProductSharedReviews(shop: ShopCode, productId: number, page: number): Promise<ProductSharedReviews>
  signup(request: SignupRequest): Promise<AuthResponse>
  login(request: LoginRequest): Promise<AuthResponse>
  getMe(): Promise<AuthUser>
  updateNickname(nickname: string): Promise<AuthUser>
}

export const api: Api = USE_MOCK ? mockApi : realApi
