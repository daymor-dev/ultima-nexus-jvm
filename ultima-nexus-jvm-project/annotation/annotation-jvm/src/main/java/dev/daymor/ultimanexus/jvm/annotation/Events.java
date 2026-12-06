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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Enables domain event generation for entity lifecycle changes.
 *
 * <p>
 * Generates {@code Created}, {@code Updated}, and
 * {@code Deleted} event records published via
 * {@code ApplicationEventPublisher}.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Events
 * public record Company(@Nullable UUID id, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface Events {

    /**
     * Which lifecycle events to publish.
     *
     * <p>
     * {@code "CREATED"}, {@code "UPDATED"}, {@code "DELETED"}.
     * Empty (default) publishes all three.
     * </p>
     *
     * @return the event types, or empty for all
     */
    String[] publish() default {};

    /**
     * The transactional phase for event delivery.
     *
     * <p>
     * {@code "AFTER_COMMIT"} (default), {@code "BEFORE_COMMIT"},
     * {@code "AFTER_ROLLBACK"}, {@code "AFTER_COMPLETION"}.
     * </p>
     *
     * @return the phase name
     */
    String on() default "AFTER_COMMIT";

    /**
     * Whether to use the outbox pattern for reliable delivery.
     *
     * @return true for outbox pattern
     */
    boolean outbox() default false;

    /**
     * Whether to publish events asynchronously.
     *
     * @return true for async publication
     */
    boolean async() default false;
}
