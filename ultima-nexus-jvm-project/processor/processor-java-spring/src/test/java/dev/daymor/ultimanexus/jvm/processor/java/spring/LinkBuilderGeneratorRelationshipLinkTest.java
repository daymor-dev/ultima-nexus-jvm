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

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the relationship links {@link LinkBuilderGenerator} emits:
 * the path they point at and how they read the related row from the domain
 * type.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class LinkBuilderGeneratorRelationshipLinkTest {

    /** The path the related type declares instead of the derived {@code /departments}. */
    private static final String DECLARED_PATH = "/teams";

    /** The relationship field. */
    private static final String FIELD = "department";

    /** Hateoas-enabled query config. */
    private static final QueryConfig HATEOAS_ENABLED
        = new QueryConfig(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_NAME, List.of(), List.of(),
            List.of(), false, false, false, Set.of(), Set.of(), true, false, false);

    private static String generate(final RelationshipDescriptor.Type type, final RelationshipCodegen codegen) {

        final EntityMetadata metadata
            = GeneratorTestHelper.metadata(CrudOperationSet.all(), List.of(property(type, codegen)), SourceKind.RECORD);
        return generate(metadata);
    }

    private static String generate(final EntityMetadata metadata) {

        return new LinkBuilderGenerator(metadata, HATEOAS_ENABLED, SecurityConfig.disabled(),
            GeneratorTestHelper.PROCESSOR_NAME).generate().toString();
    }

    private static
        PropertyDescriptor property(final RelationshipDescriptor.Type type, final RelationshipCodegen codegen) {

        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(type, GeneratorTestHelper.TARGET_ENTITY, GeneratorTestHelper.TARGET_SOURCE)
                .withTargetRestPath(DECLARED_PATH),
            new RelationshipMapping(false, "", FIELD, false), new RelationshipPersistence(false, List.of(), "", false),
            codegen);
        return new PropertyDescriptor(FIELD, GeneratorTestHelper.TARGET_ENTITY, List.of(), false, false, false,
            relationship);
    }

    private static ClassName companyType(final String suffix) {

        return ClassName.get(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_NAME + suffix);
    }

    private static RelationshipCodegen findOnly() {

        return new RelationshipCodegen(true, false, false, false, false, false, true);
    }

    @Test
    void shouldLinkSingularRelationshipUnderTheDeclaredPathWhenTheTargetDeclaresOne() {

        final String code = generate(RelationshipDescriptor.Type.MANY_TO_ONE, findOnly());

        assertThat(code).contains("bagBuilder.add(\"department\", urlPrefix + \"/teams/\" + entity.getDepartment()")
            .doesNotContain("\"/departments/\"");
    }

    @Test
    void shouldLinkCollectionRelationshipUnderTheDeclaredPathWhenTheTargetDeclaresOne() {

        final String code = generate(RelationshipDescriptor.Type.MANY_TO_MANY,
            new RelationshipCodegen(false, true, false, true, false, false, true));

        assertThat(code).contains("urlPrefix + \"/companies/\" + entity.getId() + \"/teams\")")
            .contains("urlPrefix + \"/companies/\" + entity.getId() + \"/teams/count\")");
    }

    @Test
    void shouldReadRelatedRowThroughGetterWhenRecordSourceGeneratesModel() {

        final DtoTypology typology = DtoTypology.split(companyType("Request"), companyType("Response"), null,
            companyType("Model"), companyType("DtoMapper"), companyType("EntityMapper"));
        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_NAME,
                ClassName.get(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_NAME),
                ClassName.get(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_CLASS_NAME), typology)
            .idTypeInfo(GeneratorTestHelper.UUID_TYPE, GeneratorTestHelper.UUID_TYPE)
            .api(CrudOperationSet.all(), GeneratorTestHelper.REST_PATH)
            .persistence(GeneratorTestHelper.TABLE_NAME, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(GeneratorTestHelper.INHERITANCE_NONE, GeneratorTestHelper.DEFAULT_DTYPE, ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(property(RelationshipDescriptor.Type.MANY_TO_ONE, findOnly())), List.of())
            .build();

        final String code = generate(metadata);

        assertThat(code).contains("relationshipLinks(final CompanyModel entity, final String urlPrefix)")
            .contains("entity.getDepartment().getId()");
    }
}
