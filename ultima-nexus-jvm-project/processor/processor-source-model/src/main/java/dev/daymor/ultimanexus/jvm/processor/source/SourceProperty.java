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

/**
 * A language-neutral view of one persistable member of a source type.
 *
 * <p>
 * The three shapes the framework accepts — a Java record component, a
 * bean-style field with accessors, and a Kotlin constructor property — collapse
 * to this single contract, so property extraction no longer has to branch on
 * the input language.
 * </p>
 *
 * {@snippet :
 *
 * for (SourceProperty property: type.properties()) {
 *
 *     if (!property.isNullable()) {
 *
 *         requireNonNullAtConstruction(property.simpleName());
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface SourceProperty extends SourceElement {

    /**
     * Returns the property's declared type.
     *
     * @return the property type
     */
    SourceTypeRef type();

    /**
     * Indicates whether the property admits {@code null}.
     *
     * <p>
     * The two languages express this differently — Java through a
     * {@code @Nullable} annotation, Kotlin through the type's own nullability
     * marker — so the decision is made by the implementation and exposed here
     * as one answer.
     * </p>
     *
     * @return {@code true} when the property admits {@code null}
     */
    boolean isNullable();

    /**
     * Indicates whether the property is excluded from persistence.
     *
     * <p>
     * Covers the transient-field notion of each source language; a property
     * reported as transient is skipped by extraction.
     * </p>
     *
     * @return {@code true} when the property is not persisted
     */
    boolean isTransient();
}
