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

package dev.daymor.ultimanexus.jvm.application.port.input.reactive;

import java.util.concurrent.Flow;

/**
 * Transport-neutral reactive input port for a static-query business-action
 * use case.
 *
 * <p>
 * The reactive peer of the blocking static-query action port: the action
 * loads nothing and saves nothing, so beyond {@link #invoke(Object)} it adds
 * no seam. The contract is the JDK-native {@link Flow.Publisher}.
 * </p>
 *
 * {@snippet :
 * // A generated reactive static query: Order.currencyCodes()
 * public interface ReactiveInputPortOrderCurrencyCodes
 *     extends ReactiveInputPortStaticQueryAction<CurrencyCodesCommand, List<String>> {
 *     // the generated bean implements invoke(...)
 * }
 * }
 *
 * @param  <IN>  The command type carrying the action's input.
 * @param  <OUT> The result type the action produces.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public interface ReactiveInputPortStaticQueryAction<IN, OUT> {

    /**
     * Invokes the action reactively, emitting its single result.
     *
     * @param  command The command carrying the action's input.
     * @return         A publisher of the result.
     */
    Flow.Publisher<OUT> invoke(IN command);
}
