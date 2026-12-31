# syntax=docker/dockerfile:1
# Um Dockerfile para todas as APIs. O docker-compose.yml diz qual construir em SERVICE.

FROM maven:3.9-eclipse-temurin-21 AS build
ARG SERVICE
WORKDIR /src
COPY ${SERVICE}/pom.xml .
COPY ${SERVICE}/src src
# As dependências baixadas ficam em cache. "locked": uma API usa o cache de cada vez, para não corrompê-lo
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    mvn -B -q package -Dmaven.test.skip=true && cp target/*.jar /app.jar

FROM eclipse-temurin:21-jre-noble AS runtime
RUN useradd --system app && mkdir /app && chown app /app
WORKDIR /app
COPY --from=build /app.jar app.jar
USER app
ENTRYPOINT ["java", "-jar", "app.jar"]

# O chatbot lê texto de imagens (OCR) e precisa do Tesseract com o idioma português
FROM runtime AS runtime-ocr
USER root
RUN apt-get update \
    && apt-get install -y --no-install-recommends tesseract-ocr tesseract-ocr-por \
    && rm -rf /var/lib/apt/lists/*
ENV TESSERACT_DATAPATH=/usr/share/tesseract-ocr/5/tessdata
USER app
