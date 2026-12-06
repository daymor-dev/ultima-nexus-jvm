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

package dev.daymor.ultimanexus.jvm.processor.common.event;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the {@code @Events} annotation off a language-neutral declaration into
 * an {@link EventsConfig}.
 *
 * <p>
 * A declaration carrying no {@code @Events} resolves to
 * {@link EventsConfig#disabled()}. An annotation that supplies no
 * {@code publish} list publishes every operation, so narrowing is opt-in;
 * an unrecognised token is reported rather than silently dropped, because a
 * misspelled operation would otherwise disable an event nobody notices is
 * missing.
 * </p>
 *
 * {@snippet :
 *
 * EventsConfig config = SourceEventsConfigReader.read(sourceType, environment);
 *
 * if (config.enabled()) {
 *
 *     // emit the publisher for config.operations()
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    EventsConfig
 * @since  0.9.0
 */
public final class SourceEventsConfigReader {

    /** The {@code @Events} annotation FQN. */
    private static final String EVENTS_FQN = "dev.daymor.ultimanexus.jvm.annotation.Events";

    /** {@code publish} attribute name. */
    private static final String PUBLISH_ATTR = "publish";

    /** {@code on} attribute name. */
    private static final String ON_ATTR = "on";

    /** {@code outbox} attribute name. */
    private static final String OUTBOX_ATTR = "outbox";

    /** {@code async} attribute name. */
    private static final String ASYNC_ATTR = "async";

    private SourceEventsConfigReader() {

        // Not instantiable
    }

    /**
     * Reads the events configuration from a language-neutral declaration.
     *
     * {@snippet :
     *
     * EventsConfig config = SourceEventsConfigReader.read(sourceType, environment);
     * }
     *
     * @param  sourceType  the annotated declaration.
     * @param  environment the diagnostic sink used to report unrecognised
     *                     attribute values, or {@code null} outside a
     *                     processing round.
     * @return             the resolved {@link EventsConfig}, never
     *                     {@code null}.
     */
    public static EventsConfig read(final SourceType sourceType, final @Nullable SourceEnvironment environment) {

        final Optional<SourceAnnotation> events = sourceType.annotation(EVENTS_FQN);

        if (events.isEmpty()) {

            return EventsConfig.disabled();
        }
        final SourceAnnotation annotation = events.get();
        return new EventsConfig(true, readOperations(annotation, sourceType, environment),
            readPhase(annotation, sourceType, environment), annotation.booleanValue(OUTBOX_ATTR).orElse(false),
            annotation.booleanValue(ASYNC_ATTR).orElse(false));
    }

    private static Set<EventOperation> readOperations(
        final SourceAnnotation annotation, final SourceType sourceType, final @Nullable SourceEnvironment environment) {

        final List<String> tokens = annotation.stringArrayValue(PUBLISH_ATTR);

        if (tokens.isEmpty()) {

            return EnumSet.allOf(EventOperation.class);
        }
        final Set<EventOperation> resolved = EnumSet.noneOf(EventOperation.class);

        for (final String token: tokens) {

            final EventOperation operation = operationOf(token);

            if (operation == null) {

                report(environment, sourceType,
                    "Unknown @Events.publish value '" + token + "'. Allowed values are CREATED, UPDATED, DELETED.");
            } else {

                resolved.add(operation);
            }
        }
        return resolved;
    }

    private static EventDeliveryPhase readPhase(
        final SourceAnnotation annotation, final SourceType sourceType, final @Nullable SourceEnvironment environment) {

        final Optional<String> token = annotation.stringValue(ON_ATTR);

        if (token.isEmpty()) {

            return EventDeliveryPhase.AFTER_COMMIT;
        }
        final EventDeliveryPhase resolved = EventDeliveryPhase.fromName(token.get());

        if (resolved == null) {

            report(environment, sourceType,
                "Unknown @Events.on value '"
                    + token.get()
                    + "'. Allowed values are AFTER_COMMIT, BEFORE_COMMIT, AFTER_ROLLBACK, AFTER_COMPLETION.");
            return EventDeliveryPhase.AFTER_COMMIT;
        }
        return resolved;
    }

    private static @Nullable EventOperation operationOf(final String token) {

        for (final EventOperation operation: EventOperation.values()) {

            if (operation.name().equals(token)) {

                return operation;
            }
        }
        return null;
    }

    private static
        void report(final @Nullable SourceEnvironment environment, final SourceType sourceType, final String message) {

        if (environment != null) {

            environment.error(message, sourceType);
        }
    }
}
