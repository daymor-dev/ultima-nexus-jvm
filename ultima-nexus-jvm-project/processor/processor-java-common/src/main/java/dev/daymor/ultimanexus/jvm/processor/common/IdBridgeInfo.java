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

package dev.daymor.ultimanexus.jvm.processor.common;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

/**
 * Describes the bridge between a strongly-typed id's wire-facing type
 * and its persistence {@code @EmbeddedId} wrapper, so the generated
 * {@code {Entity}EntityMapper} can convert between them.
 *
 * <p>
 * The embeddable is a single-component record, so it exposes a
 * single-arg canonical constructor and a record accessor over its
 * inner column ({@code embeddableAccessor}). When the wire-facing type
 * is the raw inner type (an explicit {@code @Id(stronglyTyped = true)}
 * over, say, {@code UUID}), {@code recordAccessor} is {@code null} and
 * the conversion is a plain wrap/unwrap. When the wire-facing type is a
 * user-written single-component record (zero-annotation mode),
 * {@code recordAccessor} names that record's component accessor so the
 * mapper can read the raw value out of it.
 * </p>
 *
 * {@snippet :
 *
 * IdBridgeInfo bridge = new IdBridgeInfo(userFacingType, embeddableType, "value", null);
 * }
 *
 * @param  userFacingType     the wire-facing id type (raw type or user
 *                            record)
 * @param  embeddableType     the persistence {@code @EmbeddedId}
 *                            wrapper
 * @param  embeddableAccessor the embeddable record's inner-column
 *                            accessor (e.g. {@code "value"})
 * @param  recordAccessor     the wire-facing record's single-component
 *                            accessor (e.g. {@code "value"}), or
 *                            {@code null} when the wire-facing type is
 *                            the raw inner type
 * @author                    Malcolm Rozé
 * @since                     0.9.0
 */
public record IdBridgeInfo(
    ClassName userFacingType, ClassName embeddableType, String embeddableAccessor, @Nullable String recordAccessor) {}
