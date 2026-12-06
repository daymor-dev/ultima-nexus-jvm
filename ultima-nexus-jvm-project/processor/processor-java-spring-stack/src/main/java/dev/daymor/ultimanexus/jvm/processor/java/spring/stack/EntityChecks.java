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

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * The one check pipeline every front end runs before it generates code from an entity declaration.
 *
 * <p>
 * The Java and Kotlin {@code @GenerateStack} processors, the {@code @GenerateApplication} emitter and the
 * frontend-only and schema-only paths each resolve the declaration into the same {@link CheckedEntity} and call
 * {@link #passed}. It runs every {@link EntityCheck} whose scope the front end generates code for, all of them
 * before the verdict is taken, so the author sees every violation of one compilation at once.
 * </p>
 *
 * {@snippet :
 *
 * if (!EntityChecks.passed(entity, environment)) {
 *
 *     return;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EntityChecks {

    private EntityChecks() {

        // Not instantiable
    }

    /**
     * Runs every check the front end owes the entity and returns whether all of them held.
     *
     * {@snippet :
     *
     * boolean ok = EntityChecks.passed(entity, environment);
     * }
     *
     * @param  entity      the entity, as its front end resolved it.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when no check refused the declaration.
     */
    public static boolean passed(final CheckedEntity entity, final SourceEnvironment environment) {

        boolean passed = true;

        for (final EntityCheck check: runBy(entity.frontEnd())) {

            passed = check.holds(entity, environment) && passed;
        }
        return passed;
    }

    /**
     * Returns the checks the front end runs, in registry order.
     *
     * {@snippet :
     *
     * List<EntityCheck> checks = EntityChecks.runBy(StackFrontEnd.FRONTEND_ONLY);
     * }
     *
     * @param  frontEnd the front end.
     * @return          every registered check whose scope the front end does not exclude.
     */
    public static List<EntityCheck> runBy(final StackFrontEnd frontEnd) {

        final List<EntityCheck> checks = new ArrayList<>();

        for (final EntityCheck check: EntityCheck.values()) {

            if (frontEnd.runs(check.scope())) {

                checks.add(check);
            }
        }
        return List.copyOf(checks);
    }
}
