FROM maven:3.9-eclipse-temurin-17 AS java-build
WORKDIR /src
COPY backend/ ./
RUN mvn -B -ntp package

FROM eclipse-temurin:17-jre AS backend
WORKDIR /app
COPY --from=java-build /src/target/echo-desk-1.0.0.jar app.jar
ENV ECHO_BIND=0.0.0.0
ENTRYPOINT ["java","-jar","app.jar"]

FROM python:3.13-slim-bookworm AS agent
WORKDIR /app
COPY agent/requirements.txt ./
RUN pip install --no-cache-dir -r requirements.txt
COPY agent/ ./
ENV ECHO_AGENT_BIND=0.0.0.0 HF_HOME=/app/data/hf ECHO_EMBED_CACHE=/app/data/embeddings
ENTRYPOINT ["python","run.py"]

FROM node:22-alpine AS ui-build
WORKDIR /src
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM nginx:alpine AS frontend
COPY frontend/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=ui-build /src/dist /usr/share/nginx/html
