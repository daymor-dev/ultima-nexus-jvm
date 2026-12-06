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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Keeps a queryable audit trail of an entity — who changed what, and
 * when.
 *
 * <p>
 * The framework's auditing fields already stamp an entity with its
 * creator and last modifier, but a stamp only describes the entity's
 * <em>current</em> state: it cannot answer what a field held last
 * Tuesday, or who changed it since. {@code @History} adds that missing
 * record. Every committed create, update, and delete appends one
 * revision, and the trail is exposed for reading at
 * {@code GET /entities/{id}/history} (paginated, newest first) with a
 * single past revision at {@code GET /entities/{id}/history/{revision}}.
 * </p>
 *
 * <p>
 * An entity read and replaced by identifier over REST can also be put
 * back to a recorded revision at
 * {@code POST /entities/{id}/history/{revision}/restore}: an ordinary
 * replace of the entity, validated, version-checked and recorded as a new
 * revision, which a caller may run only with both a write role of the
 * entity and a role that reads the trail.
 * </p>
 *
 * <p>
 * A revision is appended only after the originating transaction commits,
 * so a write that later rolls back leaves nothing behind — the trail
 * records what happened, never what was merely attempted. The trail is
 * append-only by construction: there is no generated endpoint or port
 * operation that rewrites or removes a recorded revision, and a restore
 * appends one more.
 * </p>
 *
 * <p>
 * On an entity declaring {@link OwnedBy} the trail is scoped by the same ownership as the entity: a
 * caller reads the history of a row only if the entity's own read by identifier returns that row for them,
 * so an owner and whoever the row was granted to read it, and nobody else. The history of a row nobody can
 * read any more, a deleted one included, is not served over HTTP.
 * </p>
 *
 * <p>
 * Recording is expressed against a vendor-neutral port, so an audited
 * entity keeps its trail on whichever persistence backend it uses — the
 * JPA, jOOQ, and R2DBC stores are peers. It composes with the rest of the
 * stack: a {@code @TenantScoped} entity keeps each tenant's trail
 * separate, and a field hidden or masked by {@link RestrictedField} is
 * hidden or masked in its recorded revisions too, so history cannot be
 * used to read around a field restriction.
 * </p>
 *
 * {@snippet :
 * // A full audit trail at GET /orders/{id}/history
 * @GenerateStack
 * @History
 * @PersistJpa
 * public record Order(@Nullable UUID id, String reference) {}
 * }
 *
 * {@snippet :
 * // A wide entity edited a field at a time — record only what changed.
 * @GenerateStack
 * @History(strategy = HistoryStrategy.DIFF)
 * @PersistJpa
 * public record Contract(@Nullable UUID id, String reference, String terms, String counterparty) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateStack
 * @see    HistoryStrategy
 * @see    OwnedBy
 * @see    RestrictedField
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface History {

    /**
     * How much of the entity each recorded revision keeps.
     *
     * <p>
     * Defaults to {@link HistoryStrategy#SNAPSHOT} — the entity's full
     * state at every revision, so reading a past version is a single row
     * read. Choose {@link HistoryStrategy#DIFF} for a wide entity edited
     * a field at a time, where storing only the changed fields is
     * markedly more compact.
     * </p>
     *
     * @return the recording strategy
     */
    HistoryStrategy strategy() default HistoryStrategy.SNAPSHOT;

    /**
     * Whether the generated read endpoints are exposed.
     *
     * <p>
     * Defaults to {@code true}. Setting it to {@code false} keeps
     * recording the trail but publishes no HTTP surface for it — the
     * shape for a compliance trail that must exist for later inspection
     * without being readable by the application's own API clients. The
     * trail remains reachable in-process through the history port.
     * </p>
     *
     * @return {@code true} to expose the read endpoints
     */
    boolean exposed() default true;

    /**
     * The roles that may read the trail.
     *
     * <p>
     * Empty (the default) leaves the trail under the entity's own read roles, so anyone who may read an
     * entity may read how it was edited. A trail often holds more than the entity shows: who edited it, and
     * what an earlier revision held. Naming roles here restricts the history routes to them while the
     * entity's own reads keep their roles. The rule is installed by the same security filter chain as the
     * entity's role matrix, on the blocking and the reactive stack alike, and a caller without one of the
     * roles receives {@code 403}.
     * </p>
     *
     * {@snippet :
     * // Listeners read the albums; only an administrator reads how they were edited.
     * @GenerateStack
     * @Secured(readRoles = "LISTENER", writeRoles = "ADMIN")
     * @History(readRoles = "ADMIN")
     * @PersistJpa
     * public record Album(@Nullable UUID id, String title) {}
     * }
     *
     * @return the roles that may read the trail, or none to follow the entity's read roles
     */
    String[] readRoles() default {};
}
