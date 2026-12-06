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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.action;

import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.adapter.input.action.InputAdapterAction;

/**
 * Spring MVC controller seam for a business-action endpoint.
 *
 * <p>
 * This interface binds an action's transport-generic
 * {@link InputAdapterAction} to the REST transport, fixing its response
 * type to {@code ResponseEntity<?>}. It deliberately declares
 * <strong>no</strong> request mapping: a business action's HTTP shape
 * depends on the action — a self-mutation maps to
 * {@code POST /{id}/<action>}, a read-only computation to
 * {@code GET /{id}/<action>}, a static factory to {@code POST /<action>}
 * — so the generated controller method carries the appropriate
 * {@code @PostMapping} / {@code @GetMapping} and the path / body binding,
 * then delegates to {@link #dispatchAction(Object)}.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/orders")
 * public class OrderController implements MvcControllerAction<ShipRequest, ShipCommand, Order> {
 *
 *     private final InputAdapterAction<ShipRequest, ShipCommand, Order, ResponseEntity<?>> shipAdapter;
 *
 *     @Override
 *     public InputAdapterAction<ShipRequest, ShipCommand, Order, ResponseEntity<?>> getInputAdapterAction() {
 *
 *         return shipAdapter;
 *     }
 *
 *     @PostMapping("/{id}/ship")
 *     public ResponseEntity<?> ship(@PathVariable UUID id, @Valid @RequestBody ShipRequest request) {
 *
 *         return dispatchAction(request.withId(id));
 *     }
 * }
 * }
 *
 * @param  <IN>        The incoming wire type.
 * @param  <CMD>       The action's command type.
 * @param  <OUT_MODEL> The action's domain result type.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public interface MvcControllerAction<IN, CMD, OUT_MODEL> {

    /**
     * Returns the REST-bound input adapter for this action.
     *
     * @return The input adapter, with its response type bound to
     *         {@code ResponseEntity<?>}.
     */
    InputAdapterAction<IN, CMD, OUT_MODEL, ResponseEntity<?>> getInputAdapterAction();

    /**
     * Dispatches an incoming request body through the action's adapter
     * pipeline and returns the HTTP response.
     *
     * @param  object The incoming request object.
     * @return        The HTTP response the action produced.
     */
    default ResponseEntity<?> dispatchAction(final IN object) {

        return getInputAdapterAction().invoke(object);
    }
}
