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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging;

import java.util.Objects;
import java.util.concurrent.Flow;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.reactive.TransactionalEventPublisher;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveEventPublisherPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * In-process {@link ReactiveEventPublisherPort} that forwards every domain
 * event to Spring, binding it to the current reactive transaction when
 * there is one.
 *
 * <p>
 * The reactive peer of {@code SpringEventPublisher}. It publishes through
 * the reactive {@link TransactionalEventPublisher} rather than the raw
 * {@link ApplicationEventPublisher} for a reason that is not optional under
 * reactive transactions: a {@code ReactiveTransactionManager} carries its
 * transaction in the Reactor context, not in a thread-local, so a plain
 * {@code publishEvent} inside a reactive write would reach a
 * {@code @TransactionalEventListener(AFTER_COMMIT)} with no transaction to
 * bind to and the listener would never run. {@code TransactionalEventPublisher}
 * reads the Reactor-managed transaction context and attaches it to each
 * published event as its source, so an {@code AFTER_COMMIT} listener — the
 * audit-history and change-feed bridges among them — fires exactly when the
 * reactive transaction commits, and not at all when it rolls back.
 * </p>
 *
 * <p>
 * When there is no reactive transaction in context — a database-free
 * reactive producer publishes an event with no surrounding write — the
 * transactional publish signals {@link NoTransactionException}; the publish
 * then falls back to a plain {@code publishEvent} delivered at
 * subscription, so a non-transactional producer keeps working. The
 * transactional path must be subscribed <em>within</em> the reactive write
 * pipeline that opened the transaction; the generated reactive service
 * chains it there. The Reactor publisher is bridged to {@link Flow.Publisher}
 * with {@code ReactorFlow.toFlow}, and a caller that takes it back with
 * {@code ReactorFlow.toMono} subscribes the very same chain — so the
 * transaction's context reaches the publish, while Reactor never reaches the
 * application's reactive ports.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveEventPublisherPort publisher = new SpringReactiveEventPublisher(applicationEventPublisher);
 *
 * Flow.Publisher<Void> published = publisher.publish(new CompanyCreatedEvent(savedCompany));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveEventPublisherPort
 * @see    TransactionalEventPublisher
 * @since  0.9.0
 */
public final class SpringReactiveEventPublisher implements ReactiveEventPublisherPort {

    /** The raw Spring publisher, used for the non-transactional fallback. */
    private final ApplicationEventPublisher applicationEventPublisher;

    /** The reactive publisher that binds each event to the current reactive transaction. */
    private final TransactionalEventPublisher transactionalEventPublisher;

    /**
     * Creates a publisher forwarding to the given Spring publisher, wrapped
     * so each event carries the reactive transaction context when one is
     * active.
     *
     * @param eventPublisher the Spring application event publisher, never
     *                       {@code null}
     */
    public SpringReactiveEventPublisher(final ApplicationEventPublisher eventPublisher) {

        this.applicationEventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher");
        this.transactionalEventPublisher = new TransactionalEventPublisher(eventPublisher);
    }

    @Override
    public <E> Flow.Publisher<Void> publish(final EntityEvent<E> event) {

        Objects.requireNonNull(event, "event");
        return ReactorFlow.toFlow(transactionalEventPublisher.publishEvent(event)
            .onErrorResume(NoTransactionException.class,
                ignored -> Mono.fromRunnable(() -> applicationEventPublisher.publishEvent(event))));
    }
}
