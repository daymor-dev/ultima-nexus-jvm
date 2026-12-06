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

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.SourceAdapterPlanReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Refuses {@code @PersistOnly} on an entity that also names a transport.
 *
 * <p>
 * The two declarations contradict each other. Honouring either one silently is how an entity meant to be
 * unreachable ends up exposed, so the contradiction is reported instead of resolved.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = PersistOnlyPrecondition.check(type, metadata.adapterPlan(), environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PersistOnlyPrecondition {

    private PersistOnlyPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that an entity declared reachable from nowhere names no transport.
     *
     * @param  type        the entity declaration, diagnostics are anchored on it.
     * @param  adapterPlan the entity's resolved adapters.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} unless {@code @PersistOnly} meets a transport.
     */
    static boolean check(final SourceType type, final AdapterPlan adapterPlan, final SourceEnvironment environment) {

        if (!SourceAdapterPlanReader.isPersistOnly(type) || !adapterPlan.hasAnyInput()) {

            return true;
        }
        environment.error("@PersistOnly says this entity is reachable from nowhere, and it also names a transport. "
            + "Remove whichever of the two is wrong: drop @PersistOnly to expose it, or drop the "
            + "@Expose* annotation to keep it internal.", type);
        return false;
    }
}
