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

/**
 * Asynchronous domain-event delivery runtime.
 *
 * <p>
 * Supplies the off-thread event-consumer surface:
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.event.async.OnEntityEvent}
 * is the consumer meta-annotation a bean places on a handler method to
 * receive a domain event off-thread after commit, and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.event.async.EventMdcTaskDecorator}
 * propagates the submitting thread's SLF4J MDC onto the executor
 * thread so that listener keeps the request's correlation, user, and
 * tenant context. The executor itself is auto-configured by the
 * matching configuration module.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.event.async;

import org.jspecify.annotations.NullMarked;
