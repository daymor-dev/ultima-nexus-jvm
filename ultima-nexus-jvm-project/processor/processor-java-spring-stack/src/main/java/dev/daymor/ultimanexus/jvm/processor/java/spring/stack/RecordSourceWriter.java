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

import java.util.Map;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionCommandRecordGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.EntityEventRecordGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.TypeTransitionUseCaseGenerator;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Writes the record sources an entity implies: its query requests, its lifecycle
 * events and its action commands.
 *
 * <p>
 * Separate from {@link StackGenerationOrchestrator} because writing a source is a
 * different job from building a {@code JavaFile}: these are rendered as text and
 * handed to the filer directly, and grouping them here keeps the orchestrator to
 * the files it assembles.
 * </p>
 *
 * {@snippet :
 *
 * new RecordSourceWriter("proc.Name").writeRecordSources(environment, origin, queryConfig, metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    StackGenerationOrchestrator
 * @since  0.9.0
 */
final class RecordSourceWriter {

    /** The canonical processor name stamped on the generated output. */
    private final String processorName;

    /**
     * Creates the writer.
     *
     * @param generatorName the canonical processor name stamped on the output.
     */
    RecordSourceWriter(final String generatorName) {

        this.processorName = generatorName;
    }

    /**
     * Writes the raw-source artefacts that cannot be expressed via
     * a JavaPoet {@code JavaFile} — currently the typed
     * {@code {Entity}FilterRequest} record. Callers invoke this
     * after writing the files returned by
     * {@link #generateAll(EntityMetadata, EntityJpaDetections, QueryConfig)},
     * sharing the same environment.
     *
     * <p>
     * The typed record is emitted whenever the query config is
     * enabled (filter or count) AND when the entity's CRUD
     * operation set carries the {@code COUNT} operation
     * (auto-derived from {@code @GenerateApplication} or any
     * {@code CrudOperationSet.all()} variant). In the latter case
     * a synthetic count-only config is constructed from
     * {@code metadata} so the unified filtered count chain has an
     * (empty) typed filter request to bind against.
     * </p>
     *
     * <p>
     * Records cannot be emitted by JavaPoet 1.13; the typed
     * filter-request record is therefore rendered as source text and
     * written through the environment's raw-source sink.
     * </p>
     *
     * @param environment the environment the sources are written through.
     * @param origin      the declaration the sources were generated from.
     * @param queryConfig the resolved query configuration.
     * @param metadata    the entity metadata used to synthesise the
     *                    count-only config when the resolved
     *                    config is disabled and count is
     *                    auto-derived.
     */
    void writeRecordSources(
        final SourceEnvironment environment, final SourceElement origin, final QueryConfig queryConfig,
        final EntityMetadata metadata) {

        writeEventRecords(environment, origin, metadata);
        writeActionCommandRecords(environment, origin, metadata);
        TypeTransitionUseCaseGenerator.writeCommandRecords(environment, origin, metadata, processorName);
        new ChildrenCreationCoordinator(metadata, processorName, note -> {

            // The note is reported once, where the use case and controller are generated.
        }).writeRecords(environment, origin);

        for (final Map.Entry<String, String> entry: renderQueryRecordSources(queryConfig, metadata).entrySet()) {

            environment.output().writeSource(entry.getKey(), entry.getValue(), origin);
        }
    }

    /**
     * Renders the typed query request records as source text, keyed by
     * qualified name, without writing them.
     *
     * <p>
     * The peer of
     * {@link #writeRecordSources(SourceEnvironment, SourceElement, QueryConfig, EntityMetadata)}
     * for a caller that renders the records without writing them.
     * </p>
     *
     * {@snippet :
     *
     * Map<String, String> records = orchestrator.renderQueryRecordSources(queryConfig, metadata);
     * }
     *
     * @param  queryConfig the resolved query block
     * @param  metadata    the entity metadata
     * @return             the rendered sources, keyed by qualified name
     */
    Map<String, String> renderQueryRecordSources(final QueryConfig queryConfig, final EntityMetadata metadata) {

        return QueryRecordSourceRenderer.render(queryConfig, metadata, processorName);
    }

    /**
     * Writes the per-action command record sources — one
     * {@code {Entity}{Verb}Command} per action — when the entity declares
     * actions and carries any input adapter (REST or messaging). The
     * command carries the action's target id (for instance shapes) and one
     * component per parameter; a controller binds its request body to it,
     * and a message consumer deserializes its payload into it.
     *
     * @param environment the environment the records are written through.
     * @param origin      the declaration the records were generated from.
     * @param metadata    the entity metadata.
     */
    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    void writeActionCommandRecords(
        final SourceEnvironment environment, final SourceElement origin, final EntityMetadata metadata) {

        if (!metadata.hasActions() || !metadata.adapterPlan().hasAnyInput()) {

            return;
        }
        final ActionNaming naming = new ActionNaming(metadata);

        for (final ActionDescriptor action: metadata.actions().actions()) {

            final TypeName idType;

            if (action.operatesOnTarget()) {

                idType = metadata.boxedIdType();
            } else {

                idType = null;
            }
            new ActionCommandRecordGenerator(metadata.packageName(), naming.commandType(action).simpleName(), idType,
                action, processorName).write(environment, origin);
        }
    }

    /**
     * Writes the entity's lifecycle-event record sources: the CRUD
     * {@code Created} / {@code Updated} / {@code DeletedEvent} records the
     * {@code @Events} configuration publishes (or all of them when a
     * messaging-output adapter needs them as wire payloads), plus the
     * {@code TransitionedEvent} when the entity declares a state machine and
     * opts into events.
     *
     * @param environment the environment the records are written through.
     * @param origin      the declaration the records were generated from.
     * @param metadata    the entity metadata.
     */
    void writeEventRecords(
        final SourceEnvironment environment, final SourceElement origin, final EntityMetadata metadata) {

        final EntityEventRecordGenerator eventRecords = new EntityEventRecordGenerator(metadata, processorName);

        if (metadata.adapterPlan().hasMessagingOutput() || metadata.adapterPlan().hasReactiveMessagingOutput()) {

            eventRecords.writeAll(environment, origin);
        } else {

            eventRecords.write(environment, origin);
        }

        if (metadata.hasStateMachine() && metadata.dtoContext().eventsConfig().publishesAny()) {

            eventRecords.writeTransitionedEvent(environment, origin);
        }
    }
}
