package io.github.trysac.hex_double_entry_ledger.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Enforces the hexagonal layout of the library. */
@AnalyzeClasses(packages = "io.github.trysac.hex_double_entry_ledger")
class HexagonalArchitectureTest {

  @ArchTest
  static final ArchRule DOMAIN_IS_FREE_OF_FRAMEWORKS_AND_OUTER_LAYERS =
      noClasses()
          .that()
          .resideInAPackage("..domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "org.springframework..",
              "org.apache.kafka..",
              "jakarta..",
              "..application..",
              "..adapters..",
              "..bootstrap..");

  @ArchTest
  static final ArchRule APPLICATION_DEPENDS_ON_DOMAIN_ONLY =
      noClasses()
          .that()
          .resideInAPackage("..application..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "org.springframework..", "org.apache.kafka..", "..adapters..", "..bootstrap..");

  @ArchTest
  static final ArchRule PORTS_ARE_INTERFACES =
      classes().that().resideInAPackage("..application.port..").should().beInterfaces();

  @ArchTest
  static final ArchRule ADAPTERS_ARE_NEVER_CALLED_BY_THE_CORE =
      noClasses()
          .that()
          .resideInAnyPackage("..domain..", "..application..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("..adapters..");

  @ArchTest
  static final ArchRule ADAPTERS_DO_NOT_DEPEND_ON_BOOTSTRAP =
      noClasses()
          .that()
          .resideInAPackage("..adapters..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("..bootstrap..");
}
