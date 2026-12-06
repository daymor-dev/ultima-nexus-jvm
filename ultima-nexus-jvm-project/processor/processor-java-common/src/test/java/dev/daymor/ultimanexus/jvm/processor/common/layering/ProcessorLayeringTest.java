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

package dev.daymor.ultimanexus.jvm.processor.common.layering;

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
 * Guardrail tests for the persistence-agnostic contract of
 * {@code processor-java-common}.
 *
 * <p>
 * {@code processor-java-common} is the vendor-neutral layer of the
 * annotation-processor stack. It must not depend on any persistence
 * backend (JPA, Hibernate, Hypersistence) or application framework
 * (Spring). All backend classification happens via the
 * {@code EntityGenerationExtension} SPI; concrete FQNs live in the
 * extension modules.
 * </p>
 *
 * <p>
 * These tests combine two checks:
 * </p>
 * <ul>
 * <li><b>ArchUnit import check</b> — no class in the module imports
 * a forbidden package prefix. Runs against the compiled classes
 * and catches any {@code import jakarta.persistence.Entity;}
 * regression.</li>
 * <li><b>Source-level string-literal scan</b> — no {@code .java}
 * file in {@code src/main/java} contains a string literal starting
 * with a forbidden vendor FQN prefix. Catches regressions in
 * hardcoded FQN strings (for example
 * {@code ClassName.get("jakarta.persistence", "Entity")}) that the
 * ArchUnit check, which inspects bytecode-level dependencies only,
 * cannot see.</li>
 * </ul>
 *
 * <p>
 * Framework-owned strings (for example
 * {@code dev.daymor.ultimanexus.jvm.annotation.GenerateEntity})
 * and JDK strings (for example {@code java.util.Set}) are
 * permitted and explicitly excluded from the forbidden-prefix
 * list.
 * </p>
 *
 * {@snippet :
 *
 * // A stray "import jakarta.persistence.Entity" in any
 * // processor-java-common source file will fail this test.
 * new ProcessorLayeringTest().shouldNotImportJakartaPersistence();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProcessorLayeringTest {

    /** The root package under audit. */
    private static final String MODULE_PACKAGE = "dev.daymor.ultimanexus.jvm.processor.common";

    /** Path from the module root to main sources. */
    private static final String MAIN_SOURCE_PATH = "src/main/java";

    /** JPA package prefix forbidden in this module. */
    private static final String JPA_PREFIX = "jakarta.persistence..";

    /** Hibernate package prefix forbidden in this module. */
    private static final String HIBERNATE_PREFIX = "org.hibernate..";

    /** Hypersistence package prefix forbidden in this module. */
    private static final String HYPERSISTENCE_PREFIX = "io.hypersistence..";

    /** Spring package prefix forbidden in this module. */
    private static final String SPRING_PREFIX = "org.springframework..";

    /** Reason string for ArchUnit violation messages. */
    private static final String AGNOSTIC_REASON
        = "processor-java-common must stay persistence-agnostic — use the EntityGenerationExtension SPI";

    /** Regex matching forbidden vendor FQN string literals. */
    private static final Pattern FORBIDDEN_STRING_LITERAL
        = Pattern.compile("\"(jakarta\\.persistence|org\\.hibernate|io\\.hypersistence|org\\.springframework)\\.");

    /** Classes under audit — compiled from this module's main source set. */
    private static final JavaClasses MODULE_CLASSES
        = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
            .importPackages(MODULE_PACKAGE);

    @Test
    void shouldNotImportJakartaPersistence() {

        final ArchRule rule = noClasses().should()
            .dependOnClassesThat()
            .resideInAnyPackage(JPA_PREFIX)
            .because(AGNOSTIC_REASON)
            .allowEmptyShould(true);
        rule.check(MODULE_CLASSES);
    }

    @Test
    void shouldNotImportOrgHibernate() {

        final ArchRule rule = noClasses().should()
            .dependOnClassesThat()
            .resideInAnyPackage(HIBERNATE_PREFIX)
            .because(AGNOSTIC_REASON)
            .allowEmptyShould(true);
        rule.check(MODULE_CLASSES);
    }

    @Test
    void shouldNotImportIoHypersistence() {

        final ArchRule rule = noClasses().should()
            .dependOnClassesThat()
            .resideInAnyPackage(HYPERSISTENCE_PREFIX)
            .because(AGNOSTIC_REASON)
            .allowEmptyShould(true);
        rule.check(MODULE_CLASSES);
    }

    @Test
    void shouldNotImportOrgSpringframework() {

        final ArchRule rule = noClasses().should()
            .dependOnClassesThat()
            .resideInAnyPackage(SPRING_PREFIX)
            .because(AGNOSTIC_REASON)
            .allowEmptyShould(true);
        rule.check(MODULE_CLASSES);
    }

    @Test
    void shouldNotContainVendorFqnStringLiterals() throws IOException {

        final Path mainSources = Path.of(MAIN_SOURCE_PATH).toAbsolutePath().normalize();
        final List<String> violations = collectStringLiteralViolations(mainSources);
        assertThat(violations).as("No source file may hardcode a vendor FQN string literal — "
            + "extensions own their vendor detection via the SPI").isEmpty();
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
