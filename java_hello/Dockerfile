# syntax=docker/dockerfile:1

# Сборка: Maven собирает фронтенд (Node ставится frontend-maven-plugin в target/node)
# и исполняемый jar. libatomic1 нужен встроенному Node.
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /workspace
RUN apt-get update -qq \
    && apt-get install -y --no-install-recommends libatomic1 \
    && rm -rf /var/lib/apt/lists/*
COPY pom.xml ./
COPY config ./config
COPY frontend ./frontend
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    --mount=type=cache,target=/root/.npm \
    mvn -B -DskipTests package

# Запуск: только JRE, без Maven, Node и исходников. Процесс работает не от root.
FROM eclipse-temurin:25-jre-noble
RUN groupadd --system app \
    && useradd --system --gid app --home-dir /app --shell /usr/sbin/nologin app
WORKDIR /app
RUN mkdir -p /app/logs \
    && chown -R app:app /app
COPY --chown=app:app --from=build /workspace/target/Homework-1.0-SNAPSHOT.jar /app/app.jar
USER app
EXPOSE 9090
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
