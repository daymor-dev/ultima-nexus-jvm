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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MdcLoggingContext}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MdcLoggingContextTest {

    /** Canonical request-id key (mirrors CorrelationKeys.REQUEST_ID). */
    private static final String REQUEST_ID = "http.request.id";

    /** Canonical tenant-id key (mirrors CorrelationKeys.TENANT_ID). */
    private static final String TENANT_ID = "tenant.id";

    /** Sample request id. */
    private static final String SAMPLE_ID = "11111111-2222-3333-4444-555555555555";

    /** SUT — stateless bridge to SLF4J's MDC. */
    private final MdcLoggingContext context = new MdcLoggingContext();

    /** Clears MDC after each test to keep tests isolated. */
    @AfterEach
    void clearMdc() {

        MDC.clear();
    }

    @Test
    void shouldBindAndReadBack() {

        context.bind(REQUEST_ID, SAMPLE_ID);

        assertThat(context.get(REQUEST_ID)).isEqualTo(SAMPLE_ID);
        assertThat(MDC.get(REQUEST_ID)).isEqualTo(SAMPLE_ID);
    }

    @Test
    void shouldUnbindKey() {

        context.bind(REQUEST_ID, SAMPLE_ID);
        context.unbind(REQUEST_ID);

        assertThat(context.get(REQUEST_ID)).isNull();
    }

    @Test
    void shouldRemoveBindingWhenValueNull() {

        context.bind(REQUEST_ID, SAMPLE_ID);
        context.bind(REQUEST_ID, null);

        assertThat(context.get(REQUEST_ID)).isNull();
    }

    @Test
    void shouldClearEveryBinding() {

        context.bind(REQUEST_ID, SAMPLE_ID);
        context.bind(TENANT_ID, "acme");
        context.clear();

        assertThat(context.get(REQUEST_ID)).isNull();
        assertThat(context.get(TENANT_ID)).isNull();
    }
}
