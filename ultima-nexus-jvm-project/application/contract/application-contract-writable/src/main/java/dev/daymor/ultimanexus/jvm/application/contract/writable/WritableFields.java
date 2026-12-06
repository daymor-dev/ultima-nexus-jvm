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

package dev.daymor.ultimanexus.jvm.application.contract.writable;

import java.util.Set;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Checks the field selection of a write by field name, such as
 * {@code updateFieldsByIdIf}, before any store is reached.
 *
 * <p>
 * A selection is refused when it is empty — there would be nothing to write —
 * or when it names a property only the server writes, such as the state of a
 * {@code @StateMachine} entity: a write by field name skips the replacement
 * hook that carries those values over, so it must not be able to set them.
 * </p>
 *
 * {@snippet :
 *
 * WritableFields.require(Set.of("revokedAt"), Set.of("status"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class WritableFields {

    private WritableFields() {

        // Not instantiable
    }

    /**
     * Refuses a selection no store could honour.
     *
     * {@snippet :
     *
     * WritableFields.require(fields, service.serverOwnedFields());
     * }
     *
     * @param  fields                the property names the write asked to change.
     * @param  serverOwned           the property names only the server writes.
     * @throws InvalidInputException when the selection is empty, or names a server-owned property.
     */
    public static void require(final Set<String> fields, final Set<String> serverOwned) {

        if (fields.isEmpty()) {

            throw new InvalidInputException("A write by field name needs at least one field");
        }

        for (final String field: fields) {

            if (serverOwned.contains(field)) {

                throw new InvalidInputException("The field '" + field + "' is written by the server only");
            }
        }
    }
}
