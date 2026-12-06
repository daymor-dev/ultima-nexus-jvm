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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.event.EventDeliveryPhase;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventOperation;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.SourceEventsConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceTypeRef;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the events reader and the generic-hierarchy reader over a
 * language-neutral declaration.
 *
 * <p>
 * The hierarchy cases build a small generic chain by hand, because the
 * type-variable substitution they exercise is exactly what a subtype's
 * argument list must supply for an inherited parameter.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NeutralEventsAndHierarchyReaderTest {

    /** The declaring type used across the cases. */
    private static final String OWNER = "com.example.Voucher";

    /** The events annotation's fully qualified name. */
    private static final String EVENTS_FQN = "dev.daymor.ultimanexus.jvm.annotation.Events";

    /** The identity interface the hierarchy cases resolve through. */
    private static final String IDENTIFIABLE = "com.example.Identifiable";

    /** An intermediate base type in the hierarchy cases. */
    private static final String BASE_ENTITY = "com.example.BaseEntity";

    /** The concrete identifier type the hierarchy cases resolve to. */
    private static final String UUID_TYPE = "java.util.UUID";

    /** The formal type-parameter name used by the intermediate type. */
    private static final String ID_PARAMETER = "I";

    /** The attribute narrowing the published operations. */
    private static final String PUBLISH_ATTR = "publish";

    /** The attribute naming the delivery phase. */
    private static final String ON_ATTR = "on";

    /** The create operation token. */
    private static final String CREATED_TOKEN = "CREATED";

    /** An operation token no version of the annotation defines. */
    private static final String UNKNOWN_OPERATION = "RENAMED";

    /** A delivery-phase token no version of the annotation defines. */
    private static final String UNKNOWN_PHASE = "WHENEVER";

    /** The package of the concrete identifier type. */
    private static final String UUID_PACKAGE = "java.util";

    /** The simple name of the concrete identifier type. */
    private static final String UUID_SIMPLE_NAME = "UUID";

    private static FakeSourceType typeCarrying(final FakeSourceAnnotation... annotations) {

        FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(), List.of());

        for (final FakeSourceAnnotation annotation: annotations) {

            type = type.withAnnotation(annotation);
        }
        return type;
    }

    @Test
    void shouldResolveEventsDisabledWhenAnnotationAbsent() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final EventsConfig config = SourceEventsConfigReader.read(typeCarrying(), environment);

        assertThat(config.enabled()).isFalse();
    }

    @Test
    void shouldPublishEveryOperationWhenPublishListOmitted() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final EventsConfig config
            = SourceEventsConfigReader.read(typeCarrying(FakeSourceAnnotation.of(EVENTS_FQN)), environment);

        assertThat(config.enabled()).isTrue();
        assertThat(config.operations()).containsExactlyInAnyOrder(EventOperation.CREATED, EventOperation.UPDATED,
            EventOperation.DELETED);
        assertThat(config.phase()).isEqualTo(EventDeliveryPhase.AFTER_COMMIT);
        assertThat(config.outbox()).isFalse();
        assertThat(config.async()).isFalse();
    }

    @Test
    void shouldNarrowOperationsWhenPublishListWritten() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation events = FakeSourceAnnotation.of(EVENTS_FQN)
            .with(PUBLISH_ATTR, List.of(CREATED_TOKEN, "DELETED"))
            .with("outbox", true)
            .with("async", true);

        final EventsConfig config = SourceEventsConfigReader.read(typeCarrying(events), environment);

        assertThat(config.operations()).containsExactlyInAnyOrder(EventOperation.CREATED, EventOperation.DELETED);
        assertThat(config.outbox()).isTrue();
        assertThat(config.async()).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldReportErrorWhenPublishValueUnknown() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation events
            = FakeSourceAnnotation.of(EVENTS_FQN).with(PUBLISH_ATTR, List.of(CREATED_TOKEN, UNKNOWN_OPERATION));

        final EventsConfig config = SourceEventsConfigReader.read(typeCarrying(events), environment);

        assertThat(config.operations()).containsExactly(EventOperation.CREATED);
        assertThat(environment.recorded().errors()).hasSize(1);
        assertThat(environment.recorded().errors().getFirst()).contains(UNKNOWN_OPERATION);
    }

    @Test
    void shouldReadDeliveryPhaseWhenWritten() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation events = FakeSourceAnnotation.of(EVENTS_FQN).with(ON_ATTR, "BEFORE_COMMIT");

        final EventsConfig config = SourceEventsConfigReader.read(typeCarrying(events), environment);

        assertThat(config.phase()).isEqualTo(EventDeliveryPhase.BEFORE_COMMIT);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldFallBackToAfterCommitWhenPhaseUnknown() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation events = FakeSourceAnnotation.of(EVENTS_FQN).with(ON_ATTR, UNKNOWN_PHASE);

        final EventsConfig config = SourceEventsConfigReader.read(typeCarrying(events), environment);

        assertThat(config.phase()).isEqualTo(EventDeliveryPhase.AFTER_COMMIT);
        assertThat(environment.recorded().errors()).hasSize(1);
        assertThat(environment.recorded().errors().getFirst()).contains(UNKNOWN_PHASE);
    }

    @Test
    void shouldReturnNullWhenTargetInterfaceIsNotInTheHierarchy() {

        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(), List.of());

        final TypeName resolved = SourceTypeHierarchyReader.resolveTypeArgument(type, IDENTIFIABLE, 0);

        assertThat(resolved).isNull();
    }

    @Test
    void shouldResolveTypeArgumentFromDirectInterface() {

        final FakeSourceTypeRef identifiable
            = new FakeSourceTypeRef(IDENTIFIABLE).withTypeArguments(List.of(new FakeSourceTypeRef(UUID_TYPE)));
        final FakeSourceType type
            = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(), List.of()).withInterfaces(List.of(identifiable));

        final TypeName resolved = SourceTypeHierarchyReader.resolveTypeArgument(type, IDENTIFIABLE, 0);

        assertThat(resolved).isEqualTo(ClassName.get(UUID_PACKAGE, UUID_SIMPLE_NAME));
    }

    @Test
    void shouldSubstituteInheritedTypeVariableWithTheSuppliedArgument() {

        final FakeSourceTypeRef identifiableOfVariable = new FakeSourceTypeRef(IDENTIFIABLE)
            .withTypeArguments(List.of(new FakeSourceTypeRef(ID_PARAMETER).asTypeVariable()));
        final FakeSourceType base = FakeSourceType.of(BASE_ENTITY, SourceShape.CONCRETE_CLASS, List.of(), List.of())
            .withTypeParameters(List.of(ID_PARAMETER))
            .withInterfaces(List.of(identifiableOfVariable));
        final FakeSourceTypeRef baseOfUuid
            = new FakeSourceTypeRef(BASE_ENTITY).withTypeArguments(List.of(new FakeSourceTypeRef(UUID_TYPE)))
                .resolvingTo(base);
        final FakeSourceType type
            = FakeSourceType.of(OWNER, SourceShape.CONCRETE_CLASS, List.of(), List.of()).withSuperclass(baseOfUuid);

        final TypeName resolved = SourceTypeHierarchyReader.resolveTypeArgument(type, IDENTIFIABLE, 0);

        assertThat(resolved).isEqualTo(ClassName.get(UUID_PACKAGE, UUID_SIMPLE_NAME));
    }

    @Test
    void shouldResolveThroughAnInheritedInterface() {

        final FakeSourceTypeRef identifiable
            = new FakeSourceTypeRef(IDENTIFIABLE).withTypeArguments(List.of(new FakeSourceTypeRef(UUID_TYPE)));
        final FakeSourceType base = FakeSourceType.of(BASE_ENTITY, SourceShape.INTERFACE, List.of(), List.of())
            .withInterfaces(List.of(identifiable));
        final FakeSourceTypeRef baseRef = new FakeSourceTypeRef(BASE_ENTITY).resolvingTo(base);
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.CONCRETE_CLASS, List.of(), List.of())
            .withInterfaces(List.of(baseRef));

        final TypeName resolved = SourceTypeHierarchyReader.resolveTypeArgument(type, IDENTIFIABLE, 0);

        assertThat(resolved).isEqualTo(ClassName.get(UUID_PACKAGE, UUID_SIMPLE_NAME));
    }
}
