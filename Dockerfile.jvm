FROM node:24-bookworm-slim AS frontend
WORKDIR /build
COPY barbearia-frontend/package*.json ./
RUN npm ci
COPY barbearia-frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /build
COPY agendamentos/pom.xml ./
COPY agendamentos/src/ ./src/
COPY --from=frontend /build/dist/barbearia-frontend/browser/ ./src/main/resources/static/
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=backend /build/target/agendamentos-0.0.1-SNAPSHOT.jar ./app.jar
ENV SPRING_PROFILES_ACTIVE=neon
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=45 -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -Duser.timezone=America/Fortaleza"
EXPOSE 8080
USER 10001:10001
ENTRYPOINT ["java","-jar","/app/app.jar"]
