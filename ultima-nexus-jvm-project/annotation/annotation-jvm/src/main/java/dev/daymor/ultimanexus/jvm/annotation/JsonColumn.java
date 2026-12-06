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
 * Marks a field for JSON column storage via Hibernate's
 * {@code @JdbcTypeCode(SqlTypes.JSON)}.
 *
 * <p>
 * {@code Map<String, ?>} and {@code JsonNode} fields are
 * auto-detected. This annotation is for explicit opt-in when
 * auto-detection is ambiguous (e.g., a nested record that could
 * be an auto-embeddable or a JSON column).
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * public record Company(@Nullable UUID id, String name, @JsonColumn Map<String, Object> metadata) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Target({
    ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface JsonColumn {

    /**
     * Custom JSON serializer class.
     *
     * @return the serializer class, or {@code void.class} for
     *         Jackson default
     */
    Class<?> serializer() default void.class;
}
