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

import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.util.function.SingletonSupplier;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeAudience;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPort;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPublisher;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedRequest;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.SequencedChange;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.SequencedChangeFeedPort;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.changefeed.EntityEventChangeFeedBridge;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.changefeed.SinkChangeFeed;

/**
 * Spring Boot auto-configuration wiring the in-process change-feed
 * backend.
 *
 * <p>
 * Registers one {@link SinkChangeFeed} that serves both the
 * {@link ChangeFeedPort} a generated {@code @ExposeStream} endpoint
 * subscribes to and the {@link ChangeFeedPublisher} the framework pushes
 * committed changes into, plus the {@link EntityEventChangeFeedBridge}
 * that turns each committed {@code EntityEvent} into a change on that
 * feed. The feed reads the optional {@link TenantContext} so a
 * multi-tenant deployment routes a change only to its owning tenant; a
 * single-tenant application has no such bean and every subscriber sees
 * every change.
 * </p>
 *
 * <p>
 * The feed keeps the latest {@value #REPLAY_SIZE_PROPERTY} changes (default 1000) so a reconnecting stream
 * client can resume from its last sequence.
 * </p>
 *
 * <p>
 * Each bean is {@link ConditionalOnMissingBean}, so an application that
 * declares its own change-feed backend — a broker-backed feed for
 * cross-instance fan-out — replaces the in-process default without
 * disabling the bridge.
 * </p>
 *
 * <p>
 * Each registered bean implements exactly one of the two ports, even
 * though one {@link SinkChangeFeed} backs both. Publishing an object that
 * implements both — the feed itself, under any name — would make it a
 * second injection candidate for the other port, so an application
 * supplying its own {@link ChangeFeedPort} would back off the port bean
 * and still leave two candidates. Every generated endpoint injects the
 * port unqualified, so that ambiguity fails startup. Exposing each
 * direction as a method reference onto the shared feed keeps exactly one
 * candidate per port, so replacing a backend works as documented.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ChangeFeedPort
 * @see    ChangeFeedPublisher
 * @since  0.9.0
 */
@AutoConfiguration
public class ChangeFeedAutoConfig {

    /** The property sizing the replay buffer a reconnecting subscriber is served from. */
    public static final String REPLAY_SIZE_PROPERTY = "ultima-nexus.changefeed.replay-size";

    /** The one in-process feed both port beans delegate to, created on first use. */
    private final SingletonSupplier<SinkChangeFeed> feed;

    /**
     * Creates the auto-configuration over the optional tenant seam the
     * shared feed stamps each published change with.
     *
     * @param tenantContext the optional current-tenant seam.
     * @param environment   supplies {@value #REPLAY_SIZE_PROPERTY}, the replay-buffer size.
     */
    public ChangeFeedAutoConfig(final ObjectProvider<TenantContext> tenantContext, final Environment environment) {

        final int replaySize
            = environment.getProperty(REPLAY_SIZE_PROPERTY, Integer.class, SinkChangeFeed.DEFAULT_REPLAY_SIZE);
        this.feed = SingletonSupplier.of(() -> new SinkChangeFeed(tenantContext.getIfAvailable(), replaySize));
    }

    /**
     * Exposes the in-process change feed as the {@link ChangeFeedPort} a
     * transport endpoint subscribes to.
     *
     * @return the change-feed port.
     */
    @Bean
    @ConditionalOnMissingBean(ChangeFeedPort.class)
    public ChangeFeedPort ultimaNexusChangeFeedPort() {

        return new FeedPort(feed);
    }

    /**
     * Exposes the in-process change feed as the
     * {@link ChangeFeedPublisher} the bridge pushes committed changes
     * into.
     *
     * @return the change-feed publisher.
     */
    @Bean
    @ConditionalOnMissingBean(ChangeFeedPublisher.class)
    public ChangeFeedPublisher ultimaNexusChangeFeedPublisher() {

        return new FeedPublisher(feed);
    }

    /**
     * Ends the in-process feed's open streams when the application stops,
     * so the web server's graceful shutdown does not wait on them.
     *
     * @return the lifecycle that completes the feed's subscriptions.
     */
    @Bean
    public ChangeFeedShutdown ultimaNexusChangeFeedShutdown() {

        return new ChangeFeedShutdown(feed::obtain);
    }

    /**
     * Registers the bridge that fans each committed {@code EntityEvent}
     * onto the feed.
     *
     * @param  publisher the change-feed publisher.
     * @param  ownership the declared entity ownership, when the application has any.
     * @return           the entity-event bridge.
     */
    @Bean
    @ConditionalOnMissingBean(EntityEventChangeFeedBridge.class)
    public EntityEventChangeFeedBridge ultimaNexusChangeFeedBridge(
        final ChangeFeedPublisher publisher, final ObjectProvider<OwnershipRegistry> ownership) {

        return new EntityEventChangeFeedBridge(publisher, ownership::getIfAvailable);
    }

    /**
     * The subscriber side of the shared feed; it implements the port alone so it is never a publisher candidate.
     *
     * @param feed the shared in-process feed.
     */
    private record FeedPort(SingletonSupplier<SinkChangeFeed> feed) implements SequencedChangeFeedPort {

        @Override
        public Flow.Publisher<SequencedChange> subscribeSequenced(
            final ChangeFeedRequest request, final @Nullable Long lastSequence) {

            return feed.obtain().subscribeSequenced(request, lastSequence);
        }

        @Override
        public Flow.Publisher<ChangeEvent> subscribe(final ChangeFeedRequest request) {

            return feed.obtain().subscribe(request);
        }
    }

    /**
     * The producer side of the shared feed; it implements the publisher alone so it is never a port candidate.
     *
     * @param feed the shared in-process feed.
     */
    private record FeedPublisher(SingletonSupplier<SinkChangeFeed> feed) implements ChangeFeedPublisher {

        @Override
        public void publish(final ChangeEvent event) {

            feed.obtain().publish(event);
        }

        @Override
        public void publish(final ChangeEvent event, final ChangeAudience audience) {

            feed.obtain().publish(event, audience);
        }
    }
}
