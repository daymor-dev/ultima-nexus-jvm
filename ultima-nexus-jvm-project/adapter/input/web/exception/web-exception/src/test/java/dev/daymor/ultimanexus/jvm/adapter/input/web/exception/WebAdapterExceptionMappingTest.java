/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.adapter.input.web.exception;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.BaseException;
import dev.daymor.ultimanexus.jvm.application.exception.ErrorMapping;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@link WebAdapterException} takes status, code and wording from an {@link ErrorMapping} on the exception it
 * adapts.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebAdapterExceptionMappingTest {

    /** The status of the mapping. */
    private static final int CONFLICT = 409;

    /** What the refusal tells. */
    private static final String REFUSAL = "The last administrator cannot be deleted.";

    @Test
    void shouldTakeStatusAndCodeFromTheMappingWhenTheExceptionIsAnnotated() {

        final WebAdapterException adapted = new WebAdapterException(new Refused());

        assertThat(adapted.getStatus()).isEqualTo(CONFLICT);
        assertThat(adapted.getCode()).isEqualTo("last_administrator");
        assertThat(adapted.getMessage()).isEqualTo(REFUSAL);
    }

    @ErrorMapping(status = CONFLICT, code = "last_administrator")
    private static final class Refused extends BaseException {

        private static final long serialVersionUID = 1L;

        Refused() {

            super("ignored", REFUSAL);
        }
    }
}
