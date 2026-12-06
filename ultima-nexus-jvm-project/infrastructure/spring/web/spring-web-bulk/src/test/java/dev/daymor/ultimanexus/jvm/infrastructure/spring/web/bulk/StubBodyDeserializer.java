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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer;

/**
 * Static factories producing pre-canned {@link BodyDeserializer}
 * stubs for the envelope-parser unit tests.
 *
 * <p>
 * Lambdas cannot implement {@link BodyDeserializer} directly because
 * its single method is generic; these factories return
 * anonymous-class implementations instead.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StubBodyDeserializer {

    private StubBodyDeserializer() {

        // Not instantiable
    }

    /**
     * Returns a deserializer that always yields {@code value},
     * casting it to the requested target type.
     *
     * @param  value the canned return value (may be {@code null}).
     * @return       a non-throwing deserializer producing
     *               {@code value}.
     */
    static BodyDeserializer returning(@Nullable final Object value) {

        return new BodyDeserializer() {

            @Override
            public <T> T deserialize(final byte[] body, final Class<T> type) {

                return type.cast(value);
            }
        };
    }
}
