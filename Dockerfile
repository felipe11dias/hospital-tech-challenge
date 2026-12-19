# syntax=docker/dockerfile:1
#
# Build unico do monorepo Maven, com um alvo por servico (docs/roadmap.md, Sprint 1;
# specs/001-autenticacao/research.md, R15). O docker-compose.yml escolhe o alvo de cada servico:
#
#   docker build --target agendamento -t hospital/agendamento-service .
#   docker build --target historico   -t hospital/historico-service   .
#   docker build --target notificacao -t hospital/notificacao-service .
#
# Nenhuma chave entra na imagem: certs/ esta no .dockerignore, e o par RSA e montado por volume
# em tempo de execucao (constituicao, Principio III).

# ------------------------------------------------------------------ fontes comuns

FROM eclipse-temurin:21-jdk AS fontes
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY agendamento-service/pom.xml agendamento-service/
COPY historico-service/pom.xml historico-service/
COPY notificacao-service/pom.xml notificacao-service/
COPY agendamento-service/src/ agendamento-service/src/
COPY historico-service/src/ historico-service/src/
COPY notificacao-service/src/ notificacao-service/src/
# Garante final de linha LF e permissao de execucao, mesmo vindo de um checkout no Windows.
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw

# ------------------------------------------------------------------ compilacao por servico
# Os testes rodam no CI e em ./mvnw verify; a imagem so empacota.

FROM fontes AS build-agendamento
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -ntp -pl agendamento-service -am package -DskipTests \
 && cp agendamento-service/target/agendamento-service-*.jar /workspace/app.jar

FROM fontes AS build-historico
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -ntp -pl historico-service -am package -DskipTests \
 && cp historico-service/target/historico-service-*.jar /workspace/app.jar

FROM fontes AS build-notificacao
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -ntp -pl notificacao-service -am package -DskipTests \
 && cp notificacao-service/target/notificacao-service-*.jar /workspace/app.jar

# ------------------------------------------------------------------ base de execucao

FROM eclipse-temurin:21-jre AS execucao
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
USER app
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]

# ------------------------------------------------------------------ alvos

FROM execucao AS agendamento
COPY --from=build-agendamento --chown=app:app /workspace/app.jar /app/app.jar
EXPOSE 8081

FROM execucao AS historico
COPY --from=build-historico --chown=app:app /workspace/app.jar /app/app.jar
EXPOSE 8083

FROM execucao AS notificacao
COPY --from=build-notificacao --chown=app:app /workspace/app.jar /app/app.jar
EXPOSE 8082
