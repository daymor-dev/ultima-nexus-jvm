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

import java.util.Set;

/**
 * Tells whether the principal acting on a write holds any of a set of roles.
 *
 * <p>
 * Each write surface knows its principal differently — a signed-in viewer, a
 * configured command-line operator, a configured message consumer — so a
 * {@link RestrictedFieldWrites} check is handed this one question rather than
 * a principal type of any one surface. An empty role set is never passed:
 * every restricted write names at least one role.
 * </p>
 *
 * {@snippet :
 *
 * RoleCheck payroll = RestrictedFieldWrites.heldBy(Set.of("PAYROLL"));
 *
 * boolean mayWriteSalary = payroll.holdsAnyOf(Set.of("PAYROLL", "ADMIN")); // true
 * }
 *
 * @author Malcolm Rozé
 * @see    RestrictedFieldWrites
 * @since  0.9.0
 */
@FunctionalInterface
public interface RoleCheck {

    /**
     * Returns whether the acting principal holds at least one of the roles.
     *
     * @param  roles the roles any one of which admits the write.
     * @return       {@code true} when the principal holds one of them.
     */
    boolean holdsAnyOf(Set<String> roles);
}
