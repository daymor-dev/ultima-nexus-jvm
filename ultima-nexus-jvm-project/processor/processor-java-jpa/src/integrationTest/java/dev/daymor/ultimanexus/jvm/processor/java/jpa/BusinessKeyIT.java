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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for field-level {@code @BusinessKey}:
 * emission of Hibernate's {@code @NaturalId}, auto unique
 * constraints, {@code @NaturalIdCache}, and passthrough of
 * user-placed {@code @NaturalId}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BusinessKeyIT {

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model/";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Compiles sources with the JPA entity processor. */
    private static final ProcessorCompilation COMPILATION = ProcessorCompilation.of(JpaGenerateEntityProcessor.class);

    /** The @GenerateEntity marker line. */
    private static final String GEN_ENTITY = "@GenerateEntity\n";

    /** Common source-file prefix (package + core imports). */
    private static final String SOURCE_PREFIX = "package test.model;\n\n"
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n";

    /** Source header including @BusinessKey import. */
    private static final String BUSINESS_KEY_HEADER
        = SOURCE_PREFIX + "import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;\n\n" + GEN_ENTITY;

    /** The expected @NaturalId marker in generated code. */
    private static final String NATURAL_ID_MARKER = "@NaturalId";

    /** The expected @NaturalIdCache marker in generated code. */
    private static final String NATURAL_ID_CACHE_MARKER = "@NaturalIdCache";

    /** The expected @Column(unique = true) marker. */
    private static final String UNIQUE_TRUE_MARKER = "unique = true";

    @Test
    @DisplayName("Should emit @NaturalId and @Column(unique = true) for single @BusinessKey field")
    void shouldEmitNaturalIdAndUniqueForSingleBusinessKey(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source
            = BUSINESS_KEY_HEADER + "public record NaturalUser(@Nullable UUID id, @BusinessKey String email) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "NaturalUser" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "NaturalUserEntity" + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains(NATURAL_ID_MARKER);
        assertThat(content).contains("import org.hibernate.annotations.NaturalId");
        assertThat(content).contains(UNIQUE_TRUE_MARKER);
    }

    @Test
    @DisplayName("Should emit @NaturalIdCache on class when @BusinessKey(cached = true)")
    void shouldEmitNaturalIdCacheWhenCached(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = BUSINESS_KEY_HEADER
            + "public record CachedUser(@Nullable UUID id, @BusinessKey(cached = true) String email) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "CachedUser" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "CachedUserEntity" + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains(NATURAL_ID_CACHE_MARKER);
        assertThat(content).contains(NATURAL_ID_MARKER);
    }

    @Test
    @DisplayName("Should emit @UniqueConstraint (not @Column unique) for compound @BusinessKey")
    void shouldEmitCompoundUniqueConstraintForMultiFieldBusinessKey(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final String source = BUSINESS_KEY_HEADER
            + "public record TenantAccount(\n"
            + "    @Nullable UUID id,\n"
            + "    @BusinessKey String tenantId,\n"
            + "    @BusinessKey String email) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "TenantAccount" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "TenantAccountEntity" + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).contains(NATURAL_ID_MARKER);
        assertThat(content).contains("@UniqueConstraint");
        assertThat(content).contains("uk_tenant_account_naturalid");
        assertThat(content).doesNotContain(UNIQUE_TRUE_MARKER);
    }

    @Test
    @DisplayName("Should not emit @NaturalId when no @BusinessKey marker present")
    void shouldNotEmitNaturalIdWhenBusinessKeyAbsent(@TempDir final Path tempDir) throws IOException {

        // Arrange — plain record, no @BusinessKey anywhere
        final String source
            = SOURCE_PREFIX + GEN_ENTITY + "public record PlainUser(@Nullable UUID id, String name) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "PlainUser" + JAVA_EXT, source);

        // Act
        COMPILATION.compile(paths, sourceFile);

        // Assert
        final Path generated = paths.generatedDir().resolve(PACKAGE_PATH + "PlainUserEntity" + JAVA_EXT);
        assertThat(generated).exists();
        final String content = Files.readString(generated);
        assertThat(content).doesNotContain(NATURAL_ID_MARKER);
        assertThat(content).doesNotContain(NATURAL_ID_CACHE_MARKER);
    }
}
