package com.bank.mail;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Module / layering boundaries enforced in CI (§18, review §A). Fails the build on
 * a violation so the modular-monolith discipline cannot silently rot.
 */
class ArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.bank.mail");

    @Test
    void domainDoesNotDependOnControllers() {
        ArchRule rule = noClasses().that().resideInAPackage("..domain..")
                .should().dependOnClassesThat().resideInAPackage("..api..");
        rule.check(CLASSES);
    }

    @Test
    void domainDoesNotDependOnSpringWeb() {
        ArchRule rule = noClasses().that().resideInAPackage("..domain..")
                .should().dependOnClassesThat().resideInAPackage("org.springframework.web..");
        rule.check(CLASSES);
    }

    @Test
    void controllersAreRestControllers() {
        ArchRule rule = classes().that().resideInAPackage("..api..").and().haveSimpleNameEndingWith("Controller")
                .should().beAnnotatedWith(org.springframework.web.bind.annotation.RestController.class);
        rule.check(CLASSES);
    }

    @Test
    void servicesAndDomainDoNotDependOnControllers() {
        ArchRule rule = noClasses().that().resideInAPackage("..service..").or().resideInAPackage("..domain..")
                .should().dependOnClassesThat().haveSimpleNameEndingWith("Controller");
        rule.check(CLASSES);
    }

    @Test
    void concreteLlmGatewaysLiveOnlyInTheLlmModule() {
        // Callers depend on the LlmGateway interface; concrete providers stay encapsulated.
        ArchRule rule = classes().that().haveSimpleNameEndingWith("LlmGateway").and().areNotInterfaces()
                .should().resideInAPackage("com.bank.mail.llm.gateway");
        rule.check(CLASSES);
    }

    @Test
    void repositoriesLiveInRepositoryOrModuleRootPackages() {
        ArchRule rule = classes().that().haveSimpleNameEndingWith("Repository")
                .and().areInterfaces()
                .should().resideInAnyPackage("..repository..", "..outbox..", "..policy..", "..mode..", "..knowledge..");
        rule.check(CLASSES);
    }
}
