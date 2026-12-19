package br.com.fiap.hospital.historico.architecture;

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
@AnalyzeClasses(packages = "br.com.fiap.hospital.historico", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String TRANSACTIONAL_SPRING = "org.springframework.transaction.annotation.Transactional";
    private static final String TRANSACTIONAL_JAKARTA = "jakarta.transaction.Transactional";

    /** 1. Controller e Messaging → Service → Repository. */
    @ArchTest
    static final ArchRule respeita_arquitetura_em_camadas = layeredArchitecture()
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
    static final ArchRule entradas_nao_acessam_repository_nem_entity = noClasses()
            .that().resideInAnyPackage("..controller..", "..messaging..")
            .should().dependOnClassesThat().resideInAnyPackage("..repository..", "..entity..")
            .because("a entidade JPA não cruza a borda da API: a resposta é sempre um DTO (Princípio VI)")
            .allowEmptyShould(true);

    /** 3. A entidade não conhece quem a usa. */
    @ArchTest
    static final ArchRule entidades_nao_dependem_de_dto_nem_das_entradas = noClasses()
            .that().resideInAPackage("..entity..")
            .should().dependOnClassesThat().resideInAnyPackage("..dto..", "..controller..", "..messaging..", "..mapper..")
            .allowEmptyShould(true);

    /** 4. Repositórios são interfaces Spring Data. */
    @ArchTest
    static final ArchRule repositories_sao_interfaces = classes()
            .that().resideInAPackage("..repository..")
            .and().doNotHaveSimpleName("package-info")
            .should().beInterfaces()
            .allowEmptyShould(true);

    /** 5. Transação só no service. */
    @ArchTest
    static final ArchRule transactional_so_em_classes_do_service = noClasses()
            .that().resideOutsideOfPackage("..service..")
            .should().beAnnotatedWith(TRANSACTIONAL_SPRING)
            .orShould().beAnnotatedWith(TRANSACTIONAL_JAKARTA)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule transactional_so_em_metodos_do_service = noMethods()
            .that().areDeclaredInClassesThat().resideOutsideOfPackage("..service..")
            .should().beAnnotatedWith(TRANSACTIONAL_SPRING)
            .orShould().beAnnotatedWith(TRANSACTIONAL_JAKARTA)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule nenhum_ciclo_entre_pacotes =
            slices().matching("br.com.fiap.hospital.historico.(*)..")
                    .should().beFreeOfCycles()
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule graphql_so_no_controller_na_config_e_nas_excecoes = noClasses()
            .that().resideOutsideOfPackages("..controller..", "..config..", "..exception..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.graphql..", "graphql..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule kafka_so_no_messaging_e_na_config = noClasses()
            .that().resideOutsideOfPackages("..messaging..", "..config..")
            .should().dependOnClassesThat().resideInAnyPackage("org.apache.kafka..", "org.springframework.kafka..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule jpa_so_na_persistencia_e_no_service = noClasses()
            .that().resideOutsideOfPackages("..entity..", "..repository..", "..service..")
            .should().dependOnClassesThat().resideInAnyPackage("jakarta.persistence..", "org.hibernate..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule seguranca_so_no_security_e_no_controller = noClasses()
            .that().resideOutsideOfPackages("..security..", "..controller..")
            .should().dependOnClassesThat().resideInAPackage("org.springframework.security..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule historico_nao_conhece_usuarios = noClasses()
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework.security.core.userdetails..",
                    "org.springframework.security.provisioning..",
                    "org.springframework.security.crypto.password..")
            .because("o histórico só verifica o token com a chave pública, sem cadastro nem senha (F1 FR-011, CA10)")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule nomes_seguem_o_papel_de_cada_pacote = classes()
            .that().resideInAPackage("..service..").and().doNotHaveSimpleName("package-info")
            .should().haveSimpleNameEndingWith("Service")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule repositories_terminam_em_Repository = classes()
            .that().resideInAPackage("..repository..").and().doNotHaveSimpleName("package-info")
            .should().haveSimpleNameEndingWith("Repository")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule controllers_terminam_em_Controller = classes()
            .that().resideInAPackage("..controller..").and().doNotHaveSimpleName("package-info")
            .should().haveSimpleNameEndingWith("Controller")
            .allowEmptyShould(true);
}
