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

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Refuses a REST create or replacement that could never succeed: one on an
 * entity whose request body is the entity itself and which has a required,
 * lazily loaded reference.
 *
 * <p>
 * Under the {@code NONE} DTO topology the generated entity is the request
 * body. A JPA entity carries its lazy to-one relationships as an id reference,
 * so a required one is written like any other member. On the other stores the
 * relationship is not read from JSON, and a reference the store requires then
 * has no way into a create: every one is refused for the missing value. The
 * entity either takes a generated DTO, which carries the reference in the
 * body, or exposes no REST create or replacement.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = RequiredReferenceWritePrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RequiredReferenceWritePrecondition {

    private RequiredReferenceWritePrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that no REST write of a {@code NONE}-topology entity would need
     * a required reference its body cannot carry.
     *
     * @param  metadata    the resolved entity metadata.
     * @param  type        the source entity declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when every REST write can be completed; {@code false} otherwise.
     */
    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    public static
        boolean check(final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        final List<PropertyDescriptor> unreachable = unwritableReferences(metadata);

        if (unreachable.isEmpty()) {

            return true;
        }
        environment.error(message(metadata, unreachable), type);
        return false;
    }

    private static List<PropertyDescriptor> unwritableReferences(final EntityMetadata metadata) {

        final AdapterPlan plan = metadata.adapterPlan();
        final CrudOperationSet operations = metadata.operations();
        final boolean restWrites = (plan.hasRestInput() || plan.hasReactiveRestInput())
            && (operations.exposesSave() || operations.hasUpdateById());

        if (!restWrites || !metadata.naming().dtoTypology().isSame() || plan.hasJpaOutput()) {

            return List.of();
        }
        return metadata.properties()
            .stream()
            .filter(RequiredReferenceWritePrecondition::isRequiredLazyReference)
            .toList();
    }

    private static boolean isRequiredLazyReference(final PropertyDescriptor property) {

        return property.isRelationship()
            && property.relationship().isToOne()
            && property.relationship().isLazy()
            && property.relationship().mappedBy().isEmpty()
            && !property.isNullable();
    }

    private static String message(final EntityMetadata metadata, final List<PropertyDescriptor> unreachable) {

        final String fields = String.join(", ", unreachable.stream().map(PropertyDescriptor::fieldName).toList());
        return metadata.entitySimpleName()
            + " requires "
            + fields
            + ", but under the NONE DTO topology the entity is the request body and its lazy relationships are not "
            + "read from it, so no REST create or replacement could set "
            + fields
            + ". Add @GenerateDto(mode = SINGLE) or @GenerateDto(mode = SPLIT) so the request body carries the "
            + "reference, make it @Nullable, or leave SAVE and UPDATE_BY_ID out of the entity's operations.";
    }
}
