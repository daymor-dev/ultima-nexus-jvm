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

package dev.daymor.ultimanexus.jvm.processor.java.spring.event;

import java.util.Locale;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventOperation;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Emits the per-entity domain-event records — {@code {Entity}CreatedEvent},
 * {@code {Entity}UpdatedEvent}, {@code {Entity}DeletedEvent} — one per
 * lifecycle change the entity's {@code @Events.publish()} selects.
 *
 * <p>
 * Each record carries an immutable snapshot of the entity's domain type
 * and implements {@code EntityEvent<Domain>}, returning its fixed
 * {@code EventType}. The records live in the entity's {@code .event}
 * sub-package so the generated service can publish them and consumers
 * can listen on a typed record or on {@code EntityEvent<?>}.
 * </p>
 *
 * <p>
 * Records are emitted as raw source text through
 * {@link dev.daymor.ultimanexus.jvm.processor.source.SourceOutput#writeSource(String, String, dev.daymor.ultimanexus.jvm.processor.source.SourceElement)}
 * because JavaPoet 1.13 has no native record support — matching the
 * existing typed-request record emitters.
 * </p>
 *
 * {@snippet :
 * new EntityEventRecordGenerator(metadata, "proc.Name").write(environment, origin);
 * }
 *
 * @author Malcolm Rozé
 * @see    "dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent"
 * @since  0.9.0
 */
@Internal
@SuppressWarnings({
    "PMD.ConsecutiveLiteralAppends", "PMD.ConsecutiveAppendsShouldReuse"
})
public final class EntityEventRecordGenerator {

    /** Sub-package the generated event records live in. */
    public static final String EVENT_SUBPACKAGE = "event";

    /** {@code EntityEvent} contract FQN. */
    private static final String ENTITY_EVENT_FQN = "dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent";

    /** {@code EventType} contract FQN. */
    private static final String EVENT_TYPE_FQN = "dev.daymor.ultimanexus.jvm.application.contract.event.EventType";

    /** Suffix appended to the entity name for each event record. */
    private static final String EVENT_SUFFIX = "Event";

    /** {@code EventType} constant name for a lifecycle transition. */
    private static final String TRANSITIONED_TYPE = "TRANSITIONED";

    /** Lead-in for an import statement. */
    private static final String IMPORT_LEADIN = "import ";

    /** Statement-terminating semicolon followed by a newline. */
    private static final String SEMICOLON_NL = ";\n";

    /** The entity metadata the events are generated for. */
    private final EntityMetadata metadata;

    /** Canonical processor name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a generator for the given entity metadata.
     *
     * @param metadata      the entity metadata.
     * @param processorName the canonical processor name written to
     *                      {@code @Generated}.
     */
    public EntityEventRecordGenerator(final EntityMetadata metadata, final String processorName) {

        this.metadata = metadata;
        this.processorName = processorName;
    }

    /**
     * Writes a record source file for every lifecycle change the
     * entity's {@code @Events} configuration publishes. A no-op when
     * {@code @Events} is absent or publishes nothing.
     *
     * @param environment the environment the records are written through.
     * @param origin      the declaration the records were generated from.
     */
    public void write(final SourceEnvironment environment, final SourceElement origin) {

        final EventsConfig events = metadata.dtoContext().eventsConfig();

        if (!events.publishesAny()) {

            return;
        }
        final ClassName domain = DomainTypes.domainOf(metadata);
        final String eventPackage = metadata.packageName() + '.' + EVENT_SUBPACKAGE;

        for (final EventOperation operation: EventOperation.values()) {

            if (events.publishes(operation)) {

                writeRecord(environment, origin, eventPackage, domain, operation);
            }
        }
    }

    /**
     * Writes the record source for every lifecycle change
     * unconditionally, regardless of the {@code @Events} configuration.
     *
     * <p>
     * Used by the messaging output adapter, whose publish-instead-of-
     * persist write path needs the event records as its wire payloads
     * even when the entity carries no {@code @Events} annotation.
     * </p>
     *
     * @param environment the environment the records are written through.
     * @param origin      the declaration the records were generated from.
     */
    public void writeAll(final SourceEnvironment environment, final SourceElement origin) {

        final ClassName domain = DomainTypes.domainOf(metadata);
        final String eventPackage = metadata.packageName() + '.' + EVENT_SUBPACKAGE;

        for (final EventOperation operation: EventOperation.values()) {

            writeRecord(environment, origin, eventPackage, domain, operation);
        }
    }

    /**
     * Returns the simple name of the event record for the given
     * lifecycle change — {@code {Entity}CreatedEvent} etc.
     *
     * @param  entitySimpleName the entity's simple name.
     * @param  operation        the lifecycle change.
     * @return                  the event record simple name.
     */
    public static String eventSimpleName(final String entitySimpleName, final EventOperation operation) {

        return entitySimpleName + capitalize(operation.name()) + EVENT_SUFFIX;
    }

    /**
     * Writes the {@code {Entity}TransitionedEvent} record published when a
     * guarded lifecycle transition commits. Generated only for
     * {@code @StateMachine} entities, independently of the entity's
     * {@code @Events} configuration, so the transition publish always has a
     * payload type even when no CRUD events are configured.
     *
     * @param environment the environment the record is written through.
     * @param origin      the declaration the record was generated from.
     */
    public void writeTransitionedEvent(final SourceEnvironment environment, final SourceElement origin) {

        final ClassName domain = DomainTypes.domainOf(metadata);
        final String eventPackage = metadata.packageName() + '.' + EVENT_SUBPACKAGE;
        final String simpleName = transitionedEventSimpleName(metadata.entitySimpleName());
        final String source = renderSource(eventPackage, domain, TRANSITIONED_TYPE, simpleName);
        environment.output().writeSource(eventPackage + '.' + simpleName, source, origin);
    }

    /**
     * Returns the simple name of the transition event record for the
     * entity — {@code {Entity}TransitionedEvent}.
     *
     * @param  entitySimpleName the entity's simple name.
     * @return                  the transition event record simple name.
     */
    public static String transitionedEventSimpleName(final String entitySimpleName) {

        return entitySimpleName + capitalize(TRANSITIONED_TYPE) + EVENT_SUFFIX;
    }

    private void writeRecord(
        final SourceEnvironment environment, final SourceElement origin, final String eventPackage,
        final ClassName domain, final EventOperation operation) {

        final String simpleName = eventSimpleName(metadata.entitySimpleName(), operation);
        final String source = renderSource(eventPackage, domain, operation.name(), simpleName);
        environment.output().writeSource(eventPackage + '.' + simpleName, source, origin);
    }

    private String renderSource(
        final String eventPackage, final ClassName domain, final String eventTypeName, final String simpleName) {

        final String domainFqn = domain.canonicalName();
        final String domainSimple = domain.simpleName();
        final boolean domainImported = !eventPackage.equals(domain.packageName());
        final StringBuilder out = new StringBuilder(512);
        out.append("package ").append(eventPackage).append(";\n\n");
        out.append(IMPORT_LEADIN).append("javax.annotation.processing.Generated;\n\n");
        out.append(IMPORT_LEADIN).append(ENTITY_EVENT_FQN).append(SEMICOLON_NL);
        out.append(IMPORT_LEADIN).append(EVENT_TYPE_FQN).append(SEMICOLON_NL);

        if (domainImported) {

            out.append(IMPORT_LEADIN).append(domainFqn).append(SEMICOLON_NL);
        }
        out.append('\n');
        out.append("@Generated(\"").append(processorName).append("\")\n");
        out.append("public record ").append(simpleName).append('(').append(domainSimple).append(" entity)\n");
        out.append("    implements EntityEvent<").append(domainSimple).append("> {\n\n");
        out.append("    @Override\n");
        out.append("    public EventType type() {\n\n");
        out.append("        return EventType.").append(eventTypeName).append(";\n");
        out.append("    }\n");
        out.append("}\n");
        return out.toString();
    }

    private static String capitalize(final String value) {

        return value.charAt(0) + value.substring(1).toLowerCase(Locale.ROOT);
    }
}
