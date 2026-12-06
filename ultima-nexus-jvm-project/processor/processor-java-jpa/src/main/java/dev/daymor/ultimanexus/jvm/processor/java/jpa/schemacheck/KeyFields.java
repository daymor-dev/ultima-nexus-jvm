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

package dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import org.jspecify.annotations.Nullable;

/**
 * Finds the fields declaring an entity's key, wherever in its hierarchy they are declared.
 *
 * <p>
 * A plain or embedded identifier is one field; a composite key declared with {@code @IdClass} is one {@code @Id}
 * field per component. The nearest type of the hierarchy declaring any key field decides.
 * </p>
 *
 * {@snippet :
 *
 * List<FieldSpec> key = new KeyFields(hierarchy).of(ClassName.get("com.example", "ReceiptBlobEntity"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class KeyFields {

    /** The generated types the hierarchy is read from. */
    private final MappedHierarchy hierarchy;

    /**
     * Creates the finder over the generated types.
     *
     * @param hierarchy the generated types.
     */
    KeyFields(final MappedHierarchy hierarchy) {

        this.hierarchy = hierarchy;
    }

    /**
     * Returns every field declaring an entity's key.
     *
     * @param  entity an entity.
     * @return        the key fields of the nearest type declaring any, empty when none is declared.
     */
    List<FieldSpec> of(final ClassName entity) {

        final List<ClassName> chain = new ArrayList<>();
        chain.add(entity);
        chain.addAll(hierarchy.ancestorsOf(entity));

        for (final ClassName type: chain) {

            final List<FieldSpec> declared = declaredBy(type);

            if (!declared.isEmpty()) {

                return declared;
            }
        }
        return List.of();
    }

    /**
     * Returns the first field declaring an entity's key.
     *
     * @param  entity an entity.
     * @return        the key field, or {@code null} when none is declared.
     */
    @Nullable
    FieldSpec first(final ClassName entity) {

        final List<FieldSpec> fields = of(entity);

        if (fields.isEmpty()) {

            return null;
        }
        return fields.getFirst();
    }

    private List<FieldSpec> declaredBy(final ClassName type) {

        final List<FieldSpec> declared = new ArrayList<>();

        for (final FieldSpec field: hierarchy.persistentFieldsOf(type)) {

            if (MappingAnnotations.has(field.annotations, MappingAnnotations.ID)
                || MappingAnnotations.has(field.annotations, MappingAnnotations.EMBEDDED_ID)) {

                declared.add(field);
            }
        }
        return List.copyOf(declared);
    }
}
