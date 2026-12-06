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

package dev.daymor.ultimanexus.jvm.configuration.spring.persistence;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceBehavior;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceCallable;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceOperationKind;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

/**
 * Unit tests for {@link PersistencePortInterceptor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class PersistencePortInterceptorTest {

    /** The wrapped output-port bean name. */
    private static final String PORT = "orderOutputPort";

    /** A read method name on the output port. */
    private static final String FIND_BY_ID = "findById";

    /** A write method name on the output port. */
    private static final String SAVE = "save";

    /** The recorded read/write kinds observed by the recording behavior. */
    private final List<PersistenceOperationKind> observedKinds = new ArrayList<>();

    /** The intercepted method invocation. */
    @Mock
    private MethodInvocation invocation;

    private PersistenceBehavior recordingBehavior() {

        return new PersistenceBehavior() {

            @Override
            public <T> T around(
                final PersistenceOperationKind kind, final String portName, final PersistenceCallable<T> call)
                throws Exception {

                observedKinds.add(kind);
                return call.call();
            }
        };
    }

    @Test
    void shouldClassifyFindAsReadAndProceed() throws Throwable {

        given(invocation.getMethod()).willReturn(method(FIND_BY_ID));
        given(invocation.proceed()).willReturn("row");
        final PersistencePortInterceptor interceptor
            = new PersistencePortInterceptor(PORT, () -> List.of(recordingBehavior()));

        final Object result = interceptor.invoke(invocation);

        assertThat(result).isEqualTo("row");
        assertThat(observedKinds).containsExactly(PersistenceOperationKind.READ);
    }

    @Test
    void shouldClassifySaveAsWriteAndProceed() throws Throwable {

        final String saved = "saved";
        given(invocation.getMethod()).willReturn(method(SAVE));
        given(invocation.proceed()).willReturn(saved);
        final PersistencePortInterceptor interceptor
            = new PersistencePortInterceptor(PORT, () -> List.of(recordingBehavior()));

        final Object result = interceptor.invoke(invocation);

        assertThat(result).isEqualTo(saved);
        assertThat(observedKinds).containsExactly(PersistenceOperationKind.WRITE);
    }

    @Test
    void shouldFoldEveryBehaviorInTheChain() throws Throwable {

        given(invocation.getMethod()).willReturn(method(FIND_BY_ID));
        given(invocation.proceed()).willReturn("row");
        final PersistencePortInterceptor interceptor
            = new PersistencePortInterceptor(PORT, () -> List.of(recordingBehavior(), recordingBehavior()));

        interceptor.invoke(invocation);

        assertThat(observedKinds).containsExactly(PersistenceOperationKind.READ, PersistenceOperationKind.READ);
    }

    private static Method method(final String name) {

        for (final Method candidate: SampleRepository.class.getMethods()) {

            if (candidate.getName().equals(name)) {

                return candidate;
            }
        }
        throw new IllegalStateException("no method " + name);
    }

    /** A sample output-port surface supplying a read and a write method to classify. */
    interface SampleRepository {

        /**
         * A read method.
         *
         * @param  id the id.
         * @return    the row.
         */
        String findById(String id);

        /**
         * A write method.
         *
         * @param  entity the entity.
         * @return        the saved value.
         */
        String save(String entity);
    }
}
