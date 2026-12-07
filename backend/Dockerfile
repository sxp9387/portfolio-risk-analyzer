# syntax=docker/dockerfile:1

FROM eclipse-temurin:17-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN --mount=type=cache,target=/root/.m2 ./mvnw -q -B dependency:go-offline
COPY src src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -q -B package -DskipTests \
    && cp target/portfolio-risk-analyzer-*.jar /app.jar

FROM eclipse-temurin:17-jre
RUN groupadd --system risk && useradd --system --gid risk --no-create-home risk
COPY --from=build /app.jar /opt/risk/app.jar
USER risk
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/opt/risk/app.jar"]
