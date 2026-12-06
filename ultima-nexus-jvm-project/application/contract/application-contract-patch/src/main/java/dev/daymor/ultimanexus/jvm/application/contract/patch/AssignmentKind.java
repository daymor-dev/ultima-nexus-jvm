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

package dev.daymor.ultimanexus.jvm.application.contract.patch;

/**
 * The persistence-mapping kind of a single {@link ScalarAssignment}
 * produced by {@link PatchApplier#asScalarAssignments(Patch)}.
 *
 * <p>
 * The kind tells a persistence adapter how to translate the
 * assignment into a bulk {@code SET} clause without re-deriving
 * the entity's mapping: a {@link #SCALAR} or {@link #EMBEDDED_SCALAR}
 * assignment is set directly by attribute path, while an
 * {@link #FK_REFERENCE} assignment carries the <em>identifier</em>
 * of the referenced row and must be set as a managed reference
 * (e.g. via {@code EntityManager.getReference(targetType, id)}).
 * A patch that touches anything outside these three kinds —
 * collections, nested non-embedded objects, conditional or
 * structural operations — is not representable as a flat
 * assignment list and {@code asScalarAssignments} returns an
 * empty {@code Optional} in that case.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ScalarAssignment
 * @see    PatchApplier#asScalarAssignments(Patch)
 * @since  0.9.0
 */
public enum AssignmentKind {

    /**
     * A plain scalar column on the entity itself; the
     * {@link ScalarAssignment#attributePath()} is a single
     * attribute name and the
     * {@link ScalarAssignment#value()} is the column value to
     * set.
     */
    SCALAR,

    /**
     * A scalar column reached through an {@code @Embedded}
     * attribute; the {@link ScalarAssignment#attributePath()} is
     * a dotted path ({@code embeddedAttr.column}) the persistence
     * adapter walks before setting the
     * {@link ScalarAssignment#value()}.
     */
    EMBEDDED_SCALAR,

    /**
     * A {@code *-to-one} association set by the referenced row's
     * identifier; the {@link ScalarAssignment#attributePath()} is
     * the association attribute name and the
     * {@link ScalarAssignment#value()} is the <em>id</em> of the
     * target row (never the target entity itself). The adapter
     * resolves the id into a managed reference before assigning
     * it, so no extra {@code SELECT} is issued.
     */
    FK_REFERENCE
}
