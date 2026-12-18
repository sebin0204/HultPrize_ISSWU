# 프론트를 빌드해 Caddy가 서빙함. 빌드 맥락은 ../frontend (docker-compose.prod.yml 참고)
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
# 운영 빌드: 가짜 데이터를 쓰지 않고, API는 같은 주소의 /api (빈 값)
ARG VITE_USE_MOCK=false
ARG VITE_API_BASE_URL=
ENV VITE_USE_MOCK=$VITE_USE_MOCK \
    VITE_API_BASE_URL=$VITE_API_BASE_URL
RUN npm run build

FROM caddy:2-alpine
COPY --from=build /app/dist /srv
