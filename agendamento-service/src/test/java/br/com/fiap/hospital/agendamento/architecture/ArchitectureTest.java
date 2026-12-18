package br.com.fiap.hospital.agendamento.architecture;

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
@AnalyzeClasses(packages = "br.com.fiap.hospital.agendamento", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String DOMAIN = "br.com.fiap.hospital.agendamento.domain..";
    private static final String APPLICATION = "br.com.fiap.hospital.agendamento.application..";
    private static final String ADAPTER = "br.com.fiap.hospital.agendamento.adapter..";
    private static final String INFRASTRUCTURE = "br.com.fiap.hospital.agendamento.infrastructure..";
    private static final String PACKAGE_INFO = "package-info";

    private static final String[] FRAMEWORKS = {
        "org.springframework..", "jakarta.persistence..", "org.hibernate..", "org.flywaydb..",
        "jakarta.validation..", "jakarta.servlet..", "org.springdoc..", "io.swagger..",
        "com.nimbusds..", "org.apache.kafka..", "com.rabbitmq..", "io.micrometer.."
    };

    private static final ArchCondition<JavaClass> TER_RUN_COMO_UNICA_ENTRADA_PUBLICA =
            new ArchCondition<>("ter run como único método público de instância") {
                @Override
                public void check(JavaClass classe, ConditionEvents eventos) {
                    List<String> publicos = classe.getMethods().stream()
                            .filter(m -> m.getModifiers().contains(JavaModifier.PUBLIC))
                            .filter(m -> !m.getModifiers().contains(JavaModifier.STATIC))
                            .map(JavaMethod::getName)
                            .distinct()
                            .toList();
                    if (!publicos.equals(List.of("run"))) {
                        eventos.add(SimpleConditionEvent.violated(classe,
                                classe.getName() + " expõe " + publicos + " em vez de só run"));
                    }
                }
            };

    @ArchTest
    static final ArchRule camadas_concentricas_so_apontam_para_dentro =
            Architectures.onionArchitecture()
                    .domainModels(DOMAIN)
                    .domainServices(DOMAIN)
                    .applicationServices(APPLICATION, ADAPTER)
                    .adapter("infrastructure", INFRASTRUCTURE)
                    .withOptionalLayers(true)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule domain_so_depende_do_jdk =
            classes().that().resideInAPackage(DOMAIN)
                    .should().onlyDependOnClassesThat().resideInAnyPackage("java..", DOMAIN)
                    .because("invariante que vale sempre mora na entidade, sem framework (Princípio VI)")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule application_so_depende_de_domain =
            noClasses().that().resideInAPackage(APPLICATION)
                    .should().dependOnClassesThat().resideInAnyPackage(ADAPTER, INFRASTRUCTURE)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule adapter_nunca_depende_de_infrastructure =
            noClasses().that().resideInAPackage(ADAPTER)
                    .should().dependOnClassesThat().resideInAPackage(INFRASTRUCTURE)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule frameworks_so_em_infrastructure =
            noClasses().that().resideOutsideOfPackage(INFRASTRUCTURE)
                    .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule casos_de_uso_terminam_em_UseCase_e_so_expoem_run =
            classes().that().resideInAPackage("..application.usecase..")
                    .and().areNotInterfaces()
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().haveSimpleNameEndingWith("UseCase")
                    .andShould(TER_RUN_COMO_UNICA_ENTRADA_PUBLICA)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule portas_do_nucleo_sao_interfaces_com_prefixo_I =
            classes().that().resideInAPackage("..application.gateway..")
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().beInterfaces()
                    .andShould().haveSimpleNameStartingWith("I")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule politicas_terminam_em_Policy_e_so_servem_casos_de_uso =
            classes().that().resideInAPackage("..application.policy..")
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().haveSimpleNameEndingWith("Policy")
                    .andShould().onlyHaveDependentClassesThat().resideInAnyPackage(
                            "..application.usecase..", "..application.policy..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule origens_de_dados_e_servicos_sao_interfaces_com_prefixo_I =
            classes().that().resideInAnyPackage("..adapter.datasource", "..adapter.service")
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().beInterfaces()
                    .andShould().haveSimpleNameStartingWith("I")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule registros_sao_records_com_sufixo_Data =
            classes().that().resideInAnyPackage("..adapter.datasource.data", "..adapter.service.data")
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().beRecords()
                    .andShould().haveSimpleNameEndingWith("Data")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule views_sao_records_com_sufixo_View =
            classes().that().resideInAPackage("..adapter.presenter.view")
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().beRecords()
                    .andShould().haveSimpleNameEndingWith("View")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule registros_e_views_nao_carregam_tipos_do_dominio =
            noClasses().that().resideInAnyPackage(
                            "..adapter.datasource.data", "..adapter.service.data", "..adapter.presenter.view")
                    .should().dependOnClassesThat().resideInAPackage(DOMAIN)
                    .because("a tradução entre domínio e registro é do gateway e do presenter")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule objetos_de_valor_sao_records =
            classes().that().resideInAPackage("..domain.vo")
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().beRecords()
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule gateways_do_adapter_implementam_uma_porta_do_nucleo =
            classes().that().resideInAPackage("..adapter.gateway")
                    .and().doNotHaveSimpleName(PACKAGE_INFO)
                    .should().implement(DescribedPredicate.describe("interface em application.gateway",
                            (JavaClass c) -> c.getPackageName().endsWith("application.gateway")))
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule entidades_jpa_so_na_persistencia_com_sufixo_JpaEntity =
            classes().that().areAnnotatedWith("jakarta.persistence.Entity")
                    .should().resideInAPackage("..infrastructure.persistence.jpa..")
                    .andShould().haveSimpleNameEndingWith("JpaEntity")
                    .allowEmptyShould(true);
}
