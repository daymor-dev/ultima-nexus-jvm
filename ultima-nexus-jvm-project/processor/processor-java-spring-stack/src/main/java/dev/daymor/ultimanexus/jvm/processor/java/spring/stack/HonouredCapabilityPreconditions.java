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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Refuses, in one pass, every declared capability the entity's resolved stack
 * would accept and never apply: a tenant scope no store confines, and the
 * blocking-only capabilities on a reactive entity.
 *
 * <p>
 * It is the {@link EntityCheck#HONOURED_CAPABILITIES} check of the one pipeline every
 * front end that builds a generated stack from {@link EntityMetadata} runs
 * ({@link EntityChecks}), so a declaration is refused the same way whatever language
 * or entry point declared it. Every check runs before the verdict is taken, so the
 * author sees every refusal at once.
 * </p>
 *
 * {@snippet :
 *
 * if (!HonouredCapabilityPreconditions.met(metadata, type, environment)) {
 *
 *     return;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantScopePrecondition
 * @see    ReactiveCapabilityPrecondition
 * @see    ReactiveSoftDeletePrecondition
 * @since  0.9.0
 */
final class HonouredCapabilityPreconditions {

    private HonouredCapabilityPreconditions() {

        // Not instantiable
    }

    /**
     * Verifies that the entity's resolved stack honours every capability it declares.
     *
     * {@snippet :
     *
     * boolean ok = HonouredCapabilityPreconditions.met(metadata, type, environment);
     * }
     *
     * @param  metadata    the entity's resolved metadata.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when every declared capability is honoured;
     *                     {@code false} when one was refused.
     */
    static boolean met(final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        final boolean tenantConfined = TenantScopePrecondition.check(metadata, origin, environment);
        final boolean reactiveSupported = ReactiveCapabilityPrecondition.check(metadata, origin, environment);
        final boolean softDeleteSupported = ReactiveSoftDeletePrecondition.check(metadata.adapterPlan(),
            metadata.persistence().flags(), origin, environment);
        return tenantConfined && reactiveSupported && softDeleteSupported;
    }
}
