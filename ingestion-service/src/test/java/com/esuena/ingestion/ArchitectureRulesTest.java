package com.esuena.ingestion;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "com.esuena.ingestion", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureRulesTest {

    private static final String[] TECHNICAL_PACKAGES = {
            "org.springframework..",
            "com.fasterxml..",
            "jakarta..",
            "javax.xml..",
            "java.sql..",
            "javax.sql..",
            "java.net..",
            "io.lettuce..",
            "redis..",
            "io.github.resilience4j..",
            "org.flywaydb..",
            "org.slf4j.."
    };

    @ArchTest
    static final ArchRule domainIsPlainJava = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(TECHNICAL_PACKAGES);

    @ArchTest
    static final ArchRule domainDoesNotKnowOuterLayers = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("..application..", "..infrastructure..", "..api..");

    @ArchTest
    static final ArchRule applicationDoesNotDependOnFrameworks = noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "com.fasterxml..", "java.sql..", "javax.sql..",
                    "io.lettuce..", "io.github.resilience4j..");

    @ArchTest
    static final ArchRule applicationDoesNotKnowInfrastructureOrApi = noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage("..infrastructure..", "..api..");
}
