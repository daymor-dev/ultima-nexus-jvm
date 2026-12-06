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

package dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow;

import java.util.Objects;
import java.util.concurrent.Flow;

import org.reactivestreams.Publisher;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Converts between Reactor and {@link Flow} without losing the subscriber
 * context.
 *
 * <p>
 * Reactor's own {@link JdkFlowAdapter} discards the context in both
 * directions: a publisher that goes out as a {@code Flow.Publisher} and comes
 * back as a {@code Flux} is subscribed through a plain {@code Flow.Subscriber},
 * which carries none. Everything the context held is then invisible below the
 * crossing — above all the reactive transaction, which Spring keeps there. A
 * transaction opened above a port never reached the database client beneath
 * it, so the "transactional" write ran on another connection in auto-commit,
 * and under load every pooled connection sat idle inside a transaction
 * waiting for a second one that never came.
 * </p>
 *
 * <p>
 * The fix is to not cross at all when both sides are Reactor. A publisher
 * converted with {@link #toFlow(Publisher)} remembers its source, and
 * {@link #toFlux(Flow.Publisher)} or {@link #toMono(Flow.Publisher)} hand that
 * source back, so the subscription stays one Reactor chain end to end. A
 * {@code Flow.Publisher} from anywhere else is adapted exactly as
 * {@code JdkFlowAdapter} would, and a {@code Flow.Subscriber} from anywhere
 * else can still subscribe to a converted publisher; only those genuinely
 * foreign ends go without the context, because they never had one.
 * </p>
 *
 * {@snippet :
 *
 * // In an output adapter: hand the neutral port a Flow.Publisher.
 * Flow.Publisher<Order> saved = ReactorFlow.toFlow(template.insert(order));
 *
 * // In a service or controller: take it back as the same Reactor chain.
 * Mono<Order> order = transactionalOperator.transactional(ReactorFlow.toMono(port.save(order)));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ReactorFlow {

    /** The name every conversion reports a missing publisher under. */
    private static final String PUBLISHER = "publisher";

    private ReactorFlow() {

        // Not instantiable
    }

    /**
     * Exposes a Reactor publisher as a {@link Flow.Publisher}.
     *
     * @param  <T>       the element type.
     * @param  publisher the Reactor publisher to expose.
     * @return           a {@code Flow.Publisher} that gives the same source
     *                   back to {@link #toFlux(Flow.Publisher)}.
     */
    public static <T> Flow.Publisher<T> toFlow(final Publisher<T> publisher) {

        Objects.requireNonNull(publisher, PUBLISHER);

        return new ReactorBackedFlowPublisher<>(publisher);
    }

    /**
     * Takes a {@link Flow.Publisher} back as a {@link Flux}.
     *
     * @param  <T>       the element type.
     * @param  publisher the publisher to adapt.
     * @return           the original Reactor source when it came from
     *                   {@link #toFlow(Publisher)}, otherwise an adapter over it.
     */
    public static <T> Flux<T> toFlux(final Flow.Publisher<T> publisher) {

        Objects.requireNonNull(publisher, PUBLISHER);

        if (publisher instanceof final ReactorBackedFlowPublisher<T> backed) {

            return Flux.from(backed.source());
        }

        return JdkFlowAdapter.flowPublisherToFlux(publisher);
    }

    /**
     * Takes a {@link Flow.Publisher} back as a {@link Mono} of its first
     * element.
     *
     * @param  <T>       the element type.
     * @param  publisher the publisher to adapt.
     * @return           the original Reactor source when it came from
     *                   {@link #toFlow(Publisher)}, otherwise an adapter over it.
     */
    public static <T> Mono<T> toMono(final Flow.Publisher<T> publisher) {

        return Mono.from(toFlux(publisher));
    }
}
