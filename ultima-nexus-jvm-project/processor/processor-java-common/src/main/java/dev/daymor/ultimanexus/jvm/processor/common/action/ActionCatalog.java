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

import java.util.List;

/**
 * The ordered business actions resolved for an entity, gating and
 * driving the generated action-endpoint surface.
 *
 * <p>
 * Carries the {@link ActionDescriptor}s discovered on the source type in
 * declaration order. The static {@link #NONE} sentinel represents an
 * entity with no business actions; generators gate on {@link #isEmpty()}.
 * </p>
 *
 * {@snippet :
 *
 * ActionCatalog actions = ActionCatalog.of(List.of(shipDescriptor, applyDiscountDescriptor));
 *
 * boolean any = !actions.isEmpty();   // true
 * }
 *
 * @param  actions the ordered action descriptors; empty when absent.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
public record ActionCatalog(List<ActionDescriptor> actions) {

    /** Sentinel for an entity with no business actions. */
    public static final ActionCatalog NONE = new ActionCatalog(List.of());

    /**
     * Creates an action catalog with a defensive copy of {@code actions}.
     *
     * @param actions the ordered action descriptors.
     */
    public ActionCatalog {

        actions = List.copyOf(actions);
    }

    /**
     * Factory creating a catalog from its ordered descriptors.
     *
     * @param  actions the ordered action descriptors.
     * @return         a new action catalog.
     */
    public static ActionCatalog of(final List<ActionDescriptor> actions) {

        return new ActionCatalog(actions);
    }

    /**
     * Returns whether the entity declares no business actions.
     *
     * @return {@code true} when no action is present.
     */
    public boolean isEmpty() {

        return actions.isEmpty();
    }
}
