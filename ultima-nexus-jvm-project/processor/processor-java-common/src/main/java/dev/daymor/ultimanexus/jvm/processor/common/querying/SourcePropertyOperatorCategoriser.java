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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Decides which filter operators a property supports, from a language-neutral
 * type reference.
 *
 * <p>
 * The operator sets themselves live on {@link PropertyOperatorCategoriser} and
 * are reused here, so both front ends answer with the same vocabulary and a new
 * operator is added in exactly one place.
 * </p>
 *
 * <p>
 * Categorisation is by qualified name first and by structure second: a type the
 * name table does not know is still recognised as an enum or as a
 * {@link Number} subtype before falling back to equality-only operators.
 * </p>
 *
 * {@snippet :
 *
 * Set<String> operators = SourcePropertyOperatorCategoriser.categorise(property.type());
 * }
 *
 * @author Malcolm Rozé
 * @see    PropertyOperatorCategoriser
 * @since  0.9.0
 */
final class SourcePropertyOperatorCategoriser {

    /** {@code java.lang.Number}, walked for structural numeric detection. */
    private static final String NUMBER_FQN = "java.lang.Number";

    /** Operators keyed by the primitive type's name. */
    private static final Map<String,
        Set<String>> PRIMITIVE_OPS = Map.of("boolean", PropertyOperatorCategoriser.BOOLEAN_OPS, "char",
            PropertyOperatorCategoriser.COMPARABLE_OPS, "byte", PropertyOperatorCategoriser.COMPARABLE_OPS, "short",
            PropertyOperatorCategoriser.COMPARABLE_OPS, "int", PropertyOperatorCategoriser.COMPARABLE_OPS, "long",
            PropertyOperatorCategoriser.COMPARABLE_OPS, "float", PropertyOperatorCategoriser.COMPARABLE_OPS, "double",
            PropertyOperatorCategoriser.COMPARABLE_OPS);

    private SourcePropertyOperatorCategoriser() {

        // Not instantiable
    }

    /**
     * Returns the operators the referenced type supports.
     *
     * @param  typeRef the referenced type
     * @return         the operator names, never {@code null}
     */
    static Set<String> categorise(final SourceTypeRef typeRef) {

        final String qualifiedName = typeRef.qualifiedName();
        final Set<String> primitiveMatch = PRIMITIVE_OPS.get(qualifiedName);

        if (primitiveMatch != null) {

            return primitiveMatch;
        }
        final Set<String> named = PropertyOperatorCategoriser.fqnLookup(qualifiedName);

        if (!named.isEmpty()) {

            return named;
        }
        return structuralCategory(typeRef);
    }

    private static Set<String> structuralCategory(final SourceTypeRef typeRef) {

        return typeRef.declaration()
            .map(SourcePropertyOperatorCategoriser::declaredCategory)
            .orElse(PropertyOperatorCategoriser.FALLBACK_OPS);
    }

    private static Set<String> declaredCategory(final SourceType declaration) {

        if (declaration.shape() == SourceShape.ENUM) {

            return PropertyOperatorCategoriser.ENUM_OPS;
        }

        if (isNumberSubtype(declaration)) {

            return PropertyOperatorCategoriser.COMPARABLE_OPS;
        }
        return PropertyOperatorCategoriser.FALLBACK_OPS;
    }

    private static boolean isNumberSubtype(final SourceType type) {

        Optional<SourceType> current = Optional.of(type);

        while (current.isPresent()) {

            if (NUMBER_FQN.equals(current.get().qualifiedName())) {

                return true;
            }
            current = current.get().superclass().flatMap(SourceTypeRef::declaration);
        }
        return false;
    }
}
