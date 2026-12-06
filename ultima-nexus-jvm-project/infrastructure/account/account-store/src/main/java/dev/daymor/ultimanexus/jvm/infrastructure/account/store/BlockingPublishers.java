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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.util.concurrent.Flow;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Exposes a blocking JDBC call as a {@link Flow.Publisher}.
 *
 * <p>
 * The call runs on the subscriber's thread, once per subscription, and nothing runs before a subscription. That is
 * honest for the blocking stack, which subscribes and waits; a reactive application uses the R2DBC stores instead of
 * blocking an event loop with these.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Long> count
 *     = BlockingPublishers.call(() -> client.sql("SELECT count(*) FROM t").query(Long.class).single());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BlockingPublishers {

    private BlockingPublishers() {

        // Not instantiable
    }

    /**
     * A publisher of the call's result.
     *
     * @param  <T>  the result type.
     * @param  work the call.
     * @return      a publisher emitting the result when it is not {@code null}, then completing, or failing with
     *              what the call threw.
     */
    static <T> Flow.Publisher<T> call(final Supplier<@Nullable T> work) {

        return ReactorFlow.toFlow(Mono.fromSupplier(work));
    }

    /**
     * A publisher of a call with no result.
     *
     * @param  work the call.
     * @return      a publisher completing after the call, or failing with what it threw.
     */
    static Flow.Publisher<Void> run(final Runnable work) {

        return ReactorFlow.toFlow(Mono.fromRunnable(work));
    }
}
