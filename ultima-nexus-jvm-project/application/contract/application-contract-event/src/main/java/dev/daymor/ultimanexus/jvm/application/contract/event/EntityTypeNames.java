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

import java.util.List;
import java.util.Objects;

/**
 * Recovers the declared entity name from the class an event carries.
 *
 * <p>
 * A stack may publish the source type an annotation was declared on
 * ({@code Order}), the generated persistence entity ({@code OrderEntity})
 * or the generated domain model ({@code OrderModel}), depending on where the
 * event is raised. Every consumer that names an entity to the outside world —
 * an audit trail, a change feed, a webhook — must use the declared name, so a
 * reader asks for {@code Order} whichever stack published the change. This is
 * the one place that name is derived.
 * </p>
 *
 * {@snippet :
 *
 * String entityType = EntityTypeNames.declaredNameOf(event.entity().getClass()); // "Order" for OrderEntity
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityEvent
 * @since  0.9.0
 */
public final class EntityTypeNames {

    /** The class-name suffixes the code generator appends to a declared entity name. */
    private static final List<String> GENERATED_SUFFIXES = List.of("Entity", "Model");

    private EntityTypeNames() {

        // Not instantiable
    }

    /**
     * Returns the declared entity name for the given class.
     *
     * <p>
     * One generated suffix is stripped when present; a class whose name is
     * only the suffix, or carries none, keeps its simple name.
     * </p>
     *
     * {@snippet :
     *
     * EntityTypeNames.declaredNameOf(OrderEntity.class); // "Order"
     * EntityTypeNames.declaredNameOf(Order.class);       // "Order"
     * }
     *
     * @param  type the class the event carries, never {@code null}.
     * @return      the declared entity name, never {@code null}.
     */
    public static String declaredNameOf(final Class<?> type) {

        final String simpleName = Objects.requireNonNull(type, "type").getSimpleName();

        for (final String suffix: GENERATED_SUFFIXES) {

            if (simpleName.length() > suffix.length() && simpleName.endsWith(suffix)) {

                return simpleName.substring(0, simpleName.length() - suffix.length());
            }
        }
        return simpleName;
    }
}
