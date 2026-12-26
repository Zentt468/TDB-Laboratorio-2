
FROM maven:3.9-eclipse-temurin-17 AS compilacion
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package


FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=compilacion /app/target/alojamientos-api.jar app.jar
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]
