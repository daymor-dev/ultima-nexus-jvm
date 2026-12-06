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
 * The principal inbound broker commands are written as.
 *
 * <p>
 * A broker message carries no authenticated principal the consumer could
 * trust: a header naming a user is only as honest as whatever put it on the
 * broker. The consumer therefore acts for one service principal its
 * deployment configures explicitly, and a field only some roles may write is
 * accepted from a message only when this principal holds one of them. The
 * default, {@link #anonymous()}, holds no role — so an unconfigured consumer
 * writes no restricted field rather than every one.
 * </p>
 *
 * {@snippet :
 *
 * MessagingPrincipal consumer = new MessagingPrincipal("payroll-importer", Set.of("PAYROLL"));
 * }
 *
 * @param  name  the name the principal is known by in logs and audits.
 * @param  roles the roles the principal holds.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public record MessagingPrincipal(String name, Set<String> roles) implements InboundPrincipal {

    /** The principal of a consumer nobody configured: it holds no role. */
    private static final MessagingPrincipal ROLELESS = new MessagingPrincipal(ANONYMOUS_NAME, Set.of());

    /**
     * Canonical constructor rejecting an absent name and copying the roles.
     *
     * @param name  the principal's name.
     * @param roles the principal's roles.
     */
    public MessagingPrincipal {

        Objects.requireNonNull(name, "name");
        roles = Set.copyOf(roles);
    }

    /**
     * Returns the principal of a consumer whose deployment configured none,
     * holding no role.
     *
     * {@snippet :
     *
     * MessagingPrincipal principal = provider.getIfAvailable(MessagingPrincipal::anonymous);
     * }
     *
     * @return the role-less principal.
     */
    public static MessagingPrincipal anonymous() {

        return ROLELESS;
    }
}
