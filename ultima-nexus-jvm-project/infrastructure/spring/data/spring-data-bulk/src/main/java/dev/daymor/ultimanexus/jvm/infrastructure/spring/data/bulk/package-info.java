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
 * Spring Data repository fragments backing the body-driven bulk
 * write batch primitives.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.bulk.RepositorySaveAll},
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.bulk.RepositoryUpdateAll},
 * and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.bulk.RepositoryPatchAll}
 * implement their
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.bulk}
 * counterpart by delegating to Spring Data's batch
 * {@code saveAll(Iterable)} (which honours the JDBC batch size
 * configured by the framework's JPA-batching defaults), and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.bulk.RepositoryDeleteAllById}
 * delegates to {@code deleteAllByIdInBatch} — falling back to a
 * {@code findAllById + deleteAll} loop when the entity has
 * cascading children, orphan removal, or lifecycle callbacks that
 * a single {@code DELETE ... WHERE id IN (...)} statement would
 * bypass.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.bulk;

import org.jspecify.annotations.NullMarked;
