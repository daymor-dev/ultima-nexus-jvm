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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RelationalAuditFields}: the four audit properties of an auditable non-ORM entity are the same
 * names and columns the JPA stack uses, only an auditable entity holds them, and only the creation pair is insert-only.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationalAuditFieldsTest {

    /** The package of the probe entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** The probe entity's simple name. */
    private static final String ENTITY_NAME = "Account";

    /** The package of the vendor's mapping annotations. */
    private static final String MAPPING_PACKAGE = "org.springframework.data.relational.core.mapping";

    /** The creation instant property. */
    private static final String CREATED_AT = "createdAt";

    /** The creator property. */
    private static final String CREATED_BY = "createdBy";

    /** The simple name of the vendor's insert-only annotation. */
    private static final String INSERT_ONLY_NAME = "InsertOnlyProperty";

    /** The string type, as it prints. */
    private static final String STRING = "java.lang.String";

    /** The instant type, as it prints. */
    private static final String INSTANT = "java.time.Instant";

    /** The declared property every case starts from. */
    private static final String REFERENCE = "reference";

    /** The vendor's column-mapping annotation. */
    private static final ClassName COLUMN = ClassName.get(MAPPING_PACKAGE, "Column");

    /** The vendor's insert-only annotation. */
    private static final ClassName INSERT_ONLY = ClassName.get(MAPPING_PACKAGE, INSERT_ONLY_NAME);

    @Test
    void shouldAppendTheFourAuditPropertiesAfterTheDeclaredOnesWhenAuditable() {

        final List<PropertyDescriptor> properties
            = RelationalAuditFields.appendTo(metadata(PersistenceFlags.of(false, true, false)), declared());

        assertThat(properties).extracting(PropertyDescriptor::fieldName)
            .containsExactly(REFERENCE, CREATED_AT, "lastModifiedAt", CREATED_BY, "lastModifiedBy");
        assertThat(properties).extracting(property -> property.type().toString())
            .containsExactly(STRING, INSTANT, INSTANT, STRING, STRING);
    }

    @Test
    void shouldAppendNothingWhenNotAuditable() {

        final List<PropertyDescriptor> properties
            = RelationalAuditFields.appendTo(metadata(PersistenceFlags.of(true, false, true)), declared());

        assertThat(properties).isEqualTo(declared());
    }

    @Test
    void shouldRecogniseAuditPropertiesOnlyOfAnAuditableEntity() {

        final PropertyDescriptor lastModified
            = RelationalAuditFields.appendTo(metadata(PersistenceFlags.of(false, true, false)), declared()).get(2);

        assertThat(RelationalAuditFields.isAudit(metadata(PersistenceFlags.of(false, true, false)), lastModified))
            .isTrue();
        assertThat(RelationalAuditFields.isAudit(metadata(PersistenceFlags.NONE), lastModified)).isFalse();
        assertThat(RelationalAuditFields.isAudit(metadata(PersistenceFlags.of(false, true, false)), declared().get(0)))
            .isFalse();
    }

    @Test
    void shouldMapEachPropertyToItsSnakeCaseColumn() {

        final List<PropertyDescriptor> properties
            = RelationalAuditFields.appendTo(metadata(PersistenceFlags.of(false, true, false)), List.of());

        assertThat(properties.stream().map(property -> field(property).toString()).toList())
            .anySatisfy(field -> assertThat(field).contains("Column(\"created_at\")"))
            .anySatisfy(field -> assertThat(field).contains("Column(\"last_modified_at\")"))
            .anySatisfy(field -> assertThat(field).contains("Column(\"created_by\")"))
            .anySatisfy(field -> assertThat(field).contains("Column(\"last_modified_by\")"));
    }

    @Test
    void shouldMarkOnlyTheCreationPropertiesInsertOnly() {

        final List<PropertyDescriptor> properties
            = RelationalAuditFields.appendTo(metadata(PersistenceFlags.of(false, true, false)), List.of());

        assertThat(properties.stream()
            .filter(property -> field(property).toString().contains(INSERT_ONLY_NAME))
            .map(PropertyDescriptor::fieldName)).containsExactlyInAnyOrder(CREATED_AT, CREATED_BY);
    }

    private static FieldSpec field(final PropertyDescriptor property) {

        return RelationalAuditFields.field(property, COLUMN, INSERT_ONLY);
    }

    private static List<PropertyDescriptor> declared() {

        return List.of(new PropertyDescriptor(REFERENCE, ClassName.get("java.lang", "String"), List.of(), false, false,
            false, null));
    }

    private static EntityMetadata metadata(final PersistenceFlags flags) {

        final ClassName uuid = ClassName.get("java.util", "UUID");

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(declared(), List.of())
            .api(CrudOperationSet.all(), "/accounts")
            .persistence("account", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }
}
