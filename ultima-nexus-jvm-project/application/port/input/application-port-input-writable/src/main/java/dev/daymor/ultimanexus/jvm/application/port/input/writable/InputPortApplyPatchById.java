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

package dev.daymor.ultimanexus.jvm.application.port.input.writable;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplicable;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input port binding of the {@link PatchApplicable} contract that
 * loads the target, applies the {@link Patch}, and persists the
 * merged result inside a single transactional boundary.
 *
 * <p>
 * The transactional bundle is essential when the entity carries
 * lazily-loaded JPA collections (e.g.
 * {@code @ElementCollection}, {@code @OneToMany}). Splitting
 * find, dispatch, and persist across separate transactions
 * detaches the loaded target before the per-entity
 * {@link PatchApplier} traverses its fields, raising
 * {@code LazyInitializationException} as soon as the applier
 * touches any lazy collection. This port is therefore used by
 * {@code InputAdapterPatchById} in place of the previous
 * three-step inline orchestration.
 * </p>
 *
 * <p>
 * Implementations declare the
 * {@link PatchApplicable#applyPatchById(Comparable, Patch, PatchApplier)}
 * method to throw {@link NotFoundException} when no entity exists
 * for the given id.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class CompanyService implements ServicePatchById<UUID, Company> {
 *
 *     private final CompanyOutputPort outputPort;
 *
 *     // ServicePatchById's @Transactional applyPatchById implementation
 *     // runs find + dispatch + save inside a single read-write transaction.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        PatchApplicable
 * @see        Patch
 * @see        PatchApplier
 * @since      0.9.0
 */
public interface InputPortApplyPatchById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends PatchApplicable<I, M> {}
