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

package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.function.Function;
import java.util.function.Supplier;

import io.grpc.stub.StreamObserver;

/**
 * Pumps a {@link Flow.Publisher} into a gRPC response observer under the
 * caller's own demand.
 *
 * <p>
 * A reactive use case returns a publisher; a gRPC procedure is handed a
 * callback-style observer. Bridging the two naively — subscribing with
 * an unbounded request and writing every element as it arrives — throws
 * away flow control in both directions: a fast database would buffer an
 * unbounded number of messages in the transport when the client reads
 * slowly, which is exactly the failure a reactive stack exists to
 * prevent.
 * </p>
 *
 * <p>
 * This pump keeps the back-pressure end to end. It requests one element
 * at a time and asks for the next only once gRPC reports the call ready
 * for another message, so a slow consumer propagates all the way back to
 * the publisher. When the transport is not ready the pump parks; gRPC's
 * on-ready handler resumes it.
 * </p>
 *
 * {@snippet :
 *
 * GrpcPublisherPump.stream(service.findAll(filter, query), responseObserver,
 *     row -> ListOrdersResponse.newBuilder().setEntity(toMessage(row)).build());
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcErrorMapper
 * @since  0.9.0
 */
public final class GrpcPublisherPump {

    private GrpcPublisherPump() {

        // Not instantiable
    }

    /**
     * Streams every element the publisher emits to the observer, mapping
     * each one onto its response message.
     *
     * <p>
     * Terminates the call exactly once: on the publisher's completion, on
     * its error translated through {@link GrpcErrorMapper}, or on client
     * cancellation.
     * </p>
     *
     * @param <T>       the element type the use case publishes.
     * @param <R>       the response message type.
     * @param publisher the reactive source.
     * @param observer  the gRPC response sink.
     * @param mapper    maps one element onto one response message.
     */
    public static <T, R> void stream(
        final Flow.Publisher<T> publisher, final StreamObserver<R> observer, final Function<T, R> mapper) {

        final GrpcPumpSubscriber<T, R> subscriber
            = new GrpcPumpSubscriber<>(observer, element -> List.of(mapper.apply(element)), false, null, false);
        subscriber.attach();
        publisher.subscribe(subscriber);
    }

    /**
     * Answers a unary call with the one element the publisher emits, or with {@code NOT_FOUND} when it completes
     * without one.
     *
     * <p>
     * A read confined to the caller's scope (an owner, a tenant, a soft-deleted row) completes empty for a row the
     * caller may not see, and a unary call closed without a message fails with
     * {@code INTERNAL: Completed without a response}. Answering {@code NOT_FOUND} instead reports a hidden row
     * exactly as an absent one: answering {@code PERMISSION_DENIED} would confirm that the row exists.
     * </p>
     *
     * @param <T>       the element type the use case publishes.
     * @param <R>       the response message type.
     * @param publisher the reactive source.
     * @param observer  the gRPC response sink.
     * @param mapper    maps the element onto the response message.
     */
    public static <T, R> void single(
        final Flow.Publisher<T> publisher, final StreamObserver<R> observer, final Function<T, R> mapper) {

        final GrpcPumpSubscriber<T, R> subscriber
            = new GrpcPumpSubscriber<>(observer, element -> List.of(mapper.apply(element)), false, null, true);
        subscriber.attach();
        publisher.subscribe(subscriber);
    }

    /**
     * Acknowledges a publisher that completes without emitting anything.
     *
     * <p>
     * A reactive delete publishes {@code Void} — it signals completion and
     * nothing else. A unary gRPC call must still answer with exactly one
     * message, and closing it empty fails the call with
     * {@code INTERNAL: Completed without a response}, so the
     * acknowledgement is built when the publisher completes rather than
     * from an element that never arrives.
     * </p>
     *
     * @param <T>             the element type the publisher declares but
     *                        does not emit.
     * @param <R>             the response message type.
     * @param publisher       the reactive source.
     * @param observer        the gRPC response sink.
     * @param acknowledgement supplies the single response message.
     */
    public static <T, R> void acknowledge(
        final Flow.Publisher<T> publisher, final StreamObserver<R> observer, final Supplier<R> acknowledgement) {

        final GrpcPumpSubscriber<T, R> subscriber
            = new GrpcPumpSubscriber<>(observer, element -> List.of(), false, acknowledgement, false);
        subscriber.attach();
        publisher.subscribe(subscriber);
    }

    /**
     * Streams the rows of every page the publisher emits.
     *
     * <p>
     * A reactive paged read publishes {@code Page} objects, not rows, but
     * the wire contract is one message per row — so each page is expanded
     * as it arrives rather than collected first, which is what keeps the
     * read incremental.
     * </p>
     *
     * @param <T>       the row type carried by each page.
     * @param <R>       the response message type.
     * @param publisher the reactive source of pages.
     * @param observer  the gRPC response sink.
     * @param mapper    maps one row onto one response message.
     */
    public static <T, R> void streamPages(
        final Flow.Publisher<? extends Iterable<T>> publisher, final StreamObserver<R> observer,
        final Function<T, R> mapper) {

        final GrpcPumpSubscriber<Iterable<T>, R> subscriber = new GrpcPumpSubscriber<>(observer, page -> {

            final List<R> messages = new ArrayList<>();
            page.forEach(row -> messages.add(mapper.apply(row)));
            return messages;
        }, true, null, false);
        subscriber.attach();
        publisher.subscribe(subscriber);
    }
}
