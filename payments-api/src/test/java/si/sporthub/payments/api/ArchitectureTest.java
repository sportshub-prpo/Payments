package si.sporthub.payments.api;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

// arhc unit testing (the layer ruels so api doesnt go direct to persistence and other stuff liek that)

@AnalyzeClasses(packages = "si.sporthub.payments")
class ArchitectureTest {

    @ArchTest
    static final ArchRule persistenceShouldNotDependOnServicesOrApi =
            noClasses().that().resideInAPackage("..persistence..")
                    .should().dependOnClassesThat().resideInAnyPackage("..services..", "..api..");

    @ArchTest
    static final ArchRule servicesShouldNotDependOnApi =
            noClasses().that().resideInAPackage("..services..")
                    .should().dependOnClassesThat().resideInAPackage("..api..");

    @ArchTest
    static final ArchRule apiShouldNotUseRepositoriesOrEntityManagerDirectly =
            noClasses().that().resideInAPackage("..api..")
                    .should().dependOnClassesThat().haveSimpleNameEndingWith("Repository")
                    .orShould().dependOnClassesThat().haveFullyQualifiedName("jakarta.persistence.EntityManager");
}