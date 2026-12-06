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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.util.concurrent.atomic.AtomicReference;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.shared.communication.PushMode;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendLiveFeed;

/**
 * A view's subscription to an entity's live change feed, open while the view is
 * attached.
 *
 * <p>
 * Each change signal marshals back onto the view's own UI through
 * {@code UI.access} before the view reloads, and server push is enabled per view
 * so an app with no live entity keeps push off. Starting twice keeps the first
 * subscription; stopping closes it, so a closed tab or a navigation away releases
 * the feed connection instead of leaking it.
 * </p>
 *
 * {@snippet :
 *
 * live.start(attachEvent.getUI(), this::refresh);
 * live.stop();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class LiveReload {

    /** The entity's neutral change feed. */
    private final FrontendLiveFeed feed;

    /** The open subscription while the view is attached; empty otherwise. */
    private final AtomicReference<FrontendLiveFeed.@Nullable LiveSubscription> subscription = new AtomicReference<>();

    LiveReload(final FrontendLiveFeed feed) {

        this.feed = feed;
    }

    void start(final UI ui, final Runnable reload) {

        if (subscription.get() != null) {

            return;
        }

        if (ui.getPushConfiguration().getPushMode() == PushMode.DISABLED) {

            ui.getPushConfiguration().setPushMode(PushMode.AUTOMATIC);
        }
        subscription.set(feed.subscribe(() -> ui.access(reload::run)));
    }

    void stop() {

        final FrontendLiveFeed.LiveSubscription open = subscription.getAndSet(null);

        if (open != null) {

            open.cancel();
        }
    }
}
