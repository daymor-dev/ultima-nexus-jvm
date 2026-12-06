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

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Lifts framework-level type-level annotations from a
 * {@code @GenerateDto}-annotated spec record onto every generated
 * DTO record (SINGLE, REQUEST, RESPONSE, PATCH_REQUEST).
 *
 * <p>
 * Currently scopes to a single annotation —
 * {@code @ProblemType} — whose RFC 9457 slug must travel with the
 * request body class so the framework's exception handler can
 * resolve the {@code type} URI when validation fails. Carrying the
 * annotation on the read-side records as well is harmless: those
 * paths never trigger validation.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RecordAnnotationLifter {

    /** Fully qualified name of {@code @ProblemType}. */
    private static final String PROBLEM_TYPE_FQN = "dev.daymor.ultimanexus.jvm.annotation.ProblemType";

    /** {@code @ProblemType} attribute name carrying the RFC 9457 slug. */
    private static final String PROBLEM_TYPE_VALUE = "value";

    private RecordAnnotationLifter() {

        // Not instantiable
    }

    /**
     * Returns the framework annotations to emit on every generated
     * DTO record for the given spec source, or an empty list when
     * none apply.
     *
     * @param  sourceType the user-annotated spec record
     * @return            the type-level annotations to emit
     */
    static List<AnnotationSpec> lift(final SourceType sourceType) {

        final String slug = sourceType.annotation(PROBLEM_TYPE_FQN)
            .flatMap(annotation -> annotation.stringValue(PROBLEM_TYPE_VALUE))
            .orElse("");

        if (slug.isEmpty()) {

            return List.of();
        }
        return List.of(AnnotationSpec.builder(ClassName.bestGuess(PROBLEM_TYPE_FQN))
            .addMember(PROBLEM_TYPE_VALUE, "$S", slug)
            .build());
    }
}
