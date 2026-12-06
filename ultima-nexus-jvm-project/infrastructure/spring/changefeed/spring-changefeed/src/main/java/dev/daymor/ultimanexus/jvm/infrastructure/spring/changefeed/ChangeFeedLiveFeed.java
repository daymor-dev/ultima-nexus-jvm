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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.changefeed;

import java.util.Objects;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicReference;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPort;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedRequest;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendLiveFeed;

/**
 * The {@link FrontendLiveFeed} for a mono-repo frontend, bridging the in-process
 * {@link ChangeFeedPort} to the view's change signal.
 *
 * <p>
 * This is the {@code ServiceBinding} realisation of the frontend live seam: a
 * generated {@code {Entity}ListView} bound to the in-process ports constructs one
 * of these for its entity type and calls {@code enableLive} with it, so the view
 * reloads whenever the entity changes anywhere in the application without any HTTP
 * round-trip. The feed subscribes to the entity's scope through the same
 * {@link ChangeFeedPort} the Server-Sent-Events endpoint uses, so a mono-repo view
 * and a remote client see the same changes. The tenant scope is read at
 * subscription time from the optional {@link TenantContext}, so a view only
 * reloads on its own tenant's changes.
 * </p>
 *
 * {@snippet :
 *
 * FrontendLiveFeed feed = new ChangeFeedLiveFeed(changeFeedPort, "Order", tenantContext);
 *
 * FrontendLiveFeed.LiveSubscription subscription = feed.subscribe(this::refresh);
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendLiveFeed
 * @see    ChangeFeedPort
 * @since  0.9.0
 */
public final class ChangeFeedLiveFeed implements FrontendLiveFeed {

    /** The in-process change feed the view scope subscribes to. */
    private final ChangeFeedPort changeFeedPort;

    /** The entity type the view follows, matched against each change. */
    private final String entityType;

    /** The current-tenant seam read at subscription time, or {@code null} in a single-tenant deployment. */
    @Nullable
    private final TenantContext tenantContext;

    /**
     * Creates a live feed subscribing to the given entity's change scope.
     *
     * @param changeFeedPort the in-process change feed
     * @param entityType     the entity type the view follows
     * @param tenantContext  the current-tenant seam, or {@code null} in a
     *                       single-tenant deployment
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The change feed and tenant context are injected singleton beans, not encapsulated state.")
    public ChangeFeedLiveFeed(
        final ChangeFeedPort changeFeedPort, final String entityType, final @Nullable TenantContext tenantContext) {

        this.changeFeedPort = Objects.requireNonNull(changeFeedPort, "changeFeedPort");
        this.entityType = Objects.requireNonNull(entityType, "entityType");
        this.tenantContext = tenantContext;
    }

    @Override
    public LiveSubscription subscribe(final Runnable onChange) {

        Objects.requireNonNull(onChange, "onChange");
        final ChangeFeedRequest request = ChangeFeedRequest.ofType(entityType, currentTenant());
        final SignalSubscriber subscriber = new SignalSubscriber(onChange);
        changeFeedPort.subscribe(request).subscribe(subscriber);
        return subscriber;
    }

    @Nullable
    private String currentTenant() {

        if (tenantContext == null) {

            return null;
        }
        return tenantContext.getCurrentTenant().map(String::valueOf).orElse(null);
    }

    /**
     * The {@link Flow.Subscriber} translating each change into a signal and, when
     * cancelled, dropping its subscription so the view leaks no feed.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class SignalSubscriber implements Flow.Subscriber<ChangeEvent>, LiveSubscription {

        /** The signal run once per change. */
        private final Runnable onChange;

        /** The active subscription, held so {@link #close()} can cancel it. */
        private final AtomicReference<Flow.@Nullable Subscription> subscription = new AtomicReference<>();

        SignalSubscriber(final Runnable signal) {

            this.onChange = signal;
        }

        @Override
        public void onSubscribe(final Flow.Subscription newSubscription) {

            subscription.set(newSubscription);
            newSubscription.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(final ChangeEvent event) {

            onChange.run();
        }

        @Override
        public void onError(final Throwable throwable) {

            subscription.set(null);
        }

        @Override
        public void onComplete() {

            subscription.set(null);
        }

        @Override
        public void cancel() {

            final Flow.Subscription active = subscription.getAndSet(null);

            if (active != null) {

                active.cancel();
            }
        }
    }
}
