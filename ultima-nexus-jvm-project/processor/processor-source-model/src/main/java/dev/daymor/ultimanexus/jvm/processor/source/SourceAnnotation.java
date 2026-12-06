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

package dev.daymor.ultimanexus.jvm.processor.source;

import java.util.List;
import java.util.Optional;

/**
 * A language-neutral view of a single annotation written on a source
 * declaration.
 *
 * <p>
 * Annotations are addressed by fully qualified name and their attributes by
 * attribute name, because that is how every reader in the processor stack
 * already consumes them. Keeping the contract string-keyed is what lets one
 * implementation wrap {@code javax.lang.model.element.AnnotationMirror} and
 * another wrap a Kotlin symbol-processing annotation without either leaking
 * into the readers.
 * </p>
 *
 * <p>
 * Every accessor distinguishes "attribute absent" from "attribute present with
 * a default-looking value": an absent attribute yields an empty
 * {@link Optional}, so a caller can tell an explicit {@code false} from an
 * unset flag. That distinction drives several generation decisions and is lost
 * by an accessor that returns a bare default.
 * </p>
 *
 * {@snippet :
 *
 * SourceAnnotation secured = type.annotation("dev.daymor.ultimanexus.jvm.annotation.Secured").orElseThrow();
 *
 * String role = secured.stringValue("role").orElse("USER");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface SourceAnnotation {

    /**
     * Returns the fully qualified name of the annotation type.
     *
     * @return the annotation's fully qualified name
     */
    String qualifiedName();

    /**
     * Indicates whether the given attribute was written explicitly at the
     * declaration site.
     *
     * <p>
     * An attribute left to its declared default reads as absent, which is what
     * lets a reader treat "the user said {@code false}" differently from "the
     * user said nothing".
     * </p>
     *
     * @param  attribute the attribute name
     * @return           {@code true} when the attribute was written explicitly
     */
    boolean hasAttribute(String attribute);

    /**
     * Reads a {@code String} attribute.
     *
     * <p>
     * Reading an array-valued attribute this way yields its first element, so a
     * caller that wants every element asks for the array explicitly.
     * </p>
     *
     * @param  attribute the attribute name
     * @return           the value, or empty when the attribute is absent
     */
    Optional<String> stringValue(String attribute);

    /**
     * Reads a {@code boolean} attribute.
     *
     * @param  attribute the attribute name
     * @return           the value, or empty when the attribute is absent
     */
    Optional<Boolean> booleanValue(String attribute);

    /**
     * Reads an {@code int} attribute.
     *
     * @param  attribute the attribute name
     * @return           the value, or empty when the attribute is absent
     */
    Optional<Integer> intValue(String attribute);

    /**
     * Reads a {@code long} attribute.
     *
     * @param  attribute the attribute name
     * @return           the value, or empty when the attribute is absent
     */
    Optional<Long> longValue(String attribute);

    /**
     * Reads an {@code enum} attribute and returns the constant's simple name.
     *
     * @param  attribute the attribute name
     * @return           the enum constant simple name, or empty when absent
     */
    Optional<String> enumValue(String attribute);

    /**
     * Reads a {@code String[]} attribute, in declaration order.
     *
     * @param  attribute the attribute name
     * @return           the values, empty when the attribute is absent
     */
    List<String> stringArrayValue(String attribute);

    /**
     * Reads an {@code enum[]} attribute and returns the constants' simple
     * names, in declaration order.
     *
     * @param  attribute the attribute name
     * @return           the enum constant simple names, empty when the
     *                   attribute is absent
     */
    List<String> enumArrayValue(String attribute);

    /**
     * Reads an {@code int[]} attribute, in declaration order.
     *
     * @param  attribute the attribute name
     * @return           the values, empty when the attribute is absent
     */
    List<Integer> intArrayValue(String attribute);

    /**
     * Reads a {@code Class}-valued attribute and returns the referenced type's
     * fully qualified name.
     *
     * @param  attribute the attribute name
     * @return           the referenced type's qualified name, or empty when
     *                   absent
     */
    Optional<String> classValue(String attribute);

    /**
     * Reads a {@code Class[]}-valued attribute and returns the referenced
     * types' fully qualified names.
     *
     * @param  attribute the attribute name
     * @return           the referenced types' qualified names, empty when the
     *                   attribute is absent
     */
    List<String> classArrayValue(String attribute);

    /**
     * Reads a nested-annotation attribute.
     *
     * @param  attribute the attribute name
     * @return           the nested annotation, or empty when absent
     */
    Optional<SourceAnnotation> annotationValue(String attribute);

    /**
     * Reads a repeated nested-annotation attribute.
     *
     * @param  attribute the attribute name
     * @return           the nested annotations, empty when the attribute is
     *                   absent
     */
    List<SourceAnnotation> annotationArrayValue(String attribute);

    /**
     * Returns the annotations written on this annotation's own type.
     *
     * <p>
     * Meta-annotation lookup walks this edge, which is how a composed
     * annotation is recognised as carrying the annotation it is meta-annotated
     * with.
     * </p>
     *
     * @return the meta-annotations, never {@code null}
     */
    List<SourceAnnotation> metaAnnotations();
}
