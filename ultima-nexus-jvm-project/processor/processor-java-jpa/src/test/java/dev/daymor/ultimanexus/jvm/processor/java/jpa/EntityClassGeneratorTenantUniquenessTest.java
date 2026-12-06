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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the uniqueness {@link EntityClassGenerator} declares on the entity of a tenant-scoped type.
 *
 * <p>
 * When Hibernate creates the schema itself, the generated mapping is the schema: a unique declared over a value alone
 * would refuse a second tenant's equal value and tell it that the value exists elsewhere. Under row-level tenancy
 * every unique the mapping declares therefore leads with the tenant column, as the generated migration's do; a
 * schema-per-tenant entity keeps its uniques as declared, because each tenant has a table of its own.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityClassGeneratorTenantUniquenessTest {

    /** The package used for generated entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** The UUID type used as ID. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** The String type of every scalar here. */
    private static final TypeName STRING_TYPE = TypeName.get(String.class);

    /** The source type name. */
    private static final ClassName SOURCE_TYPE = ClassName.get(PACKAGE_NAME, "Voucher");

    /** The generated entity class name. */
    private static final String ENTITY_CLASS_NAME = "VoucherEntity";

    /** The processor canonical name used in @Generated. */
    private static final String PROCESSOR_NAME
        = "dev.daymor.ultimanexus.jvm.processor.java.jpa.JpaGenerateEntityProcessor";

    /** The table name. */
    private static final String TABLE_NAME = "voucher";

    /** The business key. */
    private static final String CODE = "code";

    /** A field declared unique. */
    private static final String EMAIL = "email";

    /** A field carrying a unique index. */
    private static final String SLUG = "slug";

    /** A field the author mapped with a column-level unique of their own. */
    private static final String SERIAL = "serial";

    /** The JPA column annotation an author may put on a field. */
    private static final ClassName JPA_COLUMN = ClassName.get("jakarta.persistence", "Column");

    /** The length the author gave the column, which must survive. */
    private static final int SERIAL_LENGTH = 40;

    /** The constraint over the declared unique field alone. */
    private static final String EMAIL_ALONE = "@UniqueConstraint(columnNames = \"email\")";

    /** The column-level uniqueness marker. */
    private static final String UNIQUE_TRUE = "unique = true";

    @Test
    void shouldLeadEveryDeclaredUniqueConstraintWithTheTenantWhenRowLevelScoped() {

        // Arrange
        final EntityGeneratorConfig config = config(TenantStrategyKind.ROW_LEVEL, BusinessKeyConfig.EMPTY);

        // Act
        final String code = generate(config);

        // Assert
        assertThat(code).contains("@UniqueConstraint(columnNames = {\"tenantId\", \"email\"})")
            .doesNotContain(EMAIL_ALONE);
    }

    @Test
    void shouldLeadEveryUniqueIndexWithTheTenantWhenRowLevelScoped() {

        // Arrange
        final EntityGeneratorConfig config = config(TenantStrategyKind.ROW_LEVEL, BusinessKeyConfig.EMPTY);

        // Act
        final String code = generate(config);

        // Assert
        assertThat(code).contains("columnList = \"tenantId, slug\"");
    }

    @Test
    void shouldDeclareTheBusinessKeyUniquePerTenantOnTheTableWhenRowLevelScoped() {

        // Arrange
        final EntityGeneratorConfig config
            = config(TenantStrategyKind.ROW_LEVEL, new BusinessKeyConfig(List.of(CODE), false));

        // Act
        final String code = generate(config);

        // Assert
        assertThat(code).contains("@UniqueConstraint(columnNames = {\"tenantId\", \"code\"})");
        assertThat(fieldBlock(code, CODE)).doesNotContain(UNIQUE_TRUE);
    }

    @Test
    void shouldMoveAnAuthorColumnLevelUniqueOntoTheTablePerTenantWhenRowLevelScoped() {

        // Arrange
        final EntityGeneratorConfig config = config(TenantStrategyKind.ROW_LEVEL, BusinessKeyConfig.EMPTY);

        // Act
        final String code = generate(config);

        // Assert
        assertThat(code).contains("@UniqueConstraint(columnNames = {\"tenantId\", \"serial\"})");
        assertThat(fieldBlock(code, SERIAL)).doesNotContain(UNIQUE_TRUE).contains("length = " + SERIAL_LENGTH);
    }

    @Test
    void shouldKeepEveryUniqueAsDeclaredWhenTenantsHaveTheirOwnSchema() {

        // Arrange
        final EntityGeneratorConfig config
            = config(TenantStrategyKind.SCHEMA, new BusinessKeyConfig(List.of(CODE), false));

        // Act
        final String code = generate(config);

        // Assert
        assertThat(code).contains(EMAIL_ALONE).contains("columnList = \"slug\"").doesNotContain("tenantId");
        assertThat(fieldBlock(code, CODE)).contains(UNIQUE_TRUE);
        assertThat(fieldBlock(code, SERIAL)).contains(UNIQUE_TRUE);
    }

    private static String generate(final EntityGeneratorConfig config) {

        return new EntityClassGenerator(config).generate().toString();
    }

    // The annotations of one field: from the end of the previous member to the field's declaration.
    private static String fieldBlock(final String code, final String field) {

        final int declaration = code.indexOf("private String " + field + ';');
        assertThat(declaration).as("field %s is declared", field).isPositive();
        final int previous = code.lastIndexOf(';', declaration - 1);
        return code.substring(previous + 1, declaration);
    }

    private static EntityGeneratorConfig config(final TenantStrategyKind strategy, final BusinessKeyConfig keys) {

        final SchemaConfig schema
            = new SchemaConfig(List.of(new SchemaConfig.IndexDefinition("", List.of(SLUG), true, "")),
                List.of(new SchemaConfig.UniqueConstraintDefinition("", List.of(EMAIL))), List.of(), Map.of(),
                SchemaConfig.FullTextSearchConfig.EMPTY);
        final AnnotationSpec authorColumn = AnnotationSpec.builder(JPA_COLUMN)
            .addMember("unique", "$L", true)
            .addMember("length", "$L", SERIAL_LENGTH)
            .build();
        final List<PropertyDescriptor> properties = List.of(scalar(CODE, List.of()), scalar(EMAIL, List.of()),
            scalar(SLUG, List.of()), scalar(SERIAL, List.of(authorColumn)));
        return EntityGeneratorConfig.builder()
            .naming(PACKAGE_NAME, ENTITY_CLASS_NAME, SOURCE_TYPE, SourceKind.RECORD, TABLE_NAME)
            .flags(new PersistenceFlags(false, false, false, TenantScope.of(true, strategy), OwnershipConfig.none()))
            .inheritance("NONE", "dtype", "", null)
            .idModel(new SourceIdFieldReader.IdField(UUID_TYPE, FakeSourceProperty.of("id", "java.util.UUID")),
                IdStrategyConfig.DEFAULT, null)
            .properties(properties)
            .detections(
                new AutoDetections(schema, keys, Map.of(), Map.of(), PersistenceConfig.EMPTY, CachedConfig.disabled()))
            .processing(new DefaultIdentityMethodBuilder(), PROCESSOR_NAME, Set.of("lombok"))
            .build();
    }

    private static PropertyDescriptor scalar(final String name, final List<AnnotationSpec> annotations) {

        return new PropertyDescriptor(name, STRING_TYPE, annotations, false, false, false, null);
    }
}
