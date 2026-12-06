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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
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
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link HateoasRelationshipLinkPlanResolver}, pinning the href
 * a generated suite expects a singular relationship link to carry.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HateoasRelationshipLinkPlanResolverTest {

    /** The package the probe entities live in. */
    private static final String PACKAGE = "com.example";

    /** The related type. */
    private static final ClassName DEPARTMENT = ClassName.get(PACKAGE, "Department");

    /** The related type's generated entity. */
    private static final ClassName DEPARTMENT_ENTITY = ClassName.get(PACKAGE, "DepartmentEntity");

    /** The owning entity's simple name. */
    private static final String EMPLOYEE = "Employee";

    /** The relationship field. */
    private static final String FIELD = "department";

    @Test
    void shouldExpectTheTargetsDeclaredPathWhenItDeclaresOne() {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(FakeSourceType.of(DEPARTMENT.canonicalName(), SourceShape.RECORD, List.of(), List.of())
                .withAnnotation(FakeSourceAnnotation.of("dev.daymor.ultimanexus.jvm.annotation.GenerateTests")))
            .build();

        final HateoasRelationshipLinkPlan plan
            = HateoasRelationshipLinkPlanResolver.resolve(employeeLinkingTo("/teams"), environment);

        assertThat(plan).isNotNull().extracting(HateoasRelationshipLinkPlan::hrefFragment).isEqualTo("/teams/");
    }

    private static EntityMetadata employeeLinkingTo(final String targetPath) {

        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, DEPARTMENT_ENTITY, DEPARTMENT)
                .withTargetRestPath(targetPath),
            new RelationshipMapping(false, "", FIELD, false), new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(true, false, false, false, false, false, true));
        final PropertyDescriptor property
            = new PropertyDescriptor(FIELD, DEPARTMENT_ENTITY, List.of(), false, false, false, relationship);
        final TypeName uuid = ClassName.get(UUID.class);
        return EntityMetadata.builder()
            .naming(PACKAGE, EMPLOYEE, ClassName.get(PACKAGE, EMPLOYEE), ClassName.get(PACKAGE, EMPLOYEE + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(List.of(property), List.of())
            .api(CrudOperationSet.all(), "/employees")
            .persistence("employee", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }
}
