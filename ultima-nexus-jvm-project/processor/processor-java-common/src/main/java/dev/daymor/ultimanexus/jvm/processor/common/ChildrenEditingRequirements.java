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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.Optional;
import java.util.stream.Stream;

import com.squareup.javapoet.TypeName;

/**
 * Decides whether a child's stack can serve the in-place editing of its ordered
 * children that the parent asked for with {@code CHILDREN_EDITOR}, and says why not.
 *
 * <p>
 * The editor reads the children of a parent through the child's filtered read,
 * writes them through the child's service and puts them in order by the property
 * the parent named, so it needs a blocking service that saves, updates and
 * deletes, a filtered read of the children by their parent ({@code FIND} on the
 * same collection), an integer ordering property and a child that holds its parent
 * as the parent's domain type.
 * </p>
 *
 * {@snippet :
 *
 * String unserved = ChildrenEditingRequirements.unserved(metadata, parentProperty, editing);
 *
 * if (unserved.isEmpty()) {
 *
 *     // the child's stack writes the accessor
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ChildrenEditingRequirements {

    private ChildrenEditingRequirements() {

        // Not instantiable
    }

    /**
     * Returns why the child's stack cannot serve the editor, or an empty string
     * when it can.
     *
     * @param  metadata the child entity metadata.
     * @param  parent   the child's property naming the parent.
     * @param  editing  what the parent declared.
     * @return          the reason, or an empty string.
     */
    public static
        String unserved(final EntityMetadata metadata, final PropertyDescriptor parent, final ChildrenEditing editing) {

        return Stream
            .of(blocking(metadata), writes(metadata), found(parent), ordering(metadata, parent),
                ChildrenCreationRequirements.held(metadata, parent, editing.parentModel()))
            .flatMap(Optional::stream)
            .findFirst()
            .orElse("");
    }

    private static Optional<String> blocking(final EntityMetadata metadata) {

        if (metadata.adapterPlan().isReactive()) {

            return Optional.of("it needs a blocking service, and the reactive stack does not offer the editor.");
        }
        return Optional.empty();
    }

    private static Optional<String> writes(final EntityMetadata metadata) {

        final CrudOperationSet operations = metadata.operations();

        if (operations.hasSave() && operations.hasUpdateById() && operations.hasDeleteById()) {

            return Optional.empty();
        }
        return Optional.of("it needs a save, an update by id and a delete by id.");
    }

    private static Optional<String> found(final PropertyDescriptor parent) {

        if (parent.relationship().inverseReads().find()) {

            return Optional.empty();
        }
        return Optional.of("the collection must also declare FIND, which is how the editor reads the children.");
    }

    private static Optional<String> ordering(final EntityMetadata metadata, final PropertyDescriptor parent) {

        final String orderBy = parent.relationship().inverseReads().orderBy();

        if (orderBy.isEmpty()) {

            return Optional.of("the collection must declare orderBy, the child property keeping the order.");
        }
        return ChildrenCreationRequirements.ordered(metadata, parent);
    }

    /**
     * Returns whether the type is one the editor can write as a text input.
     *
     * @param  type the property type.
     * @return      whether the editor offers the property.
     */
    public static boolean editable(final TypeName type) {

        final TypeName boxed = type.box();

        return TypeName.get(String.class).equals(boxed)
            || TypeName.LONG.box().equals(boxed)
            || TypeName.INT.box().equals(boxed)
            || TypeName.DOUBLE.box().equals(boxed)
            || TypeName.BOOLEAN.box().equals(boxed)
            || "java.math.BigDecimal".equals(boxed.toString())
            || "java.math.BigInteger".equals(boxed.toString())
            || "java.util.UUID".equals(boxed.toString());
    }
}
