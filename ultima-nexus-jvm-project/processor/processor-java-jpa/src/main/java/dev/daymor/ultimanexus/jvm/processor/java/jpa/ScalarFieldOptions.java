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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.List;
import java.util.function.Predicate;

import com.squareup.javapoet.AnnotationSpec;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;

/**
 * Options record consumed by
 * {@link ScalarFieldBuilder#build(dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor,
 * javax.lang.model.element.Modifier, ScalarFieldOptions)}. Groups
 * the two boolean flags, the column-check / warnings lists, and the
 * SPI-driven scalar-inference-suppression predicate into a typed
 * payload so the public scalar-field API does not take raw boolean
 * parameters — the project's checkstyle ruleset forbids boolean
 * parameters on public methods.
 *
 * {@snippet :
 *
 * ScalarFieldOptions options = new ScalarFieldOptions(columnChecks, true, true, warnings, spec -> false);
 *
 * FieldSpec field = ScalarFieldBuilder.build(property, Modifier.PRIVATE, options);
 * }
 *
 * @param  columnChecks               the column-level {@code CHECK}
 *                                    constraints (defensive copy)
 * @param  isBusinessKey              whether the field is a business
 *                                    / natural key — when
 *                                    {@code true} Hibernate
 *                                    {@code @NaturalId} is emitted
 * @param  autoUnique                 whether to auto-emit
 *                                    {@code @Column(unique = true)}
 *                                    for a single-field natural key
 * @param  warnings                   a mutable sink collecting
 *                                    diagnostic messages about
 *                                    suppressed, conflicting
 *                                    inferences; never {@code null}
 * @param  scalarInferenceSuppressors the SPI-driven predicate that
 *                                    reports whether an annotation
 *                                    marks the field as a virtual
 *                                    / read-only column (for
 *                                    example Hibernate
 *                                    {@code @Formula}); the
 *                                    scalar-field builder then
 *                                    skips column / embedded /
 *                                    enum inferences. Use
 *                                    {@link #noSuppressors()} when
 *                                    no SPI is wired in
 * @author                            Malcolm Rozé
 * @since                             0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "The warnings list is an intentional mutable sink — the builder appends diagnostic "
        + "messages to it while generating the field.")
public record ScalarFieldOptions(
    List<SchemaConfig.CheckConstraintDefinition> columnChecks, boolean isBusinessKey, boolean autoUnique,
    List<String> warnings, Predicate<AnnotationSpec> scalarInferenceSuppressors) {

    /** Shared no-op predicate returned by {@link #noSuppressors()}. */
    private static final Predicate<AnnotationSpec> NO_SUPPRESSORS = spec -> false;

    /**
     * Creates a scalar-field options record with a defensive copy
     * of the column-checks list.
     *
     * @param columnChecks               the column-level check
     *                                   constraints
     * @param isBusinessKey              whether this field is a
     *                                   business key
     * @param autoUnique                 whether to auto-emit
     *                                   {@code @Column(unique = true)}
     * @param warnings                   the warnings sink (not
     *                                   copied — the builder
     *                                   appends to it during
     *                                   generation)
     * @param scalarInferenceSuppressors the scalar-inference
     *                                   suppression predicate
     */
    public ScalarFieldOptions {

        columnChecks = List.copyOf(columnChecks);
    }

    /**
     * Convenience constructor for call sites that do not yet thread
     * the SPI through — defaults the suppression predicate to
     * {@link #noSuppressors()}. Used by tests and legacy call sites
     * that build options without an extension registry.
     *
     * @param columnChecks  the column-level check constraints
     * @param isBusinessKey whether this field is a business key
     * @param autoUnique    whether to auto-emit
     *                      {@code @Column(unique = true)}
     * @param warnings      the warnings sink (not copied — the
     *                      builder appends to it during generation)
     */
    public ScalarFieldOptions(
        final List<SchemaConfig.CheckConstraintDefinition> columnChecks, final boolean isBusinessKey,
        final boolean autoUnique, final List<String> warnings) {

        this(columnChecks, isBusinessKey, autoUnique, warnings, noSuppressors());
    }

    /**
     * Returns the no-op suppression predicate — safe default for
     * call sites without SPI wiring.
     *
     * @return a predicate that never suppresses scalar inference
     */
    public static Predicate<AnnotationSpec> noSuppressors() {

        return NO_SUPPRESSORS;
    }
}
