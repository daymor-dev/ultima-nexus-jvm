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

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * A path that turns an entity declaration into generated code, and the {@link CheckScope}s it runs.
 *
 * <p>
 * Every path runs {@link EntityChecks#passed}, which runs each registered {@link EntityCheck} whose scope the
 * path generates code for. A path that skips a scope names the reason here, so a check cannot be dropped by a
 * front end without a stated, tested decision.
 * </p>
 *
 * {@snippet :
 *
 * if (!EntityChecks.passed(new CheckedEntity(StackFrontEnd.KOTLIN_STACK, type, metadata, declared, key, surfaces),
 *     environment)) {
 *
 *     return;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum StackFrontEnd {

    /** The javac {@code @GenerateStack} processor generating the full stack. */
    JAVA_STACK(Described.STACK_ENTITY, Map.of()),

    /** The javac {@code @GenerateStack} processor in the migrations-only compile. */
    STACK_SCHEMA_PASS(
        Described.STACK_ENTITY,
        Map.of(CheckScope.STACK,
            "A migrations-only compile (ultimanexus.persist.phase=migrations) generates the tables and the .proto, "
                + "before the jOOQ code generation the stack is compiled against; the full compile of the same "
                + "sources runs these checks before it generates the stack.")),

    /** The Kotlin symbol processor for {@code @GenerateStack}. */
    KOTLIN_STACK(Described.STACK_ENTITY, Map.of()),

    /** The {@code @GenerateApplication} emitter, javac and Kotlin alike, for each inner entity. */
    APPLICATION("an entity declared inside @GenerateApplication", Map.of()),

    /** The javac processor generating only the client and the views of a {@code @GenerateClient} entity. */
    FRONTEND_ONLY(
        "an entity annotated @GenerateClient or @GenerateFrontend",
        Map.of(CheckScope.STORE,
            "A frontend-only entity has no store: it reaches the backend through the typed client, and the backend "
                + "deployable declaring the entity with @GenerateStack runs these checks on its store.",
            CheckScope.STACK,
            "A frontend-only entity generates no server stack: the backend deployable declaring the entity with "
                + "@GenerateStack runs these checks on the stack it generates.")),

    /** The javac {@code @GenerateStack} processor registering the table of a {@code @GenerateEntity}-only type. */
    ENTITY_SCHEMA(
        "an entity annotated @GenerateEntity",
        Map.of(CheckScope.STORE,
            "A @GenerateEntity type generates the persistent entity alone, which no store adapter, ownership or "
                + "tenant filter reads; its own processor validates the mapping.",
            CheckScope.STACK, "A @GenerateEntity type generates no stack."));

    /** How the refusal of an undeliverable declaration describes the entity on this path. */
    private final String described;

    /** The scopes this path skips, each with the reason. */
    private final Map<CheckScope, String> skipped;

    StackFrontEnd(final String described, final Map<CheckScope, String> skipped) {

        this.described = described;
        final Map<CheckScope, String> ordered = new EnumMap<>(CheckScope.class);
        ordered.putAll(skipped);
        this.skipped = Collections.unmodifiableMap(ordered);
    }

    /**
     * Returns how a refusal describes an entity on this path.
     *
     * {@snippet :
     *
     * String described = StackFrontEnd.APPLICATION.declaration(); // "an entity declared inside @GenerateApplication"
     * }
     *
     * @return the description.
     */
    public String declaration() {

        return described;
    }

    /**
     * Returns the scopes this path skips, each mapped to the reason it does not apply.
     *
     * {@snippet :
     *
     * String why = StackFrontEnd.FRONTEND_ONLY.exclusions().get(CheckScope.STACK);
     * }
     *
     * @return the skipped scopes and their reasons, in scope order.
     */
    public Map<CheckScope, String> exclusions() {

        return skipped;
    }

    /**
     * Returns whether this path runs the checks of the given scope.
     *
     * {@snippet :
     *
     * boolean runs = StackFrontEnd.APPLICATION.runs(CheckScope.STACK); // true
     * }
     *
     * @param  scope the scope.
     * @return       {@code true} unless the scope is excluded on this path.
     */
    public boolean runs(final CheckScope scope) {

        return !skipped.containsKey(scope);
    }

    /** The descriptions more than one path shares. */
    private static final class Described {

        /** An entity of the {@code @GenerateStack} paths. */
        private static final String STACK_ENTITY = "an entity annotated @GenerateStack";
    }
}
