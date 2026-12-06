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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application.layering;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guardrail tests for the persistence-isolation contract of
 * {@code processor-java-spring-application}.
 *
 * <p>
 * {@code processor-java-spring-application} is a Tier 3 processor
 * that orchestrates full-application generation on top of the
 * Spring-CRUD module. It may import {@code org.springframework.*}
 * and the Spring-CRUD module's API freely, but must not depend on
 * Hibernate or Hypersistence directly. Persistence vendor-specific
 * emission belongs in {@code processor-java-hibernate} via the SPI.
 * </p>
 *
 * <p>
 * These tests combine two checks:
 * </p>
 * <ul>
 * <li><b>ArchUnit import check</b> — no class in the module imports
 * a forbidden package prefix.</li>
 * <li><b>Source-level string-literal scan</b> — no {@code .java}
 * file in {@code src/main/java} contains a string literal starting
 * with a forbidden vendor FQN prefix.</li>
 * </ul>
 *
 * {@snippet :
 *
 * // A stray "import org.hibernate.annotations.Formula" in any
 * // processor-java-spring-application source file will fail this test.
 * new ProcessorLayeringTest().shouldNotImportOrgHibernate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProcessorLayeringTest {

    /** The root package under audit. */
    private static final String MODULE_PACKAGE = "dev.daymor.ultimanexus.jvm.processor.java.spring.application";

    /** Path from the module root to main sources. */
    private static final String MAIN_SOURCE_PATH = "src/main/java";

    /** Hibernate package prefix forbidden in this module. */
    private static final String HIBERNATE_PREFIX = "org.hibernate..";

    /** Hypersistence package prefix forbidden in this module. */
    private static final String HYPERSISTENCE_PREFIX = "io.hypersistence..";

    /** Reason string for ArchUnit violation messages. */
    private static final String PERSISTENCE_ISOLATION_REASON
        = "processor-java-spring-application must stay persistence-vendor-agnostic — delegate via the SPI";

    /** Regex matching forbidden vendor FQN string literals. */
    private static final Pattern FORBIDDEN_STRING_LITERAL
        = Pattern.compile("\"(org\\.hibernate|io\\.hypersistence)\\.");

    /** Classes under audit — compiled from this module's main source set. */
    private static final JavaClasses MODULE_CLASSES
        = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
            .importPackages(MODULE_PACKAGE);

    @Test
    void shouldNotImportOrgHibernate() {

        final ArchRule rule = noClasses().should()
            .dependOnClassesThat()
            .resideInAnyPackage(HIBERNATE_PREFIX)
            .because(PERSISTENCE_ISOLATION_REASON)
            .allowEmptyShould(true);
        rule.check(MODULE_CLASSES);
    }

    @Test
    void shouldNotImportIoHypersistence() {

        final ArchRule rule = noClasses().should()
            .dependOnClassesThat()
            .resideInAnyPackage(HYPERSISTENCE_PREFIX)
            .because(PERSISTENCE_ISOLATION_REASON)
            .allowEmptyShould(true);
        rule.check(MODULE_CLASSES);
    }

    @Test
    void shouldNotContainVendorFqnStringLiterals() throws IOException {

        final Path mainSources = Path.of(MAIN_SOURCE_PATH).toAbsolutePath().normalize();
        final List<String> violations = collectStringLiteralViolations(mainSources);
        assertThat(violations).as("No source file may hardcode a persistence-vendor FQN — delegate via the SPI")
            .isEmpty();
    }

    private static List<String> collectStringLiteralViolations(final Path root) throws IOException {

        final List<String> violations = new ArrayList<>();

        if (!Files.exists(root)) {

            return violations;
        }
        Files.walkFileTree(root, new SimpleFileVisitor<>() {

            @Override
            public FileVisitResult visitFile(final Path file, final BasicFileAttributes attrs) throws IOException {

                if (file.toString().endsWith(".java")) {

                    scanFile(file, violations);
                }
                return FileVisitResult.CONTINUE;
            }
        });
        return violations;
    }

    private static void scanFile(final Path file, final List<String> violations) throws IOException {

        final List<String> lines = Files.readAllLines(file);

        for (int i = 0; i < lines.size(); i++) {

            final String line = lines.get(i);

            if (isJavadocLine(line)) {

                continue;
            }

            if (FORBIDDEN_STRING_LITERAL.matcher(line).find()) {

                violations.add(file.toString() + ":" + (i + 1) + " → " + line.strip());
            }
        }
    }

    private static boolean isJavadocLine(final String line) {

        final String stripped = line.stripLeading();
        return stripped.startsWith("*");
    }
}
