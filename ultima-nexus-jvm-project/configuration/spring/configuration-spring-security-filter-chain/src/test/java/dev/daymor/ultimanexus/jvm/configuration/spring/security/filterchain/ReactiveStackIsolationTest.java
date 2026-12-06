/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Keeps the servlet API out of reach of the reactive classes.
 *
 * <p>
 * A WebFlux application has no servlet API on its class path. A reactive class
 * that reaches a servlet-typed class — even only to call one of its static
 * helpers — fails with {@code NoClassDefFoundError} the first time that path
 * runs, on the event loop, where the request then never completes. The unit
 * tests cannot see it, because this module's test class path carries the
 * servlet API; only the transitive dependency graph shows it.
 * </p>
 *
 * {@snippet :
 *
 * // A reactive handler calling FederatedBrokerLoginHandler.errorCodeOf(...)
 * // fails this test: that class implements the servlet handler interfaces.
 * new ReactiveStackIsolationTest().shouldKeepServletApiOutOfReachOfReactiveClasses();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveStackIsolationTest {

    /** The classes of this module, without tests or libraries. */
    private static final JavaClasses MODULE_CLASSES
        = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
            .importPackagesOf(ReactiveStackIsolationTest.class);

    @Test
    void shouldKeepServletApiOutOfReachOfReactiveClasses() {

        noClasses().that()
            .haveSimpleNameStartingWith("Reactive")
            .or()
            .haveSimpleName("BrokerReactiveExchange")
            .should()
            .transitivelyDependOnClassesThat()
            .resideInAnyPackage("jakarta.servlet..")
            .because("a WebFlux application has no servlet API, so reaching it fails on the event loop")
            .check(MODULE_CLASSES);
    }
}
