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
import java.util.function.Function;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Unit tests for {@link SchemaModelFactory} verifying primary-key,
 * scalar, relationship, and foreign-key column derivation from
 * {@link EntityMetadata}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SchemaModelFactoryTest {

    /** The property every row-level tenant-scoped table keeps its tenant in. */
    private static final String TENANT_PROPERTY = "tenantId";

    /** The embedded member's name on the owning entity. */
    private static final String HOLDER_FIELD = "calibration";

    /** The generated embeddable's simple name. */
    private static final String HOLDER_TYPE = "Calibration";

    /** One column the embeddable contributes. */
    private static final String SCALE_COLUMN = "scale";

    /** Another column the embeddable contributes. */
    private static final String ZERO_POINT_COLUMN = "zeroPoint";

    /** The named constraint asserted on. */
    private static final String UK_COMPANY_NAME = "uk_company_name";

    /** The named index asserted on. */
    private static final String IDX_COMPANY_NAME = "idx_company_name";

    /** A second indexed field, indexed without uniqueness. */
    private static final String SLUG_FIELD = "slug";

    /** The named non-unique index asserted on. */
    private static final String IDX_COMPANY_SLUG = "idx_company_slug";

    /** The foreign-key column referencing a company. */
    private static final String COMPANY_FK = "company_id";

    /** The column a multi-word to-one reference is stored in. */
    private static final String COVER_ART_FK = "cover_art_id";

    /** SQL type for UUID identifiers. */
    private static final String UUID = "uuid";

    /** SQL type for 64-bit integers. */
    private static final String BIGINT = "bigint";

    /** Resolver returning a fixed uuid id type for any target. */
    private static final Function<String, String> UUID_RESOLVER = target -> UUID;

    private static EntityMetadata company() {

        return EntityMetadataFixtures.metadata(EntityMetadataFixtures.COMPANY,
            List.of(EntityMetadataFixtures.scalarString(EntityMetadataFixtures.NAME_FIELD)));
    }

    private static EntityMetadata department() {

        return EntityMetadataFixtures.metadata(EntityMetadataFixtures.DEPARTMENT, List.of(EntityMetadataFixtures
            .nullableManyToOne(EntityMetadataFixtures.COMPANY_FIELD, EntityMetadataFixtures.COMPANY)));
    }

    @Test
    void shouldEmitPrimaryKeyColumnFromIdType() {

        // Arrange, Act
        final SchemaModel model = SchemaModelFactory.from(company(), UUID_RESOLVER);

        // Assert
        assertThat(model.columns()).first().satisfies(column -> {

            assertThat(column.name()).isEqualTo("id");
            assertThat(column.sqlType()).isEqualTo(UUID);
            assertThat(column.primaryKey()).isTrue();
        });
    }

    @Test
    void shouldEmitScalarColumn() {

        // Arrange, Act
        final SchemaModel model = SchemaModelFactory.from(company(), UUID_RESOLVER);

        // Assert
        assertThat(model.columns()).anySatisfy(column -> {

            assertThat(column.name()).isEqualTo(EntityMetadataFixtures.NAME_FIELD);
            assertThat(column.sqlType()).isEqualTo("varchar");
        });
    }

    @Test
    void shouldEmitForeignKeyColumnForToOneRelationship() {

        // Arrange, Act
        final SchemaModel model = SchemaModelFactory.from(department(), UUID_RESOLVER);

        // Assert
        assertThat(model.columns()).anySatisfy(column -> {

            assertThat(column.name()).isEqualTo(COMPANY_FK);
            assertThat(column.foreignKey()).isTrue();
        });
    }

    @Test
    void shouldSnakeCaseMultiWordForeignKeyTheWayEveryBackendReadsIt() {

        // Arrange — lower-casing alone would give "coverart_id", a column no backend asks for
        final EntityMetadata track = EntityMetadataFixtures.metadata("Track",
            List.of(EntityMetadataFixtures.nullableManyToOne("coverArt", "Artwork")));

        // Act
        final SchemaModel model = SchemaModelFactory.from(track, UUID_RESOLVER);

        // Assert
        assertThat(model.columns()).extracting(SchemaModel.Column::name)
            .contains(COVER_ART_FK)
            .doesNotContain("coverart_id");
        assertThat(model.relationships()).singleElement()
            .satisfies(relationship -> assertThat(relationship.column()).isEqualTo(COVER_ART_FK));
    }

    @Test
    void shouldEmitRelationshipEdgeForToOneRelationship() {

        // Arrange, Act
        final SchemaModel model = SchemaModelFactory.from(department(), UUID_RESOLVER);

        // Assert
        assertThat(model.relationships()).singleElement().satisfies(relationship -> {

            assertThat(relationship.fieldName()).isEqualTo(EntityMetadataFixtures.COMPANY_FIELD);
            assertThat(relationship.targetEntity()).isEqualTo(EntityMetadataFixtures.COMPANY);
            assertThat(relationship.cardinality()).isEqualTo(SchemaModel.Cardinality.MANY_TO_ONE);
        });
    }

    @Test
    void shouldResolveForeignKeyTypeFromTargetIdResolver() {

        // Arrange, Act — target resolves to bigint
        final SchemaModel model = SchemaModelFactory.from(department(), target -> BIGINT);

        // Assert
        assertThat(model.columns()).anySatisfy(column -> {

            assertThat(column.name()).isEqualTo(COMPANY_FK);
            assertThat(column.sqlType()).isEqualTo(BIGINT);
        });
    }

    @Test
    void shouldCarryDeclaredUniqueConstraintIntoModel() {

        // Arrange
        final EntityMetadata metadata
            = EntityMetadataFixtures.metadataWithUniqueConstraints(EntityMetadataFixtures.COMPANY,
                List.of(EntityMetadataFixtures.scalarString(EntityMetadataFixtures.NAME_FIELD)),
                List.of(new PersistenceConfig.UniqueConstraintDefinition(UK_COMPANY_NAME,
                    List.of(EntityMetadataFixtures.NAME_FIELD))));

        // Act
        final SchemaModel model = SchemaModelFactory.from(metadata, target -> null);

        // Assert
        assertThat(model.uniqueConstraints()).singleElement().satisfies(constraint -> {

            assertThat(constraint.name()).isEqualTo(UK_COMPANY_NAME);
            assertThat(constraint.columns()).containsExactly(EntityMetadataFixtures.NAME_FIELD);
        });
    }

    @Test
    void shouldMakeEveryUniqueConstraintPerTenantWhenEntityIsTenantScopedRowLevel() {

        // Rows of different tenants share one table: a constraint over the value alone would refuse a second
        // tenant's equal value and tell it the value is taken elsewhere.
        final EntityMetadata metadata
            = EntityMetadataFixtures.metadataWithUniqueConstraints(EntityMetadataFixtures.COMPANY,
                List.of(EntityMetadataFixtures.scalarString(EntityMetadataFixtures.NAME_FIELD)),
                List.of(new PersistenceConfig.UniqueConstraintDefinition(UK_COMPANY_NAME,
                    List.of(EntityMetadataFixtures.NAME_FIELD))),
                tenantScoped(TenantStrategyKind.ROW_LEVEL));

        final SchemaModel model = SchemaModelFactory.from(metadata, target -> null);

        assertThat(model.uniqueConstraints()).singleElement().satisfies(constraint -> {

            assertThat(constraint.name()).isEqualTo(UK_COMPANY_NAME);
            assertThat(constraint.columns()).containsExactly(TENANT_PROPERTY, EntityMetadataFixtures.NAME_FIELD);
        });
    }

    @Test
    void shouldNotRepeatTheTenantWhenConstraintAlreadyNamesIt() {

        final EntityMetadata metadata
            = EntityMetadataFixtures.metadataWithUniqueConstraints(EntityMetadataFixtures.COMPANY,
                List.of(EntityMetadataFixtures.scalarString(EntityMetadataFixtures.NAME_FIELD)),
                List.of(new PersistenceConfig.UniqueConstraintDefinition(UK_COMPANY_NAME,
                    List.of(TENANT_PROPERTY, EntityMetadataFixtures.NAME_FIELD))),
                tenantScoped(TenantStrategyKind.ROW_LEVEL));

        final SchemaModel model = SchemaModelFactory.from(metadata, target -> null);

        assertThat(model.uniqueConstraints()).singleElement()
            .satisfies(constraint -> assertThat(constraint.columns()).containsExactly(TENANT_PROPERTY,
                EntityMetadataFixtures.NAME_FIELD));
    }

    @Test
    void shouldKeepUniqueConstraintAsDeclaredWhenTenantsHaveTheirOwnSchema() {

        final EntityMetadata metadata
            = EntityMetadataFixtures.metadataWithUniqueConstraints(EntityMetadataFixtures.COMPANY,
                List.of(EntityMetadataFixtures.scalarString(EntityMetadataFixtures.NAME_FIELD)),
                List.of(new PersistenceConfig.UniqueConstraintDefinition(UK_COMPANY_NAME,
                    List.of(EntityMetadataFixtures.NAME_FIELD))),
                tenantScoped(TenantStrategyKind.SCHEMA));

        final SchemaModel model = SchemaModelFactory.from(metadata, target -> null);

        assertThat(model.uniqueConstraints()).singleElement()
            .satisfies(
                constraint -> assertThat(constraint.columns()).containsExactly(EntityMetadataFixtures.NAME_FIELD));
    }

    @Test
    void shouldMakeUniqueIndexPerTenantWhenEntityIsTenantScopedRowLevel() {

        // Arrange
        final EntityMetadata metadata = EntityMetadataFixtures.metadataWithIndexes(EntityMetadataFixtures.COMPANY,
            List.of(EntityMetadataFixtures.scalarString(EntityMetadataFixtures.NAME_FIELD),
                EntityMetadataFixtures.scalarString(SLUG_FIELD)),
            List.of(new PersistenceConfig.IndexDefinition("", List.of(EntityMetadataFixtures.NAME_FIELD), true, ""),
                new PersistenceConfig.IndexDefinition(IDX_COMPANY_SLUG, List.of(SLUG_FIELD), false, "")),
            tenantScoped(TenantStrategyKind.ROW_LEVEL));

        // Act
        final SchemaModel model = SchemaModelFactory.from(metadata, target -> null);

        // Assert
        assertThat(model.indexes()).extracting(SchemaModel.Index::name, SchemaModel.Index::columns)
            .containsExactly(
                tuple("idx_companys_" + EntityMetadataFixtures.NAME_FIELD,
                    List.of(TENANT_PROPERTY, EntityMetadataFixtures.NAME_FIELD)),
                tuple(IDX_COMPANY_SLUG, List.of(SLUG_FIELD)));
    }

    @Test
    void shouldKeepUniqueIndexAsDeclaredWhenTenantsHaveTheirOwnSchema() {

        // Arrange
        final EntityMetadata metadata
            = EntityMetadataFixtures
                .metadataWithIndexes(EntityMetadataFixtures.COMPANY,
                    List.of(EntityMetadataFixtures.scalarString(EntityMetadataFixtures.NAME_FIELD)),
                    List.of(new PersistenceConfig.IndexDefinition(IDX_COMPANY_NAME,
                        List.of(EntityMetadataFixtures.NAME_FIELD), true, "")),
                    tenantScoped(TenantStrategyKind.SCHEMA));

        // Act
        final SchemaModel model = SchemaModelFactory.from(metadata, target -> null);

        // Assert
        assertThat(model.indexes()).singleElement()
            .satisfies(index -> assertThat(index.columns()).containsExactly(EntityMetadataFixtures.NAME_FIELD));
    }

    @Test
    void shouldCarryNoUniqueConstraintWhenNoneDeclared() {

        // Arrange, Act
        final SchemaModel model = SchemaModelFactory.from(company(), target -> null);

        // Assert
        assertThat(model.uniqueConstraints()).isEmpty();
    }

    @Test
    void shouldEmitTheColumnsAnEmbeddedValueObjectContributes() {

        // An @Embedded member is not one column, it is several, held flat in the owning table.
        // Skipping it left the migration describing a table the entity could not be written to — and
        // the gap stayed invisible wherever ddl-auto created the missing columns instead.
        final PropertyDescriptor holder = new PropertyDescriptor(HOLDER_FIELD,
            ClassName.get(EntityMetadataFixtures.PACKAGE_NAME, HOLDER_TYPE), List.of(), false, true, false, null);
        final List<PropertyDescriptor> members = List.of(EntityMetadataFixtures.scalarString(SCALE_COLUMN),
            EntityMetadataFixtures.scalarString(ZERO_POINT_COLUMN));
        final EmbeddableTypeInfo grouped
            = new EmbeddableTypeInfo(ClassName.get(EntityMetadataFixtures.PACKAGE_NAME, HOLDER_TYPE),
                ClassName.get(EntityMetadataFixtures.PACKAGE_NAME, HOLDER_TYPE), members, List.of(), true,
                List.of(SCALE_COLUMN, ZERO_POINT_COLUMN), HOLDER_FIELD, GetterNames.OwnerShape.BEAN);
        final EntityMetadata metadata
            = EntityMetadataFixtures.metadataWithEmbeddables("Reading", List.of(holder), List.of(grouped));

        final SchemaModel model = SchemaModelFactory.from(metadata, target -> null);

        assertThat(model.columns()).extracting(SchemaModel.Column::name)
            .as("the embedded members must reach the table the entity is written to")
            .contains(SCALE_COLUMN, ZERO_POINT_COLUMN)
            .as("the holder itself is not a column")
            .doesNotContain(HOLDER_FIELD);
    }

    private static PersistenceFlags tenantScoped(final TenantStrategyKind strategy) {

        return new PersistenceFlags(false, false, false, TenantScope.of(true, strategy), OwnershipConfig.none());
    }
}
