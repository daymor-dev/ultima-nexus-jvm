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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationContext;
import dev.daymor.ultimanexus.jvm.processor.common.spi.SpecialFieldsContribution;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.IdStrategyConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for
 * {@link SpringAuditingEntityGenerationExtension}. Verifies that
 * the extension contributes the four auditing fields, getters,
 * builder properties, and the {@code AuditingEntityListener}
 * class reference when {@code auditable} is true, and nothing
 * otherwise.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class SpringAuditingEntityGenerationExtensionTest {

    /** The package used for generated entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** The UUID id type. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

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

    /** JavaPoet's {@code name} attribute on {@code FieldSpec} / {@code MethodSpec}. */
    private static final String NAME_ATTRIBUTE = "name";

    /** The created-at field name. */
    private static final String CREATED_AT_FIELD = "createdAt";

    /** The last-modified-at field name. */
    private static final String LAST_MODIFIED_AT_FIELD = "lastModifiedAt";

    /** The created-by field name. */
    private static final String CREATED_BY_FIELD = "createdBy";

    /** The last-modified-by field name. */
    private static final String LAST_MODIFIED_BY_FIELD = "lastModifiedBy";

    /** The non-updatable {@code @Column} member rendered by JavaPoet. */
    private static final String NON_UPDATABLE_COLUMN_MEMBER = "updatable = false";

    private EntityGeneratorConfig createConfig(final boolean auditable) {

        return EntityGeneratorConfig.builder()
            .naming(PACKAGE_NAME, ENTITY_CLASS_NAME, SOURCE_TYPE, SourceKind.RECORD, TABLE_NAME)
            .flags(PersistenceFlags.of(false, auditable, false))
            .inheritance(INHERITANCE_NONE, DEFAULT_DTYPE, "", null)
            .idModel(new SourceIdFieldReader.IdField(UUID_TYPE, FakeSourceProperty.of("id", "java.util.UUID")),
                IdStrategyConfig.DEFAULT, null)
            .properties(List.<PropertyDescriptor>of())
            .processing(new DefaultIdentityMethodBuilder(), PROCESSOR_NAME, EXCLUDED_PACKAGES)
            .build();
    }

    private static SpecialFieldsContribution contributionFor(final EntityGeneratorConfig config) {

        final SpringAuditingEntityGenerationExtension extension = new SpringAuditingEntityGenerationExtension();
        final EntityGenerationContext context = new EntityGenerationContext(config);
        return extension.contributeSpecialFields(context);
    }

    @Test
    void shouldOrderAfterHibernateSoTheAuditingListenerIsAppendedLast() {

        final SpringAuditingEntityGenerationExtension extension = new SpringAuditingEntityGenerationExtension();

        assertThat(extension.order()).isEqualTo(SpringAuditingEntityGenerationExtension.SPRING_ORDER);
    }

    @Test
    void shouldContributeFourAuditingFieldsWhenAuditableIsTrue() {

        final SpecialFieldsContribution contribution = contributionFor(createConfig(true));

        assertThat(contribution.fields()).extracting(NAME_ATTRIBUTE)
            .containsExactly(CREATED_AT_FIELD, LAST_MODIFIED_AT_FIELD, CREATED_BY_FIELD, LAST_MODIFIED_BY_FIELD);
    }

    @Test
    void shouldContributeFourAuditingGettersWhenAuditableIsTrue() {

        final SpecialFieldsContribution contribution = contributionFor(createConfig(true));

        assertThat(contribution.getters()).extracting(NAME_ATTRIBUTE)
            .containsExactly("getCreatedAt", "getLastModifiedAt", "getCreatedBy", "getLastModifiedBy");
    }

    @Test
    void shouldAnnotateCreatedAtFieldWithCreatedDateAndNonUpdatableColumn() {

        final SpecialFieldsContribution contribution = contributionFor(createConfig(true));

        final String rendered = contribution.fields().get(0).toString();
        assertThat(rendered).contains("org.springframework.data.annotation.CreatedDate");
        assertThat(rendered).contains(NON_UPDATABLE_COLUMN_MEMBER);
    }

    @Test
    void shouldAnnotateLastModifiedAtFieldWithLastModifiedDateWithoutColumn() {

        final SpecialFieldsContribution contribution = contributionFor(createConfig(true));

        final String rendered = contribution.fields().get(1).toString();
        assertThat(rendered).contains("org.springframework.data.annotation.LastModifiedDate");
        assertThat(rendered).doesNotContain(NON_UPDATABLE_COLUMN_MEMBER);
    }

    @Test
    void shouldContributeAuditingEntityListenerWhenAuditableIsTrue() {

        final SpecialFieldsContribution contribution = contributionFor(createConfig(true));

        assertThat(contribution.entityListeners())
            .containsExactly(ClassName.get("org.springframework.data.jpa.domain.support", "AuditingEntityListener"));
    }

    @Test
    void shouldContributeFourBuilderPropertiesWhenAuditableIsTrue() {

        final SpecialFieldsContribution contribution = contributionFor(createConfig(true));

        assertThat(contribution.builderProperties()).extracting(PropertyDescriptor::fieldName)
            .containsExactly(CREATED_AT_FIELD, LAST_MODIFIED_AT_FIELD, CREATED_BY_FIELD, LAST_MODIFIED_BY_FIELD);
    }

    @Test
    void shouldContributeNothingWhenAuditableIsFalse() {

        final SpecialFieldsContribution contribution = contributionFor(createConfig(false));

        assertThat(contribution).isSameAs(SpecialFieldsContribution.NONE);
        assertThat(contribution.isEmpty()).isTrue();
    }

    @Test
    void shouldContributeNothingWhenGeneratorConfigPayloadIsMissing() {

        final SpringAuditingEntityGenerationExtension extension = new SpringAuditingEntityGenerationExtension();
        final EntityGenerationContext context = new EntityGenerationContext(null);

        final SpecialFieldsContribution contribution = extension.contributeSpecialFields(context);

        assertThat(contribution.isEmpty()).isTrue();
    }
}
