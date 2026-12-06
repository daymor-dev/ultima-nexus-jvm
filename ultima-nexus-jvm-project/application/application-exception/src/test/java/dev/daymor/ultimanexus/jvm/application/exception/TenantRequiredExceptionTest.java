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

package dev.daymor.ultimanexus.jvm.application.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TenantRequiredException}: its code and how a missing tenant is found under the wrappers the
 * infrastructure puts around it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantRequiredExceptionTest {

    /** The message of the infrastructure wrapper. */
    private static final String WRAPPER = "Could not open JPA EntityManager for transaction";

    @Test
    void shouldCarryTheTenantRequiredCode() {

        assertThat(new TenantRequiredException().getCode()).isEqualTo(TenantRequiredException.TENANT_REQUIRED_CODE);
    }

    @Test
    void shouldFindItselfWhenThrownDirectly() {

        final TenantRequiredException missing = new TenantRequiredException();

        assertThat(TenantRequiredException.foundIn(missing)).containsSame(missing);
    }

    @Test
    void shouldFindTheMissingTenantUnderTheWrappersAroundIt() {

        final TenantRequiredException missing = new TenantRequiredException();
        final IllegalStateException wrapped = new IllegalStateException(WRAPPER, new RuntimeException(missing));

        assertThat(TenantRequiredException.foundIn(wrapped)).containsSame(missing);
    }

    @Test
    void shouldFindNothingInAnUnrelatedFailure() {

        assertThat(TenantRequiredException.foundIn(new IllegalStateException(WRAPPER, new RuntimeException())))
            .isEmpty();
    }

    @Test
    void shouldStopWhenTheCausesLoopBack() {

        final CyclicFailure first = new CyclicFailure();
        final CyclicFailure second = new CyclicFailure();
        first.causedBy(second);
        second.causedBy(first);

        assertThat(TenantRequiredException.foundIn(first)).isEmpty();
    }

    /** A failure whose cause can be pointed back at an earlier link, as a misbehaving library may do. */
    private static final class CyclicFailure extends RuntimeException {

        private static final long serialVersionUID = 1L;

        /** The link this failure reports as its cause. */
        private RuntimeException next;

        /**
         * Points this failure's cause at {@code cause}.
         *
         * @param cause the next link.
         */
        void causedBy(final RuntimeException cause) {

            next = cause;
        }

        @Override
        public Throwable getCause() {

            return next;
        }
    }
}
