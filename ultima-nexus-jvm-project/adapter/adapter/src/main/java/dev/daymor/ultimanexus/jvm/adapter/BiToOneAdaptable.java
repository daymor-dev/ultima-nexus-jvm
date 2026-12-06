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
 * Functional interface for adapting two source objects into a
 * single target object with a railway-oriented result.
 *
 * <p>
 * {@code BiToOneAdaptable} is the dual-input, single-output adapter
 * in the Ultima Nexus adapter layer. Each adaptation returns an
 * {@link AdaptableResult} that either continues with the converted
 * value or stops early with an alternative value, enabling
 * fail-fast composition via {@link #then} and {@link #compose}.
 * </p>
 *
 * {@snippet :
 * BiToOneAdaptable<String, String, String, String> combiner;
 * combiner = (s1, s2) -> AdaptableResult.continueWith(s1 + s2);
 *
 * // Using the adapt method
 * AdaptableResult<String, String> r = combiner.adapt("Hi", "!");
 * }
 *
 * @param  <S1>   The first source type.
 * @param  <S2>   The second source type.
 * @param  <T>    The type of the target to continue with.
 * @param  <STOP> The type of the target to stop early with.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@FunctionalInterface
public interface BiToOneAdaptable<S1, S2, T, STOP> {

    /**
     * Converts two source objects to a target object.
     *
     * @param  source1 The first source object to convert.
     * @param  source2 The second source object to convert.
     * @return         The adapted target object wrapped in an
     *                 {@link AdaptableResult}.
     */
    AdaptableResult<T, STOP> adapt(S1 source1, S2 source2);

    /**
     * Composes this bi-adaptable to run after another adaptable.
     *
     * @param  <N>  The target type of the next bi-adaptable.
     * @param  next The next bi-adaptable to use.
     * @return      A new BiToOneAdaptable.
     */
    default <N> BiToOneAdaptable<S1, S2, N, STOP> then(final Adaptable<? super T, N, STOP> next) {

        return (input1, input2) -> adapt(input1, input2).fold(next::adapt, AdaptableResult::stopWith);
    }

    /**
     * Composes this bi-adaptable to run before another bi-adaptable.
     *
     * @param  <P1>   The first source type of the previous bi-adaptable.
     * @param  <P2>   The second source type of the previous bi-adaptable.
     * @param  before The previous bi-adaptable to use.
     * @return        A new BiToOneAdaptable.
     */
    default <P1, P2> BiToOneAdaptable<P1, P2, T, STOP> compose(
        final BiAdaptable<? super P1, ? super P2, S1, S2, STOP> before) {

        return (input1, input2) -> before.adapt(input1, input2).fold(this::adapt, AdaptableResult::stopWith);
    }

    /**
     * Helper method to perform a process on a bi-adapted input and give an
     * adapted output.
     *
     * @param  <IN1>         The first type of the input.
     * @param  <IN2>         The second type of the input.
     * @param  <IN_ADAPTED1> The first type of the adapted input.
     * @param  <IN_ADAPTED2> The second type of the adapted input.
     * @param  <OUT>         The type of the output.
     * @param  <OUT_ADAPTED> The type of the adapted output.
     * @param  input1        The non-adapted first input to process.
     * @param  input2        The non-adapted second input to process.
     * @param  inputAdapter  A bi-adapter to adapt the input.
     * @param  outputAdapter An adapter to adapt the output.
     * @param  process       A function to process a bi-adapted input and
     *                       give a non-adapted output.
     * @return               The adapted output.
     */
    static <IN1, IN2, IN_ADAPTED1, IN_ADAPTED2, OUT, OUT_ADAPTED> OUT_ADAPTED adaptProcess(
        final IN1 input1, final IN2 input2,
        final BiAdaptable<IN1, IN2, IN_ADAPTED1, IN_ADAPTED2, OUT_ADAPTED> inputAdapter,
        final Adaptable<OUT, OUT_ADAPTED, OUT_ADAPTED> outputAdapter,
        final BiFunction<? super IN_ADAPTED1, ? super IN_ADAPTED2, ? extends OUT> process) {

        return of(inputAdapter, from(process), outputAdapter).adapt(input1, input2)
            .fold(Function.identity(), Function.identity());
    }

    /**
     * Creates an identity BiToOneAdaptable with the left input.
     *
     * @param  <S>    The right source type.
     * @param  <T>    The left source type.
     * @param  <STOP> The type of the target to stop early with.
     * @return        An identity BiToOneAdaptable.
     */
    static <S, T, STOP> BiToOneAdaptable<T, S, T, STOP> leftIdentity() {

        return (input1, input2) -> AdaptableResult.continueWith(input1);
    }

    /**
     * Creates an identity BiToOneAdaptable with the right input.
     *
     * @param  <S>    The left source type.
     * @param  <T>    The right source type.
     * @param  <STOP> The type of the target to stop early with.
     * @return        An identity BiToOneAdaptable.
     */
    static <S, T, STOP> BiToOneAdaptable<S, T, T, STOP> rightIdentity() {

        return (input1, input2) -> AdaptableResult.continueWith(input2);
    }

    /**
     * Creates a new BiToOneAdaptable from a bi-function.
     * Will always continue with the result of the bi-function.
     *
     * @param  <S1>       The first source type.
     * @param  <S2>       The second source type.
     * @param  <T>        The target type.
     * @param  <STOP>     The type of the target to stop early with.
     * @param  biFunction The function to use.
     * @return            A new BiToOneAdaptable.
     */
    static <S1, S2, T, STOP> BiToOneAdaptable<S1, S2, T, STOP> from(
        final BiFunction<? super S1, ? super S2, ? extends T> biFunction) {

        return (input1, input2) -> AdaptableResult.continueWith(biFunction.apply(input1, input2));
    }

    /**
     * Creates a new BiToOneAdaptable from one
     * BiToOneAdaptable and one {@link Adaptable}.
     *
     * @param  <S1>       The first source type.
     * @param  <S2>       The second source type.
     * @param  <N>        The intermediate type.
     * @param  <T>        The target type.
     * @param  <STOP>     The type of the target to stop early with.
     * @param  adaptable1 The first adaptable to use.
     * @param  adaptable2 The second adaptable to use.
     * @return            A new BiToOneAdaptable.
     */
    static <S1, S2, N, T, STOP> BiToOneAdaptable<S1, S2, T, STOP> of(
        final BiToOneAdaptable<S1, S2, N, STOP> adaptable1, final Adaptable<N, T, STOP> adaptable2) {

        return adaptable1.then(adaptable2);
    }

    /**
     * Creates a new BiToOneAdaptable from one
     * {@link BiAdaptable} and one BiToOneAdaptable.
     *
     * @param  <S1>       The first source type.
     * @param  <S2>       The second source type.
     * @param  <N1>       The intermediate first type.
     * @param  <N2>       The intermediate second type.
     * @param  <T>        The target type.
     * @param  <STOP>     The type of the target to stop early with.
     * @param  adaptable1 The first adaptable to use.
     * @param  adaptable2 The second adaptable to use.
     * @return            A new BiToOneAdaptable.
     */
    static <S1, S2, N1, N2, T, STOP> BiToOneAdaptable<S1, S2, T, STOP> of(
        final BiAdaptable<S1, S2, N1, N2, STOP> adaptable1, final BiToOneAdaptable<N1, N2, T, STOP> adaptable2) {

        return adaptable2.compose(adaptable1);
    }

    /**
     * Creates a new BiToOneAdaptable from one
     * {@link BiAdaptable}, one BiToOneAdaptable, and one
     * {@link Adaptable}.
     *
     * @param  <S1>       The first source type.
     * @param  <S2>       The second source type.
     * @param  <N1>       The first intermediate first type.
     * @param  <N2>       The first intermediate second type.
     * @param  <M>        The second intermediate type.
     * @param  <T>        The target type.
     * @param  <STOP>     The type of the target to stop early with.
     * @param  adaptable1 The first adaptable to use.
     * @param  adaptable2 The second adaptable to use.
     * @param  adaptable3 The third adaptable to use.
     * @return            A new BiToOneAdaptable.
     */
    static <S1, S2, N1, N2, M, T, STOP> BiToOneAdaptable<S1, S2, T, STOP> of(
        final BiAdaptable<S1, S2, N1, N2, STOP> adaptable1, final BiToOneAdaptable<N1, N2, M, STOP> adaptable2,
        final Adaptable<M, T, STOP> adaptable3) {

        return adaptable2.compose(adaptable1).then(adaptable3);
    }
}
