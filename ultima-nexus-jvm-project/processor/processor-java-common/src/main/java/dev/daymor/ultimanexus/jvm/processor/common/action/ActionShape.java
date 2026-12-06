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

package dev.daymor.ultimanexus.jvm.processor.common.action;

/**
 * The kind of a business-action method, determining the orchestration
 * the generated use case applies and the default HTTP shape of its
 * endpoint.
 *
 * <p>
 * The shape is resolved from the action method's signature: its return
 * type relative to the enclosing entity type, and whether it is static.
 * Each shape maps to a distinct load / call / save template in the
 * generated input port and a distinct default HTTP method.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum ActionShape {

    /**
     * Returns the entity type: a self-mutation. The generated use case
     * loads the target, calls the user's method, and persists the
     * returned value. Default endpoint {@code POST /{id}/<action>}.
     */
    SELF_MUTATION,

    /**
     * Returns {@code void}: a side-effect or validation. The generated
     * use case loads the target and calls the user's method; nothing is
     * persisted. Default endpoint {@code POST /{id}/<action>}.
     */
    VOID,

    /**
     * Returns a type other than the entity: a read-only computation. The
     * generated use case loads the target and calls the user's method,
     * returning the value without persisting. Default endpoint
     * {@code GET /{id}/<action>}.
     */
    QUERY,

    /**
     * A {@code static} method returning the entity type: a factory. The
     * generated use case calls the method and persists the result, with
     * no target to load. Default endpoint {@code POST /<action>} at the
     * collection level (no {@code {id}}).
     */
    STATIC_FACTORY,

    /**
     * A {@code static} method returning a type other than the entity: a
     * pure computation (calculator or validator). The generated use case
     * calls the method and returns its value, with no target to load and
     * nothing to persist. Default endpoint {@code POST /<action>} at the
     * collection level (no {@code {id}}).
     */
    STATIC_QUERY,

    /**
     * An instance self-mutation method marked {@code @Action(bulk = true)}:
     * applied across the set of entities matching the request filter. The
     * generated use case loads the matching set, runs the method on each,
     * and persists the results, returning an aggregate bulk result.
     * Default endpoint {@code POST /<action>} at the collection level (no
     * {@code {id}}) binding the entity's filter.
     */
    BULK_MUTATION
}
