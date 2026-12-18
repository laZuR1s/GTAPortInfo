FROM node:24-alpine AS ui
WORKDIR /ui
COPY frontend/package*.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm test && npm run build

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml ./
COPY src ./src
COPY --from=ui /ui/dist ./frontend/dist
RUN mvn -B -ntp package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/target/gtaportinfo-1.0.0.jar ./app.jar
ENV APP_ADDRESS=0.0.0.0
EXPOSE 8787
ENTRYPOINT ["java", "-jar", "app.jar"]
