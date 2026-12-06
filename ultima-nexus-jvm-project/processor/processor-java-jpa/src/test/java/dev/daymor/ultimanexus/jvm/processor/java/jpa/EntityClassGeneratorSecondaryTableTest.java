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
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityClassGenerator}'s
 * {@code @InSecondaryTable} handling: a source field carrying the
 * framework's {@code @InSecondaryTable("detail_table")} marker
 * must be emitted on the generated entity field as
 * {@code @Column(table = "detail_table")} — routing the column to
 * the secondary table declared on the enclosing entity.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class EntityClassGeneratorSecondaryTableTest {

    /** The package used for generated entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** The UUID type used as ID. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** The String type used for properties. */
    private static final TypeName STRING_TYPE = TypeName.get(String.class);

    /** The source type name. */
    private static final ClassName SOURCE_TYPE = ClassName.get(PACKAGE_NAME, "Company");

    /** The generated entity class name. */
    private static final String ENTITY_CLASS_NAME = "CompanyEntity";

    /** The processor canonical name used in @Generated. */
    private static final String PROCESSOR_NAME
        = "dev.daymor.ultimanexus.jvm.processor.java.jpa.JpaGenerateEntityProcessor";

    /** Excluded annotation packages. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok");

    /** The default inheritance strategy. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The default discriminator column. */
    private static final String DEFAULT_DTYPE = "dtype";

    /** The table name. */
    private static final String TABLE_NAME = "company";

    /** The framework annotation package. */
    private static final String FRAMEWORK_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** The {@code @InSecondaryTable} annotation simple name. */
    private static final String IN_SECONDARY_TABLE = "InSecondaryTable";

    /** The secondary table name used in the tests. */
    private static final String DETAILS_TABLE = "company_details";

    /** The {@code table = "<name>"} fragment we expect on emitted {@code @Column}. */
    private static final String TABLE_MEMBER_FRAGMENT = "table = \"" + DETAILS_TABLE + "\"";

    /** The description field name. */
    private static final String DESCRIPTION_FIELD = "description";

    /** Pre-built {@link ClassName} for JPA's {@code @Column}. */
    private static final ClassName JPA_COLUMN_CLASS = ClassName.get("jakarta.persistence", "Column");

    /** Arbitrary length used in the user-column preservation test. */
    private static final int SAMPLE_COLUMN_LENGTH = 2000;

    private EntityGeneratorConfig createConfig(final List<PropertyDescriptor> properties) {

        return EntityGeneratorConfig.builder()
            .naming(PACKAGE_NAME, ENTITY_CLASS_NAME, SOURCE_TYPE, SourceKind.RECORD, TABLE_NAME)
            .inheritance(INHERITANCE_NONE, DEFAULT_DTYPE, "", null)
            .idModel(new SourceIdFieldReader.IdField(UUID_TYPE, FakeSourceProperty.of("id", "java.util.UUID")),
                IdStrategyConfig.DEFAULT, null)
            .properties(properties)
            .processing(new DefaultIdentityMethodBuilder(), PROCESSOR_NAME, EXCLUDED_PACKAGES)
            .build();
    }

    private static AnnotationSpec inSecondaryTable(final String tableName) {

        return AnnotationSpec.builder(ClassName.get(FRAMEWORK_PACKAGE, IN_SECONDARY_TABLE))
            .addMember("value", "$S", tableName)
            .build();
    }

    @Test
    void shouldEmitColumnTableWhenInSecondaryTablePresent() {

        // Arrange — nullable String field routed to the secondary table
        final AnnotationSpec marker = inSecondaryTable(DETAILS_TABLE);
        final List<PropertyDescriptor> properties = List
            .of(new PropertyDescriptor(DESCRIPTION_FIELD, STRING_TYPE, List.of(marker), false, false, false, null));
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(properties));

        // Act
        final JavaFile result = generator.generate();

        // Assert — emitted @Column carries table="..." and the framework
        // marker is NOT propagated to the generated entity.
        final String code = result.toString();
        assertThat(code).contains(TABLE_MEMBER_FRAGMENT);
        assertThat(code).doesNotContain("@InSecondaryTable");
        assertThat(code).doesNotContain(FRAMEWORK_PACKAGE + '.' + IN_SECONDARY_TABLE);
    }

    @Test
    void shouldMergeInSecondaryTableWithNullableFalseInSingleColumn() {

        // Arrange — non-nullable field routed to secondary table should
        // still get @Column(nullable = false) plus the table attribute
        final AnnotationSpec marker = inSecondaryTable(DETAILS_TABLE);
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor("name", STRING_TYPE, List.of(marker), false, false, false, null));
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(properties));

        // Act
        final JavaFile result = generator.generate();

        // Assert
        final String code = result.toString();
        assertThat(code).contains("nullable = false");
        assertThat(code).contains(TABLE_MEMBER_FRAGMENT);
    }

    @Test
    void shouldAppendTableAttributeToUserColumnWhenBothProvided() {

        // Arrange — user already wrote @Column(length = 2000);
        // framework adds table = "..." without clobbering the length.
        final AnnotationSpec marker = inSecondaryTable(DETAILS_TABLE);
        final AnnotationSpec userColumn
            = AnnotationSpec.builder(JPA_COLUMN_CLASS).addMember("length", "$L", SAMPLE_COLUMN_LENGTH).build();
        final List<PropertyDescriptor> properties = List.of(new PropertyDescriptor(DESCRIPTION_FIELD, STRING_TYPE,
            List.of(marker, userColumn), false, false, false, null));
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(properties));

        // Act
        final JavaFile result = generator.generate();

        // Assert
        final String code = result.toString();
        assertThat(code).contains("length = " + SAMPLE_COLUMN_LENGTH);
        assertThat(code).contains(TABLE_MEMBER_FRAGMENT);
    }

    @Test
    void shouldPreserveUserColumnTableWhenAlreadySet() {

        // Arrange — user explicitly wrote @Column(table = "override") and
        // @InSecondaryTable; the user's explicit table wins (no duplicate).
        final AnnotationSpec marker = inSecondaryTable(DETAILS_TABLE);
        final AnnotationSpec userColumn
            = AnnotationSpec.builder(JPA_COLUMN_CLASS).addMember("table", "$S", "override").build();
        final List<PropertyDescriptor> properties = List.of(new PropertyDescriptor(DESCRIPTION_FIELD, STRING_TYPE,
            List.of(marker, userColumn), false, false, false, null));
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(properties));

        // Act
        final JavaFile result = generator.generate();

        // Assert
        final String code = result.toString();
        assertThat(code).contains("table = \"override\"");
        assertThat(code).doesNotContain(TABLE_MEMBER_FRAGMENT);
    }
}
