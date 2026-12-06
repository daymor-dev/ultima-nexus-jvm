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

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadataBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JooqOutputPrecondition} verifying the compile
 * error a jOOQ-output entity raises when it declares a relationship, and
 * that the check is inert for entities that are not jOOQ-persisted or that
 * are flat.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqOutputPreconditionTest {

    /** Qualified name of the declaration under test. */
    private static final String SUBJECT_FQN = "com.example.Subject";

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test entity name. */
    private static final String ENTITY_NAME = "Account";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "AccountEntity";

    /** Test resource path. */
    private static final String PATH = "/accounts";

    /** The inverse field name both relationship fixtures map back through. */
    private static final String INVERSE_FIELD = "accounts";

    /** The UUID id type the flat entity declares. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    @Test
    void shouldPassWhenFlatEntity() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = JooqOutputPrecondition.check(jooqMetadata(List.of()), type, environment);

        assertThat(ok).as("flat jOOQ entity passes").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptToOneRelationship() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok
            = JooqOutputPrecondition.check(jooqMetadata(List.of(relationshipProperty())), type, environment);

        assertThat(ok).as("to-one maps through its foreign key").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptManyToManyRelationship() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = JooqOutputPrecondition.check(jooqMetadata(List.of(manyToManyProperty())), type, environment);

        assertThat(ok).as("many-to-many maps through its join table").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRejectVersionedEntityWithActionableMessage() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = JooqOutputPrecondition
            .check(jooqMetadata(List.of(), PersistenceFlags.of(true, false, false)), type, environment);

        assertThat(ok).as("a versioned jOOQ entity is rejected").isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains(ENTITY_NAME, "versioned", "@PersistR2dbc");
    }

    @Test
    void shouldBeInertForJpaEntity() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok
            = JooqOutputPrecondition.check(jpaMetadata(List.of(relationshipProperty())), type, environment);

        assertThat(ok).as("non-jOOQ entity is inert").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static PropertyDescriptor manyToManyProperty() {

        final ClassName tag = ClassName.get(PACKAGE_NAME, "Tag");
        final RelationshipDescriptor relationship
            = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_MANY, tag, tag, INVERSE_FIELD);
        return new PropertyDescriptor("tags", tag, List.of(), false, false, false, relationship);
    }

    private static PropertyDescriptor relationshipProperty() {

        final ClassName owner = ClassName.get(PACKAGE_NAME, "Owner");
        final RelationshipDescriptor relationship
            = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE, owner, owner, INVERSE_FIELD);
        return new PropertyDescriptor("owner", owner, List.of(), false, false, false, relationship);
    }

    private static EntityMetadata jooqMetadata(final List<PropertyDescriptor> properties) {

        return jooqMetadata(properties, PersistenceFlags.NONE);
    }

    private static
        EntityMetadata jooqMetadata(final List<PropertyDescriptor> properties, final PersistenceFlags flags) {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JOOQ),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
        return commonParts(builder(), properties, flags).adapterPlan(plan).build();
    }

    private static EntityMetadata jpaMetadata(final List<PropertyDescriptor> properties) {

        return commonParts(builder(), properties, PersistenceFlags.NONE).build();
    }

    private static EntityMetadataBuilder builder() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE));
    }

    private static EntityMetadataBuilder commonParts(
        final EntityMetadataBuilder builder, final List<PropertyDescriptor> properties, final PersistenceFlags flags) {

        final TypeName idType = UUID_TYPE;
        return builder.idTypeInfo(idType, idType)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("account", SourceKind.RECORD, flags, new InheritanceInfo(INHERITANCE_NONE, "dtype", ""),
                PersistenceConfig.EMPTY);
    }
}
