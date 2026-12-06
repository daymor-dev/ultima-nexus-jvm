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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral {@code @Persistence} reader.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourcePersistenceConfigReaderTest {

    /** The fully qualified name of the annotation under test. */
    private static final String PERSISTENCE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Persistence";

    /** The qualified name of the type used by the probes. */
    private static final String VOUCHER_FQN = "com.example.Voucher";

    /** The attribute holding the secondary-table references. */
    private static final String SECONDARY_TABLES_ATTR = "secondaryTables";

    /** The qualified name of the secondary-table reference annotation. */
    private static final String SECONDARY_TABLE_REF_FQN = "dev.daymor.ultimanexus.jvm.annotation.SecondaryTableRef";

    /** The attribute naming the primary-key join column. */
    private static final String PK_JOIN_COLUMN_ATTR = "pkJoinColumn";

    /** The qualified name of the annotation routing a field to a secondary table. */
    private static final String IN_SECONDARY_TABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.InSecondaryTable";

    /** The field the routing probes route to a secondary table. */
    private static final String TERMS = "terms";

    /** The secondary table the routing probes declare. */
    private static final String DETAIL_TABLE = "voucher_detail";

    /** The type of the probes' text properties. */
    private static final String STRING_TYPE = "java.lang.String";

    /** The join column the secondary-table probes write. */
    private static final String JOIN_COLUMN = "voucher_id";

    private static FakeSourceType voucher() {

        return FakeSourceType.of(VOUCHER_FQN, SourceShape.RECORD, List.of("id"), List.of());
    }

    @Test
    @DisplayName("Should return the empty config when the annotation is absent")
    void shouldReturnEmptyConfigWhenAnnotationAbsent() {

        // Arrange
        final FakeSourceType type = voucher();

        // Act
        final PersistenceConfig result = SourcePersistenceConfigReader.read(type);

        // Assert
        assertThat(result).isEqualTo(PersistenceConfig.EMPTY);
    }

    @Test
    @DisplayName("Should read every declared flag")
    void shouldReadEveryDeclaredFlag() {

        // Arrange
        final FakeSourceType type = voucher().withAnnotation(FakeSourceAnnotation.of(PERSISTENCE_FQN)
            .with("immutable", true)
            .with("dynamicInsert", true)
            .with("dynamicUpdate", true)
            .with("restorable", true));

        // Act
        final PersistenceConfig result = SourcePersistenceConfigReader.read(type);

        // Assert
        assertThat(result.immutable()).isTrue();
        assertThat(result.dynamicInsert()).isTrue();
        assertThat(result.dynamicUpdate()).isTrue();
        assertThat(result.restorable()).isTrue();
    }

    @Test
    @DisplayName("Should default every unwritten flag to false")
    void shouldDefaultUnwrittenFlagsToFalse() {

        // Arrange
        final FakeSourceType type = voucher().withAnnotation(FakeSourceAnnotation.of(PERSISTENCE_FQN));

        // Act
        final PersistenceConfig result = SourcePersistenceConfigReader.read(type);

        // Assert
        assertThat(result.immutable()).isFalse();
        assertThat(result.restorable()).isFalse();
        assertThat(result.secondaryTables()).isEmpty();
    }

    @Test
    @DisplayName("Should skip a secondary table declared without a name")
    void shouldSkipSecondaryTableWithoutName() {

        // Arrange
        final FakeSourceType type = voucher().withAnnotation(FakeSourceAnnotation.of(PERSISTENCE_FQN)
            .with(SECONDARY_TABLES_ATTR,
                List.of(FakeSourceAnnotation.of(SECONDARY_TABLE_REF_FQN).with(PK_JOIN_COLUMN_ATTR, JOIN_COLUMN))));

        // Act
        final PersistenceConfig result = SourcePersistenceConfigReader.read(type);

        // Assert
        assertThat(result.secondaryTables()).isEmpty();
    }

    @Test
    @DisplayName("Should read a named secondary table with its join column")
    void shouldReadNamedSecondaryTable() {

        // Arrange
        final String tableName = DETAIL_TABLE;
        final FakeSourceType type = voucher().withAnnotation(FakeSourceAnnotation.of(PERSISTENCE_FQN)
            .with(SECONDARY_TABLES_ATTR,
                List.of(FakeSourceAnnotation.of(SECONDARY_TABLE_REF_FQN)
                    .with("name", tableName)
                    .with(PK_JOIN_COLUMN_ATTR, JOIN_COLUMN))));

        // Act
        final PersistenceConfig result = SourcePersistenceConfigReader.read(type);

        // Assert
        assertThat(result.secondaryTables()).hasSize(1);
        assertThat(result.secondaryTables().getFirst().name()).isEqualTo(tableName);
        assertThat(result.secondaryTables().getFirst().pkJoinColumn()).isEqualTo(JOIN_COLUMN);
    }

    @Test
    @DisplayName("Should report an error when a restorable entity is not soft-deleted")
    void shouldReportErrorWhenRestorableWithoutSoftDelete() {

        // Arrange
        final FakeSourceType type = voucher();
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final PersistenceConfig config = new PersistenceConfig(false, false, false, List.of(), List.of(), true);

        // Act
        SourcePersistenceConfigReader.validate(config, PersistenceFlags.NONE, type, environment);

        // Assert
        assertThat(environment.recorded().errors()).hasSize(1);
    }

    @Test
    @DisplayName("Should stay silent when a restorable entity is soft-deleted")
    void shouldStaySilentWhenRestorableAndSoftDeleted() {

        // Arrange
        final FakeSourceType type = voucher();
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final PersistenceConfig config = new PersistenceConfig(false, false, false, List.of(), List.of(), true);

        // Act
        SourcePersistenceConfigReader.validate(config,
            new PersistenceFlags(false, false, true, TenantScope.NONE, OwnershipConfig.none()), type, environment);

        // Assert
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should report every field routed to a secondary table the entity does not declare")
    void shouldReportErrorWhenFieldIsRoutedToUndeclaredSecondaryTable() {

        // Arrange
        final FakeSourceType type = FakeSourceType.withProperties(VOUCHER_FQN, SourceShape.RECORD,
            List.of(FakeSourceProperty.of("id", STRING_TYPE), routedTo(TERMS, "voucher_details"),
                routedTo("notes", DETAIL_TABLE)),
            List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final PersistenceConfig config = new PersistenceConfig(false, false, false, List.of(),
            List.of(new PersistenceConfig.SecondaryTableDefinition(DETAIL_TABLE, JOIN_COLUMN)), false);

        // Act
        SourcePersistenceConfigReader.validate(config, PersistenceFlags.NONE, type, environment);

        // Assert
        assertThat(environment.recorded().errors()).containsExactly(
            "@InSecondaryTable(\"voucher_details\") on field 'terms' of Voucher names a table the entity does not "
                + "declare as a secondary table (declared secondary tables: voucher_detail). Declare it with "
                + "@Persistence(secondaryTables = @SecondaryTableRef(name = \"voucher_details\")), or route the field "
                + "to one of the declared tables.");
    }

    @Test
    @DisplayName("Should name no declared table when the entity declares no secondary table")
    void shouldReportNoDeclaredTableWhenEntityDeclaresNone() {

        // Arrange
        final FakeSourceType type = FakeSourceType.withProperties(VOUCHER_FQN, SourceShape.RECORD,
            List.of(routedTo(TERMS, DETAIL_TABLE)), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        SourcePersistenceConfigReader.validate(PersistenceConfig.EMPTY, PersistenceFlags.NONE, type, environment);

        // Assert
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("(declared secondary tables: none)", "field 'terms'", "\"" + DETAIL_TABLE + "\"");
    }

    private static FakeSourceProperty routedTo(final String field, final String table) {

        return FakeSourceProperty.of(field, STRING_TYPE)
            .withAnnotation(FakeSourceAnnotation.of(IN_SECONDARY_TABLE_FQN).with("value", table));
    }
}
