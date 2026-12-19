package br.com.fiap.hospital.agendamento.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * A infraestrutura como módulos-plugin substituíveis, verificada em build (ADR-002).
 *
 * <p>Trocar uma tecnologia deve ser apagar um subpacote e criar outro ao lado. Isso só é verdade
 * se não há ciclos, se nenhum módulo conhece um módulo-irmão — só {@code main} liga as pontas —
 * e se cada biblioteca aparece só no módulo que a encapsula. O canal KAFKA e o canal RABBITMQ
 * são módulos distintos: um broker não conhece o outro (ADR-006).
 */
@AnalyzeClasses(packages = "br.com.fiap.hospital.agendamento", importOptions = ImportOption.DoNotIncludeTests.class)
class InfrastructureModulesTest {

    private static final String MAIN = "..infrastructure.main..";
    private static final String API = "..infrastructure.api..";
    private static final String PERSISTENCE = "..infrastructure.persistence..";
    private static final String KAFKA = "..infrastructure.messaging.kafka..";
    private static final String RABBITMQ = "..infrastructure.messaging.rabbitmq..";
    private static final String TOKEN = "..infrastructure.token..";
    private static final String CRYPTO = "..infrastructure.crypto..";

    @ArchTest
    static final ArchRule nenhum_ciclo_entre_pacotes =
            slices().matching("br.com.fiap.hospital.agendamento.(**)")
                    .should().beFreeOfCycles()
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule api_nao_conhece_outros_modulos =
            noClasses().that().resideInAPackage(API)
                    .should().dependOnClassesThat().resideInAnyPackage(MAIN, PERSISTENCE, KAFKA, RABBITMQ, TOKEN, CRYPTO)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule persistencia_nao_conhece_outros_modulos =
            noClasses().that().resideInAPackage(PERSISTENCE)
                    .should().dependOnClassesThat().resideInAnyPackage(MAIN, API, KAFKA, RABBITMQ, TOKEN, CRYPTO)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule canal_kafka_nao_conhece_outros_modulos =
            noClasses().that().resideInAPackage(KAFKA)
                    .should().dependOnClassesThat().resideInAnyPackage(MAIN, API, PERSISTENCE, RABBITMQ, TOKEN, CRYPTO)
                    .because("um broker fora do ar não pode segurar o outro (ADR-006)")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule canal_rabbitmq_nao_conhece_outros_modulos =
            noClasses().that().resideInAPackage(RABBITMQ)
                    .should().dependOnClassesThat().resideInAnyPackage(MAIN, API, PERSISTENCE, KAFKA, TOKEN, CRYPTO)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule token_e_criptografia_nao_conhecem_outros_modulos =
            noClasses().that().resideInAnyPackage(TOKEN, CRYPTO)
                    .should().dependOnClassesThat().resideInAnyPackage(MAIN, API, PERSISTENCE, KAFKA, RABBITMQ)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule jpa_so_na_persistencia =
            noClasses().that().resideOutsideOfPackages(PERSISTENCE, MAIN)
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "jakarta.persistence..", "org.hibernate..", "org.springframework.data..",
                            "org.springframework.transaction..", "org.flywaydb..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule kafka_so_no_canal_kafka =
            noClasses().that().resideOutsideOfPackages(KAFKA, MAIN)
                    .should().dependOnClassesThat().resideInAnyPackage("org.apache.kafka..", "org.springframework.kafka..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule amqp_so_no_canal_rabbitmq =
            noClasses().that().resideOutsideOfPackages(RABBITMQ, MAIN)
                    .should().dependOnClassesThat().resideInAnyPackage("org.springframework.amqp..", "com.rabbitmq..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule nimbus_so_no_modulo_de_token =
            noClasses().that().resideOutsideOfPackage(TOKEN)
                    .should().dependOnClassesThat().resideInAPackage("com.nimbusds..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule spring_security_so_na_api_no_token_e_na_criptografia =
            noClasses().that().resideOutsideOfPackages(API, TOKEN, CRYPTO, MAIN)
                    .should().dependOnClassesThat().resideInAPackage("org.springframework.security..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule http_validacao_e_documentacao_so_na_api =
            noClasses().that().resideOutsideOfPackages(API, MAIN)
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework.web..", "jakarta.servlet..", "jakarta.validation..",
                            "org.springdoc..", "io.swagger..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule pre_authorize_so_nos_rest_controllers =
            methods().that().areAnnotatedWith("org.springframework.security.access.prepost.PreAuthorize")
                    .should().beDeclaredInClassesThat().haveSimpleNameEndingWith("RestController")
                    .because("a autorização por perfil fica na borda, nunca no núcleo (constituição, Princípio III; research R17)")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule user_details_service_so_na_seguranca_da_api =
            classes().that().implement("org.springframework.security.core.userdetails.UserDetailsService")
                    .should().resideInAPackage("..infrastructure.api.rest.spring.security..")
                    .because("a senha só é conferida na cadeia Basic, pela porta ICredencialReader (research R1, R17)")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule rest_controllers_terminam_em_RestController =
            classes().that().areAnnotatedWith("org.springframework.web.bind.annotation.RestController")
                    .should().haveSimpleNameEndingWith("RestController")
                    .andShould().resideInAPackage("..infrastructure.api.rest.spring..")
                    .allowEmptyShould(true);
}
