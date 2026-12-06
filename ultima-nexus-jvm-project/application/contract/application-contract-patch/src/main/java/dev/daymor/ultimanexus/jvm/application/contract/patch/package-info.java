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

/**
 * Defines the partial-update ({@code PATCH}) contracts for the
 * application layer.
 *
 * <p>
 * This package contains framework-agnostic types representing the
 * three PATCH wire-format strategies the framework supports
 * ({@code application/json} via the partial-DTO merge,
 * {@code application/merge-patch+json} per RFC 7396, and
 * {@code application/json-patch+json} per RFC 6902). It has no
 * runtime dependency on Spring, Jackson, or any web framework — a
 * web-layer adapter parses the incoming HTTP body into one of
 * these representations and a per-entity {@code PatchApplier}
 * resolves it against the domain model.
 * </p>
 *
 * <p>
 * Primary types:
 * </p>
 * <ul>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.patch.Patch}
 * — the sealed interface every patch document implements.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.patch.MergeDtoPatch}
 * — the partial-DTO representation, carrying a partially-populated
 * domain model.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch}
 * — the RFC 7396 representation, carrying a partial JSON tree
 * where {@code null} marks deletions.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatch}
 * — the RFC 6902 representation, carrying an ordered list of
 * {@link dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatchOperation}
 * entries.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier}
 * — the per-entity SPI applying any of the three patch shapes to
 * a domain model, and exposing
 * {@link dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier#asScalarAssignments(dev.daymor.ultimanexus.jvm.application.contract.patch.Patch)}
 * so a persistence adapter can detect when a patch is
 * representable as a single bulk {@code UPDATE … SET …}
 * statement.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.patch.ScalarAssignment}
 * — one {@code attribute := value} entry of such a flattened
 * {@code SET} clause.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.patch.AssignmentKind}
 * — how a persistence adapter should interpret a
 * {@code ScalarAssignment} ({@code SCALAR}, {@code EMBEDDED_SCALAR},
 * {@code FK_REFERENCE}).</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.patch;

import org.jspecify.annotations.NullMarked;
