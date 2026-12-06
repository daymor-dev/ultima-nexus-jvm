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

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.slf4j.spi.LoggingEventBuilder;

import dev.daymor.ultimanexus.jvm.annotation.LogLevel;
import dev.daymor.ultimanexus.jvm.application.contract.logging.ObservationLoggingKeys;

/**
 * Micrometer {@link ObservationHandler} that emits structured SLF4J
 * records on the start, stop, and error lifecycle of every observation
 * the framework or Spring Boot opens.
 *
 * <p>
 * The handler is the single subscriber for entry / exit / error
 * logging across the whole framework. There is no parallel codegen
 * weave or HTTP filter — the runtime observation pipeline routes both
 * the framework's per-CRUD-operation observations and Spring Boot's
 * {@code http.server.requests} observation through the same lifecycle
 * hooks.
 * </p>
 *
 * <p>
 * Per-entity behaviour is driven by the framework's {@code @Logged}
 * annotation, which the observation convention surfaces as a fixed
 * set of low-cardinality tags on every observation opened for the
 * annotated entity. The handler delegates tag-reading + default
 * resolution to {@link LoggingPolicy}; it owns only the lifecycle
 * hooks, per-class SLF4J logger resolution, and record assembly.
 * Error records are always emitted regardless of policy — the
 * responsible baseline. Each record is written to a per-class
 * {@link Logger} resolved from the
 * {@link ObservationLoggingKeys#TARGET_CLASS} key the convention
 * stashes on the {@link Observation.Context}; observations without a
 * resolvable target class fall through to a stable framework-wide
 * fallback logger named {@link #DEFAULT_LOGGER_NAME}.
 * </p>
 *
 * <p>
 * Method-argument rendering is deferred: the convention installs a
 * {@link Supplier} under
 * {@link ObservationLoggingKeys#ARGUMENTS_SUPPLIER} that is invoked
 * only when the policy says arguments must appear. The supplier
 * renders argument values through the generated entity / DTO
 * {@code toString} — fields marked {@code @Masked} are redacted
 * before the value reaches the log record.
 * </p>
 *
 * {@snippet :
 * ObservationRegistry registry = ObservationRegistry.create();
 * registry.observationConfig().observationHandler(new LoggingObservationHandler());
 * }
 *
 * @author Malcolm Rozé
 * @see    ObservationHandler
 * @see    LoggingPolicy
 * @see    ObservationLoggingKeys
 * @since  0.9.0
 */
@SuppressFBWarnings(
    value = "RV_RETURN_VALUE_IGNORED",
    justification = "SLF4J LoggingEventBuilder.addKeyValue is fluent — the returned builder is the same instance.")
public final class LoggingObservationHandler implements ObservationHandler<Observation.Context> {

    /** Default fallback logger name when the context exposes no target class. */
    public static final String DEFAULT_LOGGER_NAME = "ultima-nexus.observation";

    /** Entry message constant. */
    static final String ENTRY_MESSAGE = "framework.entry";

    /** Exit message constant. */
    static final String EXIT_MESSAGE = "framework.exit";

    /** Error message constant. */
    static final String ERROR_MESSAGE = "framework.error";

    /** Structured-field key carrying the elapsed duration in milliseconds. */
    static final String DURATION_KEY = "duration_ms";

    /** Structured-field key carrying the observation's name. */
    static final String NAME_KEY = "observation";

    /** Structured-field key carrying the rendered arguments list. */
    static final String ARGUMENTS_KEY = "arguments";

    /** Nanoseconds per millisecond. */
    private static final double NANOS_PER_MILLI = 1_000_000.0;

    /** Context-bag key for the start nanos stashed at {@code onStart}. */
    private static final String START_NANOS_KEY = "ultima-nexus.logging.start-nanos";

    /** Resolves the per-observation policy from tags + defaults. */
    private final LoggingPolicy policy;

    /** Per-class logger cache. */
    private final ConcurrentMap<Class<?>, Logger> loggerCache = new ConcurrentHashMap<>();

    /** Fallback logger when the context carries no resolvable target class. */
    private final Logger fallbackLogger = LoggerFactory.getLogger(DEFAULT_LOGGER_NAME);

    /**
     * Creates the handler with the runtime fallback policy applied
     * when an observation carries no {@code @Logged}-derived tags.
     *
     * @param defaultEntry     whether to emit {@code framework.entry}
     *                         records by default.
     * @param defaultExit      whether to emit {@code framework.exit}
     *                         records by default.
     * @param defaultArguments whether to render argument lists by
     *                         default.
     * @param defaultLevel     the SLF4J level entry / exit records
     *                         use by default.
     */
    public LoggingObservationHandler(
        final boolean defaultEntry, final boolean defaultExit, final boolean defaultArguments,
        final LogLevel defaultLevel) {

        this.policy
            = new LoggingPolicy(defaultEntry, defaultExit, defaultArguments, LoggingPolicy.mapLevel(defaultLevel));
    }

    /**
     * No-arg constructor wiring the handler with the most permissive
     * defaults — entry / exit on, arguments off, DEBUG — for direct
     * use in tests and for applications wiring the handler manually
     * without going through the auto-configuration.
     */
    public LoggingObservationHandler() {

        this(true, true, false, LogLevel.DEBUG);
    }

    @Override
    public boolean supportsContext(final Observation.Context context) {

        return true;
    }

    @Override
    public void onStart(final Observation.Context context) {

        context.put(START_NANOS_KEY, System.nanoTime());

        if (!policy.shouldEmitEntry(context)) {

            return;
        }
        final Logger logger = resolveLogger(context);
        final Level level = policy.resolveLevel(context);

        if (!logger.isEnabledForLevel(level)) {

            return;
        }
        final LoggingEventBuilder builder = logger.atLevel(level);
        addCommonFields(builder, context);
        addArgumentsIfNeeded(builder, context);
        builder.log(ENTRY_MESSAGE);
    }

    @Override
    public void onStop(final Observation.Context context) {

        if (!policy.shouldEmitExit(context)) {

            return;
        }
        final Logger logger = resolveLogger(context);
        final Level level = policy.resolveLevel(context);

        if (!logger.isEnabledForLevel(level)) {

            return;
        }
        final LoggingEventBuilder builder = logger.atLevel(level);
        addCommonFields(builder, context);
        builder.addKeyValue(DURATION_KEY, nanosToMillis(elapsedNanos(context)));
        builder.log(EXIT_MESSAGE);
    }

    @Override
    public void onError(final Observation.Context context) {

        final Logger logger = resolveLogger(context);
        final Throwable error = context.getError();
        final LoggingEventBuilder builder = logger.atError().setCause(error);
        addCommonFields(builder, context);
        builder.log(ERROR_MESSAGE);
    }

    private void addArgumentsIfNeeded(final LoggingEventBuilder builder, final Observation.Context context) {

        if (!policy.shouldRenderArguments(context)) {

            return;
        }
        final Object supplier = context.get(ObservationLoggingKeys.ARGUMENTS_SUPPLIER);

        if (supplier instanceof Supplier<?> rendered) {

            final Object value = rendered.get();

            if (value != null) {

                builder.addKeyValue(ARGUMENTS_KEY, value.toString());
            }
        }
    }

    private Logger resolveLogger(final Observation.Context context) {

        final Class<?> target = resolveTargetClass(context);

        if (target == null) {

            return fallbackLogger;
        }
        return loggerCache.computeIfAbsent(target, LoggerFactory::getLogger);
    }

    private static @Nullable Class<?> resolveTargetClass(final Observation.Context context) {

        final Object stashed = context.get(ObservationLoggingKeys.TARGET_CLASS);

        if (stashed instanceof Class<?> targetClass) {

            return userClassOf(targetClass);
        }
        return null;
    }

    private static Class<?> userClassOf(final Class<?> rawClass) {

        if (rawClass.getName().contains("$$")) {

            final Class<?> superClass = rawClass.getSuperclass();

            if (superClass != null && !superClass.equals(Object.class)) {

                return superClass;
            }
        }
        return rawClass;
    }

    private static void addCommonFields(final LoggingEventBuilder builder, final Observation.Context context) {

        builder.addKeyValue(NAME_KEY, context.getName());

        for (final KeyValue tag: context.getLowCardinalityKeyValues()) {

            if (tag.getKey().startsWith("ultima-nexus.logging.")) {

                continue;
            }
            builder.addKeyValue(tag.getKey(), tag.getValue());
        }
    }

    private static long elapsedNanos(final Observation.Context context) {

        final Object start = context.get(START_NANOS_KEY);

        if (start instanceof final Long startNanos) {

            return System.nanoTime() - startNanos;
        }
        return 0L;
    }

    private static double nanosToMillis(final long nanos) {

        return nanos / NANOS_PER_MILLI;
    }
}
