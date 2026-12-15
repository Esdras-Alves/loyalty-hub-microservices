# syntax=docker/dockerfile:1
# Build único para todos os serviços: docker build --build-arg SERVICE=ledger-service .

FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY loyalty-commons/pom.xml loyalty-commons/
COPY accrual-service/pom.xml accrual-service/
COPY ledger-service/pom.xml ledger-service/
COPY rewards-service/pom.xml rewards-service/
COPY notification-service/pom.xml notification-service/
COPY api-gateway/pom.xml api-gateway/
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline -DskipTests || true

COPY . .
ARG SERVICE
RUN ./mvnw -B -q -pl ${SERVICE} -am package -DskipTests \
    && cp ${SERVICE}/target/${SERVICE}-*.jar /workspace/app.jar

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
USER app
WORKDIR /app
COPY --from=build /workspace/app.jar app.jar
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
