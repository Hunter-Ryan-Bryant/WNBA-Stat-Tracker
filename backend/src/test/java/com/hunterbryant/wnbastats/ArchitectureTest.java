package com.hunterbryant.wnbastats;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.core.importer.Location;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Entity;
import org.springframework.web.bind.annotation.RestController;

/**
 * Guards the core/sport-module boundary and layering. Rules that target packages which don't
 * exist yet allow an empty match so they start enforcing as soon as those packages land.
 */
@AnalyzeClasses(packages = "com.hunterbryant.wnbastats",
        importOptions = {ImportOption.DoNotIncludeTests.class, ArchitectureTest.ExcludeAotGenerated.class})
class ArchitectureTest {

    /**
     * Spring's ahead-of-time processing (the native image build) generates wiring classes such as
     * {@code BasketballModule__BeanDefinitions} next to the hand-written ones. They register every
     * bean, sport modules included, so they're not subject to the layering rules.
     */
    static class ExcludeAotGenerated implements ImportOption {
        @Override
        public boolean includes(Location location) {
            return !location.contains("__");
        }
    }

    /** The core may use the SPI in {@code sport}, but never a concrete sport's implementation. */
    @ArchTest
    static final ArchRule coreDoesNotDependOnSportImplementations = noClasses()
            .that().resideOutsideOfPackage("com.hunterbryant.wnbastats.sport..")
            .should().dependOnClassesThat().resideInAPackage("com.hunterbryant.wnbastats.sport.(*)..")
            .because("sport modules plug into the core through the SportModule interface only");

    /** Sport modules must not reach into one another. */
    @ArchTest
    static final ArchRule sportModulesAreIndependent = slices()
            .matching("com.hunterbryant.wnbastats.sport.(*)..")
            .should().notDependOnEachOther()
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule importerDoesNotDependOnWeb = noClasses()
            .that().resideInAPackage("..importer..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.web..", "..common.web..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule controllersDoNotReturnEntities = methods()
            .that().areDeclaredInClassesThat().areAnnotatedWith(RestController.class)
            .should().notHaveRawReturnType(DescribedPredicate.describe(
                    "a JPA entity", (JavaClass c) -> c.isAnnotatedWith(Entity.class)))
            .allowEmptyShould(true);
}
