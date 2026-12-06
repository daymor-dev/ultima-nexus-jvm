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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.schedule;

import java.util.concurrent.Flow;

/**
 * A subscription ignoring demand and cancellation, for a publisher that emits nothing.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class NoopSubscription implements Flow.Subscription {

    @Override
    public void request(final long demand) {

        // Nothing is emitted, so there is no demand to serve.
    }

    @Override
    public void cancel() {

        // Nothing is held, so there is nothing to cancel.
    }
}
