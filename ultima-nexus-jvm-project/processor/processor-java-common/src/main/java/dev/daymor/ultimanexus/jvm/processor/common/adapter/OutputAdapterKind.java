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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

/**
 * A driven (output) adapter that fulfils an output port the
 * application core depends on.
 *
 * <p>
 * The core's use cases persist and load through output ports
 * ({@code OutputPortSave}, {@code OutputPortFindById}, …) that are
 * transport- and storage-neutral. Persistence is therefore just one
 * output adapter among peers: a JPA repository fulfils the ports today,
 * but a message producer could fulfil them instead, giving a core with
 * no database at all. This enum names the output adapters the generator
 * can emit. The set chosen for an entity is carried by
 * {@link AdapterPlan}; when none is named explicitly, {@link #JPA} is
 * the applied default.
 * </p>
 *
 * {@snippet :
 *
 * if (adapterPlan.outputs().contains(OutputAdapterKind.JPA)) {
 *
 *     // emit the JPA repository + its persistence output adapter
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AdapterPlan
 * @see    InputAdapterKind
 * @since  0.9.0
 */
public enum OutputAdapterKind {

    /**
     * A JPA repository fulfilling the persistence output ports. The
     * applied default when an entity names no output adapter.
     */
    JPA,

    /**
     * A jOOQ adapter fulfilling the persistence output ports over the
     * database-derived {@code Tables.*} classes, selected by
     * {@code @PersistJooq}. Like {@link #JPA} it is a relational store,
     * so it keeps the full CRUD surface; the generator emits a thin
     * adapter written against jOOQ's type-safe DSL instead of a Spring
     * Data repository, proving the persistence ports are not
     * JPA-shaped.
     */
    JOOQ,

    /**
     * A Spring Data JDBC adapter fulfilling the persistence output ports
     * over {@code JdbcAggregateTemplate}, selected by
     * {@code @PersistJdbc}. Like {@link #JPA} and {@link #JOOQ} it is a
     * blocking relational store keeping the full CRUD surface, but it maps
     * rows directly with no ORM — no lazy loading, no dirty checking, and
     * no persistence context — making it the blocking twin of {@link
     * #R2DBC}, which reads the same relational mapping non-blockingly.
     */
    JDBC,

    /**
     * A message producer fulfilling the output ports, for a core that
     * emits rather than persists, selected by
     * {@code @ExposeMessaging(direction = "OUTBOUND" | "BOTH")}. The
     * generator emits an output adapter that publishes a domain event for
     * each write instead of persisting it, giving a core with no database.
     */
    MESSAGING,

    /**
     * An HTTP client fulfilling the write output ports, for a core that
     * calls a downstream service rather than persisting, selected by
     * {@code @CallHttp(service = "…")}. The generator emits an output
     * adapter that sends each write to the service through the neutral
     * {@code HttpClientPort} instead of persisting it, giving a core with
     * no database.
     */
    HTTP,

    /**
     * A reactive R2DBC adapter fulfilling the persistence output ports
     * non-blockingly, selected by {@code @PersistR2dbc}. Like {@link #JPA}
     * and {@link #JOOQ} it is a relational store keeping the full CRUD
     * surface, but the generated adapter returns {@link
     * java.util.concurrent.Flow.Publisher} results over Spring Data R2DBC,
     * so the persistence path never blocks the event loop.
     */
    R2DBC,

    /**
     * A reactive HTTP client fulfilling the write output ports
     * non-blockingly, selected by {@code @CallHttpReactive(service = "…")}.
     * The generated adapter sends each write through the neutral
     * {@code HttpClientPort} over a reactive client, returning {@link
     * java.util.concurrent.Flow.Publisher} results, so a reactive stack's
     * downstream calls stay off the blocking path.
     */
    HTTP_REACTIVE,

    /**
     * A reactive message producer fulfilling the output ports
     * non-blockingly, selected by
     * {@code @ExposeReactiveMessaging(direction = "OUTBOUND" | "BOTH")}.
     * The generated adapter publishes each write through a reactive
     * stream binding, returning {@link
     * java.util.concurrent.Flow.Publisher} results, giving a reactive core
     * with no database.
     */
    MESSAGING_REACTIVE,

    /**
     * An AI model fulfilling the write path, selected by
     * {@code @CallAi(model = "…")}. Unlike the other output adapters it is
     * not an exclusive store replacement: alone it is the entity's only
     * output and the write surface is the model call (store-free, like
     * {@link #HTTP}); together with a relational store ({@link #JPA},
     * {@link #JOOQ}, {@link #R2DBC}) it layers onto the persistence write
     * path as an enrichment, calling the model through the neutral AI ports
     * and persisting the result. The store-free versus store-keeping mode is
     * decided by whether a relational store is also present.
     */
    AI,

    /**
     * A notification sender fulfilling the write path, selected by
     * {@code @SendNotification(channels = …)}. Like {@link #AI} it is not
     * an exclusive store replacement: alone it is the entity's only output
     * and the write surface is the send (store-free, like {@link #HTTP});
     * together with a relational store it layers onto the persistence write
     * path as an after-commit side effect, so a notification never fires for
     * a write that rolled back. The send goes through the channel-neutral
     * {@code NotificationPort}, with mail, SMS, push, chat, and webhook as
     * pluggable channel backends.
     */
    NOTIFICATION
}
