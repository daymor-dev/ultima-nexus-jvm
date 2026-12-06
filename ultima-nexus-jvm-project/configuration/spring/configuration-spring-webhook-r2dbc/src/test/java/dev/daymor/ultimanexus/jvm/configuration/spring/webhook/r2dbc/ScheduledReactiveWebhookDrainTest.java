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

package dev.daymor.ultimanexus.jvm.configuration.spring.webhook.r2dbc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook.ReactiveWebhookDeliveryPipeline;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.times;

/**
 * Unit tests for {@link ScheduledReactiveWebhookDrain}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ScheduledReactiveWebhookDrainTest {

    /** How many deliveries one pass attempts. */
    private static final int BATCH = 10;

    /** How many ticks the scheduler subscribes for. */
    private static final int TICKS = 2;

    /** The pipeline the drain runs. */
    @Mock
    private ReactiveWebhookDeliveryPipeline pipeline;

    @Test
    void shouldStartNewPassOnEveryTickWhenTheSchedulerResubscribes() {

        given(pipeline.drain(BATCH)).willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(0L)));
        final Mono<Void> poll = new ScheduledReactiveWebhookDrain(pipeline, BATCH).poll();

        // Spring calls the method once and re-subscribes to what it returned on every tick.
        poll.block();
        poll.block();

        then(pipeline).should(times(TICKS)).drain(BATCH);
    }
}
