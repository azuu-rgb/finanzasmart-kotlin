FROM gradle:8.14.3-jdk21 AS build
WORKDIR /app
COPY . .
RUN gradle buildFatJar --no-daemon -q

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/build/libs/finanzasmart-api.jar app.jar
ENV PORT=8080
EXPOSE 8080
CMD ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
