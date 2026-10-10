FROM maven:3.9-eclipse-temurin-24 AS development

WORKDIR /app

COPY pom.xml .

RUN mvn -q dependency:go-offline

CMD ["mvn", "spring-boot:run"]

FROM development AS build

COPY src ./src

RUN mvn -q -DskipTests clean package

FROM eclipse-temurin:24-jre-alpine AS production

RUN addgroup -S app && adduser -S -G app app

WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

RUN chown -R app:app /app

USER app

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
