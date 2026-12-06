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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

/**
 * What an {@link EntityCheck} judges, and therefore which {@link StackFrontEnd} runs it.
 *
 * <p>
 * Every front end runs every check of every scope it generates code for; a scope it skips is named in
 * {@link StackFrontEnd#exclusions()} with the reason, so a skipped check is a stated decision rather than an
 * omission.
 * </p>
 *
 * {@snippet :
 *
 * boolean runs = StackFrontEnd.FRONTEND_ONLY.runs(CheckScope.STACK); // false
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum CheckScope {

    /**
     * The declaration itself, read the same way whatever is generated from it: its attribute values, its
     * relationships, its DTO and cache configuration.
     */
    DECLARATION,

    /**
     * Whether the entity's resolved store honours what the declaration asks of it: tenant confinement, row
     * ownership, the reactive capabilities, a business-key lookup, a store-only entity.
     */
    STORE,

    /** Whether the generated server stack (transports, services, adapters) honours the declaration. */
    STACK
}
