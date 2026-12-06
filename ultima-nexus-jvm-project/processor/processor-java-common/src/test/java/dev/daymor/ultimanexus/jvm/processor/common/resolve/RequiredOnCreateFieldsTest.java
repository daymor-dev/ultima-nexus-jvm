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

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RequiredOnCreateFields}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RequiredOnCreateFieldsTest {

    /** The rendered create constraint. */
    private static final String CREATE_CONSTRAINT = "@jakarta.validation.constraints.NotNull(groups = "
        + "dev.daymor.ultimanexus.jvm.application.contract.writable.RequiredOnCreate.class)";

    /** A non-null client-supplied field. */
    private static final String NAME = "name";

    /** The state field of the probe's state machine. */
    private static final String STATUS = "status";

    /** The probe's state enum. */
    private static final ClassName STATUS_ENUM = ClassName.get("com.example", "OrderStatus");

    /** The qualified name of the probe type. */
    private static final String ORDER_FQN = "com.example.Order";

    @Test
    void shouldRequireNonNullClientSuppliedFieldOnCreate() {

        final List<PropertyDescriptor> marked = marked(plain(), property(NAME, ClassName.get(String.class)));

        assertThat(annotationsOf(marked.getFirst())).containsExactly(CREATE_CONSTRAINT);
    }

    @Test
    void shouldLeaveNullableFieldOptional() {

        final PropertyDescriptor nullable = new PropertyDescriptor(NAME, ClassName.get(String.class),
            List.of(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build()), false, false, false, null);

        assertThat(annotationsOf(marked(plain(), nullable).getFirst())).doesNotContain(CREATE_CONSTRAINT);
    }

    @Test
    void shouldLeavePrimitiveFieldUnmarked() {

        assertThat(annotationsOf(marked(plain(), property("paid", TypeName.BOOLEAN)).getFirst())).isEmpty();
    }

    @Test
    void shouldKeepDeclaredPresenceConstraintAsDeclared() {

        final PropertyDescriptor declared = new PropertyDescriptor(NAME, ClassName.get(String.class),
            List.of(AnnotationSpec.builder(ProcessorClassNames.NOT_BLANK).build()), false, false, false, null);

        assertThat(annotationsOf(marked(plain(), declared).getFirst())).doesNotContain(CREATE_CONSTRAINT);
    }

    @Test
    void shouldLeaveStateMachineStateUnmarked() {

        final FakeSourceType source = plain().withAnnotation(
            FakeSourceAnnotation.of("dev.daymor.ultimanexus.jvm.annotation.StateMachine").with("field", STATUS));
        final PropertyDescriptor state
            = new PropertyDescriptor(STATUS, STATUS_ENUM, List.of(), true, false, false, null);

        assertThat(annotationsOf(marked(source, state).getFirst())).isEmpty();
    }

    private static List<PropertyDescriptor> marked(final FakeSourceType source, final PropertyDescriptor property) {

        return RequiredOnCreateFields.marked(List.of(property), source, DtoConfig.DEFAULT, OwnershipConfig.none(),
            AdapterPlan.DEFAULT);
    }

    private static FakeSourceType plain() {

        return FakeSourceType.of(ORDER_FQN, SourceShape.RECORD, List.of(), List.of());
    }

    private static PropertyDescriptor property(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(), false, false, false, null);
    }

    private static List<String> annotationsOf(final PropertyDescriptor property) {

        return property.annotations().stream().map(AnnotationSpec::toString).toList();
    }
}
