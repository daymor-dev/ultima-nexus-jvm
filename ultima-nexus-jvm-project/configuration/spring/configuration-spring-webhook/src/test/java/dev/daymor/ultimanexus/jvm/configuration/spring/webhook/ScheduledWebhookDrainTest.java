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

package dev.daymor.ultimanexus.jvm.configuration.spring.webhook;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.SystemWorkScope;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookDeliveryPipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link ScheduledWebhookDrain}: each poll runs as framework bookkeeping that belongs to no tenant, so
 * its
 * transaction opens under a JPA tenancy runtime with no tenant bound.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScheduledWebhookDrainTest {

    /** The batch size the poll passes on. */
    private static final int BATCH = 10;

    /** How deep the recording scope is entered. */
    private int depth;

    /** The scope that records whether the poll ran inside it. */
    private final SystemWorkScope scope = () -> {

        depth++;
        return () -> depth--;
    };

    @Test
    void shouldRunEachPollInsideTheSystemWorkScope() {

        final WebhookDeliveryPipeline pipeline = mock(WebhookDeliveryPipeline.class);
        final boolean[] inside = new boolean[1];
        willAnswer(invocation -> {

            inside[0] = depth > 0;
            return 0;
        }).given(pipeline).drain(BATCH);

        new ScheduledWebhookDrain(pipeline, BATCH, scope).poll();

        assertThat(inside[0]).isTrue();
        assertThat(depth).isZero();
    }
}
