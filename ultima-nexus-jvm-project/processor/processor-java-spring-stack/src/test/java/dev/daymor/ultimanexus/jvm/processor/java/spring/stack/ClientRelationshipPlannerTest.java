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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ClientRelationshipPlanner}, verifying that a
 * collection-valued relationship's enabled codegen flags each contribute the
 * matching sub-resource client operation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ClientRelationshipPlannerTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the owner entity. */
    private static final String ENTITY_NAME = "Company";

    /** The {@code java.util} package the JDK types are drawn from. */
    private static final String JAVA_UTIL = "java.util";

    /** The UUID id type the entities are keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get(JAVA_UTIL, "UUID");

    /** The inheritance discriminator the builder requires. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The REST path the owner entity is exposed at. */
    private static final String PATH = "/companies";

    /** The relationship field name. */
    private static final String RELATION_FIELD = "tags";

    /** The find-relationship client method name. */
    private static final String FIND_TAGS = "findTags";

    /** The link-relationship client method name. */
    private static final String LINK_TAGS = "linkTags";

    /** The generated target-entity type name the find operation decodes. */
    private static final String TAG_ENTITY = "TagEntity";

    @Test
    void shouldPlanEveryEnabledSubResourceForCollectionRelationship() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientRelationshipPlanner.plan(operations, metadataWith(allFlags()));

        assertThat(operations).extracting(ClientOperationDescriptor::methodName)
            .contains(FIND_TAGS, "countTags", "hasTags", LINK_TAGS, "unlinkTags", "isLinkedTags");
    }

    @Test
    void shouldPlanFindAsPageOfTargetEntityUnderOwnerScopedPath() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientRelationshipPlanner.plan(operations, metadataWith(allFlags()));

        final ClientOperationDescriptor find = operationNamed(operations, FIND_TAGS);
        assertThat(find.method()).as("find is a GET").isEqualTo("GET");
        assertThat(find.pathTemplate()).as("find sits under the owner id and relation segment").isEqualTo("/{id}/tags");
        assertThat(find.elementType()).as("find decodes a page of the target entity")
            .isEqualTo(ClassName.get(PACKAGE_NAME, TAG_ENTITY));
    }

    @Test
    void shouldLetTheCallerAskForEveryPageOfTheCollection() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientRelationshipPlanner.plan(operations, metadataWith(allFlags()));

        assertThat(operationNamed(operations, FIND_TAGS).queryParameters()).extracting(ClientParameter::wireName)
            .as("the server answers a page, so a read without paging sees only the first")
            .containsExactly("page", "size");
    }

    @Test
    void shouldPlanLinkPairOnTargetIdPathWithOwnerIdType() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientRelationshipPlanner.plan(operations, metadataWith(allFlags()));

        final ClientOperationDescriptor link = operationNamed(operations, LINK_TAGS);
        assertThat(link.method()).as("link is idempotent PUT").isEqualTo("PUT");
        assertThat(link.pathTemplate()).as("link targets the pair path").isEqualTo("/{id}/tags/{targetId}");
        assertThat(link.pathParameters()).extracting("name").containsExactly("id", "targetId");
    }

    @Test
    void shouldPlanFindUnderTheTargetsDeclaredPathWhenItDeclaresOne() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientRelationshipPlanner.plan(operations, metadataWith(allFlags(), "/labels"));

        assertThat(operationNamed(operations, FIND_TAGS).pathTemplate()).isEqualTo("/{id}/labels");
    }

    @Test
    void shouldPlanNothingWhenRelationshipCodegenDisabled() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        ClientRelationshipPlanner.plan(operations, metadataWith(RelationshipCodegen.NONE));

        assertThat(operations).isEmpty();
    }

    private static
        ClientOperationDescriptor operationNamed(final List<ClientOperationDescriptor> operations, final String name) {

        return operations.stream().filter(operation -> operation.methodName().equals(name)).findFirst().orElseThrow();
    }

    private static RelationshipCodegen allFlags() {

        return new RelationshipCodegen(true, true, true, true, false, false, true);
    }

    private static EntityMetadata metadataWith(final RelationshipCodegen codegen) {

        return metadataWith(codegen, "/tags");
    }

    private static EntityMetadata metadataWith(final RelationshipCodegen codegen, final String targetPath) {

        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY, ClassName.get(PACKAGE_NAME, TAG_ENTITY),
                ClassName.get(PACKAGE_NAME, "Tag")).withTargetRestPath(targetPath),
            new RelationshipMapping(false, "", "companies", false),
            new RelationshipPersistence(false, List.of(), "", false), codegen);
        final PropertyDescriptor property = new PropertyDescriptor(RELATION_FIELD, ClassName.get(JAVA_UTIL, "Set"),
            List.of(), false, false, false, relationship);

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "CompanyEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(property), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
