"""docs/api.md 2. BE ↔ AI 요청·응답 모델."""

from typing import List, Optional

from pydantic import BaseModel, Field

from codes import ErrorCode, EvidenceSource, GarmentType, TriggerCode

AxisScore = Field(ge=0, le=5)


class AnalyzeRequest(BaseModel):
    """2-1. 분석 요청. 링크/캡처 검사에 따라 일부 필드는 빈 값일 수 있음."""

    productText: str = ""
    images: List[str] = Field(default_factory=list, description="base64 인코딩 이미지")
    reviews: List[str] = Field(default_factory=list)


class Material(BaseModel):
    """읽은 소재 하나. codes.md에 없는 소재(면 등)는 code가 None이고, 비율을 모르면 percent가 None."""

    code: Optional[TriggerCode] = None
    name: str
    percent: Optional[int] = Field(default=None, ge=0, le=100)


class Detected(BaseModel):
    code: TriggerCode
    source: EvidenceSource
    evidence: str = Field(description="원문 그대로 (요약·수정 금지)")


class AxisScores(BaseModel):
    """6개 축 모두 필수, 0~5 정수."""

    ROUGHNESS: int = AxisScore
    PRESSURE: int = AxisScore
    WEIGHT: int = AxisScore
    SEAM: int = AxisScore
    TAG: int = AxisScore
    HEAT: int = AxisScore


class AnalyzeResponse(BaseModel):
    """2-2. 분석 응답."""

    productName: Optional[str] = Field(default=None, description="이름이 분명할 때만. 없으면 null")
    category: Optional[str] = Field(default=None, description="글에 적힌 옷 종류(니트, 가디건 등). 없으면 null")
    materials: List[Material]
    detected: List[Detected]
    axisScores: AxisScores


class ClassifyDiscomfortRequest(BaseModel):
    """2-4. 후기 직접 입력 분류 요청. 길이(앞뒤 공백을 자른 1~100자)는 엔드포인트에서 확인함."""

    text: str


class ClassifyDiscomfortResponse(BaseModel):
    """2-4. 후기 불편 항목 16개(codes.md 4-2) 중 하나. 맞는 것이 없거나 애매하면 null."""

    code: Optional[TriggerCode] = None


class ClassifyGarmentRequest(BaseModel):
    """2-5. 옷 종류 분류 요청. 길이(앞뒤 공백을 자른 1~200자)는 엔드포인트에서 확인함."""

    name: str


class ClassifyGarmentResponse(BaseModel):
    """2-5. 옷 종류(codes.md 6장) 하나. 이름만으로 알 수 없으면 null."""

    garmentType: Optional[GarmentType] = None


class HealthResponse(BaseModel):
    status: str


class ErrorResponse(BaseModel):
    """0-3. 에러 응답."""

    code: ErrorCode
    message: str
