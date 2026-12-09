# AI 분석 서비스 이미지. 빌드: 저장소 루트에서 `docker build -t isswu-ai ./ai`
FROM python:3.11-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1

WORKDIR /app

# 의존성을 먼저 설치해 두면 코드만 바뀔 때 이 단계는 캐시를 씀
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY . .

# root가 아닌 사용자로 실행함
RUN useradd --create-home appuser
USER appuser

EXPOSE 8000

# 키(LLM_API_KEY, LLM_MODEL)는 이미지에 넣지 않고 실행할 때 환경변수로 넘김
HEALTHCHECK --interval=30s --timeout=5s --start-period=10s \
    CMD python -c "import urllib.request; urllib.request.urlopen('http://localhost:8000/health', timeout=3)"

CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8000"]
