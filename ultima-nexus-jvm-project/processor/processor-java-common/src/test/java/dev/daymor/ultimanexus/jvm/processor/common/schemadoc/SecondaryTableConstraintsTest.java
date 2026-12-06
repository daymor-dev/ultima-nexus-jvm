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

package dev.daymor.ultimanexus.jvm.processor.common.schemadoc;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SecondaryTableConstraints#unplaceable(EntityMetadata)}: the unique constraints and indexes no
 * single
 * table can hold once the entity's fields are split across its owner and secondary tables.
 *
 * <p>
 * A constraint or index belongs to one table. Under row-level tenancy every unique leads with the tenant column, which
 * only the owner table has, so a unique on a field moved to a secondary table would span two tables and the generated
 * migration and mapping would name a column the table does not have. Each such declaration is refused at compile time.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecondaryTableConstraintsTest {

    /** The entity. */
    private static final String EMPLOYEE = "Employee";

    /** The entity's package. */
    private static final String PACKAGE_NAME = "com.example";

    /** The owner table. */
    private static final String OWNER_TABLE = "employees";

    /** The columns a unique on the routed field spans under row-level tenancy. */
    private static final String TENANT_LED_BADGE = "(tenantId, badge)";

    /** The annotation a tenant refusal names. */
    private static final String TENANT_SCOPED = "@TenantScoped";

    /** A unique index on the routed field. */
    private static final String BADGE_INDEX = "ux_badge";

    /** A unique constraint spanning both tables. */
    private static final String NAME_BADGE_UNIQUE = "uk_name_badge";

    /** An index spanning both tables. */
    private static final String NAME_BADGE_INDEX = "idx_name_badge";

    /** The identifier type. */
    private static final ClassName UUID = ClassName.get("java.util", "UUID");

    /** The secondary table the routed field is stored in. */
    private static final String DETAILS = "employee_details";

    /** The field moved to the secondary table. */
    private static final String BADGE = "badge";

    /** A field kept in the owner table. */
    private static final String NAME = "name";

    /** The row-level tenant scope. */
    private static final TenantScope ROW_LEVEL = TenantScope.of(true, TenantStrategyKind.ROW_LEVEL);

    @Test
    void shouldRefuseUniqueOnSecondaryTableFieldWhenRowLevelScoped() {

        // Arrange
        final EntityMetadata metadata = metadata(ROW_LEVEL,
            List.of(new PersistenceConfig.UniqueConstraintDefinition("", List.of(BADGE))), List.of());

        // Act
        final List<String> refusals = SecondaryTableConstraints.unplaceable(metadata);

        // Assert
        assertThat(refusals).singleElement()
            .asString()
            .contains(EMPLOYEE, TENANT_LED_BADGE, OWNER_TABLE, DETAILS, TENANT_SCOPED, "@InSecondaryTable", "SCHEMA");
    }

    @Test
    void shouldRefuseUniqueIndexOnSecondaryTableFieldWhenRowLevelScoped() {

        // Arrange
        final EntityMetadata metadata = metadata(ROW_LEVEL, List.of(),
            List.of(new PersistenceConfig.IndexDefinition(BADGE_INDEX, List.of(BADGE), true, "")));

        // Act
        final List<String> refusals = SecondaryTableConstraints.unplaceable(metadata);

        // Assert
        assertThat(refusals).singleElement().asString().contains(BADGE_INDEX, TENANT_LED_BADGE, DETAILS);
    }

    @Test
    void shouldPlaceUniqueOnSecondaryTableFieldWhenNotTenantScoped() {

        // Arrange
        final EntityMetadata metadata
            = metadata(TenantScope.NONE, List.of(new PersistenceConfig.UniqueConstraintDefinition("", List.of(BADGE))),
                List.of(new PersistenceConfig.IndexDefinition(BADGE_INDEX, List.of(BADGE), true, "")));

        // Act / Assert
        assertThat(SecondaryTableConstraints.unplaceable(metadata)).isEmpty();
    }

    @Test
    void shouldPlaceUniqueOnSecondaryTableFieldWhenTenantsHaveTheirOwnSchema() {

        // Arrange
        final EntityMetadata metadata = metadata(TenantScope.of(true, TenantStrategyKind.SCHEMA),
            List.of(new PersistenceConfig.UniqueConstraintDefinition("", List.of(BADGE))), List.of());

        // Act / Assert
        assertThat(SecondaryTableConstraints.unplaceable(metadata)).isEmpty();
    }

    @Test
    void shouldPlaceUniqueOnAnOwnerTableFieldAndNonUniqueIndexWhenRowLevelScoped() {

        // Arrange
        final EntityMetadata metadata
            = metadata(ROW_LEVEL, List.of(new PersistenceConfig.UniqueConstraintDefinition("", List.of(NAME))),
                List.of(new PersistenceConfig.IndexDefinition("idx_badge", List.of(BADGE), false, "")));

        // Act / Assert
        assertThat(SecondaryTableConstraints.unplaceable(metadata)).isEmpty();
    }

    @Test
    void shouldRefuseConstraintSpanningTheOwnerAndSecondaryTable() {

        // Arrange
        final EntityMetadata metadata = metadata(TenantScope.NONE,
            List.of(new PersistenceConfig.UniqueConstraintDefinition(NAME_BADGE_UNIQUE, List.of(NAME, BADGE))),
            List.of(new PersistenceConfig.IndexDefinition(NAME_BADGE_INDEX, List.of(NAME, BADGE), false, "")));

        // Act
        final List<String> refusals = SecondaryTableConstraints.unplaceable(metadata);

        // Assert
        assertThat(refusals).hasSize(2)
            .anySatisfy(refusal -> assertThat(refusal).contains(NAME_BADGE_UNIQUE, "(name, badge)", DETAILS))
            .anySatisfy(refusal -> assertThat(refusal).contains(NAME_BADGE_INDEX))
            .noneSatisfy(refusal -> assertThat(refusal).contains(TENANT_SCOPED));
    }

    private static EntityMetadata metadata(
        final TenantScope scope, final List<PersistenceConfig.UniqueConstraintDefinition> uniques,
        final List<PersistenceConfig.IndexDefinition> indexes) {

        final List<PropertyDescriptor> properties = List.of(EntityMetadataFixtures.scalarString(NAME),
            EntityMetadataFixtures.inSecondaryTable(BADGE, DETAILS));
        final PersistenceConfig config = new PersistenceConfig(false, false, false, List.of(),
            List.of(new PersistenceConfig.SecondaryTableDefinition(DETAILS, "employee_id")), false)
            .withUniqueConstraints(uniques)
            .withIndexes(indexes);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, EMPLOYEE, ClassName.get(PACKAGE_NAME, EMPLOYEE),
                ClassName.get(PACKAGE_NAME, "EmployeeEntity"))
            .idTypeInfo(UUID, UUID)
            .api(CrudOperationSet.all(), "/employees")
            .persistence(OWNER_TABLE, SourceKind.RECORD,
                new PersistenceFlags(false, false, false, scope, OwnershipConfig.none()),
                new InheritanceInfo("NONE", "DTYPE", ""), config)
            .propertyCatalog(properties, List.of())
            .build();
    }
}
