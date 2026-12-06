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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

/**
 * Describes a record component that should be generated as a
 * Hibernate JSON column via
 * {@code @JdbcTypeCode(SqlTypes.JSON)}.
 *
 * <p>
 * A {@link JsonColumnDescriptor} is produced by the
 * {@code JsonColumnResolver} for components that either
 * carry an explicit {@code @JsonColumn} marker or are
 * auto-detected as JSON-shaped types
 * ({@code Map&lt;String, ?&gt;}, {@code JsonNode}). Auto-detection
 * is suppressed by user-placed annotations that already pin a
 * different persistence shape ({@code @JdbcTypeCode},
 * {@code @Convert}, {@code @Transient}, relationship annotations,
 * {@code @Column(columnDefinition = ...)}).
 * </p>
 *
 * {@snippet :
 *
 * JsonColumnDescriptor descriptor = new JsonColumnDescriptor(false);
 * }
 *
 * @param  explicit whether the component was flagged by an
 *                  explicit {@code @JsonColumn} annotation
 *                  (informational only — emission is identical)
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record JsonColumnDescriptor(boolean explicit) {}
