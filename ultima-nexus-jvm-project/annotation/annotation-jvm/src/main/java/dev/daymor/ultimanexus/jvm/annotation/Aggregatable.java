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
 * Per-property opt-in to the {@code GET /aggregate} endpoint:
 * marks a scalar property as eligible to appear in
 * {@code ?aggregate=...} expressions.
 *
 * <p>
 * The annotation is the closed-world allowlist for aggregation —
 * only properties carrying {@link Aggregatable @Aggregatable} can
 * be the target of {@code sum}, {@code avg}, {@code min},
 * {@code max}, or {@code field.count()}. The field-less
 * {@code count()} is always available regardless of any
 * {@link Aggregatable} declarations.
 * </p>
 *
 * <p>
 * Numeric types ({@code Number}, {@code BigDecimal}, {@code int},
 * {@code long}, {@code double}) are accepted by every aggregate
 * function. Non-numeric types ({@code String}, {@code LocalDate},
 * {@code Instant}, ...) accept only {@code count}, {@code min},
 * {@code max}; the framework rejects {@code sum} / {@code avg} on
 * non-numeric fields at parse time with HTTP 400.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Queryable(filterable = true, aggregate = true)
 * public record Sale(
 *     @Nullable UUID id, @Aggregatable BigDecimal revenue, @Aggregatable Integer quantity, @Groupable String status) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Groupable
 * @see    Queryable#aggregate()
 * @since  0.9.0
 */
@Target({
    ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface Aggregatable {}
