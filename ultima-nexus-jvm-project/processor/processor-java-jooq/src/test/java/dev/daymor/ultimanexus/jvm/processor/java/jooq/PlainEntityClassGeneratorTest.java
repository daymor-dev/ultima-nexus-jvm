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

package dev.daymor.ultimanexus.jvm.processor.java.jooq;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PlainEntityClassGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PlainEntityClassGeneratorTest {

    /** The persistence-mapping annotation jOOQ entities must not carry. */
    private static final String COLUMN = "@Column";

    /** The generated mapper between the DTO and the domain model. */
    private static final String DTO_MAPPER = "AccountDtoMapper";

    /** The generated mapper between the domain model and the entity. */
    private static final String ENTITY_MAPPER = "AccountEntityMapper";

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Account";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The String scalar type. */
    private static final ClassName STRING_TYPE = ClassName.get("java.lang", "String");

    /** The scalar property the test entity declares. */
    private static final String REFERENCE_FIELD = "reference";

    /** The start of the reference field's setter. */
    private static final String SETTER = "public void setReference(";

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    @Test
    void shouldGenerateIdentifiablePlainPojoWhenGenerating() {

        final String code = generate();

        assertThat(code).as("class shape").contains("class AccountEntity implements Identifiable<UUID>");
        assertThat(code).as("@Generated").contains("@Generated(\"test.Processor\")");
        assertThat(code).as("id field").contains("private UUID id;");
        assertThat(code).as("scalar field").contains("private String reference;");
        assertThat(code).as("scalar getter").contains("public String getReference()");
        assertThat(code).as("builder").contains("public static Builder builder()");
    }

    @Test
    void shouldNotEmitAnyPersistenceMappingAnnotationsWhenGenerating() {

        final String code = generate();

        assertThat(code).as("no @Table").doesNotContain("@Table");
        assertThat(code).as("no @Column").doesNotContain(COLUMN);
        assertThat(code).as("no @Entity").doesNotContain("@Entity");
        assertThat(code).as("no jakarta.persistence").doesNotContain("jakarta.persistence");
        assertThat(code).as("no Spring Data mapping").doesNotContain("org.springframework.data");
        assertThat(code).as("no Hibernate-proxy identity").doesNotContain("HibernateProxy");
    }

    @Test
    void shouldStayGetterOnlyWhenEntityIsItsOwnDomainType() {

        // Arrange, Act
        final String code = generate();

        // Assert
        assertThat(code).doesNotContain(SETTER);
    }

    @Test
    void shouldEmitSetterForPatchMapperWhenEntityIsBridgedToDomainType() {

        // Arrange
        final DtoTypology split = DtoTypology.split(ClassName.get(PACKAGE_NAME, "AccountRequest"),
            ClassName.get(PACKAGE_NAME, "AccountResponse"), null, ClassName.get(PACKAGE_NAME, "AccountModel"),
            ClassName.get(PACKAGE_NAME, DTO_MAPPER), ClassName.get(PACKAGE_NAME, ENTITY_MAPPER));

        // Act
        final String code = new PlainEntityClassGenerator(metadata(split), PROCESSOR_NAME).generate().toString();

        // Assert
        assertThat(code).contains(SETTER + "final String reference) {\n        this.reference = reference;\n    }");
    }

    @Test
    void shouldCarryBeanValidationAnnotationsWhenEntityServesAsRequestBody() {

        // Arrange
        final AnnotationSpec notBlank
            = AnnotationSpec.builder(ClassName.get("jakarta.validation.constraints", "NotBlank")).build();
        final List<PropertyDescriptor> scalars = List
            .of(new PropertyDescriptor(REFERENCE_FIELD, STRING_TYPE, List.of(notBlank), false, false, false, null));

        // Act
        final String code
            = new PlainEntityClassGenerator(metadata(DtoTypology.SAME, scalars), PROCESSOR_NAME).generate().toString();

        // Assert
        assertThat(code).contains("@NotBlank");
    }

    @Test
    void shouldHoldFourAuditPropertiesWhenAuditable() {

        final String code
            = new PlainEntityClassGenerator(auditable(DtoTypology.SAME), PROCESSOR_NAME).generate().toString();

        assertThat(code).as("the instant and author of the creation and of the last modification")
            .contains("private Instant createdAt;")
            .contains("private Instant lastModifiedAt;")
            .contains("private String createdBy;")
            .contains("private String lastModifiedBy;")
            .contains("public Instant getLastModifiedAt()")
            .contains("Builder createdBy(");
        assertThat(code).as("jOOQ maps by generated table, not by annotation").doesNotContain(COLUMN);
    }

    @Test
    void shouldHoldNoAuditPropertyWhenNotAuditable() {

        assertThat(generate()).doesNotContain("createdAt").doesNotContain("lastModified").doesNotContain("createdBy");
    }

    @Test
    void shouldLetThePatchMapperIgnoreAuditPropertiesWhenAuditableAndBridgedToDomain() {

        final String code = new PlainEntityClassGenerator(
            auditable(
                DtoTypology.single(ClassName.get(PACKAGE_NAME, "AccountDto"), ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                    ClassName.get(PACKAGE_NAME, DTO_MAPPER), ClassName.get(PACKAGE_NAME, ENTITY_MAPPER))),
            PROCESSOR_NAME).generate().toString();

        // The mapper names the audit properties as targets it ignores, so the entity must declare them or MapStruct
        // reports the ignore as an unknown property.
        assertThat(code).contains("public void setLastModifiedBy(").contains("public void setCreatedAt(");
    }

    private static EntityMetadata auditable(final DtoTypology typology) {

        return metadata(typology,
            List.of(new PropertyDescriptor(REFERENCE_FIELD, STRING_TYPE, List.of(), false, false, false, null)),
            PersistenceFlags.of(false, true, false));
    }

    private static String generate() {

        return new PlainEntityClassGenerator(metadata(DtoTypology.SAME), PROCESSOR_NAME).generate().toString();
    }

    private static EntityMetadata metadata(final DtoTypology typology) {

        return metadata(typology,
            List.of(new PropertyDescriptor(REFERENCE_FIELD, STRING_TYPE, List.of(), false, false, false, null)));
    }

    private static EntityMetadata metadata(final DtoTypology typology, final List<PropertyDescriptor> scalars) {

        return metadata(typology, scalars, PersistenceFlags.NONE);
    }

    private static EntityMetadata metadata(
        final DtoTypology typology, final List<PropertyDescriptor> scalars, final PersistenceFlags flags) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "AccountEntity"), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(scalars, List.of())
            .api(CrudOperationSet.all(), "/accounts")
            .persistence("account", SourceKind.RECORD, flags, new InheritanceInfo(INHERITANCE_NONE, "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }
}
