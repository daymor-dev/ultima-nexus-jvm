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

package dev.daymor.ultimanexus.jvm.adapter;

import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Sealed result of a bi-adaptation process, representing either a
 * successful continuation with two values or an early stop.
 *
 * <p>
 * {@code BiAdaptableResult} implements a railway-oriented pattern
 * for dual-value pipelines: a {@link Continue} carries both
 * converted values forward, while a {@link Stopped} short-circuits
 * with an alternative value. The {@link #fold} method collapses
 * both branches into a single return type.
 * </p>
 *
 * {@snippet :
 *
 * // Create a continue result with two values
 * BiAdaptableResult<Integer, Double, String> success = BiAdaptableResult.continueWith(42, 3.14);
 *
 * // Create a stop result
 * BiAdaptableResult<Integer, Double, String> failure = BiAdaptableResult.stopWith("Error occurred");
 *
 * // Fold the result
 * String message = success.fold((i, d) -> "Got: " + i + " and " + d, error -> "Failed: " + error);
 * }
 *
 * @param  <C1> The type of the first value to continue with.
 * @param  <C2> The type of the second value to continue with.
 * @param  <S>  The type of the value to stop early with.
 * @author      Malcolm Rozé
 * @see         BiAdaptable
 * @see         Continue
 * @see         Stopped
 * @since       0.9.0
 */
public sealed interface BiAdaptableResult<C1, C2, S> permits BiAdaptableResult.Continue, BiAdaptableResult.Stopped {

    /**
     * Creates a Continue result with the given values.
     *
     * @param  value1 The first value to continue with.
     * @param  value2 The second value to continue with.
     * @param  <C1>   The type of the first value to continue with.
     * @param  <C2>   The type of the second value to continue with.
     * @param  <S>    The type of the value to stop with.
     * @return        a Continue result containing the value.
     */
    static <C1, C2, S> BiAdaptableResult<C1, C2, S> continueWith(final C1 value1, final C2 value2) {

        return new Continue<>(value1, value2);
    }

    /**
     * Creates a Stop result with the given value.
     *
     * @param  value The value to stop with.
     * @param  <C1>  The type of the first value to continue with.
     * @param  <C2>  The type of the second value to continue with.
     * @param  <S>   The type of the value to stop with.
     * @return       a Stop result containing the value.
     */
    static <C1, C2, S> BiAdaptableResult<C1, C2, S> stopWith(final S value) {

        return new Stopped<>(value);
    }

    /**
     * Folds this result into a single value using the provided functions.
     *
     * @param  <R>        The type of the folded value.
     * @param  onContinue A bi-function to apply if this is a Continue result.
     * @param  onStopped  A function to apply if this is a Stop result.
     * @return            The folded value.
     */
    default <R> R fold(
        final BiFunction<? super C1, ? super C2, ? extends R> onContinue,
        final Function<? super S, ? extends R> onStopped) {

        return switch (this) {

            case Continue(final C1 value1, final C2 value2) -> onContinue.apply(value1, value2);
            case Stopped(final S value) -> onStopped.apply(value);
        };
    }

    /**
     * Indicates that the bi-adaptation process should continue with the
     * provided values.
     *
     * @param <C1>   The type of the first value being adapted.
     * @param <C2>   The type of the second value being adapted.
     * @param <S>    The type of the value to stop early with.
     * @param value1 The first value to continue with.
     * @param value2 The second value to continue with.
     */
    record Continue<C1, C2, S>(C1 value1, C2 value2) implements BiAdaptableResult<C1, C2, S> {}

    /**
     * Indicates that the bi-adaptation process should stop with the provided
     * values.
     *
     * @param <C1>  The type of the first value being adapted.
     * @param <C2>  The type of the second value being adapted.
     * @param <S>   The type of the value to stop early with.
     * @param value The value to stop with.
     */
    record Stopped<C1, C2, S>(S value) implements BiAdaptableResult<C1, C2, S> {}
}
