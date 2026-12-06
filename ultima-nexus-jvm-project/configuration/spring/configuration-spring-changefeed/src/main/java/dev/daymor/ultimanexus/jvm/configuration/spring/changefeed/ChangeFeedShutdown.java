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

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import org.springframework.context.SmartLifecycle;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.changefeed.SinkChangeFeed;

/**
 * Ends every open change-feed stream when the application stops.
 *
 * <p>
 * A client following a feed holds an HTTP request open for as long as the application runs. On shutdown the web
 * server's graceful phase waits for in-flight requests, so each open stream would hold the shutdown until the
 * graceful timeout, 30 seconds by default, and then be cut. Stopping in a phase above the graceful one completes
 * the streams first: every client sees its stream end and the shutdown proceeds at once. The feed stays usable,
 * so a context that is started again serves new subscriptions.
 * </p>
 *
 * {@snippet :
 *
 * SmartLifecycle shutdown = new ChangeFeedShutdown(() -> feed);
 * }
 *
 * @author Malcolm Rozé
 * @see    SinkChangeFeed#completeOpenSubscriptions()
 * @since  0.9.0
 */
public final class ChangeFeedShutdown implements SmartLifecycle {

    /**
     * The phase this stops in: above the web server's graceful-shutdown phase ({@code DEFAULT_PHASE - 1024}),
     * because a higher phase stops first.
     */
    private static final int PHASE = DEFAULT_PHASE - 512;

    /** The feed whose subscriptions are completed. */
    private final Supplier<SinkChangeFeed> feed;

    /** Whether the application is running, as the container expects a lifecycle bean to report. */
    private final AtomicBoolean running = new AtomicBoolean();

    /**
     * Creates the lifecycle over the feed it completes.
     *
     * @param feed supplies the in-process feed, never {@code null}.
     */
    public ChangeFeedShutdown(final Supplier<SinkChangeFeed> feed) {

        this.feed = feed;
    }

    @Override
    public void start() {

        running.set(true);
    }

    @Override
    public void stop() {

        feed.get().completeOpenSubscriptions();
        running.set(false);
    }

    @Override
    public boolean isRunning() {

        return running.get();
    }

    @Override
    public int getPhase() {

        return PHASE;
    }
}
