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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Action;
import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveMessaging;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;

/**
 * Domain record persisted reactively through the R2DBC output adapter and
 * driven by a reactive, non-blocking message surface instead of HTTP.
 *
 * <p>
 * {@link ExposeReactiveMessaging} (with no {@code @ExposeReactiveRest})
 * makes the framework generate reactive Spring Cloud Stream
 * {@code Function<Flux<Message>, Mono<Void>>} consumers rather than a
 * controller, so a broker message drives the write end to end over the
 * entity's reactive ports — the message-driven peer of
 * {@code @ExposeReactiveRest}. {@link PersistR2dbc} keeps the persistence
 * non-blocking, so the inbound event loop never makes a blocking call.
 * </p>
 *
 * <p>
 * Its business actions travel the same way: {@code rename} and {@code open} are not read-only, so each is bound to
 * a reactive function ({@code telemetryRename}, {@code telemetryOpen}) that rebuilds the action's command from the
 * message and runs the action's reactive use case, with no controller.
 * </p>
 *
 * <p>
 * The merge patch and the {@link Bulk} operations travel the same way: {@code telemetryPatch} merges a partial body
 * into one row, and {@code telemetrySaveAll}, {@code telemetryUpdateAll} and {@code telemetryDeleteAll} write a batch
 * carried as a JSON array, under the same limits and delivery semantic as the REST bulk surface. A soft-delete restore
 * has no reactive peer, because the reactive stack has no soft delete.
 * </p>
 *
 * <p>
 * {@link Events} publishes each lifecycle change after commit, and the functional tests are generated: the write
 * suite proves a save, an update and a delete message each land in the table, the events suite proves each publishes
 * its event after commit, the action suite proves {@code rename} persists, the patch suite proves a patch changes the
 * row, and the bulk suites prove a batch is saved, replaced and deleted - all over the message transport.
 * </p>
 *
 * {@snippet :
 *
 * Telemetry telemetry = Telemetry.builder().metric("cpu").build();
 * }
 *
 * @param  id     The unique identifier.
 * @param  metric The metric name (non-nullable).
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveMessaging
@PersistR2dbc
@Bulk(operations = {
    BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.DELETE_ALL_BY_ID
})
@Events
@GenerateTests(unit = false, integration = false, dataBuilder = false)
public record Telemetry(@Nullable UUID id, String metric) {

    /**
     * Renames the metric — a self-mutation returning a copy under the new name.
     *
     * @param  newMetric The replacement metric name.
     * @return           A telemetry record carrying {@code newMetric}.
     */
    @Action
    public Telemetry rename(final String newMetric) {

        return new Telemetry(id, newMetric);
    }

    /**
     * Starts recording a metric — a static factory that creates the row.
     *
     * @param  name The metric to record.
     * @return      A new telemetry record for {@code name}.
     */
    @Action
    public static Telemetry open(final String name) {

        return new Telemetry(null, name);
    }
}
