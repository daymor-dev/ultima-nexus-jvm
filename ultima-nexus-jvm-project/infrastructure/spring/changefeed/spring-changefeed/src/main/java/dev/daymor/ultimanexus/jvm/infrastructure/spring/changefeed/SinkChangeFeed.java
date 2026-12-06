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
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeAudience;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPort;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPublisher;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedRequest;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.SequencedChange;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.SequencedChangeFeedPort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * In-process change-feed backend fulfilling both {@link ChangeFeedPort}
 * and {@link ChangeFeedPublisher} over a single Reactor multicast sink.
 *
 * <p>
 * A publish stamps the change with the next sequence number and emits
 * into a multicast sink that replays its latest {@code replaySize} changes
 * to each new subscription; every open subscription views that sink
 * filtered to its own scope. A plain {@link #subscribe(ChangeFeedRequest)}
 * skips the replay and sees live changes only; {@link #subscribeSequenced}
 * resumes after a sequence, which is how a reconnecting
 * client's {@code Last-Event-ID} is honoured. The buffer is in memory and
 * bounded: a position older than it (or from before a restart) is answered
 * with a resync item rather than a silent gap. Sequence numbers are per
 * server process and start at the start-up time in microseconds, so those of
 * an earlier run are recognised as unreplayable. Reactor is confined to this
 * class: the port boundary hands back a JDK-native {@link Flow.Publisher}
 * via {@code ReactorFlow}.
 * </p>
 *
 * <p>
 * Fan-out is single-instance and in-process: a change on this JVM reaches
 * every subscriber connected to this JVM. A multi-instance deployment
 * that needs a change on instance A to reach a client on instance B backs
 * the feed with the messaging event backend instead; that is a separate,
 * opt-in backend that replaces this bean.
 * </p>
 *
 * <p>
 * A subscription never ends on its own, so a server shutting down would
 * wait for every open stream until its graceful-shutdown timeout.
 * {@link #completeOpenSubscriptions()} ends them all at once and swaps in
 * a fresh sink, so the feed stays usable afterwards — a stopped context
 * that is started again (a paused test context, for one) serves new
 * subscriptions as before.
 * </p>
 *
 * {@snippet :
 * SinkChangeFeed feed = new SinkChangeFeed();
 * feed.publish(ChangeEvent.of("Order", orderId, EventType.UPDATED, orderDto));
 * Flow.Publisher<ChangeEvent> subscription = feed.subscribe(ChangeFeedRequest.ofType("Order", tenantId));
 * }
 *
 * @author Malcolm Rozé
 * @see    ChangeFeedPort
 * @see    ChangeFeedPublisher
 * @since  0.9.0
 */
public final class SinkChangeFeed implements SequencedChangeFeedPort, ChangeFeedPublisher {

    /** How many of the latest changes a reconnecting subscriber can be replayed, unless configured otherwise. */
    public static final int DEFAULT_REPLAY_SIZE = 1000;

    /** Microseconds in a millisecond, the scale sequence numbers start at. */
    private static final long MICROS_PER_MILLI = 1000;

    /** The smallest replay buffer a feed can have. */
    private static final int MIN_REPLAY_SIZE = 1;

    /** The name of the request argument. */
    private static final String REQUEST = "request";

    /** Serialises publishing, so a sequence number and its emission stay in order. */
    private final ReentrantLock publishLock = new ReentrantLock();

    /** The number of the last published change; the feed head. */
    private final AtomicLong head;

    /** The head when the feed was last closed: changes up to it are no longer replayable. */
    private final AtomicLong floor;

    /** How many of the latest changes the replay buffer keeps. */
    private final int replaySize;

    /** The multicast sink every publish emits into and every subscription views, replaying its latest changes. */
    private final AtomicReference<Sinks.Many<ScopedChange>> sink;

    /** The current-tenant seam read at publish time, or {@code null} in a single-tenant deployment. */
    @Nullable
    private final TenantContext tenantContext;

    /**
     * Creates a change feed that stamps each publish with the current
     * tenant read from the given context.
     *
     * @param tenantContext the current-tenant seam, or {@code null} in a
     *                      single-tenant deployment where every
     *                      subscriber sees every change.
     */
    public SinkChangeFeed(final @Nullable TenantContext tenantContext) {

        this(tenantContext, DEFAULT_REPLAY_SIZE);
    }

    /**
     * Creates a change feed with a replay buffer of the given size.
     *
     * @param tenantContext the current-tenant seam, or {@code null} in a
     *                      single-tenant deployment.
     * @param replaySize    how many of the latest changes a reconnecting
     *                      subscriber can be replayed; at least one.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The tenant context is an injected singleton bean, not encapsulated state.")
    public SinkChangeFeed(final @Nullable TenantContext tenantContext, final int replaySize) {

        if (replaySize < MIN_REPLAY_SIZE) {

            throw new IllegalArgumentException("replaySize must be at least 1, was " + replaySize);
        }
        this.tenantContext = tenantContext;
        this.replaySize = replaySize;
        // Numbering starts at the start-up time in microseconds, so a restarted server (or another instance) never
        // reuses the numbers of an earlier run: a client carrying one of those is told to resynchronise.
        final long start = System.currentTimeMillis() * MICROS_PER_MILLI;
        this.head = new AtomicLong(start);
        this.floor = new AtomicLong(start);
        this.sink = new AtomicReference<>(newSink(replaySize));
    }

    /**
     * Fans a committed change out to every live subscriber whose scope
     * matches, stamping the publishing tenant so a subscriber only sees
     * its own tenant's changes.
     *
     * @param event the change to broadcast, never {@code null}.
     */
    @Override
    public void publish(final ChangeEvent event) {

        publish(event, ChangeAudience.shared());
    }

    /**
     * Fans a committed change out to the live subscribers entitled to read
     * the changed row: the publishing tenant is stamped as for
     * {@link #publish(ChangeEvent)}, and a subscription narrowed to an
     * ownership scope receives the change only when its scope admits the
     * audience.
     *
     * @param event    the change to broadcast, never {@code null}.
     * @param audience who the changed row belongs to, never {@code null}.
     */
    @Override
    public void publish(final ChangeEvent event, final ChangeAudience audience) {

        Objects.requireNonNull(event, "event");
        Objects.requireNonNull(audience, "audience");
        final String tenant = currentTenant();

        publishLock.lock();

        try {

            sink.get().tryEmitNext(new ScopedChange(head.incrementAndGet(), tenant, audience, event));
        } finally {

            publishLock.unlock();
        }
    }

    @Nullable
    private String currentTenant() {

        if (tenantContext == null) {

            return null;
        }
        return tenantContext.getCurrentTenant().map(String::valueOf).orElse(null);
    }

    /**
     * Opens a live feed of the changes matching the request's scope and
     * tenant.
     *
     * @param  request the scope to follow, never {@code null}.
     * @return         a cold {@link Flow.Publisher} of the matching
     *                 changes, never {@code null}.
     */
    @Override
    public Flow.Publisher<ChangeEvent> subscribe(final ChangeFeedRequest request) {

        Objects.requireNonNull(request, REQUEST);
        return ReactorFlow.toFlow(Flux.defer(() -> liveFrom(request, head.get())).map(ScopedChange::event));
    }

    /**
     * Opens a live feed that first replays what the subscriber missed.
     *
     * <p>
     * With a {@code lastSequence} still inside the replay buffer, the
     * changes after it that the request's scope may read are emitted in
     * order and the feed continues live. With one the buffer no longer
     * holds (older than the retained window, or ahead of this feed because
     * the server restarted) a resync item is emitted first and the feed
     * continues live from its head. With {@code null} only live changes
     * are emitted.
     * </p>
     *
     * @param  request      the scope to follow, never {@code null}.
     * @param  lastSequence the last sequence the subscriber received, or
     *                      {@code null}.
     * @return              a cold {@link Flow.Publisher} of the sequenced
     *                      changes, never {@code null}.
     */
    @Override
    public Flow.Publisher<SequencedChange> subscribeSequenced(
        final ChangeFeedRequest request, final @Nullable Long lastSequence) {

        Objects.requireNonNull(request, REQUEST);
        return ReactorFlow.toFlow(Flux.defer(() -> resume(request, lastSequence)));
    }

    private Flux<SequencedChange> resume(final ChangeFeedRequest request, final @Nullable Long lastSequence) {

        final long current = head.get();

        if (lastSequence == null) {

            return sequenced(request, current);
        }

        if (replayable(lastSequence, current)) {

            return sequenced(request, lastSequence);
        }

        return Flux.concat(Flux.just(SequencedChange.resync(current)), sequenced(request, current));
    }

    // A position is replayable when every change after it is still retained: it is not ahead of the head (a previous
    // run of the server) and not older than the retained window.
    private boolean replayable(final long lastSequence, final long current) {

        final long oldestKept = Math.max(floor.get(), current - replaySize);

        return lastSequence <= current && lastSequence >= oldestKept;
    }

    private Flux<SequencedChange> sequenced(final ChangeFeedRequest request, final long after) {

        return liveFrom(request, after).map(scoped -> SequencedChange.of(scoped.sequence(), scoped.event()));
    }

    // The replay sink hands a new subscriber its retained changes, then the live ones; only those after the given
    // sequence and inside the request's scope are kept.
    private Flux<ScopedChange> liveFrom(final ChangeFeedRequest request, final long after) {

        return openFeed().filter(scoped -> scoped.sequence() > after
            && matchesTenant(request.tenant(), scoped.tenant())
            && request.matches(scoped.event())
            && request.permits(scoped.audience()));
    }

    /**
     * Completes every open subscription and starts a fresh feed for the
     * ones that follow.
     *
     * <p>
     * Called when the application stops, before the web server waits for
     * in-flight requests: a live stream is one of them, and it would
     * otherwise hold the shutdown for its whole timeout.
     * </p>
     *
     * {@snippet :
     * feed.completeOpenSubscriptions(); // every streaming client sees the end of its stream
     * }
     */
    public void completeOpenSubscriptions() {

        publishLock.lock();

        try {

            floor.set(head.get());
            sink.getAndSet(newSink(replaySize)).tryEmitComplete();
        } finally {

            publishLock.unlock();
        }
    }

    // Read at subscription time, not when the publisher is assembled, so a subscription made after the
    // feed was closed joins the fresh sink.
    private Flux<ScopedChange> openFeed() {

        return sink.get().asFlux();
    }

    private static Sinks.Many<ScopedChange> newSink(final int replaySize) {

        return Sinks.many().replay().limit(replaySize);
    }

    private static
        boolean matchesTenant(final @Nullable String subscriptionTenant, final @Nullable String eventTenant) {

        return subscriptionTenant == null || subscriptionTenant.equals(eventTenant);
    }

    /**
     * A change paired with the tenant that produced it, so a
     * multi-tenant deployment routes each change only to subscribers of
     * the owning tenant.
     *
     * @param sequence the feed position of the change.
     * @param tenant   the producing tenant, or {@code null} in a
     *                 single-tenant deployment.
     * @param audience who the changed row belongs to.
     * @param event    the neutral change.
     */
    private record ScopedChange(long sequence, @Nullable String tenant, ChangeAudience audience, ChangeEvent event) {}
}
