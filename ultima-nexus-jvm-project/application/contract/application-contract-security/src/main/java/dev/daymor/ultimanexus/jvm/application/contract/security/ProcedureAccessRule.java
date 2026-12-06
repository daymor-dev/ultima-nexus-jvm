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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.List;
import java.util.Objects;

/**
 * The roles a caller must hold to invoke one remote procedure.
 *
 * <p>
 * A remote-procedure transport has no URL and no HTTP verb to hang an
 * authorisation rule on — the unit it dispatches on is the procedure
 * itself. This rule names that unit by its fully-qualified name
 * ({@code package.Service/Method} for gRPC) and carries the role list
 * the entity's {@code @Secured} declaration resolves to for the
 * operation the procedure performs, so reads and writes over a procedure
 * are guarded by exactly the lists that guard the same operations over
 * HTTP.
 * </p>
 *
 * <p>
 * An empty role list means "any authenticated caller": the rule exists
 * because the entity is secured, so the procedure is never reachable
 * anonymously, but no specific role was named for its category.
 * </p>
 *
 * {@snippet :
 *
 * ProcedureAccessRule read = new ProcedureAccessRule("shop.OrderService/GetOrder", List.of("CLERK", "AUDITOR"));
 *
 * ProcedureAccessRule write = new ProcedureAccessRule("shop.OrderService/CreateOrder", List.of("CLERK"));
 *
 * ProcedureAccessRule anyone = new ProcedureAccessRule("shop.OrderService/ListOrders", List.of());
 * }
 *
 * @param  procedure The fully-qualified procedure name the rule matches
 *                   exactly, for example
 *                   {@code "shop.OrderService/GetOrder"}.
 * @param  roles     The roles, without the {@code ROLE_} prefix, any one
 *                   of which grants access; empty for any authenticated
 *                   caller.
 * @author           Malcolm Rozé
 * @see              ProcedureSecurityContribution
 * @since            0.9.0
 */
public record ProcedureAccessRule(String procedure, List<String> roles) {

    /**
     * Canonical constructor rejecting a blank procedure name and copying
     * the role list.
     *
     * @param procedure the fully-qualified procedure name.
     * @param roles     the granting roles.
     */
    public ProcedureAccessRule {

        Objects.requireNonNull(procedure, "procedure");

        if (procedure.isBlank()) {

            throw new IllegalArgumentException("A procedure access rule needs the procedure's full name.");
        }
        roles = List.copyOf(Objects.requireNonNull(roles, "roles"));
    }

    /**
     * Whether any authenticated caller may invoke the procedure.
     *
     * {@snippet :
     *
     * boolean open = new ProcedureAccessRule("shop.OrderService/ListOrders", List.of()).anyAuthenticated();
     * // open == true
     * }
     *
     * @return {@code true} when the rule names no role.
     */
    public boolean anyAuthenticated() {

        return roles.isEmpty();
    }
}
