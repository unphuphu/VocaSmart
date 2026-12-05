# Build từ gốc repo (kiến trúc mục 13.3), vì Maven đọc migration ở ../database/migrations:
#   docker build -f backend/Dockerfile -t vocasmart-api .

FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace/backend

# Tải dependency trước để Docker cache lớp này khi chỉ sửa mã nguồn.
COPY backend/mvnw backend/pom.xml ./
COPY backend/.mvn .mvn
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY database /workspace/database
COPY backend/src src
RUN ./mvnw -B -q package -DskipTests \
    && cp target/backend-*.jar /workspace/app.jar

# Tách jar thành app.jar + lib/ (CDS chỉ nạp được class nằm trong file jar, không nạp từ thư mục).
RUN java -Djarmode=tools -jar /workspace/app.jar extract --destination /workspace/extracted

FROM eclipse-temurin:21-jre
WORKDIR /app

RUN groupadd --system app && useradd --system --gid app --no-create-home app
COPY --from=build /workspace/extracted/ ./

# CDS (Class Data Sharing): chạy thử một lần tới khi context khởi tạo xong rồi thoát, lưu các class đã nạp vào
# app.jsa. Lúc chạy thật JVM đọc archive này nên khởi động nhanh hơn rõ trên máy 0.1 CPU của Render Free.
# Lần chạy thử không có database: tắt Flyway và việc Hibernate đọc metadata JDBC (Hikari chỉ kết nối khi dùng).
# Dùng cùng cờ JVM với JAVA_TOOL_OPTIONS ở Render (mục 13.3) để archive khớp lúc chạy thật.
RUN java -XX:ArchiveClassesAtExit=app.jsa \
      -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k \
      -Dspring.context.exit=onRefresh \
      -Dspring.profiles.active=prod \
      -DDB_URL=jdbc:postgresql://127.0.0.1:1/cds -DDB_USERNAME=cds -DDB_PASSWORD=cds \
      -Dspring.flyway.enabled=false \
      -Dspring.jpa.hibernate.ddl-auto=none \
      -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
      -Dspring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect \
      -jar app.jar \
    && chown app:app app.jsa

USER app
ENV SPRING_PROFILES_ACTIVE=prod
# Render đặt PORT; JAVA_TOOL_OPTIONS (bộ nhớ, GC) đặt ở Render theo mục 13.3.
EXPOSE 8080
ENTRYPOINT ["java", "-XX:SharedArchiveFile=app.jsa", "-jar", "app.jar"]
