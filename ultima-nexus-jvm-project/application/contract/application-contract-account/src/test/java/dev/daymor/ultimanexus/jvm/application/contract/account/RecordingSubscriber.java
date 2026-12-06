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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Flow;

/** A subscriber that requests one element on subscribing and records every signal it receives. */
final class RecordingSubscriber implements Flow.Subscriber<Void> {

    /** The signal of a subscription. */
    static final String SUBSCRIBE = "subscribe";

    /** The signal of a completion. */
    static final String COMPLETE = "complete";

    /** The signal of a failure. */
    static final String ERROR = "error";

    /** The signals received, in order. */
    private final List<String> received = new ArrayList<>();

    /** The failure received, if any. */
    private Throwable cause;

    /** Whether it asks for an element when subscribed. */
    private final boolean requesting;

    RecordingSubscriber(final boolean requesting) {

        this.requesting = requesting;
    }

    List<String> signals() {

        return List.copyOf(received);
    }

    Throwable failure() {

        return cause;
    }

    @Override
    public void onSubscribe(final Flow.Subscription subscription) {

        received.add(SUBSCRIBE);

        if (requesting) {

            subscription.request(1);
        }
    }

    @Override
    public void onNext(final Void item) {

        received.add("next");
    }

    @Override
    public void onError(final Throwable error) {

        received.add(ERROR);
        cause = error;
    }

    @Override
    public void onComplete() {

        received.add(COMPLETE);
    }
}
