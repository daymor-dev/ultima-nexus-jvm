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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

/**
 * The live-update seam a generated view subscribes to so it refreshes itself
 * when the entity changes, independent of how the change signal is delivered.
 *
 * <p>
 * This is the seam that keeps the base views free of any streaming type while
 * still refreshing in real time. A generated {@code {Entity}FrontendLiveFeed}
 * supplies an implementation that either subscribes to the in-process change feed
 * (the {@code ServiceBinding} case) or consumes the entity's remote change-feed
 * endpoint over Server-Sent Events (the {@code ClientBinding} case). The view
 * calls only {@link #subscribe}, so it live-updates the same way regardless of
 * the binding; the delivery mechanism stays in the generated glue.
 * </p>
 *
 * <p>
 * The listener carries no payload — a change signal means "this entity changed,
 * reload what you show". A view reloads through its {@link FrontendDataAccessor}
 * rather than trusting a pushed snapshot, so a coalesced burst of changes costs
 * one reload and the view never renders a partial update.
 * </p>
 *
 * {@snippet :
 *
 * FrontendLiveFeed feed = onChange -> changeFeed.subscribe(onChange);
 *
 * FrontendLiveFeed.LiveSubscription subscription = feed.subscribe(this::refresh);
 * // later, when the view detaches:
 * subscription.cancel();
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendDataAccessor
 * @since  0.9.0
 */
@FunctionalInterface
public interface FrontendLiveFeed {

    /**
     * Subscribes to the entity's change signal, running {@code onChange} on each
     * change until the returned handle is cancelled.
     *
     * <p>
     * The returned handle cancels the subscription and releases any underlying
     * connection, so a view that opens a feed on attach and cancels it on detach
     * leaks nothing. {@code onChange} may run on a thread other than the one that
     * subscribed; a view marshals back onto its own thread before touching the UI.
     * </p>
     *
     * @param  onChange the action run once per change signal
     * @return          the subscription handle; cancelling it stops the signals
     */
    LiveSubscription subscribe(Runnable onChange);

    /**
     * The handle a {@link FrontendLiveFeed} subscription hands back, cancelled when
     * the subscriber no longer wants the signals.
     *
     * <p>
     * Cancelling declares no checked exception: a view cancels its feed while
     * detaching, where a failure to release the feed must not break navigation away
     * from the view, so an implementation swallows or logs its own transport errors
     * rather than surfacing them here.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @FunctionalInterface
    interface LiveSubscription {

        /**
         * Cancels the subscription and releases any underlying connection.
         */
        void cancel();
    }
}
