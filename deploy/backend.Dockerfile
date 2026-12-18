# 백엔드 이미지. 빌드 맥락은 ../backend (docker-compose.prod.yml 참고)
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
COPY src src
# 메모리가 작은 서버에서도 빌드되도록 그레이들 메모리를 줄임 (스왑이 있어야 함, docs/deploy.md)
RUN ./gradlew bootJar -x test --no-daemon -Dorg.gradle.jvmargs=-Xmx768m \
    && cp "$(ls build/libs/*.jar | grep -v -- '-plain' | head -n 1)" /app/app.jar

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/app.jar app.jar
RUN useradd --create-home appuser
USER appuser
EXPOSE 8080
# 키와 비밀번호는 이미지에 넣지 않고 실행할 때 환경변수로 받음
ENV JAVA_OPTS="-Xmx512m"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
