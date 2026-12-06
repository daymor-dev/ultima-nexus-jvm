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

package dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MappedSchemaReader}: the schema a generated mapping
 * expects, with every name the mapping leaves unnamed resolved the way the
 * provider resolves it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MappedSchemaReaderTest {

    /** The ledger table of shared objects. */
    private static final String LEDGER_TABLE = "receipt_file_blob";

    /** The tenant column. */
    private static final String TENANT_COLUMN = "tenant_id";

    /** The checksum column. */
    private static final String HASH_COLUMN = "content_hash";

    /** The storage key column. */
    private static final String STORAGE_COLUMN = "storage_key";

    /** The package of the probe types. */
    private static final String PACKAGE_NAME = "com.example";

    /** A package standing in for a persistence vendor's. */
    private static final String VENDOR = "com.vendor";

    /** The table the implicitly named probe maps to. */
    private static final String INVOICE_LINE = "invoice_line";

    /** The allocation size the provider reserves when the mapping names none. */
    private static final long DEFAULT_ALLOCATION = 50L;

    /** The JSON document field of the implicitly named probe. */
    private static final String ATTRIBUTES = "attributes";

    /** The table of the secondary-table probe. */
    private static final String EMPLOYEE_TABLE = "employee";

    /** The {@code name} member. */
    private static final String NAME = "name";

    @Test
    void shouldResolveImplicitNamesAndSequenceAsProviderDoesWhenMappingLeavesThemUnnamed() {

        // Arrange
        final TypeSpec line = TypeSpec.classBuilder("InvoiceLine")
            .addAnnotation(MappingAnnotations.ENTITY)
            .addField(FieldSpec.builder(long.class, "serialVersionUID", Modifier.PRIVATE, Modifier.STATIC).build())
            .addField(FieldSpec.builder(Long.class, "id", Modifier.PRIVATE)
                .addAnnotation(MappingAnnotations.ID)
                .addAnnotation(MappingAnnotations.GENERATED_VALUE)
                .build())
            .addField(FieldSpec.builder(BigDecimal.class, "unitPrice", Modifier.PRIVATE).build())
            .addField(FieldSpec
                .builder(ParameterizedTypeName.get(ClassName.get(Map.class), ClassName.get(String.class),
                    ClassName.get(String.class)), ATTRIBUTES, Modifier.PRIVATE)
                .addAnnotation(AnnotationSpec.builder(ClassName.get(VENDOR, "JdbcTypeCode"))
                    .addMember("value", "$T.$L", ClassName.get(VENDOR, "SqlTypes"), "JSON")
                    .build())
                .build())
            .build();

        // Act
        final SchemaSnapshot mapped = new MappedSchemaReader().add(JavaFile.builder(PACKAGE_NAME, line).build()).read();

        // Assert
        assertThat(mapped.tables()).containsOnlyKeys(INVOICE_LINE);
        assertThat(mapped.columnsOf(INVOICE_LINE)).containsExactly(
            Map.entry("id", new SchemaSnapshot.Column("bigint", SqlTypeFamily.BIGINT, false, false)),
            Map.entry("unit_price", new SchemaSnapshot.Column("numeric(38,2)", SqlTypeFamily.DECIMAL, false, false)),
            Map.entry(ATTRIBUTES, new SchemaSnapshot.Column("jsonb", SqlTypeFamily.JSON, false, false)));
        assertThat(mapped.sequences()).as("a numeric id left to the provider draws from <entity>_seq")
            .containsExactly(Map.entry("invoice_line_seq", DEFAULT_ALLOCATION));
        assertThat(mapped.unresolved()).isEmpty();
    }

    @Test
    void shouldRecordFieldRoutedToUndeclaredSecondaryTableWhenEntityDoesNotDeclareIt() {

        // Arrange
        final TypeSpec employee = TypeSpec.classBuilder("EmployeeEntity")
            .addAnnotation(MappingAnnotations.ENTITY)
            .addAnnotation(
                AnnotationSpec.builder(MappingAnnotations.TABLE).addMember(NAME, "$S", EMPLOYEE_TABLE).build())
            .addField(FieldSpec.builder(ClassName.get(UUID.class), "id", Modifier.PRIVATE)
                .addAnnotation(MappingAnnotations.ID)
                .build())
            .addField(FieldSpec.builder(String.class, "bio", Modifier.PRIVATE)
                .addAnnotation(AnnotationSpec.builder(MappingAnnotations.COLUMN)
                    .addMember("table", "$S", "employee_detail")
                    .build())
                .build())
            .build();

        // Act
        final SchemaSnapshot mapped
            = new MappedSchemaReader().add(JavaFile.builder(PACKAGE_NAME, employee).build()).read();

        // Assert
        assertThat(mapped.unresolved()).containsExactly("field EmployeeEntity.bio is mapped to table employee_detail, "
            + "which EmployeeEntity does not declare as a secondary table");
        assertThat(mapped.columnsOf(EMPLOYEE_TABLE)).containsOnlyKeys("id");
    }

    @Test
    void shouldTypeKeyByWrappedValueWhenIdIsStronglyTyped() {

        // Arrange
        final ClassName wrapper = ClassName.get(PACKAGE_NAME, "OrderIdEmbeddable");
        final TypeSpec order = TypeSpec.classBuilder("OrderEntity")
            .addAnnotation(MappingAnnotations.ENTITY)
            .addAnnotation(AnnotationSpec.builder(MappingAnnotations.TABLE).addMember(NAME, "$S", "`order`").build())
            .addField(FieldSpec.builder(wrapper, "id", Modifier.PRIVATE)
                .addAnnotation(MappingAnnotations.EMBEDDED_ID)
                .build())
            .build();

        // Act
        final SchemaSnapshot mapped = new MappedSchemaReader().add(JavaFile.builder(PACKAGE_NAME, order).build())
            .addKeyWrapper(wrapper, "id", TypeName.get(UUID.class))
            .read();

        // Assert
        assertThat(mapped.columnsOf("order"))
            .containsExactly(Map.entry("id", new SchemaSnapshot.Column("uuid", SqlTypeFamily.UUID, false, false)));
    }

    @Test
    void shouldMapEveryIdFieldOfCompositeKeyDeclaredWithIdClass() {

        // Arrange
        final TypeSpec ledger = TypeSpec.classBuilder("ReceiptBlobEntity")
            .addAnnotation(MappingAnnotations.ENTITY)
            .addAnnotation(AnnotationSpec.builder(MappingAnnotations.TABLE).addMember(NAME, "$S", LEDGER_TABLE).build())
            .addField(idField("tenantId", TENANT_COLUMN))
            .addField(idField("contentHash", HASH_COLUMN))
            .addField(FieldSpec.builder(String.class, "storageKey", Modifier.PRIVATE)
                .addAnnotation(
                    AnnotationSpec.builder(MappingAnnotations.COLUMN).addMember(NAME, "$S", STORAGE_COLUMN).build())
                .build())
            .build();

        // Act
        final SchemaSnapshot mapped
            = new MappedSchemaReader().add(JavaFile.builder(PACKAGE_NAME, ledger).build()).read();

        // Assert
        assertThat(mapped.columnsOf(LEDGER_TABLE)).containsOnlyKeys(TENANT_COLUMN, HASH_COLUMN, STORAGE_COLUMN);
    }

    private static FieldSpec idField(final String name, final String column) {

        return FieldSpec.builder(String.class, name, Modifier.PRIVATE)
            .addAnnotation(MappingAnnotations.ID)
            .addAnnotation(AnnotationSpec.builder(MappingAnnotations.COLUMN).addMember(NAME, "$S", column).build())
            .build();
    }
}
