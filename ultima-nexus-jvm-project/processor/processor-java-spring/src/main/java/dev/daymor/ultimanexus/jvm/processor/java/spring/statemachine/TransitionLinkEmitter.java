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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;

/**
 * Emits the state-conditional HATEOAS transition links into a generated
 * link-builder method body.
 *
 * <p>
 * For a {@code @StateMachine} entity this writes a {@code switch} over the
 * state enum that, per source state, adds one {@code _links.<event>}
 * affordance for each legal outgoing event — each pointing at the event's
 * transition sub-resource. A client following the representation therefore
 * sees only the transitions the current state permits; illegal events are
 * simply absent. The legal set is fixed at generation time from the
 * {@code @Transition} graph, so no runtime table lookup is needed for the
 * links. Kept out of the shared link-builder generator so the state-machine
 * imports and the per-state grouping stay isolated to this concern.
 * </p>
 *
 * {@snippet :
 *
 * new TransitionLinkEmitter(metadata, "entity", "urlPrefix", "COLLECTION_PATH", "ID_SEGMENT").emitInto(methodBuilder);
 *
 * // Writes:
 * // switch (entity.getStatus()) {
 * // case DRAFT -> {
 * // bagBuilder.add("submit", urlPrefix + COLLECTION_PATH + ID_SEGMENT + entity.getId() + "/" + "submit");
 * // }
 * // default -> { ... }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    TransitionTableGenerator
 * @since  0.9.0
 */
public final class TransitionLinkEmitter {

    /** The entity metadata supplying the state machine and state getter. */
    private final EntityMetadata metadata;

    /** The link-builder method's entity-parameter name. */
    private final String entityParam;

    /** The link-builder method's url-prefix parameter name. */
    private final String urlPrefixParam;

    /** The link-builder's collection-path constant field name. */
    private final String collectionPathField;

    /** The link-builder's id-segment constant field name. */
    private final String idSegmentField;

    /**
     * Creates an emitter bound to a link-builder method's local names.
     *
     * @param entityMetadata      the entity metadata.
     * @param entityParameter     the entity-parameter name in the method.
     * @param urlPrefixParameter  the url-prefix parameter name.
     * @param collectionPathConst the collection-path constant field name.
     * @param idSegmentConst      the id-segment constant field name.
     */
    public TransitionLinkEmitter(
        final EntityMetadata entityMetadata, final String entityParameter, final String urlPrefixParameter,
        final String collectionPathConst, final String idSegmentConst) {

        this.metadata = entityMetadata;
        this.entityParam = entityParameter;
        this.urlPrefixParam = urlPrefixParameter;
        this.collectionPathField = collectionPathConst;
        this.idSegmentField = idSegmentConst;
    }

    /**
     * Emits the per-state transition-link {@code switch} into the method,
     * or nothing when the entity declares no state machine.
     *
     * @param method the link-builder method being assembled.
     */
    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    public void emitInto(final MethodSpec.Builder method) {

        final StateMachineDescriptor machine = metadata.stateMachine();
        final TypeName stateType = machine.stateEnumType();

        if (stateType == null) {

            return;
        }
        final String stateGetter = GetterNames.toGetterName(machine.stateField(), stateType);
        method.beginControlFlow("if ($N.$L() == null)", entityParam, stateGetter);
        method.addStatement("return $N.build()", "bagBuilder");
        method.endControlFlow();
        method.beginControlFlow("switch ($N.$L())", entityParam, stateGetter);
        final Map<String, List<TransitionDescriptor>> byState = new LinkedHashMap<>();

        for (final TransitionDescriptor transition: machine.publicTransitions()) {

            byState.computeIfAbsent(transition.from(), key -> new ArrayList<>()).add(transition);
        }

        for (final Map.Entry<String, List<TransitionDescriptor>> entry: byState.entrySet()) {

            emitCase(method, entry.getKey(), entry.getValue());
        }
        method.addCode("default -> {\n");
        method.addCode("    // terminal state — no outgoing transitions\n");
        method.addCode("}\n");
        method.endControlFlow();
    }

    private void emitCase(
        final MethodSpec.Builder method, final String state, final List<TransitionDescriptor> transitions) {

        method.beginControlFlow("case $L ->", state);

        for (final TransitionDescriptor transition: transitions) {

            method.addStatement("bagBuilder.add($S, $N + $N + $N + $N.getId() + $S + $S)", transition.event(),
                urlPrefixParam, collectionPathField, idSegmentField, entityParam, "/", transition.event());
        }
        method.endControlFlow();
    }
}
