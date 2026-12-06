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
 * marks a scalar property as eligible to appear in the
 * {@code ?groupBy=...} list.
 *
 * <p>
 * The annotation is the closed-world allowlist for grouping —
 * only properties carrying {@link Groupable @Groupable} can be
 * named in the {@code ?groupBy=} parameter. Properties of any
 * comparable type ({@code String}, enums, dates, IDs, numerics)
 * may be groupable; high-cardinality columns
 * ({@code description}, {@code body}, {@code BigDecimal} amounts)
 * are usually omitted because they produce one bucket per row,
 * defeating the purpose of grouping.
 * </p>
 *
 * <p>
 * Distinct from {@link Aggregatable}: a numeric column may be both
 * (sum over revenue grouped by status) or just one of the two
 * (e.g., aggregable revenue, but not groupable since per-row
 * cardinality is meaningless).
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Queryable(filterable = true, aggregate = true)
 * public record Sale(
 *     @Nullable UUID id, @Aggregatable BigDecimal revenue, @Groupable String status, @Groupable String country) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Aggregatable
 * @see    Queryable#aggregate()
 * @since  0.9.0
 */
@Target({
    ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface Groupable {}
