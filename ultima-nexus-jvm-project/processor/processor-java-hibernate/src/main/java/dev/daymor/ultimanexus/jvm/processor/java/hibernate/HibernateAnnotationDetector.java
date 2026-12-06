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

package dev.daymor.ultimanexus.jvm.processor.java.hibernate;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

/**
 * Recognises the Hibernate annotations a user may have written by hand.
 *
 * <p>
 * Kept apart from the emission side of the extension because recognising what
 * the user already wrote and deciding what to emit are different jobs that
 * change for different reasons: this class grows when Hibernate adds a mapping
 * annotation, the extension grows when the framework emits something new.
 * </p>
 *
 * <p>
 * Every check is a predicate over the annotation's name, so none of it depends
 * on the language the declaration was written in.
 * </p>
 *
 * {@snippet :
 *
 * if (HibernateAnnotationDetector.isNaturalId(annotation)) {
 *
 *     // treat the field as an implicit business key
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class HibernateAnnotationDetector {

    /** The package every Hibernate mapping annotation lives in. */
    private static final String HIBERNATE_ANNOTATIONS = "org.hibernate.annotations";

    /** The simple name of Hibernate's natural-id marker. */
    private static final String NATURAL_ID_NAME = "NaturalId";

    /** The {@code @Formula} annotation, matched on the emitted spec. */
    private static final ClassName FORMULA = ClassName.get(HIBERNATE_ANNOTATIONS, "Formula");

    /** The {@code @Formula} annotation FQN. */
    private static final String FORMULA_FQN = HIBERNATE_ANNOTATIONS + ".Formula";

    /** The {@code @JdbcTypeCode} annotation FQN. */
    private static final String JDBC_TYPE_CODE_FQN = HIBERNATE_ANNOTATIONS + ".JdbcTypeCode";

    /** The {@code @Type} annotation FQN. */
    private static final String TYPE_FQN = HIBERNATE_ANNOTATIONS + ".Type";

    /** The {@code @CollectionType} annotation FQN. */
    private static final String COLLECTION_TYPE_FQN = HIBERNATE_ANNOTATIONS + ".CollectionType";

    /** The {@code @Any} annotation FQN. */
    private static final String ANY_FQN = HIBERNATE_ANNOTATIONS + ".Any";

    /** The {@code @ManyToAny} annotation FQN. */
    private static final String MANY_TO_ANY_FQN = HIBERNATE_ANNOTATIONS + ".ManyToAny";

    private HibernateAnnotationDetector() {

        // Not instantiable
    }

    /**
     * Reports whether the annotation is Hibernate's {@code @NaturalId}.
     *
     * <p>
     * The package is checked as well as the name so that a user's own
     * {@code @NaturalId} in another package is not mistaken for a business-key
     * marker.
     * </p>
     *
     * {@snippet :
     *
     * boolean businessKey = HibernateAnnotationDetector.isNaturalId(annotation);
     * }
     *
     * @param  annotation the annotation under inspection.
     * @return            {@code true} when it is Hibernate's
     *                    {@code @NaturalId}.
     */
    static boolean isNaturalId(final SourceAnnotation annotation) {

        final String fqn = annotation.qualifiedName();
        return NATURAL_ID_NAME.equals(fqn.substring(fqn.lastIndexOf('.') + 1)) && fqn.startsWith(HIBERNATE_ANNOTATIONS);
    }

    /**
     * Reports whether the annotation means "this field is not a plain
     * persistent scalar", so the auto-detector must infer nothing for it.
     *
     * {@snippet :
     *
     * boolean skip = HibernateAnnotationDetector.suppressesAutoDetection(annotation);
     * }
     *
     * @param  annotation the annotation under inspection.
     * @return            {@code true} when auto-detection must be skipped.
     */
    static boolean suppressesAutoDetection(final SourceAnnotation annotation) {

        final String fqn = annotation.qualifiedName();
        return fqn.startsWith(HIBERNATE_ANNOTATIONS + ".") && isSuppressingHibernateAnnotation(fqn);
    }

    /**
     * Reports whether an already-emitted annotation turns the field into a
     * read-only SQL expression, which makes the standard column inferences
     * either invalid or silently ignored.
     *
     * {@snippet :
     *
     * boolean virtual = HibernateAnnotationDetector.suppressesScalarInference(spec);
     * }
     *
     * @param  spec the annotation spec under inspection.
     * @return      {@code true} when the field is a virtual column.
     */
    static boolean suppressesScalarInference(final AnnotationSpec spec) {

        return AnnotationSpecs.hasSimpleName(spec, FORMULA);
    }

    private static boolean isSuppressingHibernateAnnotation(final String fqn) {

        // Hibernate marker annotations that imply "this field is not
        // a plain persistent scalar — skip auto-detection".
        return JDBC_TYPE_CODE_FQN.equals(fqn)
            || TYPE_FQN.equals(fqn)
            || COLLECTION_TYPE_FQN.equals(fqn)
            || ANY_FQN.equals(fqn)
            || MANY_TO_ANY_FQN.equals(fqn)
            || FORMULA_FQN.equals(fqn);
    }
}
