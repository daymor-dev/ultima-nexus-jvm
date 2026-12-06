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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SourceCrudSurfaceReader}, the single source of truth both
 * the application processor and the test processor consult so a generated test
 * suite mirrors the surface the generated application really exposes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceCrudSurfaceReaderTest {

    /** An entity requesting the full CRUD surface. */
    private static final CrudOperationSet FULL_SURFACE = CrudOperationSet.all();

    /** An immutable persistence config. */
    private static final PersistenceConfig IMMUTABLE
        = new PersistenceConfig(true, false, false, List.of(), List.of(), false);

    private static AdapterPlan plan(final OutputAdapterKind output) {

        return new AdapterPlan(Set.of(InputAdapterKind.REST), Set.of(output));
    }

    @Nested
    class StoreFreeOutput {

        @Test
        void shouldKeepEveryOperationWhenTheStoreIsRelational() {

            final CrudOperationSet surface
                = SourceCrudSurfaceReader.resolve(FULL_SURFACE, plan(OutputAdapterKind.JPA), PersistenceConfig.EMPTY);

            assertThat(surface.hasFindById()).isTrue();
            assertThat(surface.hasSave()).isTrue();
        }

        @Test
        void shouldNarrowToWriteOperationsWhenAiReplacesTheStore() {

            final CrudOperationSet surface
                = SourceCrudSurfaceReader.resolve(FULL_SURFACE, plan(OutputAdapterKind.AI), PersistenceConfig.EMPTY);

            assertThat(surface.hasSave()).isTrue();
            assertThat(surface.hasFindById()).isFalse();
            assertThat(surface.hasFindAll()).isFalse();
            assertThat(surface.hasExistsById()).isFalse();
        }

        @Test
        void shouldNarrowToWriteOperationsWhenAnHttpServiceReplacesTheStore() {

            final CrudOperationSet surface
                = SourceCrudSurfaceReader.resolve(FULL_SURFACE, plan(OutputAdapterKind.HTTP), PersistenceConfig.EMPTY);

            assertThat(surface.hasSave()).isTrue();
            assertThat(surface.hasFindById()).isFalse();
        }

        @Test
        void shouldNarrowToWriteOperationsWhenMessagingReplacesTheStore() {

            final CrudOperationSet surface = SourceCrudSurfaceReader.resolve(FULL_SURFACE,
                plan(OutputAdapterKind.MESSAGING), PersistenceConfig.EMPTY);

            assertThat(surface.hasSave()).isTrue();
            assertThat(surface.hasFindAll()).isFalse();
        }
    }

    @Nested
    class Immutability {

        @Test
        void shouldNarrowToReadOperationsWhenTheEntityIsImmutable() {

            final CrudOperationSet surface
                = SourceCrudSurfaceReader.resolve(FULL_SURFACE, plan(OutputAdapterKind.JPA), IMMUTABLE);

            assertThat(surface.hasFindById()).isTrue();
            assertThat(surface.hasSave()).isFalse();
            assertThat(surface.hasUpdateById()).isFalse();
            assertThat(surface.hasDeleteById()).isFalse();
        }

        @Test
        void shouldLeaveNoOperationWhenAnImmutableEntityIsAlsoStoreFree() {

            final CrudOperationSet surface
                = SourceCrudSurfaceReader.resolve(FULL_SURFACE, plan(OutputAdapterKind.AI), IMMUTABLE);

            assertThat(surface.hasAnyWriteOp()).isFalse();
            assertThat(surface.hasFindById()).isFalse();
        }
    }
}
