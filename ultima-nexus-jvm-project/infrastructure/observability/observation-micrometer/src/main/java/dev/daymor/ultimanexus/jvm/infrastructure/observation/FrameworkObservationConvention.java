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

package dev.daymor.ultimanexus.jvm.infrastructure.observation;

import java.util.Arrays;
import java.util.Set;
import java.util.function.Supplier;

import io.micrometer.common.KeyValue;
import io.micrometer.common.KeyValues;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationConvention;
import io.micrometer.observation.annotation.Observed;
import io.micrometer.observation.aop.ObservedAspect;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Logged;
import dev.daymor.ultimanexus.jvm.annotation.LoggedOperation;
import dev.daymor.ultimanexus.jvm.application.contract.logging.ObservationLoggingKeys;

/**
 * Applies the framework-standard naming and tagging policy to every
 * observation created by the generated class-level {@code @Observed}
 * weave.
 *
 * <p>
 * The convention reads the intercepted method off the join point and
 * rewrites the observation so that:
 * </p>
 * <ul>
 * <li>the <strong>metric name</strong> is the fixed
 * {@code ultima-nexus.crud}; the entity and operation ride as tag
 * dimensions rather than being baked into the name;</li>
 * <li>the <strong>contextual (span) name</strong> becomes
 * {@code {prefix}#{method}};</li>
 * <li>four low-cardinality tags — {@code entity}, {@code operation},
 * {@code layer=service}, and {@code outcome} ({@code success} when
 * the method returned, {@code failure} when it threw) — are attached
 * to every observation, so per-operation success/failure rates and
 * latencies chart from the one timer;</li>
 * <li>when the intercepted target's concrete class carries the
 * framework {@code @Logged} annotation, additional low-cardinality
 * tags ({@code ultima-nexus.logging.level}, {@code .arguments},
 * {@code .entry}, {@code .exit}, {@code .operation-allowed}) are
 * attached so the framework's logging observation handler can apply
 * the per-entity policy at runtime, with each tag overriding the
 * corresponding {@code ultima-nexus.logging.*} property only when the
 * user explicitly set the attribute on the annotation;</li>
 * <li>the {@code Observation.Context} bag is populated with two keys
 * from {@link ObservationLoggingKeys} — {@code TARGET_CLASS}
 * (the intercepted target's concrete class, used by the handler to
 * resolve a per-class SLF4J logger) and {@code ARGUMENTS_SUPPLIER}
 * (a deferred {@link Supplier} rendering the argument list only when
 * the handler decides to emit it).</li>
 * </ul>
 *
 * {@snippet :
 *
 * ObservationConvention<ObservedAspect.ObservedAspectContext> convention = new FrameworkObservationConvention();
 * }
 *
 * @author Malcolm Rozé
 * @see    ObservedAspect
 * @see    ObservationLoggingKeys
 * @since  0.9.0
 */
public final class FrameworkObservationConvention
    implements ObservationConvention<ObservedAspect.ObservedAspectContext> {

    /** Low-cardinality tag key for the entity prefix. */
    private static final String ENTITY_TAG = "entity";

    /** Low-cardinality tag key for the CRUD operation name. */
    private static final String OPERATION_TAG = "operation";

    /** Low-cardinality tag key for the hexagonal layer. */
    private static final String LAYER_TAG = "layer";

    /** Low-cardinality tag key for the operation outcome. */
    private static final String OUTCOME_TAG = "outcome";

    /** Outcome tag value when the operation completed without error. */
    private static final String OUTCOME_SUCCESS = "success";

    /** Outcome tag value when the operation threw. */
    private static final String OUTCOME_FAILURE = "failure";

    /** Fixed hexagonal-layer tag value for generated services. */
    private static final String SERVICE_LAYER = "service";

    /** Separator between entity prefix and method in the span name. */
    private static final char SPAN_SEPARATOR = '#';

    /** Fixed metric name shared by every framework CRUD observation. */
    private static final String METRIC_NAME = "ultima-nexus.crud";

    /** Tag value rendered for "true" booleans. */
    private static final String TRUE_VALUE = "true";

    /** Tag value rendered for "false" booleans. */
    private static final String FALSE_VALUE = "false";

    @Override
    public boolean supportsContext(final Observation.Context context) {

        return context instanceof ObservedAspect.ObservedAspectContext;
    }

    @Override
    public String getName() {

        return METRIC_NAME;
    }

    @Override
    public String getContextualName(final ObservedAspect.ObservedAspectContext context) {

        return prefix(context) + SPAN_SEPARATOR + methodName(context);
    }

    @Override
    public KeyValues getLowCardinalityKeyValues(final ObservedAspect.ObservedAspectContext context) {

        populateContextBag(context);
        KeyValues values
            = KeyValues.of(KeyValue.of(ENTITY_TAG, prefix(context)), KeyValue.of(OPERATION_TAG, methodName(context)),
                KeyValue.of(LAYER_TAG, SERVICE_LAYER), KeyValue.of(OUTCOME_TAG, outcome(context)));
        final Logged logged = resolveLogged(context);

        if (logged == null) {

            return values;
        }
        final String method = methodName(context);

        if (loggedAttributeSet(logged, "level")) {

            values = values.and(ObservationLoggingKeys.LEVEL_TAG, logged.level().name());
        }

        if (loggedAttributeSet(logged, "arguments")) {

            values = values.and(ObservationLoggingKeys.ARGUMENTS_TAG, booleanTag(logged.arguments()));
        }

        if (loggedAttributeSet(logged, "entry")) {

            values = values.and(ObservationLoggingKeys.ENTRY_TAG, booleanTag(logged.entry()));
        }

        if (loggedAttributeSet(logged, "exit")) {

            values = values.and(ObservationLoggingKeys.EXIT_TAG, booleanTag(logged.exit()));
        }

        if (logged.operations().length > 0) {

            values = values.and(ObservationLoggingKeys.OPERATION_ALLOWED_TAG,
                booleanTag(isOperationAllowed(logged.operations(), method)));
        }
        return values;
    }

    private static void populateContextBag(final ObservedAspect.ObservedAspectContext context) {

        final ProceedingJoinPoint joinPoint = context.getProceedingJoinPoint();
        final Object target = joinPoint.getTarget();

        if (target != null) {

            context.put(ObservationLoggingKeys.TARGET_CLASS, target.getClass());
        }
        final Object[] args = joinPoint.getArgs();
        final Supplier<String> argsRenderer = () -> Arrays.toString(args);
        context.put(ObservationLoggingKeys.ARGUMENTS_SUPPLIER, argsRenderer);
    }

    private static @Nullable Logged resolveLogged(final ObservedAspect.ObservedAspectContext context) {

        final Object target = context.getProceedingJoinPoint().getTarget();

        if (target == null) {

            return null;
        }
        return target.getClass().getAnnotation(Logged.class);
    }

    private static boolean loggedAttributeSet(final Logged logged, final String attribute) {

        try {

            final Object current = Logged.class.getMethod(attribute).invoke(logged);
            final Object dflt = Logged.class.getMethod(attribute).getDefaultValue();
            return current != null && dflt != null && !current.equals(dflt);
        } catch (final ReflectiveOperationException ignored) {

            return false;
        }
    }

    private static boolean isOperationAllowed(final LoggedOperation[] allowed, final String method) {

        return Set.of(allowed).stream().anyMatch(operation -> OperationMethodNames.methodFor(operation).equals(method));
    }

    private static String booleanTag(final boolean value) {

        if (value) {

            return TRUE_VALUE;
        }
        return FALSE_VALUE;
    }

    private static String prefix(final ObservedAspect.ObservedAspectContext context) {

        final Object target = context.getProceedingJoinPoint().getTarget();

        if (target != null) {

            final Observed observed = target.getClass().getAnnotation(Observed.class);

            if (observed != null && !observed.name().isBlank()) {

                return observed.name();
            }
        }
        return SERVICE_LAYER;
    }

    private static String methodName(final ObservedAspect.ObservedAspectContext context) {

        final ProceedingJoinPoint joinPoint = context.getProceedingJoinPoint();
        return ((MethodSignature) joinPoint.getSignature()).getMethod().getName();
    }

    private static String outcome(final ObservedAspect.ObservedAspectContext context) {

        if (context.getError() == null) {

            return OUTCOME_SUCCESS;
        }
        return OUTCOME_FAILURE;
    }
}
