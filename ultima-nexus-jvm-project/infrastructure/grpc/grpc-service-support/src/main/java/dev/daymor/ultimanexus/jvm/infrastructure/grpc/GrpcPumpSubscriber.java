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

import java.util.List;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.function.Supplier;

import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import org.jspecify.annotations.Nullable;

/**
 * Subscribes with a demand of one, renewing it only when the
 * transport can accept another message.
 *
 * @param <T> the published element type.
 * @param <R> the response message type.
 */
final class GrpcPumpSubscriber<T, R> implements Flow.Subscriber<T> {

    /** The sink each mapped element is written to. */
    private final StreamObserver<R> observer;

    /**
     * Maps a published element onto the messages it produces.
     *
     * <p>
     * One-to-many rather than one-to-one because a reactive paged read
     * publishes a page whose rows each become their own message, while
     * a single-value read produces exactly one.
     * </p>
     */
    private final Function<T, List<R>> mapper;

    /** The call observer, when the transport exposes flow control. */
    private final ServerCallStreamObserver<R> call;

    /**
     * Whether the response side actually streams.
     *
     * <p>
     * gRPC buffers a unary response rather than flow controlling it,
     * and documents that the on-ready handler may never fire for such a
     * call — so honouring {@code isReady()} there would park the pump
     * forever. Only a streaming response is gated.
     * </p>
     */
    private final boolean flowControlled;

    /**
     * Supplies the single response of a call whose publisher emits
     * nothing, or {@code null} when the messages come from elements.
     */
    private final Supplier<R> acknowledgement;

    /** Whether completing without an element reports {@code NOT_FOUND}. */
    private final boolean elementRequired;

    /** Whether an element has been delivered. */
    private final AtomicBoolean delivered = new AtomicBoolean();

    /** Guards against terminating the call twice. */
    private final AtomicBoolean terminated = new AtomicBoolean();

    /** The active subscription, once {@code onSubscribe} has run. */
    private Flow.Subscription subscription;

    GrpcPumpSubscriber(
        final StreamObserver<R> observer, final Function<T, List<R>> mapper, final boolean flowControlled,
        final @Nullable Supplier<R> acknowledgement, final boolean elementRequired) {

        this.observer = observer;
        this.elementRequired = elementRequired;
        this.mapper = mapper;
        this.flowControlled = flowControlled;
        this.acknowledgement = acknowledgement;

        if (observer instanceof final ServerCallStreamObserver<R> serverCall) {

            this.call = serverCall;
        } else {

            this.call = null;
        }
    }

    @Override
    public void onSubscribe(final Flow.Subscription active) {

        this.subscription = active;
        requestWhenReady();
    }

    /**
     * Wires the call's cancellation and readiness callbacks.
     *
     * <p>
     * Called while the procedure is still on the stack, because gRPC
     * documents that {@code setOnCancelHandler} may only be invoked
     * before the service returns its observer — doing it from
     * {@code onSubscribe} would violate that whenever the publisher
     * subscribes on another thread, as an R2DBC one does.
     * </p>
     */
    void attach() {

        if (call == null) {

            return;
        }
        call.setOnCancelHandler(() -> {

            terminated.set(true);
            final Flow.Subscription active = subscription;

            if (active != null) {

                active.cancel();
            }
        });

        if (flowControlled) {

            // Renews demand only when the transport drains, which is what keeps a slow
            // client from forcing the server to buffer the whole result set.
            call.setOnReadyHandler(this::requestWhenReady);
        }
    }

    @Override
    public void onNext(final T element) {

        if (terminated.get()) {

            return;
        }
        delivered.set(true);
        mapper.apply(element).forEach(observer::onNext);
        requestWhenReady();
    }

    @Override
    public void onError(final Throwable failure) {

        if (terminated.compareAndSet(false, true)) {

            observer.onError(GrpcErrorMapper.toStatusException(failure));
        }
    }

    @Override
    public void onComplete() {

        if (terminated.compareAndSet(false, true)) {

            if (elementRequired && !delivered.get()) {

                observer.onError(GrpcErrorMapper.notFound());
                return;
            }

            if (acknowledgement != null) {

                observer.onNext(acknowledgement.get());
            }
            observer.onCompleted();
        }
    }

    /**
     * Requests the next element when the call can carry it.
     *
     * <p>
     * When the transport is saturated the pump stops requesting and
     * the on-ready handler calls back in, which is the point at which
     * demand actually propagates to the publisher.
     * </p>
     *
     * <p>
     * The readiness gate applies only to a response that actually
     * streams. gRPC documents that the on-ready handler may never fire
     * for a unary call — the response is buffered rather than flow
     * controlled — so gating there would park the pump forever and the
     * server would cancel the stream.
     * </p>
     */
    private void requestWhenReady() {

        if (terminated.get() || subscription == null) {

            return;
        }

        if (call == null || !flowControlled || call.isReady()) {

            subscription.request(1);
        }
    }
}
