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
import java.util.Optional;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceMethod;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceTypeRef;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the identifier reader over a language-neutral declaration.
 *
 * <p>
 * A state-holding declaration exposes its identifier as a property while an
 * interface only exposes a getter, so both routes are asserted — picking the
 * wrong one yields a null identifier type and a generator that emits an
 * unusable entity.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NeutralIdFieldReaderTest {

    /** The declaring type used across the cases. */
    private static final String OWNER = "com.example.Voucher";

    /** The identifier member name. */
    private static final String ID = "id";

    /** The identifier type's qualified name. */
    private static final String UUID_TYPE = "java.util.UUID";

    /** The identity interface the hierarchy route resolves through. */
    private static final String IDENTIFIABLE = "com.example.Identifiable";

    /** The expected resolved identifier type. */
    private static final TypeName UUID_NAME = ClassName.get("java.util", "UUID");

    /** A non-identifier property name. */
    private static final String CODE = "code";

    /** The string type used by the fake properties. */
    private static final String STRING_TYPE = "java.lang.String";

    /** The bean accessor for the identifier. */
    private static final String ID_GETTER = "getId";

    @Test
    void shouldReadIdentifierFromRecordComponent() {

        final FakeSourceType type = FakeSourceType.withProperties(OWNER, SourceShape.RECORD,
            List.of(FakeSourceProperty.of(ID, UUID_TYPE), FakeSourceProperty.of(CODE, STRING_TYPE)), List.of());

        final Optional<SourceIdFieldReader.IdField> resolved = SourceIdFieldReader.read(type, ID);

        assertThat(resolved).isPresent();
        assertThat(resolved.orElseThrow().type()).isEqualTo(UUID_NAME);
        assertThat(resolved.orElseThrow().element().simpleName()).isEqualTo(ID);
    }

    @Test
    void shouldReadIdentifierFromConcreteClassField() {

        final FakeSourceType type = FakeSourceType.withProperties(OWNER, SourceShape.CONCRETE_CLASS,
            List.of(FakeSourceProperty.of(ID, UUID_TYPE)), List.of());

        final Optional<SourceIdFieldReader.IdField> resolved = SourceIdFieldReader.read(type, ID);

        assertThat(resolved).isPresent();
        assertThat(resolved.orElseThrow().type()).isEqualTo(UUID_NAME);
    }

    @Test
    void shouldReadIdentifierFromGetterWhenInterface() {

        final FakeSourceType type = FakeSourceType.withProperties(OWNER, SourceShape.INTERFACE, List.of(),
            List.of(FakeSourceMethod.of(ID_GETTER, UUID_TYPE)));

        final Optional<SourceIdFieldReader.IdField> resolved = SourceIdFieldReader.read(type, ID);

        assertThat(resolved).isPresent();
        assertThat(resolved.orElseThrow().type()).isEqualTo(UUID_NAME);
        assertThat(resolved.orElseThrow().element().simpleName()).isEqualTo(ID_GETTER);
    }

    @Test
    void shouldIgnoreGetterThatTakesParameters() {

        final FakeSourceMethod withParameter
            = FakeSourceMethod.of(ID_GETTER, UUID_TYPE).withParameter(FakeSourceProperty.of("which", STRING_TYPE));
        final FakeSourceType type
            = FakeSourceType.withProperties(OWNER, SourceShape.INTERFACE, List.of(), List.of(withParameter));

        assertThat(SourceIdFieldReader.read(type, ID)).isEmpty();
    }

    @Test
    void shouldReturnEmptyWhenNoIdentifierIsDeclared() {

        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of());

        assertThat(SourceIdFieldReader.read(type, ID)).isEmpty();
    }

    @Test
    void shouldResolveTypeFromMemberWhenStateHolding() {

        final FakeSourceType type = FakeSourceType.withProperties(OWNER, SourceShape.RECORD,
            List.of(FakeSourceProperty.of(ID, UUID_TYPE)), List.of());

        assertThat(SourceAnnotations.resolveIdType(type, IDENTIFIABLE, ID)).isEqualTo(UUID_NAME);
    }

    @Test
    void shouldResolveTypeFromHierarchyWhenInterface() {

        final FakeSourceTypeRef identifiable
            = new FakeSourceTypeRef(IDENTIFIABLE).withTypeArguments(List.of(new FakeSourceTypeRef(UUID_TYPE)));
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.INTERFACE, List.of(), List.of())
            .withInterfaces(List.of(identifiable));

        assertThat(SourceAnnotations.resolveIdType(type, IDENTIFIABLE, ID)).isEqualTo(UUID_NAME);
    }

    @Test
    void shouldResolveTypeToNullWhenNeitherRouteYields() {

        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of());

        assertThat(SourceAnnotations.resolveIdType(type, IDENTIFIABLE, ID)).isNull();
    }
}
