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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Runtime marker placed on a reactive controller handler method to opt that single endpoint into
 * {@code Idempotency-Key} replay.
 *
 * <p>
 * The reactive peer of the servlet stack's {@code @Idempotent}. The code generator stamps it on every generated
 * single-entity write ({@code save}, {@code updateById}, {@code patchById}) whose entity carries
 * {@code @ApiMeta(idempotent = true)}; the bulk writes are covered by the bulk path rule of the same filter. A
 * request carrying an {@code Idempotency-Key} to a marked handler is answered, on a repeat of the same key and the
 * same body from the same caller, with the stored response; the same key with another body is refused with
 * {@code 422}. A key is scoped to the authenticated caller, the method and the path, so one caller can never be
 * answered with another's response.
 * </p>
 *
 * <p>
 * Hand-written reactive controllers can apply the annotation directly to opt their own write endpoints in.
 * </p>
 *
 * {@snippet :
 *
 * @Idempotent
 * @PostMapping("/orders")
 * public Mono<ResponseEntity<Order>> place(@RequestBody Order order) {
 *
 *     return orders.place(order);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {}
