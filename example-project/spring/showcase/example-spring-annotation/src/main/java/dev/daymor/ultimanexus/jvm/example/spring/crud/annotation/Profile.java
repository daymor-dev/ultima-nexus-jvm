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

package dev.daymor.ultimanexus.jvm.example.spring.crud.annotation;

import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;
import dev.daymor.ultimanexus.jvm.annotation.JsonColumn;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.annotation.Masked;

/**
 * User profile with Hibernate 7 JSON columns — a showcase of
 * the {@code @JsonColumn} feature.
 *
 * <p>
 * The generator emits {@code @JdbcTypeCode(SqlTypes.JSON)} for
 * every JSON-shaped component. Two flavours are demonstrated:
 * </p>
 * <ul>
 * <li><b>Auto-detected</b> — {@code attributes} is a
 * {@code Map<String, Object>}, which is recognised without any
 * annotation. Hibernate persists it as {@code JSONB} on
 * PostgreSQL, native {@code JSON} on MySQL / SQL Server /
 * Oracle 23c+, and the dialect-appropriate equivalent elsewhere.</li>
 * <li><b>Explicit opt-in</b> — {@code preferences} carries
 * {@link JsonColumn} to force JSON storage on an otherwise
 * ambiguous type (another {@code Map}) and to signal intent to
 * future readers.</li>
 * </ul>
 *
 * <p>
 * {@code JsonNode} is also auto-detected by the processor, but
 * is deliberately avoided in this example because it is not
 * {@link java.io.Serializable} — which JPA entities implementing
 * {@code Identifiable} are required to be. Prefer {@code Map}
 * or a user-defined record (with {@code @JsonColumn} forcing
 * JSON over auto-embeddable) when serialization across
 * application boundaries is required.
 * </p>
 *
 * <p>
 * Hibernate 7 auto-detects Jackson on the classpath and reuses
 * Spring Boot's configured {@code ObjectMapper} — no extra
 * runtime wiring is required, and {@code hypersistence-utils}
 * is no longer needed for basic JSON mapping.
 * </p>
 *
 * <p>
 * {@code apiKey} carries {@link Masked} so it never leaks through
 * the generated {@code toString} — the rendered string keeps only
 * the trailing four characters. The column still persists and
 * serializes normally; masking is a {@code toString}/logging
 * concern, not a wire concern.
 * </p>
 *
 * @param  id          the generated identifier
 * @param  username    the unique username
 * @param  apiKey      a sensitive credential masked in
 *                     {@code toString}
 * @param  attributes  free-form attributes (auto-detected JSON)
 * @param  preferences explicit JSON opt-in for a
 *                     {@code Map} that might otherwise be
 *                     ambiguous
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
@GenerateEntity
public record Profile(
    @Nullable UUID id, String username, @Masked(strategy = MaskStrategy.LAST_FOUR) String apiKey,
    Map<String, Object> attributes, @JsonColumn Map<String, String> preferences) {}
