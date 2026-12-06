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

package dev.daymor.ultimanexus.jvm.adapter.output.bulk;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the body-driven bulk output adapters
 * {@link OutputAdapterSaveAll}, {@link OutputAdapterUpdateAll},
 * {@link OutputAdapterPatchAll}, and {@link OutputAdapterDeleteAllById}:
 * each must run the model list through its input pipeline, call
 * the data-source batch operation, and run the result back
 * through its output pipeline.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OutputAdapterBulkTest {

    /** Sample entity name. */
    private static final String NAME = "Acme";

    @Test
    void shouldRunSaveAllThroughItsPipelinesAndDataSource() {

        final AtomicReference<List<TestIdentifiable<UUID>>> capturedSources = new AtomicReference<>();
        final UUID assignedId = UUID.randomUUID();
        final OutputAdapterSaveAll<TestIdentifiable<UUID>, TestIdentifiable<UUID>> adapter
            = new OutputAdapterSaveAll<>() {

                @Override
                public List<TestIdentifiable<UUID>> saveSourceAll(final List<TestIdentifiable<UUID>> sources) {

                    capturedSources.set(sources);
                    final List<TestIdentifiable<UUID>> persisted = new ArrayList<>(sources.size());

                    for (final TestIdentifiable<UUID> source: sources) {

                        persisted.add(new TestIdentifiable<>(assignedId, source.name()));
                    }
                    return persisted;
                }

                @Override
                public
                    Adaptable<List<? extends TestIdentifiable<UUID>>, List<TestIdentifiable<UUID>>,
                        List<TestIdentifiable<UUID>>>
                    saveAllInputAdapters() {

                    return Adaptable.from(ArrayList::new);
                }

                @Override
                public
                    Adaptable<List<TestIdentifiable<UUID>>, List<TestIdentifiable<UUID>>, List<TestIdentifiable<UUID>>>
                    saveAllOutputAdapters() {

                    return Adaptable.identity();
                }
            };

        final List<TestIdentifiable<UUID>> result = adapter.saveAll(List.of(new TestIdentifiable<>(null, NAME)));

        assertThat(capturedSources.get()).singleElement().satisfies(s -> assertThat(s.name()).isEqualTo(NAME));
        assertThat(result).singleElement().satisfies(r -> assertThat(r.getId()).isEqualTo(assignedId));
    }

    @Test
    void shouldRunUpdateAllThroughItsPipelinesAndDataSource() {

        final AtomicReference<List<TestIdentifiable<UUID>>> capturedSources = new AtomicReference<>();
        final UUID id = UUID.randomUUID();
        final OutputAdapterUpdateAll<UUID, UUID, TestIdentifiable<UUID>, TestIdentifiable<UUID>> adapter
            = new OutputAdapterUpdateAll<>() {

                @Override
                public List<TestIdentifiable<UUID>> updateSourceAll(final List<TestIdentifiable<UUID>> sources) {

                    capturedSources.set(sources);
                    return sources;
                }

                @Override
                public
                    Adaptable<List<? extends TestIdentifiable<UUID>>, List<TestIdentifiable<UUID>>,
                        List<TestIdentifiable<UUID>>>
                    updateAllInputAdapters() {

                    return Adaptable.from(ArrayList::new);
                }

                @Override
                public
                    Adaptable<List<TestIdentifiable<UUID>>, List<TestIdentifiable<UUID>>, List<TestIdentifiable<UUID>>>
                    updateAllOutputAdapters() {

                    return Adaptable.identity();
                }
            };

        final List<TestIdentifiable<UUID>> result = adapter.updateAll(List.of(new TestIdentifiable<>(id, NAME)));

        assertThat(capturedSources.get()).singleElement().satisfies(s -> assertThat(s.getId()).isEqualTo(id));
        assertThat(result).singleElement().satisfies(r -> assertThat(r.getId()).isEqualTo(id));
    }

    @Test
    void shouldRunPatchAllThroughItsPipelinesAndDataSource() {

        final AtomicReference<List<TestIdentifiable<UUID>>> capturedSources = new AtomicReference<>();
        final UUID id = UUID.randomUUID();
        final OutputAdapterPatchAll<UUID, UUID, TestIdentifiable<UUID>, TestIdentifiable<UUID>> adapter
            = new OutputAdapterPatchAll<>() {

                @Override
                public List<TestIdentifiable<UUID>> patchSourceAll(final List<TestIdentifiable<UUID>> sources) {

                    capturedSources.set(sources);
                    return sources;
                }

                @Override
                public
                    Adaptable<List<? extends TestIdentifiable<UUID>>, List<TestIdentifiable<UUID>>,
                        List<TestIdentifiable<UUID>>>
                    patchAllInputAdapters() {

                    return Adaptable.from(ArrayList::new);
                }

                @Override
                public
                    Adaptable<List<TestIdentifiable<UUID>>, List<TestIdentifiable<UUID>>, List<TestIdentifiable<UUID>>>
                    patchAllOutputAdapters() {

                    return Adaptable.identity();
                }
            };

        final List<TestIdentifiable<UUID>> result = adapter.patchAll(List.of(new TestIdentifiable<>(id, NAME)));

        assertThat(capturedSources.get()).singleElement().satisfies(s -> assertThat(s.getId()).isEqualTo(id));
        assertThat(result).singleElement().satisfies(r -> assertThat(r.getId()).isEqualTo(id));
    }

    @Test
    void shouldRunDeleteAllByIdThroughItsPipelinesAndDataSource() {

        final AtomicReference<List<UUID>> capturedIds = new AtomicReference<>();
        final UUID idA = UUID.randomUUID();
        final UUID idB = UUID.randomUUID();
        final OutputAdapterDeleteAllById<UUID, UUID> adapter = new OutputAdapterDeleteAllById<>() {

            @Override
            public Void deleteSourceAllById(final List<UUID> ids) {

                capturedIds.set(ids);
                return null;
            }

            @Override
            public Adaptable<List<UUID>, List<UUID>, Void> deleteAllByIdInputAdapters() {

                return Adaptable.from(ArrayList::new);
            }

            @Override
            public Adaptable<Void, Void, Void> deleteAllByIdOutputAdapters() {

                return Adaptable.identity();
            }
        };

        adapter.deleteAllById(List.of(idA, idB));

        assertThat(capturedIds.get()).containsExactly(idA, idB);
    }
}
