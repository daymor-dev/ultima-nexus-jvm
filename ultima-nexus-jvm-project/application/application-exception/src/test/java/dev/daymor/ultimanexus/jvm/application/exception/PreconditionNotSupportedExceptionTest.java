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
 * Unit tests for {@link PreconditionNotSupportedException}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PreconditionNotSupportedExceptionTest {

    /** The resource the refused request addressed. */
    private static final String RESOURCE = "Pulse";

    /** The detail of the internal cause, which a client must never see. */
    private static final String INTERNAL_DETAIL = "no read port";

    @Test
    void shouldCarryTheFixedCodeAndNameTheResourceWhenCreated() {

        final PreconditionNotSupportedException exception = new PreconditionNotSupportedException(RESOURCE);

        assertThat(exception.getCode()).isEqualTo("precondition_not_supported");
        assertThat(exception.getMessage()).contains(RESOURCE, "If-Match", "If-Unmodified-Since");
        assertThat(exception.getCause()).isNull();
    }

    @Test
    void shouldKeepTheCauseWhenCreatedWithOne() {

        final Throwable cause = new IllegalStateException(INTERNAL_DETAIL);

        final PreconditionNotSupportedException exception = new PreconditionNotSupportedException(RESOURCE, cause);

        assertThat(exception.getCause()).isSameAs(cause);
        assertThat(exception.getMessage()).doesNotContain(INTERNAL_DETAIL);
    }
}
