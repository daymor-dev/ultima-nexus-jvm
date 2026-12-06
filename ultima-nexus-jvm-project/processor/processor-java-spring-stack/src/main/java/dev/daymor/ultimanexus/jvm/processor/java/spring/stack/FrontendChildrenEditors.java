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

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.ChildrenEditing;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;

/**
 * The ordered-children editors a generated web form shows: one per collection of the entity that declares
 * {@code CHILDREN_EDITOR}.
 *
 * <p>
 * The editor reads and stores the children through an accessor the child's stack generates, so a form shows it only
 * when it is bound to the in-process service of a blocking stack: a client-bound or reactive form has no accessor to
 * call. Where the accessor lives and what it is called is decided here once, from the parent's name and the
 * collection, so the form, the controller and the child's stack cannot disagree.
 * </p>
 *
 * {@snippet :
 *
 * List<FrontendChildrenEditors.Editor> editors = FrontendChildrenEditors.of(metadata, binding);
 *
 * ClassName accessor = editors.get(0).accessor();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendChildrenEditors {

    /** The suffix of the form's constructor parameter holding an editor's accessor. */
    private static final String PARAM_SUFFIX = "Children";

    private FrontendChildrenEditors() {

        // Not instantiable
    }

    /**
     * Resolves the editors of an entity's web forms.
     *
     * @param  metadata the entity under generation.
     * @param  binding  how the views reach entities.
     * @return          the editors, in declaration order; empty when the views are client-bound or reactive.
     */
    static List<Editor> of(final EntityMetadata metadata, final FrontendBinding binding) {

        if (binding.clientBound() || binding.reactiveBound()) {

            return List.of();
        }
        final List<Editor> editors = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!property.isRelationship()) {

                continue;
            }
            final RelationshipDescriptor relationship = property.relationship();

            if (relationship.type() == RelationshipDescriptor.Type.ONE_TO_MANY
                && relationship.codegen().childrenEditor()) {

                editors
                    .add(new Editor(property.fieldName(), ClassName.get(relationship.targetSourceType().packageName(),
                        ChildrenEditing.accessorName(metadata.sourceTypeName().simpleName(), property.fieldName()))));
            }
        }
        return editors;
    }

    /**
     * One editor of a form.
     *
     * @param collection the collection's name.
     * @param accessor   the accessor the child's stack generates.
     */
    record Editor(String collection, ClassName accessor) {

        /**
         * Returns the name of the form's constructor parameter holding the accessor.
         *
         * @return the parameter name.
         */
        String param() {

            return collection + PARAM_SUFFIX;
        }
    }
}
