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

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DslJsonTypeSupportPrecondition}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DslJsonTypeSupportPreconditionTest {

    /** A type whose simple name appears throughout the fixtures. */
    private static final String OFFSET_DATE_TIME = "OffsetDateTime";

    /** The field name whose accessor prefix the precondition rejects. */
    private static final String ISSUED_AT = "issuedAt";

    /** The entity the diagnostics are anchored to. */
    private static final String SUBJECT_FQN = "com.example.Subject";

    /** The marker whose presence means DSL-JSON is the serializer. */
    private static final String COMPILED_JSON_FQN = "com.dslplatform.json.CompiledJson";

    /** The {@code java.time} package. */
    private static final String JAVA_TIME = "java.time";

    /** Fragment of the message the rejection carries. */
    private static final String REJECTION_MESSAGE = "cannot be serialised by DSL-JSON";

    /** The one java.time type DSL-JSON ships no converter for. */
    private static final String INSTANT = "Instant";

    /** A representative timestamp field name. */
    private static final String PLAYED_AT = "playedAt";

    @Test
    @DisplayName("Should reject java.time.Instant when DSL-JSON is the serializer")
    void shouldRejectInstantWhenDslJsonIsOnTheClasspath() {

        // Arrange
        final FakeSourceEnvironment environment = dslJsonEnvironment();

        // Act
        final boolean supported
            = DslJsonTypeSupportPrecondition.check(List.of(property(PLAYED_AT, INSTANT)), subject(), environment);

        // Assert
        assertThat(supported).as("an Instant property is refused before DSL-JSON reports it against generated code")
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains(REJECTION_MESSAGE)
            .contains(PLAYED_AT)
            .as("the message names the type that works instead, which is the only actionable part")
            .contains("java.time.OffsetDateTime");
    }

    @Test
    @DisplayName("Should accept java.time.Instant when DSL-JSON is not the serializer")
    void shouldAcceptInstantWhenDslJsonIsAbsent() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported
            = DslJsonTypeSupportPrecondition.check(List.of(property(PLAYED_AT, INSTANT)), subject(), environment);

        // Assert
        assertThat(supported).as("Jackson serialises Instant, so the check must not fire off DSL-JSON's absence")
            .isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should accept every java.time type DSL-JSON does ship a converter for")
    void shouldAcceptTheSupportedTemporalTypes() {

        // Arrange
        final FakeSourceEnvironment environment = dslJsonEnvironment();
        final List<PropertyDescriptor> properties = List.of(property("a", "LocalDate"), property("b", "LocalTime"),
            property("c", "LocalDateTime"), property("d", OFFSET_DATE_TIME), property("e", "OffsetTime"),
            property("f", "ZonedDateTime"), property("g", "Duration"));

        // Act
        final boolean supported = DslJsonTypeSupportPrecondition.check(properties, subject(), environment);

        // Assert
        assertThat(supported).as("the gap is Instant alone; rejecting a sibling would be a worse defect").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should report every unsupported property rather than only the first")
    void shouldReportEveryUnsupportedProperty() {

        // Arrange
        final FakeSourceEnvironment environment = dslJsonEnvironment();
        final List<PropertyDescriptor> properties
            = List.of(property("startedAt", INSTANT), property("endedAt", INSTANT));

        // Act
        final boolean supported = DslJsonTypeSupportPrecondition.check(properties, subject(), environment);

        // Assert
        assertThat(supported).isFalse();
        assertThat(environment.recorded().errors()).as("a user fixing one at a time would recompile once per property")
            .hasSize(2);
    }

    @Test
    @DisplayName("Should reject a property whose name begins with an accessor prefix")
    void shouldRejectPropertyNameBeginningWithAccessorPrefix() {

        // Arrange — verified against DSL-JSON 2.0.2: 'issuedAt' fails, 'createdAt' does not
        final FakeSourceEnvironment environment = dslJsonEnvironment();

        // Act
        final boolean supported = DslJsonTypeSupportPrecondition.check(List.of(property(ISSUED_AT, OFFSET_DATE_TIME)),
            subject(), environment);

        // Assert
        assertThat(supported).as("a name DSL-JSON reads as an accessor is refused before it reaches generated code")
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains(REJECTION_MESSAGE)
            .contains(ISSUED_AT);
    }

    @Test
    @DisplayName("Should reject the get and set prefixes as well as is")
    void shouldRejectEveryAccessorPrefix() {

        // Arrange
        final FakeSourceEnvironment environment = dslJsonEnvironment();

        // Act
        final boolean supported = DslJsonTypeSupportPrecondition.check(
            List.of(property("getter", OFFSET_DATE_TIME), property("settle", OFFSET_DATE_TIME)), subject(),
            environment);

        // Assert
        assertThat(supported).isFalse();
        assertThat(environment.recorded().errors()).hasSize(2);
    }

    @Test
    @DisplayName("Should accept a name that merely contains an accessor prefix elsewhere")
    void shouldAcceptNameContainingAccessorPrefixElsewhere() {

        // Arrange
        final FakeSourceEnvironment environment = dslJsonEnvironment();

        // Act
        final boolean supported = DslJsonTypeSupportPrecondition.check(
            List.of(property("createdAt", OFFSET_DATE_TIME), property("revisedAt", OFFSET_DATE_TIME)), subject(),
            environment);

        // Assert
        assertThat(supported).as("only a LEADING prefix confuses DSL-JSON").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should accept an accessor prefix that is the whole name")
    void shouldAcceptAccessorPrefixThatIsTheWholeName() {

        // Arrange — 'get' alone compiles under DSL-JSON 2.0.2; only prefix + remainder fails
        final FakeSourceEnvironment environment = dslJsonEnvironment();

        // Act
        final boolean supported
            = DslJsonTypeSupportPrecondition.check(List.of(property("get", OFFSET_DATE_TIME)), subject(), environment);

        // Assert
        assertThat(supported).isTrue();
    }

    private static FakeSourceEnvironment dslJsonEnvironment() {

        return FakeSourceEnvironment.builder()
            .withType(FakeSourceType.of(COMPILED_JSON_FQN, SourceShape.CONCRETE_CLASS, List.of(), List.of()))
            .build();
    }

    private static FakeSourceType subject() {

        return FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
    }

    private static PropertyDescriptor property(final String fieldName, final String simpleName) {

        final TypeName type = ClassName.get(JAVA_TIME, simpleName);

        return new PropertyDescriptor(fieldName, type, List.<AnnotationSpec>of(), false, false, false, null);
    }
}
