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

package dev.daymor.ultimanexus.jvm.test.integration.spring.service.writable;

import java.io.Serializable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServicePatchById;
import dev.daymor.ultimanexus.jvm.test.integration.spring.service.ServiceTestBase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test interface for {@link ServicePatchById}
 * implementations.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @DataJpaTest}, {@code @Transactional}, and
 * {@code @Import} (your service and output port classes) to
 * verify that your service correctly loads, merges, and persists
 * patched entities through the output ports against a real JPA
 * slice. The {@code @Transactional} annotation is inherited from
 * {@link ServiceTestBase} and ensures that each test method runs
 * inside a transaction that is rolled back after the test
 * completes.
 * </p>
 *
 * <p>
 * The patch and per-entity {@link PatchApplier} are supplied by
 * the implementer; the default tests then assert that:
 * </p>
 * <ul>
 * <li>Patching an existing entity returns the merged result
 * reflecting the mutation.</li>
 * <li>Patching a non-existent id raises
 * {@link NotFoundException}.</li>
 * </ul>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * import org.springframework.beans.factory.annotation.Autowired;
 * import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
 * import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
 * import org.springframework.context.annotation.Import;
 * import org.springframework.transaction.annotation.Transactional;
 *
 * import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
 * import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
 *
 * @DataJpaTest
 * @Transactional
 * @Import({
 *     CompanyService.class, CompanyOutputPort.class
 * })
 * class CompanyServiceIT implements ServicePatchByIdTest<UUID, CompanyEntity> {
 *
 *     @Autowired
 *     private CompanyService service;
 *
 *     @Autowired
 *     private TestEntityManager entityManager;
 *
 *     @Override
 *     public ServicePatchById<UUID, CompanyEntity> getServicePatchById() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public CompanyEntity createAndPersistEntity() {
 *
 *         return entityManager.persistFlushFind(CompanyEntity.builder().name("Acme").build());
 *     }
 *
 *     @Override
 *     public UUID getNonExistentId() {
 *
 *         return UUID.fromString("00000000-0000-0000-0000-000000000000");
 *     }
 *
 *     @Override
 *     public Patch buildPatch() {
 *
 *         return new CompanyMergePatch("Renamed");
 *     }
 *
 *     @Override
 *     public PatchApplier<CompanyEntity> buildPatchApplier() {
 *
 *         return (target, patch) -> {
 *
 *             target.setName(((CompanyMergePatch) patch).name());
 *             return target;
 *         };
 *     }
 *
 *     @Override
 *     public void assertPatchApplied(final CompanyEntity merged) {
 *
 *         assertThat(merged.getName()).isEqualTo("Renamed");
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <E> The entity type implementing {@link Identifiable}.
 * @author     Malcolm Rozé
 * @see        ServicePatchById
 * @since      0.9.0
 */
public interface ServicePatchByIdTest<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends ServiceTestBase<I, E> {

    /**
     * Returns the service under test.
     *
     * @return The {@link ServicePatchById} implementation to test.
     */
    ServicePatchById<I, E> getServicePatchById();

    /**
     * Builds the {@link Patch} payload to apply. Implementers
     * typically return a merge-patch DTO or a JSON-patch operation
     * list.
     *
     * @return The patch payload.
     */
    Patch buildPatch();

    /**
     * Builds the per-entity {@link PatchApplier} that merges the
     * patch returned by {@link #buildPatch()} into the loaded
     * target.
     *
     * @return The patch applier.
     */
    PatchApplier<E> buildPatchApplier();

    /**
     * Asserts that the merged entity reflects the mutation
     * encoded in {@link #buildPatch()}.
     *
     * @param merged The patched entity returned by the service.
     */
    void assertPatchApplied(E merged);

    @Test
    @DisplayName("Should return merged entity when patch applied" + " to existing id")
    default void shouldReturnMergedEntityWhenPatchAppliedToExistingId() {

        // Arrange
        final E persisted = createAndPersistEntity();
        final I id = persisted.getId();
        assertThat(id).isNotNull();

        // Act
        final E merged = getServicePatchById().applyPatchById(id, buildPatch(), buildPatchApplier());

        // Assert
        assertThat(merged).isNotNull();
        assertPatchApplied(merged);
    }

    @Test
    @DisplayName("Should throw NotFoundException when patching" + " non-existent id")
    default void shouldThrowNotFoundExceptionWhenPatchingNonExistentId() {

        // Arrange
        final I id = getNonExistentId();
        final Patch patch = buildPatch();
        final PatchApplier<E> applier = buildPatchApplier();

        // Act / Assert
        assertThatThrownBy(() -> getServicePatchById().applyPatchById(id, patch, applier))
            .isInstanceOf(NotFoundException.class);
    }
}
