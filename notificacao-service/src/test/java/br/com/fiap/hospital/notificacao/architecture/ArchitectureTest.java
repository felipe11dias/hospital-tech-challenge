package br.com.fiap.hospital.notificacao.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Camadas do serviço de notificações, verificadas em build (ADR-004, Princípio VI).
 *
 * <p>Duas entradas (o consumidor e o agendador) delegam ao service; só o service fala com o
 * repositório e com o envio de e-mail. {@code allowEmptyShould(true)} deixa as regras
 * existirem antes das classes.
 */
@AnalyzeClasses(packages = "br.com.fiap.hospital.notificacao", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String TRANSACTIONAL_SPRING = "org.springframework.transaction.annotation.Transactional";

    @ArchTest
    static final ArchRule respeita_arquitetura_em_camadas = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Entrada").definedBy("..messaging..", "..scheduler..")
            .layer("Service").definedBy("..service..")
            .layer("Mail").definedBy("..mail..")
            .layer("Repository").definedBy("..repository..")
            .whereLayer("Entrada").mayNotBeAccessedByAnyLayer()
            .whereLayer("Service").mayOnlyBeAccessedByLayers("Entrada")
            .whereLayer("Mail").mayOnlyBeAccessedByLayers("Service")
            .whereLayer("Repository").mayOnlyBeAccessedByLayers("Service")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule entradas_e_envio_nao_acessam_repository = noClasses()
            .that().resideInAnyPackage("..messaging..", "..scheduler..", "..mail..")
            .should().dependOnClassesThat().resideInAPackage("..repository..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule documentos_nao_dependem_de_outro_pacote_do_projeto = noClasses()
            .that().resideInAPackage("..document..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..messaging..", "..scheduler..", "..service..", "..repository..",
                    "..mail..", "..dto..", "..migration..", "..config..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule repositories_sao_interfaces = classes()
            .that().resideInAPackage("..repository..")
            .and().doNotHaveSimpleName("package-info")
            .should().beInterfaces()
            .allowEmptyShould(true);

    /** Sem transação multi-documento: a idempotência está no _id derivado (ADR-010). */
    @ArchTest
    static final ArchRule transactional_nao_e_usado = noClasses()
            .should().beAnnotatedWith(TRANSACTIONAL_SPRING)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule transactional_nao_e_usado_em_metodos = noMethods()
            .should().beAnnotatedWith(TRANSACTIONAL_SPRING)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule nenhum_ciclo_entre_pacotes =
            slices().matching("br.com.fiap.hospital.notificacao.(*)..")
                    .should().beFreeOfCycles()
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule amqp_so_no_messaging_e_na_config = noClasses()
            .that().resideOutsideOfPackages("..messaging..", "..config..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.amqp..", "com.rabbitmq..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule email_e_resiliencia_so_no_mail = noClasses()
            .that().resideOutsideOfPackages("..mail..", "..config..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework.mail..", "jakarta.mail..", "io.github.resilience4j..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule mongock_so_nas_migracoes_e_na_config = noClasses()
            .that().resideOutsideOfPackages("..migration..", "..config..")
            .should().dependOnClassesThat().resideInAPackage("io.mongock..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule agendamento_por_relogio_so_no_scheduler = noClasses()
            .that().resideOutsideOfPackages("..scheduler..", "..config..")
            .should().beAnnotatedWith("org.springframework.scheduling.annotation.Scheduled")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule services_terminam_em_Service = classes()
            .that().resideInAPackage("..service..").and().doNotHaveSimpleName("package-info")
            .should().haveSimpleNameEndingWith("Service")
            .allowEmptyShould(true);
}
