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

package dev.daymor.ultimanexus.jvm.processor.java.spring.action;

import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.ActionStateGuard;

/**
 * Builds the expression that merges an action's mapped result onto the loaded
 * entity, shared by every action use-case generator.
 *
 * <p>
 * Every non-relationship, non-identifier property of the mapped result is
 * copied onto a builder of the loaded entity, except the state the entity's
 * state machine owns, which the {@link ActionStateGuard} decides. The
 * identifier and the relationships stay those of the loaded entity.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock merged = ActionMergeExpression.of(metadata, stateGuard);
 * }
 *
 * @author Malcolm Rozé
 * @see    ActionStateGuard
 * @since  0.9.0
 */
@Internal
public final class ActionMergeExpression {

    /** The identifier property, never merged. */
    private static final String ID_FIELD = "id";

    private ActionMergeExpression() {

        // Not instantiable
    }

    /**
     * Returns the merge expression over the {@code entity} and {@code mapped} locals.
     *
     * @param  metadata   the entity metadata.
     * @param  stateGuard the guard deciding which state is merged.
     * @return            the expression building the merged entity.
     */
    public static CodeBlock of(final EntityMetadata metadata, final ActionStateGuard stateGuard) {

        final CodeBlock.Builder merge = CodeBlock.builder().add("entity.toBuilder()");

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!property.isRelationship()
                && !ID_FIELD.equals(property.fieldName())
                && !stateGuard.excludesFromMerge(property.fieldName())) {

                merge.add(".$L(mapped.$L())", property.fieldName(),
                    GetterNames.toGetterName(property.fieldName(), property.type()));
            }
        }
        stateGuard.contributeMergedState(merge);
        return merge.add(".build()").build();
    }
}
