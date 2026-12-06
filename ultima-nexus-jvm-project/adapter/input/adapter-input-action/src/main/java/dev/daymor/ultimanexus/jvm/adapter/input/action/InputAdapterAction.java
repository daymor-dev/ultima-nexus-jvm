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

package dev.daymor.ultimanexus.jvm.adapter.input.action;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.action.Invocable;

/**
 * Transport-generic input adapter for a business-action use case.
 *
 * <p>
 * {@code InputAdapterAction} bridges an external boundary — a REST
 * controller, a message listener, an outbound HTTP exchange — to an
 * action's {@link Invocable} use case. It uses {@link Adaptable}
 * pipelines to convert the incoming wire shape {@code IN} into the
 * action's command {@code CMD} and to convert the action's domain
 * result {@code OUT_MODEL} into the transport's response {@code OUT}.
 * </p>
 *
 * <p>
 * The result type {@code OUT} is deliberately generic: a REST adapter
 * binds it to {@code ResponseEntity<?>}, while a messaging adapter binds
 * it to its reply shape ({@code Void}, an ack, or a reply message). The
 * use case itself — reached through {@link #getInvocable()} — names no
 * transport, so the same action is driven through any adapter that
 * supplies the two pipelines.
 * </p>
 *
 * {@snippet :
 * public class MyController implements InputAdapterAction<ShipRequest, ShipCommand, Order, ResponseEntity<?>> {
 *
 *     @Override
 *     public Invocable<ShipCommand, Order> getInvocable() {
 *
 *         return shipUseCase;
 *     }
 *
 *     @Override
 *     public Adaptable<ShipRequest, ShipCommand, ResponseEntity<?>> actionInputAdapters() {
 *
 *         return Adaptable.from(mapper::toCommand);
 *     }
 *
 *     @Override
 *     public Adaptable<Order, ResponseEntity<?>, ResponseEntity<?>> actionOutputAdapters() {
 *
 *         return Adaptable.from(mapper::toResponse);
 *     }
 * }
 * }
 *
 * @param  <IN>        The incoming wire type.
 * @param  <CMD>       The action's command type.
 * @param  <OUT_MODEL> The action's domain result type.
 * @param  <OUT>       The transport response type.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public interface InputAdapterAction<IN, CMD, OUT_MODEL, OUT> {

    /**
     * Gets the action use case this adapter drives.
     *
     * @return The action's {@link Invocable} use case.
     */
    Invocable<CMD, OUT_MODEL> getInvocable();

    /**
     * Invokes the action use case for the given command.
     *
     * @param  command The command to invoke the action with.
     * @return         The action's domain result.
     */
    default OUT_MODEL invokeAction(final CMD command) {

        return getInvocable().invoke(command);
    }

    /**
     * Gets the input adapters that convert the incoming wire shape into
     * the action's command before invocation.
     *
     * @return The input adapters.
     */
    Adaptable<IN, CMD, OUT> actionInputAdapters();

    /**
     * Gets the output adapters that convert the action's domain result
     * into the transport response after invocation.
     *
     * @return The output adapters.
     */
    Adaptable<OUT_MODEL, OUT, OUT> actionOutputAdapters();

    /**
     * Adapts an incoming object through the action pipeline: maps it to
     * the command, invokes the use case, and maps the result to the
     * transport response.
     *
     * @param  object The incoming object.
     * @return        The transport response.
     */
    default OUT invoke(final IN object) {

        return Adaptable.adaptProcess(object, actionInputAdapters(), actionOutputAdapters(), this::invokeAction);
    }
}
