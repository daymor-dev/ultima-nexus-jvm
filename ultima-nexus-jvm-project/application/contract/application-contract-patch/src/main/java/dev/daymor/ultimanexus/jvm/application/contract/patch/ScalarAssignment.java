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

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * One {@code attribute := value} assignment of a patch that has
 * been resolved to a flat, directly-SQL-expressible {@code SET}
 * clause by {@link PatchApplier#asScalarAssignments(Patch)}.
 *
 * <p>
 * A persistence adapter consumes a list of these to build a
 * single bulk {@code UPDATE … SET … WHERE …} statement instead of
 * loading and mutating each matching row. The {@link #kind()}
 * tells the adapter how to interpret {@link #attributePath()} and
 * {@link #value()}: a {@link AssignmentKind#SCALAR} /
 * {@link AssignmentKind#EMBEDDED_SCALAR} assignment is applied
 * straight to the (possibly dotted) attribute path, while a
 * {@link AssignmentKind#FK_REFERENCE} assignment carries the
 * <em>identifier</em> of the referenced row, which the adapter
 * resolves into a managed reference before assigning.
 * </p>
 *
 * <p>
 * {@link #value()} is {@link Nullable} because clearing a column
 * (setting it to {@code NULL}) is a legitimate assignment — a
 * partial-DTO patch under {@code MergeNullSemantic.DELETE}, an
 * RFC 7396 {@code null} member, or an RFC 6902 {@code replace}
 * with a {@code null} operand all produce one. For an
 * {@link AssignmentKind#FK_REFERENCE} a {@code null} value means
 * "detach the association".
 * </p>
 *
 * {@snippet :
 *
 * ScalarAssignment status = ScalarAssignment.scalar("status", "ARCHIVED");
 *
 * ScalarAssignment city = ScalarAssignment.embeddedScalar("address.city", "Tokyo");
 *
 * ScalarAssignment category = ScalarAssignment.fkReference("category", categoryId);
 *
 * ScalarAssignment cleared = ScalarAssignment.scalar("note", null);
 * }
 *
 * @param  attributePath the entity attribute to assign — a single
 *                       name for {@link AssignmentKind#SCALAR}
 *                       and {@link AssignmentKind#FK_REFERENCE},
 *                       a dotted path for
 *                       {@link AssignmentKind#EMBEDDED_SCALAR};
 *                       never {@code null} or blank.
 * @param  kind          how the adapter should interpret this
 *                       assignment; never {@code null}.
 * @param  value         the value to assign — a column value for
 *                       scalar kinds, the target row's identifier
 *                       for {@link AssignmentKind#FK_REFERENCE};
 *                       may be {@code null} to clear / detach.
 * @author               Malcolm Rozé
 * @see                  AssignmentKind
 * @see                  PatchApplier#asScalarAssignments(Patch)
 * @since                0.9.0
 */
public record ScalarAssignment(String attributePath, AssignmentKind kind, @Nullable Object value) {

    /**
     * Canonical constructor validating {@code attributePath} and
     * {@code kind}.
     *
     * @throws NullPointerException     when {@code attributePath}
     *                                  or {@code kind} is
     *                                  {@code null}.
     * @throws IllegalArgumentException when {@code attributePath}
     *                                  is blank.
     */
    public ScalarAssignment {

        Objects.requireNonNull(attributePath, "attributePath");
        Objects.requireNonNull(kind, "kind");

        if (attributePath.isBlank()) {

            throw new IllegalArgumentException("attributePath must not be blank");
        }
    }

    /**
     * Creates a {@link AssignmentKind#SCALAR} assignment.
     *
     * @param  attributePath the entity attribute name.
     * @param  value         the column value, or {@code null} to
     *                       clear it.
     * @return               a new {@code ScalarAssignment}.
     */
    public static ScalarAssignment scalar(final String attributePath, @Nullable final Object value) {

        return new ScalarAssignment(attributePath, AssignmentKind.SCALAR, value);
    }

    /**
     * Creates a {@link AssignmentKind#EMBEDDED_SCALAR} assignment.
     *
     * @param  attributePath the dotted path through the embedded
     *                       attribute to the column
     *                       ({@code embeddedAttr.column}).
     * @param  value         the column value, or {@code null} to
     *                       clear it.
     * @return               a new {@code ScalarAssignment}.
     */
    public static ScalarAssignment embeddedScalar(final String attributePath, @Nullable final Object value) {

        return new ScalarAssignment(attributePath, AssignmentKind.EMBEDDED_SCALAR, value);
    }

    /**
     * Creates a {@link AssignmentKind#FK_REFERENCE} assignment.
     *
     * @param  attributePath the {@code *-to-one} association
     *                       attribute name.
     * @param  id            the identifier of the referenced row,
     *                       or {@code null} to detach the
     *                       association.
     * @return               a new {@code ScalarAssignment}.
     */
    public static ScalarAssignment fkReference(final String attributePath, @Nullable final Object id) {

        return new ScalarAssignment(attributePath, AssignmentKind.FK_REFERENCE, id);
    }
}
