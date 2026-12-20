package br.com.fiap.hospital.history.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Arquitetura em camadas do histórico, verificada em build (ADR-003, Princípio VI).
 *
 * <p>As cinco regras vêm do projeto de referência da Fase 1 ({@code postech-restaurantes-app},
 * {@code fase-01/camadas}); as demais confinam cada biblioteca ao pacote que a usa.
 * {@code allowEmptyShould(true)} deixa as regras existirem antes das classes.
 */
@AnalyzeClasses(packages = "br.com.fiap.hospital.history", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String TRANSACTIONAL_SPRING = "org.springframework.transaction.annotation.Transactional";
    private static final String TRANSACTIONAL_JAKARTA = "jakarta.transaction.Transactional";

    /** 1. Controller e Messaging → Service → Repository. */
    @ArchTest
    static final ArchRule follows_layered_architecture = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Controller").definedBy("..controller..")
            .layer("Messaging").definedBy("..messaging..")
            .layer("Service").definedBy("..service..", "..mapper..")
            .layer("Repository").definedBy("..repository..")
            .whereLayer("Controller").mayNotBeAccessedByAnyLayer()
            .whereLayer("Messaging").mayNotBeAccessedByAnyLayer()
            .whereLayer("Service").mayOnlyBeAccessedByLayers("Controller", "Messaging")
            .whereLayer("Repository").mayOnlyBeAccessedByLayers("Service")
            .allowEmptyShould(true);

    /** 2. As entradas não alcançam a persistência. */
    @ArchTest
    static final ArchRule entry_points_do_not_access_repository_or_entity = noClasses()
            .that().resideInAnyPackage("..controller..", "..messaging..")
            .should().dependOnClassesThat().resideInAnyPackage("..repository..", "..entity..")
            .because("a entidade JPA não cruza a borda da API: a resposta é sempre um DTO (Princípio VI)")
            .allowEmptyShould(true);

    /** 3. A entidade não conhece quem a usa. */
    @ArchTest
    static final ArchRule entities_do_not_depend_on_dto_or_entry_points = noClasses()
            .that().resideInAPackage("..entity..")
            .should().dependOnClassesThat().resideInAnyPackage("..dto..", "..controller..", "..messaging..", "..mapper..")
            .allowEmptyShould(true);

    /** 4. Repositórios são interfaces Spring Data. */
    @ArchTest
    static final ArchRule repositories_are_interfaces = classes()
            .that().resideInAPackage("..repository..")
            .and().doNotHaveSimpleName("package-info")
            .should().beInterfaces()
            .allowEmptyShould(true);

    /** 5. Transação só no service. */
    @ArchTest
    static final ArchRule transactional_only_on_service_classes = noClasses()
            .that().resideOutsideOfPackage("..service..")
            .should().beAnnotatedWith(TRANSACTIONAL_SPRING)
            .orShould().beAnnotatedWith(TRANSACTIONAL_JAKARTA)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule transactional_only_on_service_methods = noMethods()
            .that().areDeclaredInClassesThat().resideOutsideOfPackage("..service..")
            .should().beAnnotatedWith(TRANSACTIONAL_SPRING)
            .orShould().beAnnotatedWith(TRANSACTIONAL_JAKARTA)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule no_cycles_between_packages =
            slices().matching("br.com.fiap.hospital.history.(*)..")
                    .should().beFreeOfCycles()
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule graphql_only_in_controller_config_and_exceptions = noClasses()
            .that().resideOutsideOfPackages("..controller..", "..config..", "..exception..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.graphql..", "graphql..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule kafka_only_in_messaging_and_config = noClasses()
            .that().resideOutsideOfPackages("..messaging..", "..config..")
            .should().dependOnClassesThat().resideInAnyPackage("org.apache.kafka..", "org.springframework.kafka..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule jpa_only_in_persistence_and_service = noClasses()
            .that().resideOutsideOfPackages("..entity..", "..repository..", "..service..")
            .should().dependOnClassesThat().resideInAnyPackage("jakarta.persistence..", "org.hibernate..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule security_only_in_security_and_controller = noClasses()
            .that().resideOutsideOfPackages("..security..", "..controller..")
            .should().dependOnClassesThat().resideInAPackage("org.springframework.security..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule history_does_not_know_users = noClasses()
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework.security.core.userdetails..",
                    "org.springframework.security.provisioning..",
                    "org.springframework.security.crypto.password..")
            .because("o histórico só verifica o token com a chave pública, sem cadastro nem senha (F1 FR-011, CA10)")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule names_follow_each_package_role = classes()
            .that().resideInAPackage("..service..").and().doNotHaveSimpleName("package-info")
            .should().haveSimpleNameEndingWith("Service")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule repositories_end_with_Repository = classes()
            .that().resideInAPackage("..repository..").and().doNotHaveSimpleName("package-info")
            .should().haveSimpleNameEndingWith("Repository")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule controllers_end_with_Controller = classes()
            .that().resideInAPackage("..controller..").and().doNotHaveSimpleName("package-info")
            .should().haveSimpleNameEndingWith("Controller")
            .allowEmptyShould(true);
}
