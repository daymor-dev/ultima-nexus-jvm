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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.logging;

import io.micrometer.common.KeyValue;
import io.micrometer.common.KeyValues;
import io.micrometer.observation.Observation;
import org.jspecify.annotations.Nullable;
import org.slf4j.event.Level;

import dev.daymor.ultimanexus.jvm.annotation.LogLevel;
import dev.daymor.ultimanexus.jvm.application.contract.logging.ObservationLoggingKeys;

/**
 * Resolves the effective per-observation logging policy by overlaying
 * the {@code @Logged}-derived tags (set by the framework observation
 * convention) onto the application-wide runtime defaults injected
 * into the constructor.
 *
 * <p>
 * Per-attribute resolution: each {@code @Logged} attribute the user
 * explicitly set surfaces as a low-cardinality tag on every
 * observation opened for the annotated entity; tags absent fall
 * through to the matching application-wide default. The handler
 * consults this policy before writing any record so a single
 * observation can mix annotation-driven and property-driven
 * behaviour without coupling the handler to either.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    LoggingObservationHandler
 * @see    ObservationLoggingKeys
 * @since  0.9.0
 */
final class LoggingPolicy {

    /** Tag value meaning "true" on a low-cardinality observation tag. */
    private static final String TRUE_VALUE = "true";

    /** Default policy: entry records on. */
    private final boolean defaultEntry;

    /** Default policy: exit records on. */
    private final boolean defaultExit;

    /** Default policy: argument logging on. */
    private final boolean defaultArguments;

    /** Default policy: SLF4J level. */
    private final Level defaultLevel;

    LoggingPolicy(
        final boolean defaultEntry, final boolean defaultExit, final boolean defaultArguments,
        final Level defaultLevel) {

        this.defaultEntry = defaultEntry;
        this.defaultExit = defaultExit;
        this.defaultArguments = defaultArguments;
        this.defaultLevel = defaultLevel;
    }

    boolean shouldEmitEntry(final Observation.Context context) {

        return operationAllowed(context) && resolveBoolean(context, ObservationLoggingKeys.ENTRY_TAG, defaultEntry);
    }

    boolean shouldEmitExit(final Observation.Context context) {

        return operationAllowed(context) && resolveBoolean(context, ObservationLoggingKeys.EXIT_TAG, defaultExit);
    }

    boolean shouldRenderArguments(final Observation.Context context) {

        return resolveBoolean(context, ObservationLoggingKeys.ARGUMENTS_TAG, defaultArguments);
    }

    Level resolveLevel(final Observation.Context context) {

        final String tag = tagValue(context, ObservationLoggingKeys.LEVEL_TAG);

        if (tag == null) {

            return defaultLevel;
        }

        try {

            return mapLevel(LogLevel.valueOf(tag));
        } catch (final IllegalArgumentException ignored) {

            return defaultLevel;
        }
    }

    static Level mapLevel(final LogLevel level) {

        return switch (level) {

            case TRACE -> Level.TRACE;
            case DEBUG -> Level.DEBUG;
            case INFO -> Level.INFO;
            case WARN -> Level.WARN;
        };
    }

    private static boolean operationAllowed(final Observation.Context context) {

        final String tag = tagValue(context, ObservationLoggingKeys.OPERATION_ALLOWED_TAG);
        return tag == null || TRUE_VALUE.equals(tag);
    }

    private static
        boolean resolveBoolean(final Observation.Context context, final String tagKey, final boolean defaultValue) {

        final String tag = tagValue(context, tagKey);

        if (tag == null) {

            return defaultValue;
        }
        return TRUE_VALUE.equals(tag);
    }

    private static @Nullable String tagValue(final Observation.Context context, final String tagKey) {

        final KeyValues tags = context.getLowCardinalityKeyValues();

        for (final KeyValue tag: tags) {

            if (tagKey.equals(tag.getKey())) {

                return tag.getValue();
            }
        }
        return null;
    }
}
