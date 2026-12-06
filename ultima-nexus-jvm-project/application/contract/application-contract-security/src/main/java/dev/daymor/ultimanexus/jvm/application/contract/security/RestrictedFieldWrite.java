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

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * One field only some principals may write, as a write surface must enforce it.
 *
 * <p>
 * The write-side half of a {@code @RestrictedField}: the field's name, the
 * roles whose holder may supply a value, and whether a create must carry the
 * field at all. A surface that does not pass its input through the
 * serializer's write guard — a command line, a broker message, a server-side
 * form — checks its writes against a set of these through
 * {@link RestrictedFieldWrites}, so every surface refuses the same writes.
 * </p>
 *
 * {@snippet :
 *
 * RestrictedFieldWrite salary = new RestrictedFieldWrite("salary", Set.of("PAYROLL"), true);
 *
 * boolean payrollMayWrite = salary.writableBy(roles -> roles.contains("PAYROLL")); // true
 * }
 *
 * @param  field            the field's name on the written model.
 * @param  roles            the roles whose holder may supply the field; never
 *                          empty, since a restriction naming nobody would
 *                          refuse every write.
 * @param  requiredOnCreate whether a create must carry the field, so its
 *                          absence is reported as a missing required field.
 * @author                  Malcolm Rozé
 * @see                     RestrictedFieldWrites
 * @since                   0.9.0
 */
public record RestrictedFieldWrite(String field, Set<String> roles, boolean requiredOnCreate) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Canonical constructor rejecting an unnamed field or an empty role set,
     * and copying the roles into a stable order.
     *
     * @param field            the field's name.
     * @param roles            the roles admitted to write it.
     * @param requiredOnCreate whether a create must carry it.
     */
    public RestrictedFieldWrite {

        Objects.requireNonNull(field, "field");
        Objects.requireNonNull(roles, "roles");

        if (field.isBlank() || roles.isEmpty()) {

            throw new IllegalArgumentException("A restricted write names its field and at least one role");
        }
        roles = Collections.unmodifiableSet(new TreeSet<>(roles));
    }

    /**
     * Returns whether a principal the given test accepts may write the field.
     *
     * {@snippet :
     *
     * boolean allowed = salary.writableBy(RestrictedFieldWrites.heldBy(Set.of("PAYROLL")));
     * }
     *
     * @param  holdsAny tells whether the acting principal holds any of the roles
     *                  it is given.
     * @return          {@code true} when the principal may supply the field.
     */
    public boolean writableBy(final RoleCheck holdsAny) {

        return holdsAny.holdsAnyOf(roles);
    }
}
