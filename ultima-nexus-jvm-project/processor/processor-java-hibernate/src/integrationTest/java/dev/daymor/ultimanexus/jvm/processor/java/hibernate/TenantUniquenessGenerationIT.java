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

package dev.daymor.ultimanexus.jvm.processor.java.hibernate;

import java.io.IOException;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationResult;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.JpaGenerateEntityProcessor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies, with the real compiler and this module's extension on the processor path, where the generated entity of a
 * tenant-scoped type declares its uniques.
 *
 * <p>
 * Hibernate creates a schema from the mapping alone, so the mapping must say what the generated migration says: under
 * row-level tenancy a business key, a {@code @Unique} field and a unique index are unique within their tenant, and none
 * of them is a column-level unique or a Hibernate natural id, both of which Hibernate makes unique across the whole
 * table. A schema-per-tenant entity keeps its uniques as declared, and a cached business key, which only a natural id
 * can serve, is refused on a row-level tenant-scoped entity.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantUniquenessGenerationIT {

    /** Compiles sources with the entity processor in processor-only mode. */
    private static final ProcessorCompilation COMPILATION = ProcessorCompilation.of(JpaGenerateEntityProcessor.class);

    /** The package path of every source. */
    private static final String PACKAGE_PATH = "test/model/";

    /** The generated entity. */
    private static final String ENTITY_FILE = PACKAGE_PATH + "VoucherEntity.java";

    /** The source of a tenant-scoped voucher, with the strategy and the key's cache flag left open. */
    private static final String VOUCHER_SOURCE = "package test.model;\n\n"
        + "import java.util.UUID;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Indexed;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Unique;\n\n"
        + "@GenerateEntity\n"
        + "@TenantScoped(strategy = \"%s\")\n"
        + "public record Voucher(UUID id, @BusinessKey(cached = %s) String code, @Unique String email,\n"
        + "    @Indexed(unique = true) String slug) {}\n";

    /** The row-level strategy. */
    private static final String ROW_LEVEL = "ROW_LEVEL";

    /** Hibernate's natural-id annotation as the generated source names it. */
    private static final String NATURAL_ID = "@NaturalId";

    @Test
    void shouldDeclareEveryUniquePerTenantWhenRowLevelScoped(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        compile(paths, ROW_LEVEL, false);

        // Assert
        final String entity = paths.readGenerated(ENTITY_FILE);
        assertThat(entity).contains("@TenantId")
            .contains("columnNames = {\"tenantId\", \"email\"}")
            .contains("columnNames = {\"tenantId\", \"code\"}")
            .contains("columnList = \"tenantId, slug\"")
            .doesNotContain("unique = true\n")
            .doesNotContain(NATURAL_ID);
    }

    @Test
    void shouldKeepEveryUniqueAsDeclaredWhenTenantsHaveTheirOwnSchema(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        compile(paths, "SCHEMA", true);

        // Assert
        final String entity = paths.readGenerated(ENTITY_FILE);
        assertThat(entity).contains("columnNames = \"email\"")
            .contains("columnList = \"slug\"")
            .contains(NATURAL_ID)
            .contains("@NaturalIdCache")
            .doesNotContain("tenantId");
    }

    @Test
    void shouldRefuseCachedBusinessKeyWhenRowLevelScoped(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        final CompilationResult result = compile(paths, ROW_LEVEL, true);

        // Assert
        assertThat(result.errors()).singleElement()
            .satisfies(error -> assertThat(error).contains("@BusinessKey(cached = true)").contains("@TenantScoped"));
        assertThat(paths.generated(ENTITY_FILE)).doesNotExist();
    }

    private static CompilationResult compile(final CompilationPaths paths, final String strategy, final boolean cached)
        throws IOException {

        final Path source
            = paths.writeSource(PACKAGE_PATH + "Voucher.java", VOUCHER_SOURCE.formatted(strategy, cached));
        return COMPILATION.compile(paths, source);
    }
}
