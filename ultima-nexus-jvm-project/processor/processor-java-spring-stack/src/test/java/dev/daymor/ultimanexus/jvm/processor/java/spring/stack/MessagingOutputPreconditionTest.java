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
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadataBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MessagingOutputPrecondition} verifying the two
 * compile errors a database-free messaging-output entity must satisfy —
 * an application-assigned UUID id and the collapsed (NONE) DTO topology
 * — and that the check is inert for entities that are not store-free
 * messaging-output entities.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MessagingOutputPreconditionTest {

    /** Qualified name of the declaration under test. */
    private static final String SUBJECT_FQN = "com.example.Subject";

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test entity name. */
    private static final String ENTITY_NAME = "Signal";

    /** The simple name of the UUID id type. */
    private static final String UUID_SIMPLE = "UUID";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "SignalEntity";

    /** The UUID id type a store-free entity must declare. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", UUID_SIMPLE);

    /** A non-UUID id type used to exercise the rejection. */
    private static final ClassName LONG_TYPE = ClassName.get("java.lang", "Long");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** A messaging-output-only adapter plan (no JPA persistence). */
    private static final AdapterPlan MESSAGING_OUTPUT
        = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.MESSAGING));

    @Test
    void shouldPassWhenUuidIdUnderCollapsedTopology() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = MessagingOutputPrecondition.check(metadata(UUID_TYPE, null), type, environment);

        assertThat(ok).as("collapsed UUID messaging output passes").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldPassWhenUuidIdUnderSplitTopology() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = MessagingOutputPrecondition.check(metadata(UUID_TYPE, splitTopology()), type, environment);

        assertThat(ok).as("split UUID messaging output passes — every topology is supported").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRejectNonUuidId() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = MessagingOutputPrecondition.check(metadata(LONG_TYPE, null), type, environment);

        assertThat(ok).as("non-uuid id rejected").isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .as("message names the entity and UUID")
            .contains(ENTITY_NAME)
            .contains(UUID_SIMPLE);
    }

    @Test
    void shouldBeInertForJpaEntity() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = MessagingOutputPrecondition.check(jpaMetadata(LONG_TYPE), type, environment);

        assertThat(ok).as("non-messaging entity is inert").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static DtoTypology splitTopology() {

        return DtoTypology.split(ClassName.get(PACKAGE_NAME, "SignalRequest"),
            ClassName.get(PACKAGE_NAME, "SignalResponse"), null, ClassName.get(PACKAGE_NAME, "SignalModel"),
            ClassName.get(PACKAGE_NAME, "SignalDtoMapper"), ClassName.get(PACKAGE_NAME, "SignalEntityMapper"));
    }

    private static EntityMetadata metadata(final ClassName idType, final DtoTypology topology) {

        final EntityMetadataBuilder builder = EntityMetadata.builder();

        if (topology == null) {

            builder.naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE));
        } else {

            builder.naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE), topology);
        }
        return commonParts(builder, idType).adapterPlan(MESSAGING_OUTPUT).build();
    }

    private static EntityMetadata jpaMetadata(final ClassName idType) {

        return commonParts(EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE)),
            idType).build();
    }

    private static EntityMetadataBuilder commonParts(final EntityMetadataBuilder builder, final ClassName idType) {

        return builder.idTypeInfo(idType, idType)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/signals")
            .persistence("signal", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY);
    }
}
