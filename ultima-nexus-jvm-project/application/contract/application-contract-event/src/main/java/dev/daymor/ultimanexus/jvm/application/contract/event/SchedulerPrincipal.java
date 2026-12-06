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

package dev.daymor.ultimanexus.jvm.application.contract.event;

import java.util.Objects;
import java.util.Set;

/**
 * The principal scheduled tasks run as.
 *
 * <p>
 * A scheduled run has no signed-in user: the clock starts it, so nobody's
 * identity is available to read. A task that reaches an owned entity would
 * therefore be refused on every write, so the deployment names the one
 * principal its schedules act for and the task runs as it, owning what it
 * files and reaching only the rows it owns. The default, {@link #anonymous()},
 * holds no role and owns nothing: an unconfigured schedule reaches only the
 * rows an entity shares, and refuses every other write.
 * </p>
 *
 * {@snippet :
 *
 * SchedulerPrincipal housekeeping = new SchedulerPrincipal("housekeeping", Set.of("COURIER"));
 * }
 *
 * @param  name  the name the principal is known by in logs and audits.
 * @param  roles the roles the principal holds.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public record SchedulerPrincipal(String name, Set<String> roles) implements InboundPrincipal {

    /** The principal of a schedule nobody configured: it holds no role. */
    private static final SchedulerPrincipal ROLELESS = new SchedulerPrincipal(ANONYMOUS_NAME, Set.of());

    /**
     * Canonical constructor rejecting an absent name and copying the roles.
     *
     * @param name  the principal's name.
     * @param roles the principal's roles.
     */
    public SchedulerPrincipal {

        Objects.requireNonNull(name, "name");
        roles = Set.copyOf(roles);
    }

    /**
     * Returns the principal of a schedule whose deployment configured none,
     * holding no role.
     *
     * {@snippet :
     *
     * SchedulerPrincipal principal = provider.getIfAvailable(SchedulerPrincipal::anonymous);
     * }
     *
     * @return the role-less principal.
     */
    public static SchedulerPrincipal anonymous() {

        return ROLELESS;
    }
}
