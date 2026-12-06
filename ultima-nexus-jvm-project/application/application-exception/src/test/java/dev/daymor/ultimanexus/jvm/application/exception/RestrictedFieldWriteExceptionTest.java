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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RestrictedFieldWriteException}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RestrictedFieldWriteExceptionTest {

    /** Sample field name. */
    private static final String FIELD = "salary";

    @Nested
    class ConstructorWithFieldNameTests {

        @Test
        void shouldSetFixedCodeAndIncludeFieldNameInMessage() {

            final RestrictedFieldWriteException exception = new RestrictedFieldWriteException(FIELD);

            assertThat(exception.getCode()).isEqualTo(RestrictedFieldWriteException.RESTRICTED_FIELD_WRITE_CODE);
            assertThat(exception.getMessage()).contains(FIELD);
            assertThat(exception.getCause()).isNull();
        }
    }

    @Nested
    class ConstructorWithFieldNameAndCauseTests {

        @Test
        void shouldPropagateCause() {

            final Throwable cause = new IllegalStateException("denied by policy");

            final RestrictedFieldWriteException exception = new RestrictedFieldWriteException(FIELD, cause);

            assertThat(exception.getCause()).isSameAs(cause);
            assertThat(exception.getMessage()).contains(FIELD);
        }
    }
}
