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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Runtime marker placed on a controller handler method to opt that
 * single endpoint into {@code Idempotency-Key} dedup processing by
 * {@link IdempotencyKeyFilter}.
 *
 * <p>
 * The framework's code generator stamps {@code @Idempotent} on
 * every generated write method ({@code save} / {@code saveAll} /
 * {@code updateById} / {@code updateAll} / {@code patchById} /
 * {@code patchAll} / {@code updateAllFiltered} /
 * {@code patchAllFiltered} / {@code deleteAllById} /
 * {@code deleteAllFiltered}) whose entity carries
 * {@code @ApiMeta(idempotent = true)}. Read operations are never
 * stamped because GET requests are already idempotent at the HTTP
 * level. The single-row {@code deleteById} kind is intentionally
 * NOT stamped — it carries no request body and HTTP DELETE on a
 * specific resource is naturally idempotent (the resource is gone
 * after the first call; retries return {@code 404} which the client
 * already expects).
 * </p>
 *
 * <p>
 * Hand-written controllers can apply the annotation directly to
 * opt their own write endpoints into dedup; no
 * {@code @ApiMeta} on the application class is required.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    IdempotencyKeyFilter
 * @see    IdempotencyStore
 * @since  0.9.0
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {}
