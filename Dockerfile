# syntax=docker/dockerfile:1
#
# Build unico do monorepo Maven, com um alvo por servico (docs/roadmap.md, Sprint 1;
# specs/001-autenticacao/research.md, R15). O docker-compose.yml escolhe o alvo de cada servico:
#
#   docker build --target scheduling   -t hospital/scheduling-service   .
#   docker build --target history      -t hospital/history-service      .
#   docker build --target notification -t hospital/notification-service .
#
# Nenhuma chave entra na imagem: certs/ esta no .dockerignore, e o par RSA e montado por volume
# em tempo de execucao (constituicao, Principio III).

# ------------------------------------------------------------------ fontes comuns

FROM eclipse-temurin:21-jdk AS sources
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY scheduling-service/pom.xml scheduling-service/
COPY history-service/pom.xml history-service/
COPY notification-service/pom.xml notification-service/
COPY scheduling-service/src/ scheduling-service/src/
COPY history-service/src/ history-service/src/
COPY notification-service/src/ notification-service/src/
# Garante final de linha LF e permissao de execucao, mesmo vindo de um checkout no Windows.
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw

# ------------------------------------------------------------------ compilacao por servico
# Os testes rodam no CI e em ./mvnw verify; a imagem so empacota.

FROM sources AS build-scheduling
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -ntp -pl scheduling-service -am package -DskipTests \
 && cp scheduling-service/target/scheduling-service-*.jar /workspace/app.jar

FROM sources AS build-history
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -ntp -pl history-service -am package -DskipTests \
 && cp history-service/target/history-service-*.jar /workspace/app.jar

FROM sources AS build-notification
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -ntp -pl notification-service -am package -DskipTests \
 && cp notification-service/target/notification-service-*.jar /workspace/app.jar

# ------------------------------------------------------------------ base de execucao

FROM eclipse-temurin:21-jre AS runtime
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
USER app
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]

# ------------------------------------------------------------------ alvos

FROM runtime AS scheduling
COPY --from=build-scheduling --chown=app:app /workspace/app.jar /app/app.jar
EXPOSE 8081

FROM runtime AS history
COPY --from=build-history --chown=app:app /workspace/app.jar /app/app.jar
EXPOSE 8083

FROM runtime AS notification
COPY --from=build-notification --chown=app:app /workspace/app.jar /app/app.jar
EXPOSE 8082
