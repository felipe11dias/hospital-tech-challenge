package br.com.fiap.hospital.notification.architecture;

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
@AnalyzeClasses(packages = "br.com.fiap.hospital.notification", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String TRANSACTIONAL_SPRING = "org.springframework.transaction.annotation.Transactional";

    @ArchTest
    static final ArchRule follows_layered_architecture = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("EntryPoint").definedBy("..messaging..", "..scheduler..")
            .layer("Service").definedBy("..service..")
            .layer("Mail").definedBy("..mail..")
            .layer("Repository").definedBy("..repository..")
            .whereLayer("EntryPoint").mayNotBeAccessedByAnyLayer()
            .whereLayer("Service").mayOnlyBeAccessedByLayers("EntryPoint")
            .whereLayer("Mail").mayOnlyBeAccessedByLayers("Service")
            .whereLayer("Repository").mayOnlyBeAccessedByLayers("Service")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule entry_points_and_sending_do_not_access_repository = noClasses()
            .that().resideInAnyPackage("..messaging..", "..scheduler..", "..mail..")
            .should().dependOnClassesThat().resideInAPackage("..repository..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule documents_do_not_depend_on_other_project_packages = noClasses()
            .that().resideInAPackage("..document..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..messaging..", "..scheduler..", "..service..", "..repository..",
                    "..mail..", "..dto..", "..migration..", "..config..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule repositories_are_interfaces = classes()
            .that().resideInAPackage("..repository..")
            .and().doNotHaveSimpleName("package-info")
            .should().beInterfaces()
            .allowEmptyShould(true);

    /** Sem transação multi-documento: a idempotência está no _id derivado (ADR-010). */
    @ArchTest
    static final ArchRule transactional_is_not_used = noClasses()
            .should().beAnnotatedWith(TRANSACTIONAL_SPRING)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule transactional_is_not_used_on_methods = noMethods()
            .should().beAnnotatedWith(TRANSACTIONAL_SPRING)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule no_cycles_between_packages =
            slices().matching("br.com.fiap.hospital.notification.(*)..")
                    .should().beFreeOfCycles()
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule amqp_only_in_messaging_and_config = noClasses()
            .that().resideOutsideOfPackages("..messaging..", "..config..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.amqp..", "com.rabbitmq..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule email_and_resilience_only_in_mail = noClasses()
            .that().resideOutsideOfPackages("..mail..", "..config..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework.mail..", "jakarta.mail..", "io.github.resilience4j..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule mongock_only_in_migrations_and_config = noClasses()
            .that().resideOutsideOfPackages("..migration..", "..config..")
            .should().dependOnClassesThat().resideInAPackage("io.mongock..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule clock_scheduling_only_in_scheduler = noClasses()
            .that().resideOutsideOfPackages("..scheduler..", "..config..")
            .should().beAnnotatedWith("org.springframework.scheduling.annotation.Scheduled")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule services_end_with_Service = classes()
            .that().resideInAPackage("..service..").and().doNotHaveSimpleName("package-info")
            .should().haveSimpleNameEndingWith("Service")
            .allowEmptyShould(true);
}
