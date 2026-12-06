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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import javax.tools.Diagnostic;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.JooqTablesPackage;
import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationResult;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests proving that every row a generated suite seeds is distinct on every unique rule of the entity, on
 * every store: a {@code @Unique} text, a {@code @Unique} number, a compound {@code @Unique} group and a business key,
 * on a tenant-scoped entity as on a plain one.
 *
 * <p>
 * The cursor-pagination suite seeds seven rows of one entity; before the seed varied the unique fields, every row
 * after the first broke the entity's unique constraint and the suite failed on its own fixture. The probes compile
 * the entity with the stack and test processors and read the generated builder and functional test.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateTestsUniqueSeedsIT {

    /** The package the entities are declared in. */
    private static final String PACKAGE_PATH = "test/model";

    /** The extension of a Java source. */
    private static final String JAVA = ".java";

    /** The stack processor, named: it lives in a module this one does not depend on. */
    private static final String STACK_PROCESSOR
        = "dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackProcessor";

    /** The package the jOOQ code generator's {@code Tables} class lives in. */
    private static final String TABLES_PACKAGE = "test.model.jooq";

    /**
     * A nullness marker read by its simple name, as JSpecify's is: the probes compile without JSpecify on the class
     * path.
     */
    private static final String NULLABLE = "package test.model;\n\nimport java.lang.annotation.ElementType;\n"
        + "import java.lang.annotation.Target;\n\n@Target(ElementType.TYPE_USE)\npublic @interface Nullable {}\n";

    /** Where the nullness marker is declared. */
    private static final String NULLABLE_PATH = PACKAGE_PATH + "/Nullable" + JAVA;

    /** The entity with every kind of unique rule. */
    private static final String BADGE_COMPONENTS = "@Unique String code, @Unique Integer serial, "
        + "@Unique(group = \"slot\") String shelf, @Unique(group = \"slot\") int position, String label";

    // The business key's lookup exists on every relational store, so each of them may declare one.
    @ParameterizedTest(name = "store annotations [{0}]")
    @CsvSource(delimiter = '|', value = {
        "''|@BusinessKey String ref, |.ref(\"Sample Ref-\" + index)",
        "@PersistJdbc|@BusinessKey String ref, |.ref(\"Sample Ref-\" + index)",
        "@PersistJooq|@BusinessKey String ref, |.ref(\"Sample Ref-\" + index)",
        "@TenantScoped @PersistJdbc|@BusinessKey String ref, |.ref(\"Sample Ref-\" + index)",
        "@TenantScoped @PersistJooq|@BusinessKey String ref, |.ref(\"Sample Ref-\" + index)"
    })
    @DisplayName("Every seeded row varies every unique rule of the entity, on every store")
    void shouldVaryEveryUniqueRuleWhenSuiteSeedsSeveralRows(
        final String persistence, final String businessKey, final String businessKeyVariation,
        @TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = List.of(paths.writeSource(NULLABLE_PATH, NULLABLE), paths
            .writeSource(PACKAGE_PATH + "/Badge" + JAVA, source("Badge", persistence, businessKey + BADGE_COMPONENTS)));

        // Act
        final CompilationResult result = compiler().compile(paths, sources);

        // Assert
        assertThat(errorsOnProbes(result, paths)).as("the probe is valid on %s", persistence).isEmpty();
        final String builder = paths.readGenerated(PACKAGE_PATH + "/BadgeTestDataBuilder" + JAVA);
        assertThat(builder).as("the indexed factory on %s", persistence)
            .contains("aBadge(final int index)")
            .contains(".code(\"Sample Code-\" + index)")
            .contains(".serial(1000 + index)")
            .contains(".shelf(\"Sample Shelf-\" + index)")
            .contains(businessKeyVariation)
            .doesNotContain(".position(1000 + index)")
            .doesNotContain(".label(\"Sample Label-\" + index)");
        final String suite = paths.readGenerated(PACKAGE_PATH + "/BadgeFT" + JAVA);
        assertThat(suite).as("the seeded rows of %s", persistence)
            .contains("BadgeTestDataBuilder.aBadge(index)")
            .contains("BadgeTestDataBuilder.aBadge(0)")
            .contains("BadgeTestDataBuilder.aBadge(1)")
            .contains("BadgeTestDataBuilder.aBadge(2)");
    }

    @Test
    @DisplayName("A unique rule no seeded row can differ on fails the compilation, naming the rule")
    void shouldRefuseEntityWhenUniqueRuleCannotBeVaried(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = List.of(paths.writeSource(NULLABLE_PATH, NULLABLE),
            paths.writeSource(PACKAGE_PATH + "/Tier" + JAVA,
                "package test.model;\n\npublic enum Tier { GOLD, SILVER }\n"),
            paths.writeSource(PACKAGE_PATH + "/Card" + JAVA, source("Card", "", "@Unique Tier tier, String label")));

        // Act
        final CompilationResult result = compiler().compile(paths, sources);

        // Assert
        assertThat(errorsOnProbes(result, paths))
            .anySatisfy(error -> assertThat(error).contains("@GenerateTests cannot seed two distinct rows of Card")
                .contains("(tier)")
                .contains("@GenerateTests(functional = false)"));
        assertThat(paths.generated(PACKAGE_PATH + "/CardFT" + JAVA)).doesNotExist();
    }

    @Test
    @DisplayName("A traversal never reaches a related field the related entity varies per row")
    void shouldTraverseOtherLeafWhenRelatedFieldIsUnique(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = List.of(paths.writeSource(NULLABLE_PATH, NULLABLE),
            paths.writeSource(PACKAGE_PATH + "/Depot" + JAVA, source("Depot", "", "@Unique String code, String name")),
            paths.writeSource(PACKAGE_PATH + "/Berth" + JAVA,
                source("Berth", "", "String label, @Filter(traversable = "
                    + "true) @Relationship(type = RelationshipType.MANY_TO_ONE, generate = RelationshipFeature.FIND) "
                    + "@Nullable Depot depot")));

        // Act
        final CompilationResult result = compiler().compile(paths, sources);

        // Assert
        assertThat(errorsOnProbes(result, paths)).isEmpty();
        assertThat(paths.readGenerated(PACKAGE_PATH + "/BerthFT" + JAVA)).contains("seedTraversalDataset")
            .contains(".name(\"Traversalmatch\")")
            .doesNotContain(".code(\"Traversalmatch\")");
    }

    private static ProcessorCompilation compiler() {

        return ProcessorCompilation.named(STACK_PROCESSOR, GenerateTestsProcessor.class.getName())
            .withOption(JooqTablesPackage.OPTION, TABLES_PACKAGE);
    }

    private static String source(final String name, final String persistence, final String components) {

        return "package test.model;\n"
            + "\n"
            + "import java.util.UUID;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Filter;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Relationship;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Unique;\n"
            + "\n"
            + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
            + "@GenerateTests\n"
            + "@GenerateStack\n"
            + "@Queryable(filterable = true, count = true)\n"
            + "@ExposeRest\n"
            + persistence
            + "\npublic record "
            + name
            + "(@Nullable UUID id, "
            + components
            + ") {}\n";
    }

    // The generated sources name framework runtime types this test does not put on the class path; only what the
    // processors report against the probes is the verdict on their declaration.
    private static List<String> errorsOnProbes(final CompilationResult result, final CompilationPaths paths) {

        return result.diagnostics()
            .stream()
            .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
            .filter(diagnostic -> diagnostic.getSource() == null
                || Path.of(diagnostic.getSource().toUri()).startsWith(paths.sourceDir()))
            .map(diagnostic -> diagnostic.getMessage(Locale.ROOT))
            .toList();
    }
}
