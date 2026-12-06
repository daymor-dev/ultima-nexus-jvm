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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.List;

/**
 * The neutral seam a generated frontend uses to drive an entity's business
 * actions — the {@code @Action}-declared operations a row exposes, and invoking
 * one on a row.
 *
 * <p>
 * A view renders a control per business action a row offers and invokes it by
 * name, exactly as the REST surface exposes each action as its own endpoint.
 * Keeping the seam here lets the reusable list view drive actions without naming
 * a rendering backend or a data-access type: a generated
 * {@code {Entity}FrontendActionAccessor} implements it over the generated typed
 * client, and the view calls it either way. Only no-argument actions that operate
 * on a single target row are surfaced as controls; parameterised, bulk, and static
 * actions are reached through their REST endpoints, not the generated view.
 * </p>
 *
 * {@snippet :
 *
 * for (UiAction action: actionAccessor.availableActions()) {
 *
 *     // render a control labelled action.label() that invokes action.operationId()
 * }
 * }
 *
 * @param  <I> the identifier type
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface FrontendActionAccessor<I> {

    /**
     * Returns the business actions surfaced as row controls, in declaration
     * order.
     *
     * <p>
     * Each carries the wording, the confirmation requirement, and the gating
     * feature flag the entity declared, so a renderer decides how to draw a
     * control without deriving any of it. The action is invoked by its
     * {@link UiAction#operationId()}.
     * </p>
     *
     * @return the actions, empty when the entity declares none renderable
     */
    List<UiAction> availableActions();

    /**
     * Invokes the named business action on the given entity.
     *
     * @param id     the entity identifier
     * @param action the action name to invoke
     */
    void invoke(I id, String action);
}
