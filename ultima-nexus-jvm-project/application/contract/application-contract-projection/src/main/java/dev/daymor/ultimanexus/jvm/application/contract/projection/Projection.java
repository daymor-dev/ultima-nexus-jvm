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

package dev.daymor.ultimanexus.jvm.application.contract.projection;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Type marker for a read-only projection over a source entity.
 *
 * <p>
 * A <em>projection</em> is a narrow, immutable view of an
 * entity — a subset of its scalar leaves, optionally including a
 * leaf reached one hop into a singular ({@code *ToOne})
 * relationship. Projection types are user-written {@code record}s;
 * the framework reads their canonical-constructor component names
 * at compile time and emits a matching query that selects exactly
 * those columns, so a projection request never over-fetches.
 * </p>
 *
 * <p>
 * {@code Projection} carries no behaviour. It exists only so that
 * the generated read stack — input ports, output ports, adapters,
 * repositories, services and controllers — can state
 * {@code P extends Projection<M>}, binding a projection type to
 * the entity it views. The {@code S} type parameter names that
 * entity (the generated {@code {Entity}Entity} type, which itself
 * implements {@link Identifiable}); it is not the user's source
 * record.
 * </p>
 *
 * <p>
 * Records are required over interface-based projections: an
 * interface projection forces the persistence layer to build a
 * reflection-backed proxy per row, whereas a record projection is
 * instantiated directly by a JPQL constructor expression. The
 * annotation processor rejects any non-record projection type at
 * compile time.
 * </p>
 *
 * {@snippet :
 * public record CompanySummary(UUID id, String name) implements Projection<CompanyEntity> {}
 * }
 *
 * @param  <S> The source entity type this projection views.
 * @author     Malcolm Rozé
 * @see        Identifiable
 * @since      0.9.0
 */
public interface Projection<S extends Identifiable<?>> {

    // Pure type marker — no members by design.
}
