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

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import org.jspecify.annotations.Nullable;

/**
 * Reads the mapping annotations of generated source.
 *
 * <p>
 * A standard annotation is recognised by its type. A vendor annotation the
 * persistence extension contributes ({@code @SoftDelete},
 * {@code @JdbcTypeCode}, {@code @Formula}) is recognised by its simple name,
 * so this module never names the vendor. A member is read from the source
 * text it renders to: a string member without its quotes, an enum member as
 * the constant's name, and a nested annotation's {@code name} as the name it
 * declares.
 * </p>
 *
 * {@snippet :
 *
 * AnnotationSpec column = MappingAnnotations.find(field.annotations, MappingAnnotations.COLUMN);
 *
 * String name = MappingAnnotations.string(column, "name");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class MappingAnnotations {

    /** The package of the standard mapping annotations. */
    static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** {@code @Entity}. */
    static final ClassName ENTITY = ClassName.get(JAKARTA_PERSISTENCE, "Entity");

    /** {@code @MappedSuperclass}. */
    static final ClassName MAPPED_SUPERCLASS = ClassName.get(JAKARTA_PERSISTENCE, "MappedSuperclass");

    /** {@code @Embeddable}. */
    static final ClassName EMBEDDABLE = ClassName.get(JAKARTA_PERSISTENCE, "Embeddable");

    /** {@code @Table}. */
    static final ClassName TABLE = ClassName.get(JAKARTA_PERSISTENCE, "Table");

    /** {@code @SecondaryTable}. */
    static final ClassName SECONDARY_TABLE = ClassName.get(JAKARTA_PERSISTENCE, "SecondaryTable");

    /** {@code @Inheritance}. */
    static final ClassName INHERITANCE = ClassName.get(JAKARTA_PERSISTENCE, "Inheritance");

    /** {@code @DiscriminatorColumn}. */
    static final ClassName DISCRIMINATOR_COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "DiscriminatorColumn");

    /** {@code @Id}. */
    static final ClassName ID = ClassName.get(JAKARTA_PERSISTENCE, "Id");

    /** {@code @EmbeddedId}. */
    static final ClassName EMBEDDED_ID = ClassName.get(JAKARTA_PERSISTENCE, "EmbeddedId");

    /** {@code @Embedded}. */
    static final ClassName EMBEDDED = ClassName.get(JAKARTA_PERSISTENCE, "Embedded");

    /** {@code @GeneratedValue}. */
    static final ClassName GENERATED_VALUE = ClassName.get(JAKARTA_PERSISTENCE, "GeneratedValue");

    /** {@code @SequenceGenerator}. */
    static final ClassName SEQUENCE_GENERATOR = ClassName.get(JAKARTA_PERSISTENCE, "SequenceGenerator");

    /** {@code @Column}. */
    static final ClassName COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "Column");

    /** {@code @Transient}. */
    static final ClassName TRANSIENT = ClassName.get(JAKARTA_PERSISTENCE, "Transient");

    /** {@code @Enumerated}. */
    static final ClassName ENUMERATED = ClassName.get(JAKARTA_PERSISTENCE, "Enumerated");

    /** {@code @Lob}. */
    static final ClassName LOB = ClassName.get(JAKARTA_PERSISTENCE, "Lob");

    /** {@code @ManyToOne}. */
    static final ClassName MANY_TO_ONE = ClassName.get(JAKARTA_PERSISTENCE, "ManyToOne");

    /** {@code @OneToOne}. */
    static final ClassName ONE_TO_ONE = ClassName.get(JAKARTA_PERSISTENCE, "OneToOne");

    /** {@code @OneToMany}. */
    static final ClassName ONE_TO_MANY = ClassName.get(JAKARTA_PERSISTENCE, "OneToMany");

    /** {@code @ManyToMany}. */
    static final ClassName MANY_TO_MANY = ClassName.get(JAKARTA_PERSISTENCE, "ManyToMany");

    /** {@code @JoinColumn}. */
    static final ClassName JOIN_COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "JoinColumn");

    /** {@code @JoinTable}. */
    static final ClassName JOIN_TABLE = ClassName.get(JAKARTA_PERSISTENCE, "JoinTable");

    /** {@code @ElementCollection}. */
    static final ClassName ELEMENT_COLLECTION = ClassName.get(JAKARTA_PERSISTENCE, "ElementCollection");

    /** {@code @CollectionTable}. */
    static final ClassName COLLECTION_TABLE = ClassName.get(JAKARTA_PERSISTENCE, "CollectionTable");

    /** {@code @OrderColumn}. */
    static final ClassName ORDER_COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "OrderColumn");

    /** The vendor annotation storing an attribute through a named JDBC type. */
    static final String JDBC_TYPE_CODE = "JdbcTypeCode";

    /** The vendor annotation replacing a column with a read-only SQL expression. */
    static final String FORMULA = "Formula";

    /** The vendor annotation keeping deleted rows under a flag column. */
    static final String SOFT_DELETE = "SoftDelete";

    /** The {@code name} member. */
    static final String NAME = "name";

    /** The {@code mappedBy} member. */
    static final String MAPPED_BY = "mappedBy";

    /** The {@code value} member. */
    static final String VALUE = "value";

    /** A {@code name = "..."} pair inside a rendered nested annotation. */
    private static final Pattern NESTED_NAME = Pattern.compile("\\bname\\s*=\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

    /** The quote around a rendered string literal. */
    private static final char QUOTE = '"';

    private MappingAnnotations() {

        // Not instantiable
    }

    /**
     * Returns the annotation of a type among several.
     *
     * @param  annotations the annotations.
     * @param  type        the annotation type.
     * @return             the annotation, or {@code null} when absent.
     */
    static @Nullable AnnotationSpec find(final List<AnnotationSpec> annotations, final ClassName type) {

        for (final AnnotationSpec annotation: annotations) {

            if (type.equals(annotation.type)) {

                return annotation;
            }
        }
        return null;
    }

    /**
     * Returns the annotation of a simple name among several.
     *
     * @param  annotations the annotations.
     * @param  simpleName  the annotation's simple name.
     * @return             the annotation, or {@code null} when absent.
     */
    static @Nullable AnnotationSpec find(final List<AnnotationSpec> annotations, final String simpleName) {

        for (final AnnotationSpec annotation: annotations) {

            if (annotation.type instanceof final ClassName className && simpleName.equals(className.simpleName())) {

                return annotation;
            }
        }
        return null;
    }

    /**
     * Returns every annotation of a type among several.
     *
     * @param  annotations the annotations.
     * @param  type        the annotation type.
     * @return             the matching annotations, in declaration order.
     */
    static List<AnnotationSpec> findAll(final List<AnnotationSpec> annotations, final ClassName type) {

        return annotations.stream().filter(annotation -> type.equals(annotation.type)).toList();
    }

    /**
     * Returns whether an annotation of a type is present.
     *
     * @param  annotations the annotations.
     * @param  type        the annotation type.
     * @return             whether it is present.
     */
    static boolean has(final List<AnnotationSpec> annotations, final ClassName type) {

        return find(annotations, type) != null;
    }

    /**
     * Returns a member's source text.
     *
     * @param  annotation the annotation, possibly absent.
     * @param  member     the member.
     * @return            the member's text, or empty when either is absent.
     */
    static String raw(final @Nullable AnnotationSpec annotation, final String member) {

        if (annotation == null) {

            return "";
        }
        final List<CodeBlock> values = annotation.members.get(member);

        if (values == null || values.isEmpty()) {

            return "";
        }
        return values.getFirst().toString().trim();
    }

    /**
     * Returns a string member without its quotes.
     *
     * @param  annotation the annotation, possibly absent.
     * @param  member     the member.
     * @return            the string, or empty when absent.
     */
    static String string(final @Nullable AnnotationSpec annotation, final String member) {

        final String raw = raw(annotation, member);

        if (raw.length() >= 2 && raw.charAt(0) == QUOTE && raw.charAt(raw.length() - 1) == QUOTE) {

            return unescape(raw.substring(1, raw.length() - 1));
        }
        return raw;
    }

    /**
     * Returns an enum member as the constant's simple name.
     *
     * @param  annotation the annotation, possibly absent.
     * @param  member     the member.
     * @return            the constant's name, or empty when absent.
     */
    static String constant(final @Nullable AnnotationSpec annotation, final String member) {

        final String raw = raw(annotation, member);
        return raw.substring(raw.lastIndexOf('.') + 1);
    }

    /**
     * Returns the name a nested annotation member declares, such as the
     * {@code @JoinColumn} of a {@code @JoinTable}'s {@code joinColumns}.
     *
     * @param  annotation the annotation, possibly absent.
     * @param  member     the member holding the nested annotation.
     * @return            the declared name, or empty when absent.
     */
    static String nestedName(final @Nullable AnnotationSpec annotation, final String member) {

        final Matcher name = NESTED_NAME.matcher(raw(annotation, member));

        if (name.find()) {

            return unescape(name.group(1));
        }
        return "";
    }

    private static String unescape(final String literal) {

        return literal.replace("\\\"", "\"").replace("\\\\", "\\");
    }
}
