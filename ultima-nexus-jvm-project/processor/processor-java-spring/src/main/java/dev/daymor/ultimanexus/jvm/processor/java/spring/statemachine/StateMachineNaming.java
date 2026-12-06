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

package dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Centralises the naming of every state-machine generated artefact so the
 * transition-table bean, the guarded use-case weave, and the
 * {@code GET /{id}/transitions} controller weave agree on the same simple
 * names.
 *
 * <p>
 * Names derive from the entity simple name — for an {@code Order} entity:
 * {@code OrderTransitions} (the transition-table bean).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class StateMachineNaming {

    /** Suffix of the generated transition-table bean. */
    private static final String TRANSITIONS_SUFFIX = "Transitions";

    /** The entity metadata whose package and names this naming derives from. */
    private final EntityMetadata metadata;

    /**
     * Creates a naming helper for the given entity.
     *
     * @param metadata the entity metadata.
     */
    public StateMachineNaming(final EntityMetadata metadata) {

        this.metadata = metadata;
    }

    /**
     * Returns the generated transition-table bean type — the
     * {@code @Component} holding the static {@code TransitionTable} and the
     * {@code legalEvents} lookup the guard weave, the transitions endpoint,
     * and the HATEOAS links all consume.
     *
     * @return the {@code {Entity}Transitions} class name.
     */
    public ClassName transitionsType() {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + TRANSITIONS_SUFFIX);
    }
}
