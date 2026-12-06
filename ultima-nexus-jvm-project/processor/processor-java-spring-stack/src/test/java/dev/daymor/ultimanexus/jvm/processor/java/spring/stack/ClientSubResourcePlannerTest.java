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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;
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
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ClientSubResourcePlanner}: a child created under its
 * parent is planned on the child's client, on the parent's path.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ClientSubResourcePlannerTest {

    /** Source package of the showcase entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** The child's reference field naming its parent. */
    private static final String AISLE = "aisle";

    /** The child entity's simple name. */
    private static final String CHILD = "Crate";

    /** The UUID id type the entities are keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    @Test
    void shouldPlanTheCreateUnderTheParentOnTheParentsPath() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientSubResourcePlanner.plan(operations,
            crate(new RelationshipCodegen(false, false, false, false, true, false, false)));

        final ClientOperationDescriptor create = operations.getFirst();
        assertThat(create.methodName()).isEqualTo("saveUnderAisle");
        assertThat(create.method()).isEqualTo("POST");
        assertThat(create.pathTemplate()).isEqualTo("/aisles/{aisleId}/crates");
        assertThat(create.pathBase()).as("the path is the parent's, so it is not appended to the child's")
            .isEqualTo(ClientPathBase.SERVICE);
        assertThat(create.pathParameters()).extracting(ClientParameter::wireName).containsExactly("aisleId");
        assertThat(create.requestBodyType()).as("the body is the child's own request").isNotNull();
    }

    @Test
    void shouldPlanNothingForReferenceServedOnlyAsField() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientSubResourcePlanner.plan(operations, crate(RelationshipCodegen.NONE));

        assertThat(operations).isEmpty();
    }

    private static EntityMetadata crate(final RelationshipCodegen codegen) {

        final ClassName aisle = ClassName.get(PACKAGE_NAME, "Aisle");
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE_NAME, "AisleEntity"),
                aisle),
            new RelationshipMapping(false, "", AISLE, false), new RelationshipPersistence(false, List.of(), "", false),
            codegen);
        final PropertyDescriptor reference
            = new PropertyDescriptor(AISLE, aisle, List.of(), false, false, false, relationship);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, CHILD, ClassName.get(PACKAGE_NAME, CHILD),
                ClassName.get(PACKAGE_NAME, CHILD + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(reference), List.of())
            .api(CrudOperationSet.all(), "/crates")
            .persistence("crate", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }
}
