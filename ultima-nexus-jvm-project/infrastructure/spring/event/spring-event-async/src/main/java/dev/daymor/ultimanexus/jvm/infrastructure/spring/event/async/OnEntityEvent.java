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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.event.async;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.core.annotation.AliasFor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Marks a method as an asynchronous, transaction-bound consumer of a
 * framework domain event.
 *
 * <p>
 * This is the framework's shortcut for the recommended off-thread event
 * consumer setup. It composes
 * {@link Async @Async("ultimaNexusEventExecutor")} with
 * {@link TransactionalEventListener @TransactionalEventListener}, so a
 * single annotation gives a consumer that runs after the publishing
 * write commits ({@code AFTER_COMMIT} by default) and on the framework's
 * dedicated event executor — virtual-thread-backed, with the request's
 * SLF4J MDC propagated — rather than on the HTTP worker thread. The
 * method still carries the business reaction; only the delivery plumbing
 * is supplied here.
 * </p>
 *
 * {@snippet :
 * @Component
 * class BulletinSearchIndexer {
 *
 *     @OnEntityEvent
 *     void onBulletinCreated(BulletinCreatedEvent event) {
 *
 *         searchIndex.add(event.entity());
 *     }
 * }
 * }
 *
 * <p>
 * The annotation deliberately does <strong>not</strong> bake in
 * {@code @Transactional}: Spring's {@code REQUIRES_NEW} always opens a
 * physical transaction and a database connection even when the listener
 * does no persistence work, so forcing it on every consumer would be
 * wasteful. A listener that <em>does</em> need its own database work —
 * the originating transaction has already committed and closed — should
 * add {@code @Transactional(propagation = Propagation.REQUIRES_NEW)}
 * itself.
 * </p>
 *
 * {@snippet :
 *
 * @OnEntityEvent
 * @Transactional(propagation = Propagation.REQUIRES_NEW)
 * void onBulletinDeleted(BulletinDeletedEvent event) {
 *
 *     auditRepository.save(new AuditRecord(event.entity()));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    TransactionalEventListener
 * @see    Async
 * @since  0.9.0
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Async("ultimaNexusEventExecutor")
@TransactionalEventListener
public @interface OnEntityEvent {

    /**
     * The transaction phase the consumer is bound to.
     *
     * <p>
     * Defaults to {@link TransactionPhase#AFTER_COMMIT}, so the
     * consumer reacts only to a change that actually committed.
     * </p>
     *
     * @return the bound transaction phase.
     */
    @AliasFor(annotation = TransactionalEventListener.class, attribute = "phase")
    TransactionPhase phase() default TransactionPhase.AFTER_COMMIT;

    /**
     * A SpEL expression gating whether the consumer handles a given
     * event.
     *
     * <p>
     * Empty (the default) handles every matching event. The expression
     * is evaluated against the event instance as the root object.
     * </p>
     *
     * @return the SpEL condition, or an empty string to handle all.
     */
    @AliasFor(annotation = TransactionalEventListener.class, attribute = "condition")
    String condition() default "";
}
