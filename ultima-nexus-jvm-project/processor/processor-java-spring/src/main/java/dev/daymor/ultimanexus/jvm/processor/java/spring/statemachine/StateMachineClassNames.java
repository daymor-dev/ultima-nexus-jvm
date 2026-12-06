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

import com.squareup.javapoet.ClassName;

/**
 * Constant pool of {@link ClassName} references for the lifecycle
 * state-machine runtime types the transition generators emit.
 *
 * <p>
 * Centralised in its own helper rather than in {@code SpringClassNames}
 * so the (package, simple-name) pairs for the vendor-neutral transition
 * table and result carriers, the transition-rejected exception, and the
 * Spring component stereotype stay together. Generators reference these
 * constants instead of recomputing the pair.
 * </p>
 *
 * {@snippet :
 * builder.addField(
 *     FieldSpec.builder(ParameterizedTypeName.get(StateMachineClassNames.TRANSITION_TABLE, stateEnum), "TABLE"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.DataClass", "PMD.LongVariable"
})
public final class StateMachineClassNames {

    /** Spring bean-injection annotation package — home of {@code @Qualifier}. */
    private static final String SPRING_BEANS_ANNOTATION = "org.springframework.beans.factory.annotation";

    /** Vendor-neutral state-machine contract package. */
    private static final String CONTRACT_STATEMACHINE = "dev.daymor.ultimanexus.jvm.application.contract.statemachine";

    /** Application-exception package — home of {@code TransitionRejectedException}. */
    private static final String APPLICATION_EXCEPTION = "dev.daymor.ultimanexus.jvm.application.exception";

    /** Reactive input-port package — home of {@code ReactiveInputPortAction}. */
    private static final String INPUT_PORT_REACTIVE = "dev.daymor.ultimanexus.jvm.application.port.input.reactive";

    /** Reactive output-port package — the reactive load / save ports the use case accesses. */
    private static final String OUTPUT_PORT_REACTIVE = "dev.daymor.ultimanexus.jvm.application.port.output.reactive";

    /** The {@code java.util.concurrent} package — {@code Flow}. */
    private static final String JAVA_UTIL_CONCURRENT = "java.util.concurrent";

    /** Spring stereotype-annotation package. */
    private static final String SPRING_STEREOTYPE = "org.springframework.stereotype";

    /** Spring web-binding annotation package. */
    private static final String SPRING_WEB_BIND = "org.springframework.web.bind.annotation";

    /** Reactive event-contract package — home of {@code ReactiveEventPublisherPort}. */
    private static final String CONTRACT_EVENT = "dev.daymor.ultimanexus.jvm.application.contract.event";

    /** Reactor scheduler package — {@code Schedulers}. */
    private static final String REACTOR_SCHEDULER = "reactor.core.scheduler";

    /** The {@code java.util} package. */
    private static final String JAVA_UTIL = "java.util";

    /** The {@code java.lang} package. */
    private static final String JAVA_LANG = "java.lang";

    /** The {@code java.time} package. */
    private static final String JAVA_TIME = "java.time";

    /** {@code TransitionTable} — the immutable {@code (state, event) -> state} graph engine. */
    public static final ClassName TRANSITION_TABLE = ClassName.get(CONTRACT_STATEMACHINE, "TransitionTable");

    /** {@code TransitionResult} — the accepted / rejected transition outcome carrier. */
    public static final ClassName TRANSITION_RESULT = ClassName.get(CONTRACT_STATEMACHINE, "TransitionResult");

    /** {@code TransitionHistoryPort} — the outbound audit-trail port for committed transitions. */
    public static final ClassName TRANSITION_HISTORY_PORT
        = ClassName.get(CONTRACT_STATEMACHINE, "TransitionHistoryPort");

    /** {@code ReactiveTransitionHistoryPort} — the reactive audit-trail port, written in the transition's pipeline. */
    public static final ClassName REACTIVE_TRANSITION_HISTORY_PORT
        = ClassName.get(CONTRACT_STATEMACHINE, "ReactiveTransitionHistoryPort");

    /** {@code TransitionHandler} — the blocking per-transition side effect. */
    public static final ClassName TRANSITION_HANDLER = ClassName.get(CONTRACT_STATEMACHINE, "TransitionHandler");

    /** {@code ReactiveTransitionHandler} — the reactive per-transition side effect. */
    public static final ClassName REACTIVE_TRANSITION_HANDLER
        = ClassName.get(CONTRACT_STATEMACHINE, "ReactiveTransitionHandler");

    /** {@code TransitionContext} — what a handler is told about its transition. */
    public static final ClassName TRANSITION_CONTEXT = ClassName.get(CONTRACT_STATEMACHINE, "TransitionContext");

    /** {@code @Qualifier} — selects the handler bean a transition names. */
    public static final ClassName QUALIFIER = ClassName.get(SPRING_BEANS_ANNOTATION, "Qualifier");

    /** {@code TransitionRecord} — one lifecycle-transition audit entry. */
    public static final ClassName TRANSITION_RECORD = ClassName.get(CONTRACT_STATEMACHINE, "TransitionRecord");

    /** {@code java.time.Instant} — the transition timestamp. */
    public static final ClassName INSTANT = ClassName.get(JAVA_TIME, "Instant");

    /** {@code TransitionRejectedException} — thrown when a guard or graph refuses a transition. */
    public static final ClassName TRANSITION_REJECTED_EXCEPTION
        = ClassName.get(APPLICATION_EXCEPTION, "TransitionRejectedException");

    /** {@code @Component} — marks the generated transition-table bean. */
    public static final ClassName COMPONENT = ClassName.get(SPRING_STEREOTYPE, "Component");

    /** {@code @GetMapping} — maps the transitions query endpoint. */
    public static final ClassName GET_MAPPING = ClassName.get(SPRING_WEB_BIND, "GetMapping");

    /** {@code @PostMapping} — maps a type-level transition drive endpoint. */
    public static final ClassName POST_MAPPING = ClassName.get(SPRING_WEB_BIND, "PostMapping");

    /** {@code @PathVariable} — binds the entity id path segment. */
    public static final ClassName PATH_VARIABLE = ClassName.get(SPRING_WEB_BIND, "PathVariable");

    /** {@code java.util.Set} — the legal-events return type. */
    public static final ClassName SET = ClassName.get(JAVA_UTIL, "Set");

    /** {@code java.util.Objects} — the null-safe state comparison of an action's state guard. */
    public static final ClassName OBJECTS = ClassName.get(JAVA_UTIL, "Objects");

    /** {@code java.util.Optional} — the {@code target} lookup return type. */
    public static final ClassName OPTIONAL = ClassName.get(JAVA_UTIL, "Optional");

    /** {@code java.lang.String} — the event-name parameter and set-element type. */
    public static final ClassName STRING = ClassName.get(JAVA_LANG, "String");

    /** {@code ReactiveEventPublisherPort} — the reactive transition-event publication seam. */
    public static final ClassName REACTIVE_EVENT_PUBLISHER_PORT
        = ClassName.get(CONTRACT_EVENT, "ReactiveEventPublisherPort");

    /** Reactor {@code Schedulers} — supplies the bounded-elastic worker for the blocking history write. */
    public static final ClassName SCHEDULERS = ClassName.get(REACTOR_SCHEDULER, "Schedulers");

    /** {@code ReactiveInputPortAction} — the neutral base of a reactive transition use case. */
    public static final ClassName REACTIVE_INPUT_PORT_ACTION
        = ClassName.get(INPUT_PORT_REACTIVE, "ReactiveInputPortAction");

    /** {@code ReactiveOutputPortFindById} — the reactive load port the use case accessor returns. */
    public static final ClassName REACTIVE_OUTPUT_PORT_FIND_BY_ID
        = ClassName.get(OUTPUT_PORT_REACTIVE, "ReactiveOutputPortFindById");

    /** {@code ReactiveOutputPortSave} — the reactive save port the use case accessor returns. */
    public static final ClassName REACTIVE_OUTPUT_PORT_SAVE
        = ClassName.get(OUTPUT_PORT_REACTIVE, "ReactiveOutputPortSave");

    /** {@code ReactiveOutputPortUpdateById} — the port a transition writes the loaded row back through. */
    public static final ClassName REACTIVE_OUTPUT_PORT_UPDATE_BY_ID
        = ClassName.get(OUTPUT_PORT_REACTIVE, "ReactiveOutputPortUpdateById");

    /** {@code ReactiveInputPortFindByIdOwned} — the scope-taking find-by-id input port of an owned entity. */
    public static final ClassName REACTIVE_INPUT_PORT_FIND_BY_ID_OWNED
        = ClassName.get(INPUT_PORT_REACTIVE, "ReactiveInputPortFindByIdOwned");

    /** {@code ReactiveInputPortFindById} — the reactive find-by-id input port the controller reads state through. */
    public static final ClassName REACTIVE_INPUT_PORT_FIND_BY_ID
        = ClassName.get(INPUT_PORT_REACTIVE, "ReactiveInputPortFindById");

    /** {@code NotFoundException} — raised when the transition's target entity is absent. */
    public static final ClassName NOT_FOUND_EXCEPTION = ClassName.get(APPLICATION_EXCEPTION, "NotFoundException");

    /** {@code java.util.concurrent.Flow} — the JDK-native reactive contract the use case returns. */
    public static final ClassName FLOW = ClassName.get(JAVA_UTIL_CONCURRENT, "Flow");

    private StateMachineClassNames() {

        // Not instantiable
    }
}
