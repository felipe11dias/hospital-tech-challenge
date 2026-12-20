package br.com.fiap.hospital.scheduling.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.library.Architectures;
import java.util.List;

/**
 * Regra de dependência da Arquitetura Limpa, verificada em build (ADR-002, Princípio VI).
 *
 * <p>O código só aponta para dentro: {@code infrastructure} → {@code adapter} →
 * {@code application} → {@code domain}. Nenhum tipo fora de {@code infrastructure} conhece
 * framework. Molde: {@code postech-fase2-restaurantes-app} (docs/referencias/projetos).
 *
 * <p>{@code allowEmptyShould(true)} deixa as regras existirem antes das classes: os pacotes
 * nascem vazios na Sprint 0, e cada regra passa a valer assim que a primeira classe chega.
 */
@AnalyzeClasses(packages = "br.com.fiap.hospital.scheduling", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String DOMAIN = "br.com.fiap.hospital.scheduling.domain..";
    private static final String APPLICATION = "br.com.fiap.hospital.scheduling.application..";
    private static final String ADAPTER = "br.com.fiap.hospital.scheduling.adapter..";
    private static final String INFRASTRUCTURE = "br.com.fiap.hospital.scheduling.infrastructure..";
    private static final String PACKAGE_INFO = "package-info";

    private static final String[] FRAMEWORKS = {
        "org.springframework..", "jakarta.persistence..", "org.hibernate..", "org.flywaydb..",
        "jakarta.validation..", "jakarta.servlet..", "org.springdoc..", "io.swagger..",
        "com.nimbusds..", "org.apache.kafka..", "com.rabbitmq..", "io.micrometer.."
    };

    private static final ArchCondition<JavaClass> HAVE_RUN_AS_ONLY_PUBLIC_ENTRY_POINT =
            new ArchCondition<>("ter run como único método público de instância") {
                @Override
                public void check(JavaClass javaClass, ConditionEvents events) {
                    List<String> publicMethods = javaClass.getMethods().stream()
                            .filter(m -> m.getModifiers().contains(JavaModifier.PUBLIC))
                            .filter(m -> !m.getModifiers().contains(JavaModifier.STATIC))
                            .map(JavaMethod::getName)
                            .distinct()
                            .toList();
                    if (!publicMethods.equals(List.of("run"))) {
                        events.add(SimpleConditionEvent.violated(javaClass,
                                javaClass.getName() + " expõe " + publicMethods + " em vez de só run"));
                    }
                }
            };

    @ArchTest
    static final ArchRule concentric_layers_only_point_inward =
            Architectures.onionArchitecture()
                    .domainModels(DOMAIN)
                    .domainServices(DOMAIN)
                    .applicationServices(APPLICATION, ADAPTER)
                    .adapter("infrastructure", INFRASTRUCTURE)
                    .withOptionalLayers(true)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule domain_only_depends_on_jdk =
            classes().that().resideInAPackage(DOMAIN)
                    .should().onlyDependOnClassesThat().resideInAnyPackage("java..", DOMAIN)
                    .because("invariante que vale sempre mora na entidade, sem framework (Princípio VI)")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule application_only_depends_on_domain =
            noClasses().that().resideInAPackage(APPLICATION)
                    .should().dependOnClassesThat().resideInAnyPackage(ADAPTER, INFRASTRUCTURE)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule adapter_never_depends_on_infrastructure =
            noClasses().that().resideInAPackage(ADAPTER)
                    .should().dependOnClassesThat().resideInAPackage(INFRASTRUCTURE)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule frameworks_only_in_infrastructure =
            noClasses().that().resideOutsideOfPackage(INFRASTRUCTURE)
                    .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule use_cases_end_with_UseCase_and_only_expose_run =
            classes().that().resideInAPackage("..application.usecase..")
                    .and().areNotInterfaces()
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().haveSimpleNameEndingWith("UseCase")
                    .andShould(HAVE_RUN_AS_ONLY_PUBLIC_ENTRY_POINT)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule core_ports_are_interfaces_prefixed_with_I =
            classes().that().resideInAPackage("..application.gateway..")
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().beInterfaces()
                    .andShould().haveSimpleNameStartingWith("I")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule policies_end_with_Policy_and_only_serve_use_cases =
            classes().that().resideInAPackage("..application.policy..")
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().haveSimpleNameEndingWith("Policy")
                    .andShould().onlyHaveDependentClassesThat().resideInAnyPackage(
                            "..application.usecase..", "..application.policy..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule data_sources_and_services_are_interfaces_prefixed_with_I =
            classes().that().resideInAnyPackage("..adapter.datasource", "..adapter.service")
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().beInterfaces()
                    .andShould().haveSimpleNameStartingWith("I")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule data_records_are_records_with_Data_suffix =
            classes().that().resideInAnyPackage("..adapter.datasource.data", "..adapter.service.data")
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().beRecords()
                    .andShould().haveSimpleNameEndingWith("Data")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule views_are_records_with_View_suffix =
            classes().that().resideInAPackage("..adapter.presenter.view")
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().beRecords()
                    .andShould().haveSimpleNameEndingWith("View")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule data_records_and_views_do_not_carry_domain_types =
            noClasses().that().resideInAnyPackage(
                            "..adapter.datasource.data", "..adapter.service.data", "..adapter.presenter.view")
                    .should().dependOnClassesThat().resideInAPackage(DOMAIN)
                    .because("a tradução entre domínio e registro é do gateway e do presenter")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule value_objects_are_records =
            classes().that().resideInAPackage("..domain.vo")
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().beRecords()
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule adapter_gateways_implement_a_core_port =
            classes().that().resideInAPackage("..adapter.gateway")
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().implement(DescribedPredicate.describe("interface em application.gateway",
                            (JavaClass c) -> c.getPackageName().endsWith("application.gateway")))
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule jpa_entities_only_in_persistence_with_JpaEntity_suffix =
            classes().that().areAnnotatedWith("jakarta.persistence.Entity")
                    .should().resideInAPackage("..infrastructure.persistence.jpa..")
                    .andShould().haveSimpleNameEndingWith("JpaEntity")
                    .allowEmptyShould(true);
}
