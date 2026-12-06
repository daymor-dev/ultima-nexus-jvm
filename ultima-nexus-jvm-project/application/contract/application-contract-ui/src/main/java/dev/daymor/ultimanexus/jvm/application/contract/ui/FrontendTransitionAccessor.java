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
 * The neutral seam a generated frontend uses to drive an entity's lifecycle
 * transitions — which transitions are legal from a row's current state, and
 * firing one.
 *
 * <p>
 * A view renders a control per legal transition and disables the rest, exactly
 * as the state-conditional hypermedia links do on the REST surface. Keeping the
 * seam here lets the reusable list view drive transitions without naming a
 * rendering-backend or a data-access type: a generated
 * {@code {Entity}TransitionAccessor} implements it over the in-process transition
 * use cases or over the generated typed client, and the view calls it either way.
 * </p>
 *
 * {@snippet :
 *
 * for (String event: transitionAccessor.availableTransitions(id)) {
 *
 *     // render a control that fires the event
 * }
 * }
 *
 * @param  <I> the identifier type
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface FrontendTransitionAccessor<I> {

    /**
     * Returns the events legal from the given entity's current state, in
     * declaration order.
     *
     * @param  id the entity identifier
     * @return    the legal transition events, empty in a terminal state
     */
    List<String> availableTransitions(I id);

    /**
     * Fires the named transition event on the given entity.
     *
     * @param id    the entity identifier
     * @param event the transition event to fire
     */
    void fire(I id, String event);
}
