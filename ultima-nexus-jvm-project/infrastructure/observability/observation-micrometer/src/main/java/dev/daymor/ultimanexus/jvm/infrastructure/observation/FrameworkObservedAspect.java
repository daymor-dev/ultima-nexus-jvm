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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.aop.ObservedAspect;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;

/**
 * Aspect that opens a Micrometer {@link Observation} around every
 * public method of a bean whose concrete class carries
 * {@code @io.micrometer.observation.annotation.Observed}.
 *
 * <p>
 * The pointcut is {@code @within(@Observed)} — a <strong>static</strong>
 * match on classes that carry the annotation. This is deliberately
 * not Micrometer's stock {@code ObservedAspect} (whose
 * {@code @within} advice is fine but is paired with a method-level
 * variant and a fixed pointcut) nor a {@code @target} runtime match:
 * {@code @target} would force Spring AOP to consider proxying
 * <em>every</em> bean and crash on {@code final} infrastructure
 * beans / {@code @ConfigurationProperties} records. Because
 * {@code @within} keys off each method's <strong>declaring type</strong>,
 * the framework's generated services re-declare every CRUD operation
 * as a thin delegating override (see the service generator) so the
 * methods are declared on the {@code @Observed} class and are
 * matched — giving full coverage of the CRUD, filtered, and bulk
 * surfaces without ever proxying unrelated beans.
 * </p>
 *
 * <p>
 * The observation is named and tagged by
 * {@link FrameworkObservationConvention}, which reads the intercepted
 * method off the {@link ObservedAspect.ObservedAspectContext} this
 * aspect supplies (reused so the convention applies identically to
 * Micrometer's own aspect). To narrow what is recorded, register a
 * Micrometer {@code ObservationPredicate} bean that filters on the
 * {@code entity} / {@code operation} tags this convention attaches.
 * </p>
 *
 * {@snippet :
 *
 * ObservationRegistry registry = ObservationRegistry.create();
 *
 * FrameworkObservedAspect aspect = new FrameworkObservedAspect(registry, new FrameworkObservationConvention());
 * }
 *
 * @author Malcolm Rozé
 * @see    FrameworkObservationConvention
 * @since  0.9.0
 */
@Aspect
public class FrameworkObservedAspect {

    /**
     * Pointcut matching public methods declared on a class annotated with {@code @Observed}.
     *
     * <p>
     * {@code @within} is a static pointcut: only classes that actually carry {@code @Observed}
     * are ever considered for proxying, so — unlike {@code @target} — it never attempts to
     * CGLIB-proxy unrelated {@code final} infrastructure beans (Spring Boot / Micrometer
     * auto-configuration classes and {@code @ConfigurationProperties} records). The generated
     * services re-declare every CRUD operation as an override (see the service generator), so
     * those methods are declared on the {@code @Observed} class and {@code @within} matches
     * them even though the framework defines their behaviour on {@code default} interface
     * methods.
     * </p>
     */
    private static final String OBSERVED_TARGET
        = "@within(io.micrometer.observation.annotation.Observed) && execution(public * *(..))";

    /** The observation registry recordings are opened on. */
    private final ObservationRegistry registry;

    /** The convention applying framework-standard naming and tags. */
    private final FrameworkObservationConvention convention;

    /**
     * Creates the aspect.
     *
     * {@snippet :
     *
     * FrameworkObservedAspect aspect = new FrameworkObservedAspect(registry, convention);
     * }
     *
     * @param registry   the observation registry.
     * @param convention the framework naming / tagging convention.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The registry and convention are framework-managed singleton beans intentionally shared; "
            + "the aspect holds the same references the container does, not a defensive copy.")
    public FrameworkObservedAspect(
        final ObservationRegistry registry, final FrameworkObservationConvention convention) {

        this.registry = registry;
        this.convention = convention;
    }

    /**
     * Observes every public method on an {@code @Observed} bean,
     * delegating to the intercepted method and recording success or
     * failure on the observation.
     *
     * @param  joinPoint the intercepted call.
     * @return           the intercepted method's return value.
     * @throws Throwable whatever the intercepted method throws,
     *                   rethrown after the observation records the
     *                   error.
     */
    @Around(OBSERVED_TARGET)
    @SuppressWarnings("checkstyle:IllegalThrows")
    public Object observe(final ProceedingJoinPoint joinPoint) throws Throwable {

        final Observation.CheckedCallable<Object, Throwable> proceed = joinPoint::proceed;
        return Observation
            .createNotStarted(convention, () -> new ObservedAspect.ObservedAspectContext(joinPoint), registry)
            .observeChecked(proceed);
    }
}
