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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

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
 * Integration tests proving that no generated test suite of an entity kept by Spring Data JDBC, jOOQ or R2DBC names
 * a JPA type, so the suites compile and start in an application with no JPA at all.
 *
 * <p>
 * Each test compiles, on one store, a parent, a child referencing it, a many-to-many owner, an entity creating no row,
 * a read-only entity and an entity served over the command line, messaging and GraphQL as well, with every query,
 * bulk and relationship surface switched on. It scans every generated suite part (functional, performance, controller
 * and repository integration tests, unit tests and test-data builders) and checks that the rows the application
 * cannot create are written through the store's own handle. The JPA probe is the control: the same scan finds the
 * entity manager there, so an empty result on the other stores is a verdict and not a blind scan.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateTestsStoreNeutralityIT {

    /** The package the entities are declared in. */
    private static final String PACKAGE_PATH = "test/model";

    /** The package the jOOQ code generator's {@code Tables} class lives in. */
    private static final String TABLES_PACKAGE = "test.model.jooq";

    /** The extension of a Java source. */
    private static final String JAVA = ".java";

    /** The text that names a JPA type, or the JPA bean, in a generated suite. */
    private static final List<String> JPA_MARKERS
        = List.of("jakarta.persistence", "org.hibernate", "EntityManager", "emf.", "(emf", "emf)", " emf;");

    /** The suffixes of a generated test-suite part. */
    private static final List<String> SUITE_SUFFIXES = List.of("FT", "IT", "PT", "Test", "TestDataBuilder");

    /** The stack processor, named: it lives in a module this one does not depend on. */
    private static final String STACK_PROCESSOR
        = "dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackProcessor";

    /** Every read and write a full stack serves. */
    private static final String FULL_STACK = "@GenerateStack\n";

    /** The opening of a stack serving the by-id and list reads, and the operations that follow. */
    private static final String READS
        = "@GenerateStack(operations = {CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, ";

    /** A stack serving reads only, so every seed goes straight to the store. */
    private static final String READ_ONLY_STACK = READS + "CrudOperation.COUNT, CrudOperation.AGGREGATE})\n";

    /** A stack that changes rows but creates none, so its write suites seed straight to the store too. */
    private static final String NO_CREATE_STACK
        = READS + "CrudOperation.UPDATE_BY_ID, CrudOperation.PATCH_BY_ID, CrudOperation.COUNT})\n";

    /** Every bulk operation. */
    private static final String EVERY_BULK = "@Bulk(operations = {BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, "
        + "BulkOperation.PATCH_ALL, BulkOperation.DELETE_ALL_BY_ID, BulkOperation.DELETE_ALL, "
        + "BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED, BulkOperation.DELETE_FILTERED})\n";

    /** The bulk operations of a stack that creates nothing. */
    private static final String NO_CREATE_BULK = "@Bulk(operations = {BulkOperation.UPDATE_ALL, "
        + "BulkOperation.PATCH_ALL, BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED})\n";

    /**
     * A nullness marker read by its simple name, as JSpecify's is: the probes compile without JSpecify on the class
     * path.
     */
    private static final String NULLABLE = "package test.model;\n\nimport java.lang.annotation.ElementType;\n"
        + "import java.lang.annotation.Target;\n\n@Target(ElementType.TYPE_USE)\npublic @interface Nullable {}\n";

    /** The nullable to-one reference to a depot. */
    private static final String DEPOT = "@Nullable Depot depot";

    /** The blocking REST transport. */
    private static final String REST = "@ExposeRest\n";

    /** Where the HATEOAS links suite the generator probes the class path for is declared. */
    private static final String HATEOAS_SUITE_PATH
        = "dev/daymor/ultimanexus/jvm/test/functional/spring/hateoas/FTHateoasLinksTest" + JAVA;

    /**
     * The HATEOAS links suite, declared so the generator sees HATEOAS on the class path and mixes in every
     * HATEOAS suite, the relationship-link one included.
     */
    private static final String HATEOAS_SUITE = "package dev.daymor.ultimanexus.jvm.test.functional.spring.hateoas;\n\n"
        + "public interface FTHateoasLinksTest {}\n";

    /** Every query surface. */
    private static final String QUERYABLE
        = "@Queryable(filterable = true, count = true, aggregate = true, hateoas = true)\n";

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
        "Spring Data JDBC|@PersistJdbc|@ExposeRest|jdbcTemplate.insert(",
        "jOOQ|@PersistJooq|@ExposeRest|dsl.insertInto(Tables.TALLY)",
        "R2DBC|@PersistR2dbc|@ExposeReactiveRest|r2dbcTemplate.insert(",
        "tenant-scoped Spring Data JDBC|@TenantScoped @PersistJdbc|@ExposeRest"
            + "|JdbcTenancy.of(tenantContext).confine(jdbcTemplate).insert(",
        "tenant-scoped jOOQ|@TenantScoped @PersistJooq|@ExposeRest|.set(Tables.TALLY.TENANT_ID, testTenant())"
    })
    @DisplayName("No generated suite of a non-JPA entity names a JPA type")
    void shouldNameNoJpaTypeWhenEntityIsNotKeptByJpa(
        final String store, final String persistence, final String transport, final String storeWrite,
        @TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = writeProbes(paths, persistence + "\n", transport + "\n");

        // Act
        final List<String> errors = errorsOnProbes(compiler().compile(paths, sources), paths);

        // Assert
        assertThat(errors).as("the probes are valid on %s", store).isEmpty();
        final List<Path> suites = suites(paths);
        assertThat(suites).as("the probes generate suites on %s", store)
            .extracting(suite -> suite.getFileName().toString())
            .contains("TallyFT.java", "CrateFT.java", "HubFT.java", "ParcelFT.java");

        if (REST.strip().equals(transport)) {

            assertThat(suites).as("the other transports' suites on %s", store)
                .extracting(suite -> suite.getFileName().toString())
                .contains("NoteCliFT.java", "NoteMessagingFT.java", "NoteGraphQlFT.java");
        }
        assertThat(jpaReferences(suites)).as("JPA references in the generated suites on %s", store).isEmpty();
        assertThat(Files.readString(paths.generated(PACKAGE_PATH + "/TallyFT" + JAVA)))
            .as("the rows of an entity creating none are written through the store on %s", store)
            .contains(storeWrite);
    }

    @Test
    @DisplayName("The scan finds the entity manager in the suites of a JPA entity")
    void shouldFindEntityManagerWhenEntityIsKeptByJpa(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = writeProbes(paths, "", REST);

        // Act
        compiler().compile(paths, sources);

        // Assert
        assertThat(jpaReferences(suites(paths))).isNotEmpty();
    }

    private static ProcessorCompilation compiler() {

        return ProcessorCompilation.named(STACK_PROCESSOR, GenerateTestsProcessor.class.getName())
            .withOption(JooqTablesPackage.OPTION, TABLES_PACKAGE);
    }

    private static
        List<Path> writeProbes(final CompilationPaths paths, final String persistence, final String transport)
            throws IOException {

        final String store = persistence + transport;
        final List<Path> sources = new ArrayList<>();

        if (REST.equals(transport)) {

            sources.add(paths.writeSource(PACKAGE_PATH + "/Note" + JAVA, source("Note",
                FULL_STACK + persistence + REST + "@ExposeCli(command = \"note\")\n@ExposeMessaging\n@ExposeGraphQl\n",
                "String label")));
        }
        sources.add(paths.writeSource(PACKAGE_PATH + "/Nullable" + JAVA, NULLABLE));
        sources.add(paths.writeSource(HATEOAS_SUITE_PATH, HATEOAS_SUITE));
        sources.add(paths.writeSource(PACKAGE_PATH + "/Berth" + JAVA,
            source("Berth", FULL_STACK + QUERYABLE + store,
                "String label, @Relationship(type = RelationshipType.MANY_TO_ONE, generate = RelationshipFeature.FIND) "
                    + DEPOT)));
        sources.add(paths.writeSource(PACKAGE_PATH + "/Fleet" + JAVA, source("Fleet", FULL_STACK + QUERYABLE + store,
            "String label, @Relationship(type = RelationshipType.MANY_TO_MANY, patchable = true) Set<Depot> depots")));
        sources.add(paths.writeSource(PACKAGE_PATH + "/Depot" + JAVA, source("Depot", FULL_STACK + QUERYABLE + store,
            "@Unique String code, @Searchable String name, @Aggregatable int headcount")));
        sources.add(paths.writeSource(PACKAGE_PATH + "/Parcel" + JAVA,
            source("Parcel", FULL_STACK + QUERYABLE + EVERY_BULK + store,
                "String label, @Aggregatable long weight, "
                    + "@Relationship(type = RelationshipType.MANY_TO_ONE, generate = RelationshipFeature.SUB_RESOURCE) "
                    + DEPOT)));
        sources.add(paths.writeSource(PACKAGE_PATH + "/Tally" + JAVA,
            source("Tally", READ_ONLY_STACK + QUERYABLE + store, "String label, @Aggregatable int total")));
        sources.add(paths.writeSource(PACKAGE_PATH + "/Crate" + JAVA,
            source("Crate", NO_CREATE_STACK + QUERYABLE + NO_CREATE_BULK + store,
                "String label, @Searchable String note, @Aggregatable int total")));
        sources.add(paths.writeSource(PACKAGE_PATH + "/Hub" + JAVA, source("Hub", FULL_STACK + store,
            "String label, @Relationship(type = RelationshipType.MANY_TO_MANY, generate = {RelationshipFeature.LINK, "
                + "RelationshipFeature.FIND, RelationshipFeature.COUNT}) Set<Depot> depots")));
        return sources;
    }

    private static String source(final String name, final String annotations, final String components) {

        return "package test.model;\n"
            + "\n"
            + "import java.util.Set;\n"
            + "import java.util.UUID;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Aggregatable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Bulk;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.ExposeCli;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.ExposeGraphQl;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Relationship;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Searchable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Unique;\n"
            + "\n"
            + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
            + "@GenerateTests\n"
            + annotations
            + "public record "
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

    private static List<Path> suites(final CompilationPaths paths) throws IOException {

        try (Stream<Path> files = Files.walk(paths.generatedDir())) {

            return files.filter(Files::isRegularFile).filter(GenerateTestsStoreNeutralityIT::isSuitePart).toList();
        }
    }

    private static boolean isSuitePart(final Path file) {

        final String name = file.getFileName().toString();

        if (!name.endsWith(JAVA)) {

            return false;
        }
        final String type = name.substring(0, name.length() - JAVA.length());
        return SUITE_SUFFIXES.stream().anyMatch(type::endsWith);
    }

    private static List<String> jpaReferences(final List<Path> suites) throws IOException {

        final List<String> references = new ArrayList<>();

        for (final Path suite: suites) {

            final List<String> lines = Files.readAllLines(suite);

            for (int index = 0; index < lines.size(); index++) {

                final String line = lines.get(index);

                if (JPA_MARKERS.stream().anyMatch(line::contains)) {

                    references.add(suite.getFileName() + ":" + (index + 1) + ": " + line.strip());
                }
            }
        }
        return references;
    }
}
