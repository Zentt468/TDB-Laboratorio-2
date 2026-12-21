# Etapa 1: compilar con Maven
FROM maven:3.9-eclipse-temurin-17 AS compilacion
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package

# Etapa 2: imagen liviana solo con Java para ejecutar
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=compilacion /app/target/alojamientos-api.jar app.jar
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]
