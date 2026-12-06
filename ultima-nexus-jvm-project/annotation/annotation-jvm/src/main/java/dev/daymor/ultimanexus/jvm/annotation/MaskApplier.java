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

import org.jspecify.annotations.Nullable;

/**
 * Static helper that applies a {@link MaskFunction} to a field
 * value when a read-side authorization check fails or when a
 * {@link Masked} field is serialised in a log / {@code toString}
 * context.
 *
 * <p>
 * Vendor-neutral — depends only on {@link MaskFunction} and
 * {@link Nullable}. Callable from any layer: the Jackson and
 * DSL-JSON serializer decorators consume it through a
 * {@code BiFunction<String, MaskFunction, String>} reference;
 * code-generated {@code toString} implementations call it
 * directly.
 * </p>
 *
 * <p>
 * The {@link MaskFunction} argument may be a built-in
 * {@link MaskStrategy} enum constant or any user-supplied
 * implementation registered through
 * {@link Masked#custom()} or {@link RestrictedField#custom()};
 * the helper treats both uniformly.
 * </p>
 *
 * {@snippet :
 *
 * String masked = MaskApplier.apply("1234567890", MaskStrategy.LAST_FOUR);
 *
 * assert "***7890".equals(masked);
 * }
 *
 * @author Malcolm Rozé
 * @see    MaskFunction
 * @see    MaskStrategy
 * @see    Masked
 * @see    RestrictedField
 * @since  0.9.0
 */
public final class MaskApplier {

    private MaskApplier() {

        // Not instantiable
    }

    /**
     * Applies the function to the value. {@code null} input is
     * passed through unchanged; otherwise the function decides
     * (a {@code null} return signals "omit the field").
     *
     * @param  value    the source value, or {@code null}
     * @param  function the masking function (enum constant or
     *                  user-supplied implementation)
     * @return          the masked value, or {@code null} when the
     *                  function chose to drop the field or when
     *                  the input was {@code null}
     */
    @Nullable
    public static String apply(@Nullable final String value, final MaskFunction function) {

        if (value == null) {

            return null;
        }
        return function.mask(value);
    }
}
