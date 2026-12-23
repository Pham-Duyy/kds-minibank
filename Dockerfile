# syntax=docker/dockerfile:1

# Buoc 1: build file jar. Khong chay test o day vi Testcontainers can Docker; test chay o CI.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
RUN --mount=type=cache,target=/root/.m2 bash ./mvnw -B -q package -DskipTests \
    && mv target/minibank-*.jar app.jar

# Buoc 2: chi giu JRE va file jar, chay bang user khong phai root.
FROM eclipse-temurin:21-jre
RUN useradd --system --no-create-home minibank
WORKDIR /app
COPY --from=build /build/app.jar app.jar
USER minibank
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
