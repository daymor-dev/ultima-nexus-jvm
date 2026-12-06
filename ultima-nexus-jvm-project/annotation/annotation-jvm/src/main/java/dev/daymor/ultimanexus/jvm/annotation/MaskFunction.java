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
 * Pluggable masking strategy. The framework's built-in
 * {@link MaskStrategy} enum implements this interface, so every
 * call site can treat built-in and user-supplied strategies
 * uniformly.
 *
 * <p>
 * Users add a custom strategy by writing a class that implements
 * {@code MaskFunction} (typically with a public no-arg
 * constructor so the framework can instantiate it via
 * reflection) and referencing it from
 * {@link Masked#custom()} or {@link RestrictedField#custom()}.
 * Bare {@link Masked} / {@link RestrictedField} keep using the
 * {@link MaskStrategy} enum — custom is an opt-in escape hatch,
 * not extra work for common cases.
 * </p>
 *
 * <p>
 * Implementations must be deterministic — the same input value
 * must always produce the same masked output — and must not
 * throw on any input. Returning {@code null} signals "omit the
 * field from the wire body", matching {@link MaskStrategy#EXCLUDE}
 * semantics.
 * </p>
 *
 * {@snippet :
 *
 * public final class LicensePlateMask implements MaskFunction {
 *
 *     @Override
 *     public String mask(final String value) {
 *
 *         if (value.length() < 3) {
 *
 *             return "***";
 *         }
 *         return "***" + value.substring(value.length() - 3);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MaskStrategy
 * @see    Masked#custom()
 * @see    RestrictedField#custom()
 * @since  0.9.0
 */
@FunctionalInterface
public interface MaskFunction {

    /**
     * Returns the masked rendering of {@code value}.
     *
     * @param  value the source value to mask; never {@code null}
     *               (callers short-circuit on {@code null} input)
     * @return       the masked rendering, or {@code null} to omit
     *               the field from the output
     */
    @Nullable
    String mask(String value);

    /**
     * Sentinel marker indicating "no custom function selected" —
     * the framework falls back to the enum-driven
     * {@link MaskStrategy}. Default value for
     * {@link Masked#custom()} and {@link RestrictedField#custom()}.
     */
    final class None implements MaskFunction {

        /**
         * Always throws — the sentinel is never instantiated.
         *
         * @throws UnsupportedOperationException always
         */
        public None() {

            throw new UnsupportedOperationException("Sentinel class - never instantiated");
        }

        @Override
        public String mask(final String value) {

            throw new UnsupportedOperationException("Sentinel class - never invoked");
        }
    }
}
