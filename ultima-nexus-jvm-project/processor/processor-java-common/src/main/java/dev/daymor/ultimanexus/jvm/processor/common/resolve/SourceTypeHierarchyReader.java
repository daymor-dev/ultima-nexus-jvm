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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeVariableName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Resolves a type argument supplied to a target interface anywhere in a
 * language-neutral declaration's hierarchy.
 *
 * <p>
 * Direct interfaces are searched first, then inherited interfaces, then the
 * superclass, so the nearest declaration wins. A type argument that resolves
 * to a type variable is substituted through the intermediate parameterized
 * type, which is what turns an inherited {@code I} back into the concrete
 * type the subtype supplied for it.
 * </p>
 *
 * {@snippet :
 *
 * // For "Company implements Identifiable<UUID>"
 * TypeName idType = SourceTypeHierarchyReader.resolveTypeArgument(sourceType, "com.example.Identifiable", 0);
 * // idType represents java.util.UUID
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SourceTypeHierarchyReader {

    private SourceTypeHierarchyReader() {

        // Not instantiable
    }

    /**
     * Resolves the type argument at the given index from the target interface
     * in the declaration's hierarchy.
     *
     * {@snippet :
     *
     * TypeName idType = SourceTypeHierarchyReader.resolveTypeArgument(sourceType, "com.example.Identifiable", 0);
     * }
     *
     * @param  sourceType          the declaration to inspect.
     * @param  targetQualifiedName the fully qualified name of the target
     *                             parameterized interface.
     * @param  typeArgIndex        the index of the type argument to extract
     *                             (0-based).
     * @return                     the resolved type name, or {@code null}
     *                             when the target is not in the hierarchy.
     */
    public static @Nullable TypeName resolveTypeArgument(
        final SourceType sourceType, final String targetQualifiedName, final int typeArgIndex) {

        final TypeName direct = findDirectTypeArg(sourceType, targetQualifiedName, typeArgIndex);

        if (direct != null) {

            return direct;
        }
        final TypeName inherited = findTypeArgFromInterfaces(sourceType, targetQualifiedName, typeArgIndex);

        if (inherited != null) {

            return inherited;
        }
        return findTypeArgFromSuperclass(sourceType, targetQualifiedName, typeArgIndex);
    }

    private static @Nullable TypeName findDirectTypeArg(
        final SourceType sourceType, final String targetQualifiedName, final int typeArgIndex) {

        for (final SourceTypeRef candidate: sourceType.interfaces()) {

            if (targetQualifiedName.equals(candidate.qualifiedName())
                && candidate.typeArguments().size() > typeArgIndex) {

                return candidate.typeArguments().get(typeArgIndex).typeName();
            }
        }
        return null;
    }

    private static @Nullable TypeName findTypeArgFromInterfaces(
        final SourceType sourceType, final String targetQualifiedName, final int typeArgIndex) {

        for (final SourceTypeRef candidate: sourceType.interfaces()) {

            final TypeName resolved = resolveThrough(candidate, targetQualifiedName, typeArgIndex);

            if (resolved != null) {

                return resolved;
            }
        }
        return null;
    }

    private static @Nullable TypeName findTypeArgFromSuperclass(
        final SourceType sourceType, final String targetQualifiedName, final int typeArgIndex) {

        return sourceType.superclass()
            .map(superclass -> resolveThrough(superclass, targetQualifiedName, typeArgIndex))
            .orElse(null);
    }

    private static @Nullable TypeName resolveThrough(
        final SourceTypeRef parentRef, final String targetQualifiedName, final int typeArgIndex) {

        final Optional<SourceType> parent = parentRef.declaration();

        if (parent.isEmpty()) {

            return null;
        }
        final TypeName resolved = resolveTypeArgument(parent.get(), targetQualifiedName, typeArgIndex);

        if (resolved == null) {

            return null;
        }
        return substituteIfVariable(resolved, parent.get(), parentRef);
    }

    private static
        TypeName substituteIfVariable(final TypeName resolved, final SourceType parent, final SourceTypeRef parentRef) {

        if (!(resolved instanceof final TypeVariableName typeVariable)) {

            return resolved;
        }
        final TypeName concrete = buildTypeVarMapping(parent, parentRef).get(typeVariable.name);

        if (concrete != null) {

            return concrete;
        }
        return resolved;
    }

    private static Map<String, TypeName> buildTypeVarMapping(final SourceType parent, final SourceTypeRef parentRef) {

        final List<String> formalNames = parent.typeParameterNames();
        final List<SourceTypeRef> actualArgs = parentRef.typeArguments();
        final Map<String, TypeName> mapping = new HashMap<>(formalNames.size());

        for (int index = 0; index < formalNames.size() && index < actualArgs.size(); index++) {

            final TypeName actual = actualArgs.get(index).typeName();

            if (!(actual instanceof TypeVariableName)) {

                mapping.put(formalNames.get(index), actual);
            }
        }
        return mapping;
    }
}
