FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B package -DskipTests

FROM eclipse-temurin:21-jre
RUN useradd -m -u 1000 user
WORKDIR /app

RUN mkdir -p /app/data && chown -R user:user /app
COPY --from=build --chown=user:user /build/target/*.jar /app/app.jar

USER user
ENV PORT=7860
ENV SPRING_PROFILES_ACTIVE=cloud
EXPOSE 7860

ENTRYPOINT ["sh", "-c", "java -Xmx512m -Dserver.port=${PORT:-7860} -jar /app/app.jar"]
