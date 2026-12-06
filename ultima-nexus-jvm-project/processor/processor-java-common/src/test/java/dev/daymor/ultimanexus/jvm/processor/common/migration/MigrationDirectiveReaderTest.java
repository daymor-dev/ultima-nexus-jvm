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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MigrationDirectiveReader} covering the
 * {@code @GenerateMigration} members and the absent-annotation default.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationDirectiveReaderTest {

    /** The annotation the reader looks for. */
    private static final String GENERATE_MIGRATION = "dev.daymor.ultimanexus.jvm.annotation.GenerateMigration";

    /** An unrelated annotation, to prove the reader ignores it. */
    private static final String OTHER = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The {@code provider} attribute name. */
    private static final String PROVIDER = "provider";

    /** A schema name used in the multi-member case. */
    private static final String SCHEMA = "billing";

    /** A table option used in the multi-member case. */
    private static final String TABLE_OPTION = "WITH (fillfactor=70)";

    @Test
    void shouldReturnDefaultsWhenNoGenerateMigrationPresent() {

        // Arrange
        final SourceType type = typeCarrying(FakeSourceAnnotation.of(OTHER));

        // Act
        final MigrationDirective directive = MigrationDirectiveReader.resolve(type);

        // Assert
        assertThat(directive.enabled()).isTrue();
        assertThat(directive.provider()).isNull();
        assertThat(directive.version()).isEmpty();
        assertThat(directive.schema()).isEmpty();
        assertThat(directive.tableOptions()).isEmpty();
    }

    @Test
    void shouldReadDisabledWhenEnabledFalse() {

        // Arrange
        final SourceType type
            = typeCarrying(FakeSourceAnnotation.of(GENERATE_MIGRATION).with("enabled", Boolean.FALSE));

        // Act
        final MigrationDirective directive = MigrationDirectiveReader.resolve(type);

        // Assert
        assertThat(directive.enabled()).isFalse();
    }

    @Test
    void shouldInheritBuildProviderWhenProviderIsDefault() {

        // Arrange
        final SourceType type = typeCarrying(FakeSourceAnnotation.of(GENERATE_MIGRATION).with(PROVIDER, "DEFAULT"));

        // Act
        final MigrationDirective directive = MigrationDirectiveReader.resolve(type);

        // Assert
        assertThat(directive.provider()).isNull();
    }

    @Test
    void shouldInheritBuildProviderWhenProviderIsQualifiedDefault() {

        // Arrange
        final SourceType type = typeCarrying(
            FakeSourceAnnotation.of(GENERATE_MIGRATION).with(PROVIDER, "GenerateMigration.Provider.DEFAULT"));

        // Act
        final MigrationDirective directive = MigrationDirectiveReader.resolve(type);

        // Assert
        assertThat(directive.provider()).isNull();
    }

    @Test
    void shouldReadLiquibaseProviderOverride() {

        // Arrange
        final SourceType type = typeCarrying(
            FakeSourceAnnotation.of(GENERATE_MIGRATION).with(PROVIDER, "GenerateMigration.Provider.LIQUIBASE"));

        // Act
        final MigrationDirective directive = MigrationDirectiveReader.resolve(type);

        // Assert
        assertThat(directive.provider()).isEqualTo(MigrationProvider.LIQUIBASE);
    }

    @Test
    void shouldReadFlywayProviderOverride() {

        // Arrange
        final SourceType type = typeCarrying(FakeSourceAnnotation.of(GENERATE_MIGRATION).with(PROVIDER, "FLYWAY"));

        // Act
        final MigrationDirective directive = MigrationDirectiveReader.resolve(type);

        // Assert
        assertThat(directive.provider()).isEqualTo(MigrationProvider.FLYWAY);
    }

    @Test
    void shouldReadVersionAndSchemaAndTableOptions() {

        // Arrange
        final SourceType type = typeCarrying(FakeSourceAnnotation.of(GENERATE_MIGRATION)
            .with("version", "010")
            .with("schema", SCHEMA)
            .with("tableOptions", List.of(TABLE_OPTION)));

        // Act
        final MigrationDirective directive = MigrationDirectiveReader.resolve(type);

        // Assert
        assertThat(directive.version()).isEqualTo("010");
        assertThat(directive.schema()).isEqualTo(SCHEMA);
        assertThat(directive.tableOptions()).containsExactly(TABLE_OPTION);
    }

    private static SourceType typeCarrying(final FakeSourceAnnotation annotation) {

        return FakeSourceType.of("com.example.Invoice", SourceShape.RECORD, List.of(), List.of())
            .withAnnotation(annotation);
    }
}
