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

import io.micrometer.observation.annotation.Observed;
import io.micrometer.observation.tck.TestObservationRegistry;
import io.micrometer.observation.tck.TestObservationRegistryAssert;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

/**
 * Unit tests for {@link FrameworkObservedAspect} proving it opens a
 * framework-named, framework-tagged observation around an
 * intercepted call and records errors.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class FrameworkObservedAspectTest {

    /** Fixed framework metric name. */
    private static final String METRIC = "ultima-nexus.crud";

    /** Sample entity prefix. */
    private static final String COMPANY = "company";

    /** Sample intercepted method name. */
    private static final String SAVE = "save";

    /** Mocked AspectJ join point. */
    @Mock
    private ProceedingJoinPoint joinPoint;

    /** Mocked method signature. */
    @Mock
    private MethodSignature signature;

    private void stubJoinPoint() throws NoSuchMethodException {

        final Method method = ObservedTarget.class.getDeclaredMethod(SAVE);
        given(this.joinPoint.getSignature()).willReturn(this.signature);
        given(this.signature.getMethod()).willReturn(method);
        given(this.joinPoint.getTarget()).willReturn(new ObservedTarget());
    }

    @Test
    void shouldOpenFrameworkObservationAndProceed() throws Throwable {

        final TestObservationRegistry registry = TestObservationRegistry.create();
        final FrameworkObservedAspect aspect
            = new FrameworkObservedAspect(registry, new FrameworkObservationConvention());
        stubJoinPoint();
        final CompanyEntityStub result = new CompanyEntityStub();
        given(this.joinPoint.proceed()).willReturn(result);

        final Object actual = aspect.observe(this.joinPoint);

        assertThat(actual).isSameAs(result);
        TestObservationRegistryAssert.assertThat(registry)
            .hasObservationWithNameEqualTo(METRIC)
            .that()
            .hasContextualNameEqualTo(COMPANY + "#" + SAVE)
            .hasLowCardinalityKeyValue("entity", COMPANY)
            .hasLowCardinalityKeyValue("operation", SAVE)
            .hasLowCardinalityKeyValue("layer", "service");
    }

    @Test
    void shouldRecordErrorAndRethrow() throws Throwable {

        final TestObservationRegistry registry = TestObservationRegistry.create();
        final FrameworkObservedAspect aspect
            = new FrameworkObservedAspect(registry, new FrameworkObservationConvention());
        stubJoinPoint();
        final IllegalStateException failure = new IllegalStateException("boom");
        given(this.joinPoint.proceed()).willThrow(failure);

        assertThatThrownBy(() -> aspect.observe(this.joinPoint)).isSameAs(failure);
        TestObservationRegistryAssert.assertThat(registry).hasObservationWithNameEqualTo(METRIC);
    }

    /** Stub target whose concrete class carries {@code @Observed}. */
    @Observed(name = COMPANY)
    static final class ObservedTarget {

        CompanyEntityStub save() {

            return new CompanyEntityStub();
        }
    }

    /** Opaque return value for the stubbed call. */
    static final class CompanyEntityStub {}
}
