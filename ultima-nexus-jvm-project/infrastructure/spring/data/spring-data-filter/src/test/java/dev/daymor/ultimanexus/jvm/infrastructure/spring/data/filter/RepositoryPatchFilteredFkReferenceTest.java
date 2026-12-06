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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.criteria.CriteriaBuilder;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.jpa.EntityManagerHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergeDtoPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.patch.ScalarAssignment;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * Unit tests asserting that a flat assignment list containing an
 * {@link dev.daymor.ultimanexus.jvm.application.contract.patch.AssignmentKind#FK_REFERENCE}
 * entry diverts {@link RepositoryPatchFiltered#patchAllFiltered} away
 * from the single-statement {@code CriteriaUpdate} path and into
 * the load-and-apply fallback.
 *
 * <p>
 * The repository's {@code isAllScalarOrEmbedded} guard ensures that
 * a managed-reference assignment never short-circuits to a bulk
 * {@code UPDATE} statement — that path has no way to set a managed
 * reference. We assert the divert by stubbing the entity-manager's
 * criteria-query allocation to throw a sentinel and verifying the
 * sentinel surfaces (proving the load path ran) while
 * {@link CriteriaBuilder#createCriteriaUpdate} stayed untouched
 * (proving the single-statement path was skipped). The static
 * {@link FilteredWriteExecutorHolder} field is wired and torn down
 * via reflection so the test owns the singleton state.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// Reflective field access is the intended technique for resetting the static holder between tests.
@SuppressWarnings("PMD.AvoidAccessibilityAlteration")
@ExtendWith(MockitoExtension.class)
class RepositoryPatchFilteredFkReferenceTest {

    /** Static holder field on {@link FilteredWriteExecutorHolder}. */
    private static final String FACTORIES_FIELD = "FACTORIES";

    /** FK-association attribute name carried in the FK_REFERENCE assignment. */
    private static final String CATEGORY_FIELD = "category";

    /** Sentinel marker thrown by the stubbed criteria-query allocation to prove the load path ran. */
    private static final String LOAD_PATH_SENTINEL = "REACHED_LOAD_PATH";

    /** Default bulk limits with no row bound — drives the unbounded branch in the repository fragment. */
    private static final BulkLimits UNBOUNDED_LIMITS = BulkLimits.of(10, 100, Map.of(), BulkSafety.OFF);

    /** Mock entity manager passed to the work function from {@link FilteredWriteExecutorHolder#execute}. */
    @Mock
    private EntityManager entityManager;

    /** Mock criteria builder returned by {@code entityManager.getCriteriaBuilder()}. */
    @Mock
    private CriteriaBuilder builder;

    /** Mock factory the bridge resolves the sentinel entity manager from. */
    @Mock
    private EntityManagerFactory entityManagerFactory;

    /** Factories registered before each test, restored after. */
    private final Collection<EntityManagerFactory> saved = new ArrayList<>();

    @BeforeEach
    void wireSentinelFactory() throws ReflectiveOperationException {

        final Collection<EntityManagerFactory> registry = registry();
        saved.addAll(registry);
        registry.clear();
        FilteredWriteExecutorHolder.register(entityManagerFactory);
        TransactionSynchronizationManager.bindResource(entityManagerFactory, new EntityManagerHolder(entityManager));
    }

    @AfterEach
    void restoreRegistry() throws ReflectiveOperationException {

        TransactionSynchronizationManager.unbindResource(entityManagerFactory);
        final Collection<EntityManagerFactory> registry = registry();
        registry.clear();
        registry.addAll(saved);
    }

    @Test
    void shouldDivertToLoadAndApplyWhenAssignmentListCarriesFkReference() {

        // Arrange
        given(entityManager.getCriteriaBuilder()).willReturn(builder);
        given(builder.createQuery(SampleEntity.class)).willThrow(new IllegalStateException(LOAD_PATH_SENTINEL));
        final SampleRepository repository = new SampleRepository(new SingleFkApplier());
        final Patch patch = MergeDtoPatch.of("ignored-partial");

        // Act / Assert
        assertThatThrownBy(() -> repository.patchAllFiltered(patch, FilterRequest.empty(), UNBOUNDED_LIMITS))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(LOAD_PATH_SENTINEL);
        then(builder).should(never()).createCriteriaUpdate(any());
    }

    @SuppressWarnings("unchecked")
    private static Collection<EntityManagerFactory> registry() throws ReflectiveOperationException {

        final Field field = FilteredWriteExecutorHolder.class.getDeclaredField(FACTORIES_FIELD);
        field.setAccessible(true);
        return (Collection<EntityManagerFactory>) field.get(null);
    }

    /** Sample entity used only as the target {@code Class<?>} literal. */
    private static final class SampleEntity implements Identifiable<UUID> {

        private static final long serialVersionUID = 1L;

        @Override
        public @Nullable UUID getId() {

            return null;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return 0;
        }

        @Override
        public boolean equals(final Object other) {

            return this == other;
        }

        @Override
        public int hashCode() {

            return System.identityHashCode(this);
        }
    }

    /** Applier whose {@code asScalarAssignments} reports a single FK_REFERENCE assignment. */
    private static final class SingleFkApplier implements PatchApplier<SampleEntity> {

        @Override
        public <P> SampleEntity applyMergeDto(final SampleEntity target, final P partial) {

            return target;
        }

        @Override
        public SampleEntity applyMergePatch(final SampleEntity target, final MergePatch patch) {

            return target;
        }

        @Override
        public SampleEntity applyJsonPatch(final SampleEntity target, final JsonPatch patch) {

            return target;
        }

        @Override
        public Optional<List<ScalarAssignment>> asScalarAssignments(final Patch patch) {

            return Optional.of(List.of(ScalarAssignment.fkReference(CATEGORY_FIELD, UUID.randomUUID())));
        }
    }

    /** Concrete fragment passing a fixed applier through the explicit-applier overload. */
    private static final class SampleRepository implements RepositoryPatchFiltered<UUID, SampleEntity> {

        /** Patch applier the repository fragment delegates row patching to. */
        private final PatchApplier<SampleEntity> applier;

        SampleRepository(final PatchApplier<SampleEntity> applier) {

            this.applier = Objects.requireNonNull(applier, "applier");
        }

        @Override
        public Class<SampleEntity> entityClass() {

            return SampleEntity.class;
        }

        @Override
        public PatchApplier<SampleEntity> patchApplier() {

            return applier;
        }
    }
}
