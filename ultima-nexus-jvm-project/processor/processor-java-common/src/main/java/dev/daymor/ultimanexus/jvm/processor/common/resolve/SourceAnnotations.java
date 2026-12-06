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

import java.util.List;
import java.util.Optional;

import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads framework annotations from a language-neutral declaration.
 *
 * <p>
 * This is the input-language-independent peer of the element-based reader
 * alongside it: the same questions, asked of a
 * {@link SourceElement} rather than a Java compiler element, so a resolver
 * written against it works for every source language the framework accepts.
 * </p>
 *
 * <p>
 * Every accessor returns the declared default when the annotation or attribute
 * is absent, matching what the element-based reader has always done, so a
 * migrated call site keeps its exact behaviour.
 * </p>
 *
 * {@snippet :
 *
 * boolean secured = SourceAnnotations.hasAnnotation(type, "dev.daymor.ultimanexus.jvm.annotation.Secured");
 *
 * String path = SourceAnnotations.readString(type, crudFqn, "path");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SourceAnnotations {

    private SourceAnnotations() {

        // Not instantiable
    }

    /**
     * Checks whether a declaration carries an annotation, directly or through a
     * meta-annotation.
     *
     * @param  element       the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @return               {@code true} when the annotation is present
     */
    public static boolean hasAnnotation(final SourceElement element, final String annotationFqn) {

        return element.hasAnnotation(annotationFqn);
    }

    /**
     * Finds an annotation by fully qualified name.
     *
     * @param  element       the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @return               the annotation, or empty when absent
     */
    public static Optional<SourceAnnotation> find(final SourceElement element, final String annotationFqn) {

        return element.annotation(annotationFqn);
    }

    /**
     * Indicates whether an attribute was written explicitly at the declaration
     * site.
     *
     * @param  element       the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @param  attribute     the attribute name
     * @return               {@code true} when written explicitly
     */
    public static
        boolean hasExplicitAttribute(final SourceElement element, final String annotationFqn, final String attribute) {

        return element.annotation(annotationFqn).filter(found -> found.hasAttribute(attribute)).isPresent();
    }

    /**
     * Reads a {@code String} attribute, defaulting to the empty string.
     *
     * @param  element       the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @param  attribute     the attribute name
     * @return               the value, or the empty string when absent
     */
    public static String readString(final SourceElement element, final String annotationFqn, final String attribute) {

        return element.annotation(annotationFqn).flatMap(found -> found.stringValue(attribute)).orElse("");
    }

    /**
     * Reads a {@code boolean} attribute, defaulting to {@code false}.
     *
     * <p>
     * A caller needing a different default reads the attribute through
     * {@link #find(SourceElement, String)} and supplies its own, which keeps a
     * boolean out of this signature.
     * </p>
     *
     * @param  element       the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @param  attribute     the attribute name
     * @return               the value, or {@code false} when absent
     */
    public static boolean readBoolean(final SourceElement element, final String annotationFqn, final String attribute) {

        return element.annotation(annotationFqn).flatMap(found -> found.booleanValue(attribute)).orElse(Boolean.FALSE);
    }

    /**
     * Reads an {@code int} attribute, defaulting to zero.
     *
     * @param  element       the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @param  attribute     the attribute name
     * @return               the value, or zero when absent
     */
    public static int readInt(final SourceElement element, final String annotationFqn, final String attribute) {

        return element.annotation(annotationFqn).flatMap(found -> found.intValue(attribute)).orElse(0);
    }

    /**
     * Reads an {@code enum} attribute as the constant's simple name.
     *
     * @param  element       the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @param  attribute     the attribute name
     * @return               the enum constant simple name, or the empty string
     */
    public static String readEnum(final SourceElement element, final String annotationFqn, final String attribute) {

        return element.annotation(annotationFqn).flatMap(found -> found.enumValue(attribute)).orElse("");
    }

    /**
     * Reads a {@code Class}-valued attribute as a qualified type name.
     *
     * @param  element       the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @param  attribute     the attribute name
     * @return               the referenced type name, or the empty string
     */
    public static String readClass(final SourceElement element, final String annotationFqn, final String attribute) {

        return element.annotation(annotationFqn).flatMap(found -> found.classValue(attribute)).orElse("");
    }

    /**
     * Reads a {@code Class[]}-valued attribute as qualified type names.
     *
     * @param  element       the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @param  attribute     the attribute name
     * @return               the referenced type names, empty when absent
     */
    public static
        List<String> readClassArray(final SourceElement element, final String annotationFqn, final String attribute) {

        return element.annotation(annotationFqn).map(found -> found.classArrayValue(attribute)).orElseGet(List::of);
    }

    /**
     * Reads a {@code CrudOperation[]} attribute.
     *
     * @param  element       the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @param  attribute     the attribute name
     * @return               the resolved operation set, all operations when
     *                       the attribute is absent
     */
    public static CrudOperationSet readOperations(
        final SourceElement element, final String annotationFqn, final String attribute) {

        final Optional<SourceAnnotation> annotation = element.annotation(annotationFqn);

        if (annotation.isEmpty()) {

            return CrudOperationSet.all();
        }
        final List<String> names = annotation.get().enumArrayValue(attribute);

        if (names.isEmpty()) {

            return CrudOperationSet.all();
        }
        return CrudOperationSet.of(names.toArray(String[]::new));
    }

    /**
     * Resolves the identifier type of a language-neutral declaration.
     *
     * <p>
     * A declaration holding its own state carries the identifier as a member,
     * so its declared type is authoritative. An interface or abstract
     * declaration does not, and its identifier type comes from the argument it
     * supplied to the identity interface instead.
     * </p>
     *
     * {@snippet :
     *
     * TypeName idType = SourceAnnotations.resolveIdType(sourceType, identifiableFqn, "id");
     * }
     *
     * @param  sourceType      the declaration to inspect
     * @param  identifiableFqn the fully qualified name of the identity
     *                         interface
     * @param  idFieldName     the expected identifier member name
     * @return                 the resolved identifier type, or {@code null}
     *                         when neither route yields one
     */
    public static @Nullable
        TypeName resolveIdType(final SourceType sourceType, final String identifiableFqn, final String idFieldName) {

        if (sourceType.shape() == SourceShape.CONCRETE_CLASS || sourceType.shape() == SourceShape.RECORD) {

            return SourceIdFieldReader.read(sourceType, idFieldName)
                .map(SourceIdFieldReader.IdField::type)
                .orElse(null);
        }
        return SourceTypeHierarchyReader.resolveTypeArgument(sourceType, identifiableFqn, 0);
    }
}
