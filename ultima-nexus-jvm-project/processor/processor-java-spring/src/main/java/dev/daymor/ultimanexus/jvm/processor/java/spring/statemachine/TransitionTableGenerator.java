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

package dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;

/**
 * Generates the {@code {Entity}Transitions} {@code @Component} — the single
 * shared holder of an entity's lifecycle transition graph.
 *
 * <p>
 * The bean exposes one immutable, statically-built
 * {@code dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionTable}
 * assembled from the entity's {@code @Transition} declarations, plus the
 * two delegate lookups the rest of the state-machine surface consumes: the
 * guarded use-case weave calls {@code target} to learn the state an event
 * leads to and the {@code GET /{id}/transitions} endpoint and the HATEOAS
 * transition links call {@code legalEvents} to advertise the events legal
 * from the entity's current state. Centralising the graph in one bean keeps
 * the table built exactly once and shared by every transport.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new TransitionTableGenerator(metadata, "proc.Name").generate();
 *
 * // Produces:
 * // @Component
 * // public class OrderTransitions {
 * //     private static final TransitionTable<OrderStatus> TABLE = TransitionTable.<OrderStatus>builder()
 * //         .add(OrderStatus.DRAFT, "submit", OrderStatus.SUBMITTED)
 * //         .add(OrderStatus.SUBMITTED, "ship", OrderStatus.SHIPPED)
 * //         .build();
 * //
 * //     public Set<String> legalEvents(OrderStatus from) { return TABLE.eventsFrom(from); }
 * //     public Optional<OrderStatus> target(OrderStatus from, String event) { return TABLE.target(from, event); }
 * //     public boolean permits(OrderStatus from, String event) { return TABLE.permits(from, event); }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    StateMachineDescriptor
 * @since  0.9.0
 */
public final class TransitionTableGenerator {

    /** The static transition-table field name. */
    private static final String TABLE_FIELD = "TABLE";

    /** The current-state parameter name. */
    private static final String FROM_PARAM = "from";

    /** The event-name parameter name. */
    private static final String EVENT_PARAM = "event";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Entity metadata supplying names, package, and the state machine. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** The resolved naming helper. */
    private final StateMachineNaming naming;

    /**
     * Creates a generator for the entity's transition-table bean.
     *
     * @param entityMetadata the entity metadata; its
     *                       {@link EntityMetadata#hasStateMachine()} must be
     *                       {@code true}.
     * @param processor      the canonical processor name written to
     *                       {@code @Generated}.
     */
    public TransitionTableGenerator(final EntityMetadata entityMetadata, final String processor) {

        this.metadata = entityMetadata;
        this.processorName = processor;
        this.naming = new StateMachineNaming(entityMetadata);
    }

    /**
     * Generates the transition-table bean class.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final StateMachineDescriptor machine = metadata.stateMachine();
        final TypeName stateType = stateType(machine);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(naming.transitionsType().simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(StateMachineClassNames.COMPONENT)
            .addAnnotation(generatedAnnotation())
            .addField(tableField(machine, stateType))
            .addMethod(legalEventsMethod(machine, stateType))
            .addMethod(targetMethod(stateType))
            .addMethod(permitsMethod(stateType));

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private static TypeName stateType(final StateMachineDescriptor machine) {

        final TypeName stateEnum = machine.stateEnumType();

        if (stateEnum == null) {

            return TypeName.OBJECT;
        }
        return stateEnum;
    }

    private FieldSpec tableField(final StateMachineDescriptor machine, final TypeName stateType) {

        final TypeName tableType = ParameterizedTypeName.get(StateMachineClassNames.TRANSITION_TABLE, stateType);
        final CodeBlock.Builder initializer
            = CodeBlock.builder().add("$T.<$T>builder()", StateMachineClassNames.TRANSITION_TABLE, stateType);

        for (final TransitionDescriptor transition: machine.transitions()) {

            initializer.add("\n.add($T.$L, $S, $T.$L)", stateType, transition.from(), transition.event(), stateType,
                transition.to());
        }
        initializer.add("\n.build()");
        return FieldSpec.builder(tableType, TABLE_FIELD, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .initializer(initializer.build())
            .build();
    }

    private static MethodSpec legalEventsMethod(final StateMachineDescriptor machine, final TypeName stateType) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("legalEvents")
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(StateMachineClassNames.SET, StateMachineClassNames.STRING))
            .addParameter(ParameterSpec.builder(stateType, FROM_PARAM).addModifiers(Modifier.FINAL).build());
        final List<String> internal = machine.transitions()
            .stream()
            .filter(TransitionDescriptor::internal)
            .map(TransitionDescriptor::event)
            .toList();

        if (internal.isEmpty()) {

            return method.addStatement("return $L.eventsFrom($N)", TABLE_FIELD, FROM_PARAM).build();
        }
        // An internal event is legal for the application but is never offered to a client.
        final CodeBlock hidden = CodeBlock.of("$T.of($L)", StateMachineClassNames.SET,
            internal.stream().map(event -> CodeBlock.of("$S", event).toString()).collect(Collectors.joining(", ")));
        return method
            .addStatement("final $T legal = new $T<>($L.eventsFrom($N))",
                ParameterizedTypeName.get(StateMachineClassNames.SET, StateMachineClassNames.STRING),
                ClassName.get(LinkedHashSet.class), TABLE_FIELD, FROM_PARAM)
            .addStatement("legal.removeAll($L)", hidden)
            .addStatement("return legal")
            .build();
    }

    private static MethodSpec targetMethod(final TypeName stateType) {

        return MethodSpec.methodBuilder("target")
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(StateMachineClassNames.OPTIONAL, stateType))
            .addParameter(ParameterSpec.builder(stateType, FROM_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(
                ParameterSpec.builder(StateMachineClassNames.STRING, EVENT_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $L.target($N, $N)", TABLE_FIELD, FROM_PARAM, EVENT_PARAM)
            .build();
    }

    private static MethodSpec permitsMethod(final TypeName stateType) {

        return MethodSpec.methodBuilder("permits")
            .addModifiers(Modifier.PUBLIC)
            .returns(TypeName.BOOLEAN)
            .addParameter(ParameterSpec.builder(stateType, FROM_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(
                ParameterSpec.builder(StateMachineClassNames.STRING, EVENT_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $L.permits($N, $N)", TABLE_FIELD, FROM_PARAM, EVENT_PARAM)
            .build();
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
