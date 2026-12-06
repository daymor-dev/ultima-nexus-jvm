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
 * Functional interface for adapting an object from one type to
 * another with a railway-oriented result.
 *
 * <p>
 * {@code Adaptable} is the single-input adapter in the Ultima Nexus
 * adapter layer. Each adaptation returns an
 * {@link AdaptableResult} that either continues with the converted
 * value or stops early with an alternative value, enabling
 * fail-fast composition via {@link #then} and {@link #compose}.
 * </p>
 *
 * {@snippet :
 *
 * Adaptable<String, Integer, String> parser = input -> {
 *
 *     try {
 *
 *         return AdaptableResult.continueWith(Integer.parseInt(input));
 *     } catch (NumberFormatException e) {
 *
 *         return AdaptableResult.stopWith("Invalid number: " + input);
 *     }
 * };
 *
 * // Using the adapt method
 * AdaptableResult<Integer, String> result = parser.adapt("42");
 * }
 *
 * @param  <S>    The source type.
 * @param  <T>    The type of the target to continue with.
 * @param  <STOP> The type of the target to stop early with.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@FunctionalInterface
public interface Adaptable<S, T, STOP> {

    /**
     * Converts a source object to a target object.
     *
     * @param  source The source object to convert.
     * @return        The adapted target object wrapped in an
     *                {@link AdaptableResult}.
     */
    AdaptableResult<T, STOP> adapt(S source);

    /**
     * Composes this adaptable to run before another adaptable.
     *
     * @param  <N>  The target type of the next adaptable.
     * @param  next The next adaptable to use.
     * @return      A new Adaptable.
     */
    default <N> Adaptable<S, N, STOP> then(final Adaptable<? super T, N, STOP> next) {

        return input -> adapt(input).fold(next::adapt, AdaptableResult::stopWith);
    }

    /**
     * Composes this adaptable to run after another adaptable.
     *
     * @param  <P>    The source type of the previous adaptable.
     * @param  before The previous adaptable to use.
     * @return        A new Adaptable.
     */
    default <P> Adaptable<P, T, STOP> compose(final Adaptable<? super P, S, STOP> before) {

        return input -> before.adapt(input).fold(this::adapt, AdaptableResult::stopWith);
    }

    /**
     * Processes an adapted input and returns an adapted output.
     *
     * @param  <IN>          The type of the input.
     * @param  <IN_ADAPTED>  The type of the adapted input.
     * @param  <OUT>         The type of the output.
     * @param  <OUT_ADAPTED> The type of the adapted output.
     * @param  input         The non-adapted input to process.
     * @param  inputAdapter  An adapter to adapt the input.
     * @param  outputAdapter An adapter to adapt the output.
     * @param  process       A function to process an adapted input and give a
     *                       non-adapted output.
     * @return               The adapted output.
     */
    static <IN, IN_ADAPTED, OUT, OUT_ADAPTED> OUT_ADAPTED adaptProcess(
        final IN input, final Adaptable<IN, IN_ADAPTED, OUT_ADAPTED> inputAdapter,
        final Adaptable<OUT, OUT_ADAPTED, OUT_ADAPTED> outputAdapter,
        final Function<? super IN_ADAPTED, ? extends OUT> process) {

        return of(inputAdapter, from(process), outputAdapter).adapt(input)
            .fold(Function.identity(), Function.identity());
    }

    /**
     * Creates an identity Adaptable.
     *
     * @param  <T>    The source type.
     * @param  <STOP> The type of the target to stop early with.
     * @return        An identity Adaptable.
     */
    static <T, STOP> Adaptable<T, T, STOP> identity() {

        return AdaptableResult::continueWith;
    }

    /**
     * Creates a new Adaptable from a function.
     * Will always continue with the result of the function.
     *
     * @param  <S>      The source type.
     * @param  <T>      The target type.
     * @param  <STOP>   The type of the target to stop early with.
     * @param  function The function to use.
     * @return          A new Adaptable.
     */
    static <S, T, STOP> Adaptable<S, T, STOP> from(final Function<? super S, ? extends T> function) {

        return input -> AdaptableResult.continueWith(function.apply(input));
    }

    /**
     * Creates a new Adaptable from two Adaptable.
     *
     * @param  <S>        The source type.
     * @param  <N>        The intermediate type.
     * @param  <T>        The target type.
     * @param  <STOP>     The type of the target to stop early with.
     * @param  adaptable1 The first adaptable to use.
     * @param  adaptable2 The second adaptable to use.
     * @return            A new Adaptable.
     */
    static <S, N, T, STOP> Adaptable<S, T, STOP> of(
        final Adaptable<S, N, STOP> adaptable1, final Adaptable<N, T, STOP> adaptable2) {

        return adaptable1.then(adaptable2);
    }

    /**
     * Creates a new Adaptable from three Adaptable.
     *
     * @param  <S>        The source type.
     * @param  <N>        The first intermediate type.
     * @param  <M>        The second intermediate type.
     * @param  <T>        The target type.
     * @param  <STOP>     The type of the target to stop early with.
     * @param  adaptable1 The first adaptable to use.
     * @param  adaptable2 The second adaptable to use.
     * @param  adaptable3 The third adaptable to use.
     * @return            A new Adaptable.
     */
    static <S, N, M, T, STOP> Adaptable<S, T, STOP> of(
        final Adaptable<S, N, STOP> adaptable1, final Adaptable<N, M, STOP> adaptable2,
        final Adaptable<M, T, STOP> adaptable3) {

        return adaptable1.then(adaptable2).then(adaptable3);
    }

    /**
     * Creates a new Adaptable from four Adaptable.
     *
     * @param  <S>        The source type.
     * @param  <N>        The first intermediate type.
     * @param  <M>        The second intermediate type.
     * @param  <O>        The third intermediate type.
     * @param  <T>        The target type.
     * @param  <STOP>     The type of the target to stop early with.
     * @param  adaptable1 The first adaptable to use.
     * @param  adaptable2 The second adaptable to use.
     * @param  adaptable3 The third adaptable to use.
     * @param  adaptable4 The fourth adaptable to use.
     * @return            A new Adaptable.
     */
    static <S, N, M, O, T, STOP> Adaptable<S, T, STOP> of(
        final Adaptable<S, N, STOP> adaptable1, final Adaptable<N, M, STOP> adaptable2,
        final Adaptable<M, O, STOP> adaptable3, final Adaptable<O, T, STOP> adaptable4) {

        return adaptable1.then(adaptable2).then(adaptable3).then(adaptable4);
    }
}
