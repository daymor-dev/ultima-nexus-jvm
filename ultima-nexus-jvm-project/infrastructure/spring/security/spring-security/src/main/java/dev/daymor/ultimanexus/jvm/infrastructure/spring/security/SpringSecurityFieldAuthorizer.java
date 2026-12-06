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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security;

import java.util.Objects;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.application.contract.security.FieldAuthorizer;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * Default {@link FieldAuthorizer} implementation that consults a
 * {@link SecurityContextAccessor} and delegates the decision to
 * the principal's role set.
 *
 * <p>
 * Generic over the entity model type so applications may register
 * a more specific authorizer (e.g. a tenant-aware variant
 * inspecting the model's tenant id alongside the principal's
 * tenant claim). The default implementation ignores the model
 * argument entirely — the decision rests solely on the principal's
 * roles.
 * </p>
 *
 * {@snippet :
 *
 * FieldAuthorizer<Employee> authorizer = new SpringSecurityFieldAuthorizer<>(accessor);
 *
 * if (authorizer.canRead(employee, "salary", Set.of("PAYROLL"))) {
 *
 *     // ... include salary in the response
 * }
 * }
 *
 * @param  <M> the entity model type the authorizer guards
 * @author     Malcolm Rozé
 * @see        FieldAuthorizer
 * @see        SpringSecurityContextAccessor
 * @since      0.9.0
 */
public class SpringSecurityFieldAuthorizer<M> implements FieldAuthorizer<M> {

    /** The accessor returning the current principal. */
    private final SecurityContextAccessor accessor;

    /**
     * Creates a field authorizer backed by the supplied accessor.
     *
     * @param accessor the security-context accessor; must not be
     *                 {@code null}
     */
    public SpringSecurityFieldAuthorizer(final SecurityContextAccessor accessor) {

        this.accessor = Objects.requireNonNull(accessor, "accessor");
    }

    @Override
    public boolean canRead(final M model, final String fieldName, final Set<String> roles) {

        return hasAnyRole(roles);
    }

    @Override
    public boolean canWrite(final M model, final String fieldName, final Set<String> roles) {

        return hasAnyRole(roles);
    }

    private boolean hasAnyRole(final Set<String> roles) {

        for (final String role: roles) {

            if (accessor.hasRole(role)) {

                return true;
            }
        }
        return false;
    }
}
