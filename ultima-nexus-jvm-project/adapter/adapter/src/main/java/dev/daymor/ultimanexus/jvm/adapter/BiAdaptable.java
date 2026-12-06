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
 * Functional interface for adapting two source objects into two
 * target objects with a railway-oriented result.
 *
 * <p>
 * {@code BiAdaptable} is the dual-input, dual-output adapter in
 * the Ultima Nexus adapter layer. Each adaptation returns a
 * {@link BiAdaptableResult} that either continues with both
 * converted values or stops early with an alternative value,
 * enabling fail-fast composition via {@link #then} and
 * {@link #compose}.
 * </p>
 *
 * {@snippet :
 * BiAdaptable<String, String, Integer, Integer, String> a;
 * a = (s1, s2) -> {
 *
 *     try {
 *
 *         int i1 = Integer.parseInt(s1);
 *         int i2 = Integer.parseInt(s2);
 *         return BiAdaptableResult.continueWith(i1, i2);
 *     } catch (NumberFormatException e) {
 *
 *         return BiAdaptableResult.stopWith("Error");
 *     }
 * };
 * }
 *
 * @param  <S1>   The first source type.
 * @param  <S2>   The second source type.
 * @param  <T1>   The first type of the target to continue with.
 * @param  <T2>   The second type of the target to continue with.
 * @param  <STOP> The type of the target to stop early with.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@FunctionalInterface
public interface BiAdaptable<S1, S2, T1, T2, STOP> {

    /**
     * Converts two source objects to two target objects.
     *
     * @param  source1 The first source object to convert.
     * @param  source2 The second source object to convert.
     * @return         The adapted target objects wrapped in an
     *                 {@link AdaptableResult}.
     */
    BiAdaptableResult<T1, T2, STOP> adapt(S1 source1, S2 source2);

    /**
     * Composes this bi-adaptable to run after another bi-adaptable.
     *
     * @param  <N1> The first target type of the next bi-adaptable.
     * @param  <N2> The second target type of the next bi-adaptable.
     * @param  next The next bi-adaptable to use.
     * @return      A new BiAdaptable.
     */
    default <
        N1, N2> BiAdaptable<S1, S2, N1, N2, STOP> then(final BiAdaptable<? super T1, ? super T2, N1, N2, STOP> next) {

        return (input1, input2) -> adapt(input1, input2).fold(next::adapt, BiAdaptableResult::stopWith);
    }

    /**
     * Composes this bi-adaptable to run before another bi-adaptable.
     *
     * @param  <P1>   The first source type of the previous bi-adaptable.
     * @param  <P2>   The second source type of the previous bi-adaptable.
     * @param  before The previous bi-adaptable to use.
     * @return        A new BiAdaptable.
     */
    default <P1, P2> BiAdaptable<P1, P2, T1, T2, STOP> compose(
        final BiAdaptable<? super P1, ? super P2, S1, S2, STOP> before) {

        return (input1, input2) -> before.adapt(input1, input2).fold(this::adapt, BiAdaptableResult::stopWith);
    }

    /**
     * Helper method to perform a process on a bi-adapted input and give a
     * bi-adapted output.
     *
     * @param  <IN1>          The first type of the input.
     * @param  <IN2>          The second type of the input.
     * @param  <IN_ADAPTED1>  The first type of the adapted input.
     * @param  <IN_ADAPTED2>  The second type of the adapted input.
     * @param  <OUT1>         The first type of the output.
     * @param  <OUT2>         The second type of the output.
     * @param  <OUT_ADAPTED1> The first type of the adapted output.
     * @param  <OUT_ADAPTED2> The second type of the adapted output.
     * @param  <FINAL_OUT>    The final type of the output.
     * @param  input1         The non-adapted first input to process.
     * @param  input2         The non-adapted second input to process.
     * @param  inputAdapter   A bi-adapter to adapt the input.
     * @param  outputAdapter  An adapter to adapt the output.
     * @param  process1       A first function to process a bi-adapted input
     *                        and give a non-adapted output.
     * @param  process2       A second function to process a bi-adapted input
     *                        and give a non-adapted output.
     * @param  finalProcess   A function to process a bi-adapted output and
     *                        give a final output.
     * @return                The adapted output.
     */
    static <
        IN1, IN2, IN_ADAPTED1, IN_ADAPTED2, OUT1, OUT2, OUT_ADAPTED1, OUT_ADAPTED2, FINAL_OUT> FINAL_OUT adaptProcess(
            final IN1 input1, final IN2 input2,
            final BiAdaptable<IN1, IN2, IN_ADAPTED1, IN_ADAPTED2, FINAL_OUT> inputAdapter,
            final BiAdaptable<OUT1, OUT2, OUT_ADAPTED1, OUT_ADAPTED2, FINAL_OUT> outputAdapter,
            final Function<? super IN_ADAPTED1, ? extends OUT1> process1,
            final Function<? super IN_ADAPTED2, ? extends OUT2> process2,
            final BiFunction<? super OUT_ADAPTED1, ? super OUT_ADAPTED2, ? extends FINAL_OUT> finalProcess) {

        return of(inputAdapter, from(process1, process2), outputAdapter).adapt(input1, input2)
            .fold(finalProcess, Function.identity());
    }

    /**
     * Creates an identity BiAdaptable.
     *
     * @param  <T1>   The first source type.
     * @param  <T2>   The second source type.
     * @param  <STOP> The type of the target to stop early with.
     * @return        An identity BiAdaptable.
     */
    static <T1, T2, STOP> BiAdaptable<T1, T2, T1, T2, STOP> identity() {

        return BiAdaptableResult::continueWith;
    }

    /**
     * Creates a new BiAdaptable from two functions.
     * Will always continue with the result of the two functions.
     *
     * @param  <S1>      The first source type.
     * @param  <S2>      The second source type.
     * @param  <T1>      The first target type.
     * @param  <T2>      The second target type.
     * @param  <STOP>    The type of the target to stop early with.
     * @param  function1 The first function to use.
     * @param  function2 The second function to use.
     * @return           A new BiAdaptable.
     */
    static <S1, S2, T1, T2, STOP> BiAdaptable<S1, S2, T1, T2, STOP> from(
        final Function<? super S1, ? extends T1> function1, final Function<? super S2, ? extends T2> function2) {

        return (input1, input2) -> BiAdaptableResult.continueWith(function1.apply(input1), function2.apply(input2));
    }

    /**
     * Creates a new BiAdaptable from two BiAdaptable.
     *
     * @param  <S1>       The first source type.
     * @param  <S2>       The second source type.
     * @param  <N1>       The intermediate first type.
     * @param  <N2>       The intermediate second type.
     * @param  <T1>       The first target type.
     * @param  <T2>       The second target type.
     * @param  <STOP>     The type of the target to stop early with.
     * @param  adaptable1 The first adaptable to use.
     * @param  adaptable2 The second adaptable to use.
     * @return            A new BiAdaptable.
     */
    static <S1, S2, N1, N2, T1, T2, STOP> BiAdaptable<S1, S2, T1, T2, STOP> of(
        final BiAdaptable<S1, S2, N1, N2, STOP> adaptable1, final BiAdaptable<N1, N2, T1, T2, STOP> adaptable2) {

        return adaptable1.then(adaptable2);
    }

    /**
     * Creates a new BiAdaptable from three BiAdaptable.
     *
     * @param  <S1>       The first source type.
     * @param  <S2>       The second source type.
     * @param  <N1>       The first type of the first intermediate result.
     * @param  <N2>       The second type of the first intermediate result.
     * @param  <M1>       The first type of the second intermediate result.
     * @param  <M2>       The second type of the second intermediate result.
     * @param  <T1>       The first target type.
     * @param  <T2>       The second target type.
     * @param  <STOP>     The type of the target to stop early with.
     * @param  adaptable1 The first adaptable to use.
     * @param  adaptable2 The second adaptable to use.
     * @param  adaptable3 The third adaptable to use.
     * @return            A new BiAdaptable.
     */
    static <S1, S2, N1, N2, M1, M2, T1, T2, STOP> BiAdaptable<S1, S2, T1, T2, STOP> of(
        final BiAdaptable<S1, S2, N1, N2, STOP> adaptable1, final BiAdaptable<N1, N2, M1, M2, STOP> adaptable2,
        final BiAdaptable<M1, M2, T1, T2, STOP> adaptable3) {

        return adaptable1.then(adaptable2).then(adaptable3);
    }

    /**
     * Creates a new BiAdaptable from four BiAdaptable.
     *
     * @param  <S1>       The first source type.
     * @param  <S2>       The second source type.
     * @param  <N1>       The first type of the first intermediate result.
     * @param  <N2>       The second type of the first intermediate result.
     * @param  <M1>       The first type of the second intermediate result.
     * @param  <M2>       The second type of the second intermediate result.
     * @param  <O1>       The first type of the third intermediate result.
     * @param  <O2>       The second type of the third intermediate result.
     * @param  <T1>       The first target type.
     * @param  <T2>       The second target type.
     * @param  <STOP>     The type of the target to stop early with.
     * @param  adaptable1 The first adaptable to use.
     * @param  adaptable2 The second adaptable to use.
     * @param  adaptable3 The third adaptable to use.
     * @param  adaptable4 The fourth adaptable to use.
     * @return            A new BiAdaptable.
     */
    static <S1, S2, N1, N2, M1, M2, O1, O2, T1, T2, STOP> BiAdaptable<S1, S2, T1, T2, STOP> of(
        final BiAdaptable<S1, S2, N1, N2, STOP> adaptable1, final BiAdaptable<N1, N2, M1, M2, STOP> adaptable2,
        final BiAdaptable<M1, M2, O1, O2, STOP> adaptable3, final BiAdaptable<O1, O2, T1, T2, STOP> adaptable4) {

        return adaptable1.then(adaptable2).then(adaptable3).then(adaptable4);
    }
}
