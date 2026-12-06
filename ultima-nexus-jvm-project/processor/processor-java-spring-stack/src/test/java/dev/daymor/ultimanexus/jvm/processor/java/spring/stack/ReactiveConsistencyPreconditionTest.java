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
import java.util.Set;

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
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveConsistencyPrecondition} verifying that a
 * reactive input over a blocking output is rejected, a reactive output
 * under a blocking input is warned, and a consistent or non-reactive stack
 * is inert.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveConsistencyPreconditionTest {

    /** Qualified name of the declaration under test. */
    private static final String SUBJECT_FQN = "com.example.Subject";

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test entity name. */
    private static final String ENTITY_NAME = "Quote";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "QuoteEntity";

    /** Test resource path. */
    private static final String PATH = "/quotes";

    /** The UUID id type the entity declares. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    @Test
    void shouldRejectWhenReactiveInputOverBlockingOutput() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata metadata
            = metadataFor(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.JPA));

        final boolean ok = ReactiveConsistencyPrecondition.check(metadata, type, environment);

        assertThat(ok).as("reactive input over blocking output is rejected").isFalse();
        assertThat(environment.recorded().errors()).hasSize(1);
    }

    @Test
    void shouldPassWhenReactiveInputOverReactiveOutput() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata metadata
            = metadataFor(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC));

        final boolean ok = ReactiveConsistencyPrecondition.check(metadata, type, environment);

        assertThat(ok).as("reactive input over reactive output passes").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldWarnWhenReactiveOutputUnderBlockingInput() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata metadata
            = metadataFor(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.R2DBC));

        final boolean ok = ReactiveConsistencyPrecondition.check(metadata, type, environment);

        assertThat(ok).as("reactive output under blocking input passes with a warning").isTrue();
        assertThat(environment.recorded().notes()).hasSize(1);
    }

    @Test
    void shouldNotWarnWhenGrpcInputOverReactiveOutput() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata metadata
            = metadataFor(EnumSet.of(InputAdapterKind.GRPC), EnumSet.of(OutputAdapterKind.R2DBC));

        final boolean ok = ReactiveConsistencyPrecondition.check(metadata, type, environment);

        // gRPC follows the stack it is paired with: over a reactive output its procedures drain the
        // service's publisher rather than reading a value, so the reactivity is not wasted.
        assertThat(ok).as("gRPC over a reactive output passes").isTrue();
        assertThat(environment.recorded().notes()).isEmpty();
    }

    @Test
    void shouldAcceptGrpcInputOverBlockingOutput() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata metadata
            = metadataFor(EnumSet.of(InputAdapterKind.GRPC), EnumSet.of(OutputAdapterKind.JPA));

        final boolean ok = ReactiveConsistencyPrecondition.check(metadata, type, environment);

        // The blocking pairing is equally valid — treating gRPC as reactive-only would reject it.
        assertThat(ok).as("gRPC over a blocking output passes").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldPassWhenReactiveMessagingInputOverReactiveOutput() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata metadata
            = metadataFor(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING), EnumSet.of(OutputAdapterKind.R2DBC));

        final boolean ok = ReactiveConsistencyPrecondition.check(metadata, type, environment);

        assertThat(ok).as("reactive messaging input over reactive output passes").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRejectWhenReactiveMessagingInputOverBlockingOutput() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata metadata
            = metadataFor(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING), EnumSet.of(OutputAdapterKind.JPA));

        final boolean ok = ReactiveConsistencyPrecondition.check(metadata, type, environment);

        assertThat(ok).as("reactive messaging input over blocking output is rejected").isFalse();
        assertThat(environment.recorded().errors()).hasSize(1);
    }

    @Test
    void shouldPassWhenReactiveMessagingOutputUnderReactiveInput() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata metadata
            = metadataFor(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.MESSAGING_REACTIVE));

        final boolean ok = ReactiveConsistencyPrecondition.check(metadata, type, environment);

        assertThat(ok).as("reactive messaging output under a reactive input passes").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldWarnWhenReactiveMessagingOutputUnderBlockingInput() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata metadata
            = metadataFor(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.MESSAGING_REACTIVE));

        final boolean ok = ReactiveConsistencyPrecondition.check(metadata, type, environment);

        assertThat(ok).as("reactive messaging output under a blocking input passes with a warning").isTrue();
        assertThat(environment.recorded().notes()).hasSize(1);
    }

    @Test
    void shouldBeInertWhenNoReactiveAdapter() {

        final FakeSourceType type = FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata metadata
            = metadataFor(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA));

        final boolean ok = ReactiveConsistencyPrecondition.check(metadata, type, environment);

        assertThat(ok).as("a fully blocking stack is inert").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static
        EntityMetadata metadataFor(final Set<InputAdapterKind> inputs, final Set<OutputAdapterKind> outputs) {

        final AdapterPlan plan = new AdapterPlan(inputs, outputs, EnumSet.noneOf(CrudOperation.class),
            BulkDeliverySemantic.ATOMIC, null, null);
        return commonParts(builder()).adapterPlan(plan).build();
    }

    private static EntityMetadataBuilder builder() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE));
    }

    private static EntityMetadataBuilder commonParts(final EntityMetadataBuilder builder) {

        final TypeName idType = UUID_TYPE;
        return builder.idTypeInfo(idType, idType)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("quote", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY);
    }
}
