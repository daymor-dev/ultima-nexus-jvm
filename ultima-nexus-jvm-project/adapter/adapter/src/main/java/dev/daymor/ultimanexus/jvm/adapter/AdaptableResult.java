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

import java.util.function.Function;

/**
 * Sealed result of an adaptation process, representing either a
 * successful continuation or an early stop.
 *
 * <p>
 * {@code AdaptableResult} implements a railway-oriented pattern:
 * a {@link Continue} carries the converted value forward, while a
 * {@link Stopped} short-circuits the pipeline with an alternative
 * value. The {@link #fold} method collapses both branches into a
 * single return type.
 * </p>
 *
 * {@snippet :
 *
 * // Create a continue result
 * AdaptableResult<Integer, String> ok = continueWith(42);
 *
 * // Create a stop result
 * AdaptableResult<Integer, String> fail = stopWith("Error");
 *
 * // Fold the result
 * String msg = ok.fold(v -> "OK:" + v, e -> "Err:" + e);
 * }
 *
 * @param  <C> The type of the value to continue with.
 * @param  <S> The type of the value to stop early with.
 * @author     Malcolm Rozé
 * @see        Adaptable
 * @see        Continue
 * @see        Stopped
 * @since      0.9.0
 */
public sealed interface AdaptableResult<C, S> permits AdaptableResult.Continue, AdaptableResult.Stopped {

    /**
     * Creates a Continue result with the given value.
     *
     * @param  value The value to continue with.
     * @param  <C>   The type of the value to continue with.
     * @param  <S>   The type of the value to stop with.
     * @return       a Continue result containing the value.
     */
    static <C, S> AdaptableResult<C, S> continueWith(final C value) {

        return new Continue<>(value);
    }

    /**
     * Creates a Stop result with the given value.
     *
     * @param  value The value to stop with.
     * @param  <C>   The type of the value to continue with.
     * @param  <S>   The type of the value to stop with.
     * @return       a Stop result containing the value.
     */
    static <C, S> AdaptableResult<C, S> stopWith(final S value) {

        return new Stopped<>(value);
    }

    /**
     * Folds this result into a single value using the provided functions.
     *
     * @param  <R>        The type of the folded value.
     * @param  onContinue A function to apply if this is a Continue result.
     * @param  onStopped  A function to apply if this is a Stop result.
     * @return            The folded value.
     */
    default <
        R> R fold(final Function<? super C, ? extends R> onContinue, final Function<? super S, ? extends R> onStopped) {

        return switch (this) {

            case Continue(final C value) -> onContinue.apply(value);
            case Stopped(final S value) -> onStopped.apply(value);
        };
    }

    /**
     * Indicates that the adaptation process should continue with the provided
     * value.
     *
     * @param <C>   The type of the value being adapted.
     * @param <S>   The type of the value to stop early with.
     * @param value The value to continue with.
     */
    record Continue<C, S>(C value) implements AdaptableResult<C, S> {}

    /**
     * Indicates that the adaptation process should stop with the provided
     * value.
     *
     * @param <C>   The type of the value being adapted.
     * @param <S>   The type of the value to stop early with.
     * @param value The value to stop with.
     */
    record Stopped<C, S>(S value) implements AdaptableResult<C, S> {}
}
