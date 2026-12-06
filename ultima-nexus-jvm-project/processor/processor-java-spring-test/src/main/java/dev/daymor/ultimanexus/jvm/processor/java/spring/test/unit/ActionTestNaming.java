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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.unit;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.CompareAndSetSurface;

/**
 * Reconstructs the names of the business-action artefacts the Spring CRUD
 * processor generates, so the action unit-test emitter can reference the
 * use-case, command, action mapper, write output port and domain type
 * without a compile dependency on the {@code processor-java-spring}
 * generators.
 *
 * <p>
 * The naming rules mirror {@code ActionNaming} and {@code DomainTypes} in
 * the Spring processor: {@code {Entity}{Verb}UseCase} /
 * {@code {Entity}{Verb}Command}, the per-entity {@code {Entity}ActionMapper},
 * and the write port — {@code {Entity}OutputPort} in {@code SAME} mode,
 * {@code {Entity}PersistenceAdapter} otherwise.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
final class ActionTestNaming {

    /** Suffix of the generated use-case bean. */
    private static final String USE_CASE_SUFFIX = "UseCase";

    /** Suffix of the generated command record. */
    private static final String COMMAND_SUFFIX = "Command";

    /** Suffix of the per-entity action bridge mapper. */
    private static final String ACTION_MAPPER_SUFFIX = "ActionMapper";

    /** Write-port suffix in {@code SAME} (NONE) mode. */
    private static final String OUTPUT_PORT_SUFFIX = "OutputPort";

    /** Write-port suffix in {@code SINGLE} / {@code SPLIT} mode. */
    private static final String PERSISTENCE_ADAPTER_SUFFIX = "PersistenceAdapter";

    /** Domain-model suffix in {@code SINGLE} / {@code SPLIT} mode (the boundary type is {@code {Entity}Model}). */
    private static final String MODEL_SUFFIX = "Model";

    /** Suffix of the generated transition-table bean a guarded use case injects. */
    private static final String TRANSITIONS_SUFFIX = "Transitions";

    /** The entity metadata whose names this helper derives. */
    private final EntityMetadata metadata;

    /** Whether the entity is in {@code NONE} DTO mode (write port is {@code OutputPort}). */
    private final boolean noneMode;

    ActionTestNaming(final EntityMetadata metadata, final boolean noneMode) {

        this.metadata = metadata;
        this.noneMode = noneMode;
    }

    String entitySimpleName() {

        return metadata.entitySimpleName();
    }

    boolean owned() {

        return metadata.owned();
    }

    boolean twoParty() {

        return metadata.ownership().twoParty();
    }

    private String verbPrefix(final ActionDescriptor action) {

        return metadata.entitySimpleName() + NamingConventions.capitalize(action.methodName());
    }

    ClassName useCaseType(final ActionDescriptor action) {

        return ClassName.get(metadata.packageName(), verbPrefix(action) + USE_CASE_SUFFIX);
    }

    ClassName commandType(final ActionDescriptor action) {

        return ClassName.get(metadata.packageName(), verbPrefix(action) + COMMAND_SUFFIX);
    }

    ClassName actionMapperType() {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + ACTION_MAPPER_SUFFIX);
    }

    /**
     * Returns the lifecycle transition the given action backs, or
     * {@code null} when the entity declares no state machine or no
     * method-level transition matches the action's method.
     *
     * @param  action the action.
     * @return        the matching transition, or {@code null}.
     */
    @Nullable
    TransitionDescriptor transitionFor(final ActionDescriptor action) {

        if (!metadata.hasStateMachine()) {

            return null;
        }

        for (final TransitionDescriptor transition: metadata.stateMachine().transitions()) {

            if (action.methodName().equals(transition.methodName())) {

                return transition;
            }
        }
        return null;
    }

    /**
     * Returns the generated {@code {Entity}Transitions} bean type the
     * guarded use case injects.
     *
     * @return the transitions bean class name.
     */
    ClassName transitionsType() {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + TRANSITIONS_SUFFIX);
    }

    /**
     * Returns whether a transition writes through the compare-and-set update of the output port rather than its plain
     * save, which the use case then calls and the test stubs and verifies.
     *
     * @return {@code true} when the transition persists conditionally.
     */
    boolean persistsConditionally() {

        return CompareAndSetSurface.persistsConditionally(metadata);
    }

    /**
     * Returns whether the entity publishes a transition event (it opts into
     * events), so the guarded use case injects an event publisher.
     *
     * @return {@code true} when the use case injects an event publisher.
     */
    boolean eventsEnabled() {

        return metadata.dtoContext().eventsConfig().publishesAny();
    }

    /**
     * Returns whether the entity persists transition history, so the guarded
     * use case injects a history port.
     *
     * @return {@code true} when the use case injects a history port.
     */
    boolean historyEnabled() {

        return metadata.stateMachine().history();
    }

    ClassName writeOutputPortType() {

        final String suffix;

        if (noneMode) {

            suffix = OUTPUT_PORT_SUFFIX;
        } else {

            suffix = PERSISTENCE_ADAPTER_SUFFIX;
        }
        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + suffix);
    }

    TypeName domainType() {

        return domainClassName();
    }

    ClassName domainClassName() {

        if (noneMode) {

            return metadata.entityTypeName();
        }
        // The application-layer model is co-located with the source type, not the
        // generated entity — they may sit in different packages.
        return ClassName.get(metadata.sourceTypeName().packageName(), metadata.entitySimpleName() + MODEL_SUFFIX);
    }

    ClassName sourceType() {

        return metadata.sourceTypeName();
    }
}
