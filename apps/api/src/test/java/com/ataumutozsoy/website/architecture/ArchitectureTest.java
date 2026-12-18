package com.ataumutozsoy.website.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Forbidden dependencies 2–4 (docs/architecture.md), spec 0001 AC-8. Each rule must pass on the
 * production code AND fail on the deliberate violations under {@code architecture.violations}.
 */
class ArchitectureTest {

  static final ArchRule CONTROLLERS_DO_NOT_USE_REPOSITORIES =
      noClasses()
          .that()
          .resideInAPackage("..web..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("..persistence..")
          .as("forbidden dependency 2: controllers never use repositories")
          .allowEmptyShould(true);

  static final ArchRule DOMAIN_DOES_NOT_USE_WEB =
      noClasses()
          .that()
          .resideInAPackage("..domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("..web..", "org.springframework.web..", "org.springframework.http..")
          .as("forbidden dependency 3: domain never uses web types or DTOs")
          .allowEmptyShould(true);

  static final ArchRule CONTENT_DOES_NOT_USE_AUTH =
      noClasses()
          .that()
          .resideInAPackage("..content..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("..auth..")
          .as("forbidden dependency 4: content never uses auth internals")
          .allowEmptyShould(true);

  static final List<ArchRule> RULES =
      List.of(
          CONTROLLERS_DO_NOT_USE_REPOSITORIES, DOMAIN_DOES_NOT_USE_WEB, CONTENT_DOES_NOT_USE_AUTH);

  @Test
  void productionCodeKeepsTheModuleBoundaries() {
    JavaClasses production =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.ataumutozsoy.website");
    RULES.forEach(rule -> rule.check(production));
  }

  @Test
  void everyRuleCatchesItsDeliberateViolation() {
    JavaClasses violations =
        new ClassFileImporter().importPackages("com.ataumutozsoy.website.architecture.violations");
    for (ArchRule rule : RULES) {
      assertThat(rule.evaluate(violations).hasViolation())
          .as("%s must report the fixture that breaks it", rule.getDescription())
          .isTrue();
    }
  }
}
