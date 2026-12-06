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

import java.lang.reflect.Method;
import java.util.stream.Collectors;

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.annotation.Observed;
import io.micrometer.observation.aop.ObservedAspect;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

/**
 * Unit tests for {@link FrameworkObservationConvention}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class FrameworkObservationConventionTest {

    /** Sample entity prefix carried by the class-level annotation. */
    private static final String PREFIX = "company";

    /** Name of the reflected method used as the intercepted target. */
    private static final String METHOD = "sampleMethod";

    /** Fixed hexagonal-layer tag value. */
    private static final String SERVICE = "service";

    /** Low-cardinality outcome tag key. */
    private static final String OUTCOME = "outcome";

    /** The convention under test. */
    private final FrameworkObservationConvention convention = new FrameworkObservationConvention();

    /** Mocked AspectJ join point exposing the intercepted method and target. */
    @Mock
    private ProceedingJoinPoint joinPoint;

    /** Mocked method signature returning the reflected method. */
    @Mock
    private MethodSignature signature;

    private ObservedAspect.ObservedAspectContext contextFor(final Object target) throws NoSuchMethodException {

        final Method method = target.getClass().getDeclaredMethod(METHOD);
        given(this.joinPoint.getSignature()).willReturn(this.signature);
        given(this.signature.getMethod()).willReturn(method);
        given(this.joinPoint.getTarget()).willReturn(target);
        return new ObservedAspect.ObservedAspectContext(this.joinPoint);
    }

    @Test
    void shouldUseFixedFrameworkMetricName() {

        assertThat(this.convention.getName()).isEqualTo("ultima-nexus.crud");
    }

    @Test
    void shouldSupportObservedAspectContext() {

        final ObservedAspect.ObservedAspectContext context = new ObservedAspect.ObservedAspectContext(this.joinPoint);

        assertThat(this.convention.supportsContext(context)).isTrue();
    }

    @Test
    void shouldNotSupportOtherContext() {

        assertThat(this.convention.supportsContext(new Observation.Context())).isFalse();
    }

    @Test
    void shouldBuildContextualNameFromPrefixAndMethod() throws NoSuchMethodException {

        final ObservedAspect.ObservedAspectContext context = contextFor(new ObservedTarget());

        assertThat(this.convention.getContextualName(context)).isEqualTo(PREFIX + "#" + METHOD);
    }

    @Test
    void shouldTagEntityOperationAndLayer() throws NoSuchMethodException {

        final ObservedAspect.ObservedAspectContext context = contextFor(new ObservedTarget());

        assertThat(this.convention.getLowCardinalityKeyValues(context)
            .stream()
            .collect(Collectors.toMap(KeyValue::getKey, KeyValue::getValue))).containsEntry("entity", PREFIX)
            .containsEntry("operation", METHOD)
            .containsEntry("layer", SERVICE);
    }

    @Test
    void shouldTagOutcomeSuccessWhenNoError() throws NoSuchMethodException {

        final ObservedAspect.ObservedAspectContext context = contextFor(new ObservedTarget());

        assertThat(this.convention.getLowCardinalityKeyValues(context)
            .stream()
            .collect(Collectors.toMap(KeyValue::getKey, KeyValue::getValue))).containsEntry(OUTCOME, "success");
    }

    @Test
    void shouldTagOutcomeFailureWhenErrorSet() throws NoSuchMethodException {

        final ObservedAspect.ObservedAspectContext context = contextFor(new ObservedTarget());
        context.setError(new IllegalStateException("boom"));

        assertThat(this.convention.getLowCardinalityKeyValues(context)
            .stream()
            .collect(Collectors.toMap(KeyValue::getKey, KeyValue::getValue))).containsEntry(OUTCOME, "failure");
    }

    @Test
    void shouldFallBackToServiceLayerWhenTargetUnannotated() throws NoSuchMethodException {

        final ObservedAspect.ObservedAspectContext context = contextFor(new UnannotatedTarget());

        assertThat(this.convention.getContextualName(context)).isEqualTo(SERVICE + "#" + METHOD);
    }

    /** Stub target whose concrete class carries {@code @Observed(name = "company")}. */
    @Observed(name = PREFIX)
    static final class ObservedTarget {

        void sampleMethod() {

            // Reflection target for the simulated intercepted method.
        }
    }

    /** Stub target with no {@code @Observed} annotation. */
    static final class UnannotatedTarget {

        void sampleMethod() {

            // Reflection target for the blank-prefix fallback case.
        }
    }
}
