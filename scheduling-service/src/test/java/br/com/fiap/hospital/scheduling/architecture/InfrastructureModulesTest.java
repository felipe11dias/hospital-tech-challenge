package br.com.fiap.hospital.scheduling.architecture;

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
@AnalyzeClasses(packages = "br.com.fiap.hospital.scheduling", importOptions = ImportOption.DoNotIncludeTests.class)
class InfrastructureModulesTest {

    private static final String MAIN = "..infrastructure.main..";
    private static final String API = "..infrastructure.api..";
    private static final String PERSISTENCE = "..infrastructure.persistence..";
    private static final String KAFKA = "..infrastructure.messaging.kafka..";
    private static final String RABBITMQ = "..infrastructure.messaging.rabbitmq..";
    private static final String TOKEN = "..infrastructure.token..";
    private static final String CRYPTO = "..infrastructure.crypto..";

    @ArchTest
    static final ArchRule no_cycles_between_packages =
            slices().matching("br.com.fiap.hospital.scheduling.(**)")
                    .should().beFreeOfCycles()
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule api_does_not_know_other_modules =
            noClasses().that().resideInAPackage(API)
                    .should().dependOnClassesThat().resideInAnyPackage(MAIN, PERSISTENCE, KAFKA, RABBITMQ, TOKEN, CRYPTO)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule persistence_does_not_know_other_modules =
            noClasses().that().resideInAPackage(PERSISTENCE)
                    .should().dependOnClassesThat().resideInAnyPackage(MAIN, API, KAFKA, RABBITMQ, TOKEN, CRYPTO)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule kafka_channel_does_not_know_other_modules =
            noClasses().that().resideInAPackage(KAFKA)
                    .should().dependOnClassesThat().resideInAnyPackage(MAIN, API, PERSISTENCE, RABBITMQ, TOKEN, CRYPTO)
                    .because("um broker fora do ar não pode segurar o outro (ADR-006)")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule rabbitmq_channel_does_not_know_other_modules =
            noClasses().that().resideInAPackage(RABBITMQ)
                    .should().dependOnClassesThat().resideInAnyPackage(MAIN, API, PERSISTENCE, KAFKA, TOKEN, CRYPTO)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule token_and_crypto_do_not_know_other_modules =
            noClasses().that().resideInAnyPackage(TOKEN, CRYPTO)
                    .should().dependOnClassesThat().resideInAnyPackage(MAIN, API, PERSISTENCE, KAFKA, RABBITMQ)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule jpa_only_in_persistence =
            noClasses().that().resideOutsideOfPackages(PERSISTENCE, MAIN)
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "jakarta.persistence..", "org.hibernate..", "org.springframework.data..",
                            "org.springframework.transaction..", "org.flywaydb..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule kafka_only_in_kafka_channel =
            noClasses().that().resideOutsideOfPackages(KAFKA, MAIN)
                    .should().dependOnClassesThat().resideInAnyPackage("org.apache.kafka..", "org.springframework.kafka..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule amqp_only_in_rabbitmq_channel =
            noClasses().that().resideOutsideOfPackages(RABBITMQ, MAIN)
                    .should().dependOnClassesThat().resideInAnyPackage("org.springframework.amqp..", "com.rabbitmq..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule nimbus_only_in_token_module =
            noClasses().that().resideOutsideOfPackage(TOKEN)
                    .should().dependOnClassesThat().resideInAPackage("com.nimbusds..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule spring_security_only_in_api_token_and_crypto =
            noClasses().that().resideOutsideOfPackages(API, TOKEN, CRYPTO, MAIN)
                    .should().dependOnClassesThat().resideInAPackage("org.springframework.security..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule http_validation_and_docs_only_in_api =
            noClasses().that().resideOutsideOfPackages(API, MAIN)
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework.web..", "jakarta.servlet..", "jakarta.validation..",
                            "org.springdoc..", "io.swagger..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule pre_authorize_only_in_rest_controllers =
            methods().that().areAnnotatedWith("org.springframework.security.access.prepost.PreAuthorize")
                    .should().beDeclaredInClassesThat().haveSimpleNameEndingWith("RestController")
                    .because("a autorização por perfil fica na borda, nunca no núcleo (constituição, Princípio III; research R17)")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule user_details_service_only_in_api_security =
            classes().that().implement("org.springframework.security.core.userdetails.UserDetailsService")
                    .should().resideInAPackage("..infrastructure.api.rest.spring.security..")
                    .because("a senha só é conferida na cadeia Basic, pela porta ICredentialReader (research R1, R17)")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule rest_controllers_end_with_RestController =
            classes().that().areAnnotatedWith("org.springframework.web.bind.annotation.RestController")
                    .should().haveSimpleNameEndingWith("RestController")
                    .andShould().resideInAPackage("..infrastructure.api.rest.spring..")
                    .allowEmptyShould(true);
}
