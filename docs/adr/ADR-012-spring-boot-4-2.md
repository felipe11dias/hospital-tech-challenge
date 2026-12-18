# ADR-012 — Spring Boot 4.2.0 e Java 21

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** Spring Boot 4.2.0 com Java 21, e não a geração 3 das aulas: a 3.5 parou de receber correções gratuitas, e a DSL de segurança das aulas vale igual.

## Contexto

Em 2026-11-23, o Spring Initializr oferecia 4.2.0 como padrão (GA), 4.1.3 e
4.0.10 — esta última no fim do ciclo de correções gratuitas. As aulas usam Spring Boot 3.x com
Spring Security 6.1; a referência da Fase 2 usa 3.5.

A pergunta é se vale descer para a versão das aulas, que facilitaria seguir o material à risca.

## Decisão

Mantém-se **Spring Boot 4.2.0** com **Java 21** (LTS). A geração 4 renomeou os starters
(`spring-boot-starter-webmvc`, `spring-boot-starter-security-oauth2-resource-server` …) e traz
Spring Security 7, com a mesma DSL de lambdas (`SecurityFilterChain`, `authorizeHttpRequests`,
`oauth2ResourceServer`) que as aulas ensinam.

## Alternativas consideradas

**Spring Boot 3.5.x**, a versão das aulas e da referência da Fase 2. Recusada: a linha 3.5 parou
de receber correções gratuitas em 2026-06-30, e todas as dependências do projeto existem para a
geração 4.

**4.0.x ou 4.1.x.** Sem vantagem sobre 4.2.0, que tem o maior horizonte de suporte.

## Consequências

- Onde o material das aulas ou a referência usar nome de starter ou classe da geração 3
  (`spring-boot-starter-web`, `Jackson2JsonMessageConverter`), vale o equivalente da geração 4
  (`spring-boot-starter-webmvc`, `JacksonJsonMessageConverter`).
- Os `plan.md` devem conferir no Initializr a disponibilidade de cada dependência nova; qualquer
  troca de versão exige novo ADR (constituição, "Stack Obrigatória").

## Referências

- Projetos de referência: [`spring-security-7`](../referencias/projetos/spring-security-7/README.md) e [`library-spring-boot-4`](../referencias/projetos/library-spring-boot-4/README.md), ambos na geração 4.
- Fase 3, Segurança: [Aula 1](../referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-01-fundamentos-de-seguranca-em-aplicacoes.pdf) (p. 5–18: configuração na geração 3)
