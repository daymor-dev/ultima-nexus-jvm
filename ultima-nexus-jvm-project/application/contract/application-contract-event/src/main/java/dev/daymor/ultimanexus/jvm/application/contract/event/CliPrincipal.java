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
 * The principal command-line writes are made as.
 *
 * <p>
 * A command-line invocation has no signed-in user: whoever can start the
 * application can pass it arguments, and an argument naming a role would be
 * only as honest as the person typing it. The generated commands therefore
 * act for one operator principal the deployment configures explicitly, and a
 * field only some roles may write is accepted on the command line only when
 * this principal holds one of them. The default, {@link #anonymous()}, holds
 * no role — so an unconfigured command line writes no restricted field
 * rather than every one.
 * </p>
 *
 * {@snippet :
 *
 * CliPrincipal operator = new CliPrincipal("payroll-operator", Set.of("PAYROLL"));
 * }
 *
 * @param  name  the name the principal is known by in logs and audits.
 * @param  roles the roles the principal holds.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public record CliPrincipal(String name, Set<String> roles) implements InboundPrincipal {

    /** The principal of a command line nobody configured: it holds no role. */
    private static final CliPrincipal ROLELESS = new CliPrincipal(ANONYMOUS_NAME, Set.of());

    /**
     * Canonical constructor rejecting an absent name and copying the roles.
     *
     * @param name  the principal's name.
     * @param roles the principal's roles.
     */
    public CliPrincipal {

        Objects.requireNonNull(name, "name");
        roles = Set.copyOf(roles);
    }

    /**
     * Returns the principal of a command line whose deployment configured
     * none, holding no role.
     *
     * {@snippet :
     *
     * CliPrincipal principal = provider.getIfAvailable(CliPrincipal::anonymous);
     * }
     *
     * @return the role-less principal.
     */
    public static CliPrincipal anonymous() {

        return ROLELESS;
    }
}
