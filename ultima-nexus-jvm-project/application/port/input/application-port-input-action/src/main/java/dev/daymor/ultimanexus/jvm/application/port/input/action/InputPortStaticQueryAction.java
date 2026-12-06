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

package dev.daymor.ultimanexus.jvm.application.port.input.action;

import dev.daymor.ultimanexus.jvm.application.contract.action.Invocable;

/**
 * Transport-neutral input port for a <em>static-query</em> business
 * action — a pure computation that neither loads nor persists an entity.
 *
 * <p>
 * A static query ({@code static ShippingCost estimateShipping(Cart cart)})
 * is a calculator or validator that depends only on its arguments: it has
 * no target to load and nothing to save, so this base — unlike
 * {@link InputPortFactoryAction} — declares no save seam and adds nothing
 * to {@link Invocable}. The generated port implements
 * {@link #invoke(Object)} by calling the user's static method and
 * returning its value directly. It names no transport, so the same query
 * is driven by a REST endpoint today and by a message listener or HTTP
 * client adapter when those transports are wired.
 * </p>
 *
 * {@snippet :
 * // A generated static-query action: Order.estimateShipping(EstimateCommand)
 * public interface InputPortOrderEstimateShipping extends InputPortStaticQueryAction<EstimateCommand, ShippingCost> {
 *
 *     @Override
 *     default ShippingCost invoke(EstimateCommand command) {
 *
 *         return Order.estimateShipping(command.cart()); // the user's static method
 *     }
 * }
 * }
 *
 * @param  <IN>  The command type carrying the action's input.
 * @param  <OUT> The computed result type.
 * @author       Malcolm Rozé
 * @see          Invocable
 * @see          InputPortFactoryAction
 * @since        0.9.0
 */
public interface InputPortStaticQueryAction<IN, OUT> extends Invocable<IN, OUT> {

    // A static query adds no seam beyond Invocable — it loads nothing and saves nothing.
}
