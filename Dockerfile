# ===== Giai đoạn 1: build file jar của module network-backend bằng JDK 17 =====
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app

# Copy file cấu hình Gradle trước để tận dụng cache khi build lại
COPY gradlew settings.gradle ./
COPY gradle gradle
COPY network-backend/build.gradle network-backend/build.gradle
# Sửa lỗi xuống dòng kiểu Windows (CRLF) làm gradlew không chạy được trên Linux
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
RUN ./gradlew --no-daemon :network-backend:dependencies > /dev/null 2>&1 || true

COPY network-backend/src network-backend/src
RUN ./gradlew --no-daemon :network-backend:bootJar -x test \
    && rm -f network-backend/build/libs/*-plain.jar

# ===== Giai đoạn 2: chạy bằng JRE 17 (nhẹ hơn) =====
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/network-backend/build/libs/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]