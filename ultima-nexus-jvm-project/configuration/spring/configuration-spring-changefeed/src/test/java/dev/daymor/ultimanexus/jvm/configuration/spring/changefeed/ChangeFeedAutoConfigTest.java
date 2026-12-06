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

package dev.daymor.ultimanexus.jvm.configuration.spring.changefeed;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPort;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPublisher;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedRequest;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.changefeed.EntityEventChangeFeedBridge;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving {@link ChangeFeedAutoConfig} registers the
 * port, publisher, and bridge over one shared in-process feed, leaves a
 * single candidate per port, and backs off when the application supplies
 * its own.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChangeFeedAutoConfigTest {

    /** The entity type the delivery test subscribes to and publishes for. */
    private static final String ORDER = "Order";

    /** The entity id carried by the published change. */
    private static final String ORDER_ID = "order-1";

    /** How long the delivery test waits for the published change to arrive. */
    private static final int TIMEOUT_SECONDS = 5;

    /** Boot-context runner with the change-feed auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ChangeFeedAutoConfig.class));

    @Test
    void shouldRegisterTheInProcessFeedPortPublisherAndBridge() {

        runner.run(context -> {

            assertThat(context).hasSingleBean(ChangeFeedPort.class);
            assertThat(context).hasSingleBean(ChangeFeedPublisher.class);
            assertThat(context).hasSingleBean(EntityEventChangeFeedBridge.class);
        });
    }

    @Test
    void shouldDeliverThePublishedChangeToTheSubscriberOfTheSameFeed() {

        runner.run(context -> {

            final ChangeEvent event = ChangeEvent.of(ORDER, ORDER_ID, EventType.UPDATED, null);
            final CompletableFuture<ChangeEvent> received = new CompletableFuture<>();
            context.getBean(ChangeFeedPort.class)
                .subscribe(ChangeFeedRequest.ofType(ORDER, null))
                .subscribe(new CapturingSubscriber(received));

            context.getBean(ChangeFeedPublisher.class).publish(event);

            assertThat(received.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isEqualTo(event);
        });
    }

    @Test
    void shouldEndOpenStreamWhenApplicationStops() {

        runner.run(context -> {

            final CompletableFuture<Void> ended = new CompletableFuture<>();
            context.getBean(ChangeFeedPort.class)
                .subscribe(ChangeFeedRequest.ofType(ORDER, null))
                .subscribe(new CompletionSubscriber(ended));

            context.close();

            assertThat(ended).succeedsWithin(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        });
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnFeed() {

        runner.withUserConfiguration(CustomFeedConfig.class)
            .run(context -> assertThat(context).getBean(ChangeFeedPort.class).isInstanceOf(NoopFeed.class));
    }

    @Test
    void shouldLeaveOnlyOnePortCandidateWhenApplicationDeclaresOwnFeed() {

        runner.withUserConfiguration(CustomFeedConfig.class)
            .run(context -> assertThat(context).hasSingleBean(ChangeFeedPort.class));
    }

    @Test
    void shouldStillRegisterThePublisherWhenApplicationDeclaresReadOnlyFeed() {

        runner.withUserConfiguration(CustomFeedConfig.class).run(context -> {

            assertThat(context).hasSingleBean(ChangeFeedPublisher.class);
            assertThat(context).hasSingleBean(EntityEventChangeFeedBridge.class);
        });
    }

    /**
     * Completes a future with the first change the feed delivers, so the
     * delivery test can assert what a real subscriber receives.
     *
     * @param  received the future completed with the first delivered
     *                  change.
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    private record CapturingSubscriber(CompletableFuture<ChangeEvent> received)
        implements Flow.Subscriber<ChangeEvent> {

        @Override
        public void onSubscribe(final Flow.Subscription subscription) {

            subscription.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(final ChangeEvent item) {

            received.complete(item);
        }

        @Override
        public void onError(final Throwable throwable) {

            received.completeExceptionally(throwable);
        }

        @Override
        public void onComplete() {

            // A broadcast feed completes only on shutdown; the assertion is on the delivered change.
        }
    }

    /**
     * Completes a future when the feed ends the stream, so the shutdown
     * test can assert a streaming client sees its stream end.
     *
     * @param  ended the future completed when the stream ends.
     * @author       Malcolm Rozé
     * @since        0.9.0
     */
    private record CompletionSubscriber(CompletableFuture<Void> ended) implements Flow.Subscriber<ChangeEvent> {

        @Override
        public void onSubscribe(final Flow.Subscription subscription) {

            subscription.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(final ChangeEvent item) {

            // Only the end of the stream matters here.
        }

        @Override
        public void onError(final Throwable throwable) {

            ended.completeExceptionally(throwable);
        }

        @Override
        public void onComplete() {

            ended.complete(null);
        }
    }

    /**
     * Supplies an application-owned change feed so the auto-config has
     * something to back off from.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    static class CustomFeedConfig {

        /**
         * Returns the application's own change-feed port.
         *
         * @return the custom port.
         */
        @Bean
        ChangeFeedPort customFeedPort() {

            return new NoopFeed();
        }
    }

    /**
     * A change-feed port that delivers nothing, standing in for an
     * application-supplied backend.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class NoopFeed implements ChangeFeedPort {

        @Override
        public Flow.Publisher<ChangeEvent> subscribe(final ChangeFeedRequest request) {

            return NoopFeed::completeImmediately;
        }

        private static void completeImmediately(final Flow.Subscriber<? super ChangeEvent> subscriber) {

            subscriber.onSubscribe(new Flow.Subscription() {

                @Override
                public void request(final long count) {

                    // No elements are ever delivered.
                }

                @Override
                public void cancel() {

                    // Nothing to cancel.
                }
            });
            subscriber.onComplete();
        }
    }
}
