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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Aggregatable;
import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.Groupable;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;

/**
 * A play event, the example of an append-only entity written from a device and never read back.
 *
 * <p>
 * {@code queueOnly = true} makes the generated offline repository hold only the durable write queue and its push:
 * no pull of the whole history, no local store, no screens. {@link Bulk} with {@code SAVE_ALL} gives the generated
 * client {@code saveAll}, which the repository sends runs of queued events through, so hundreds of queued plays cost a
 * few requests.
 * </p>
 *
 * <p>
 * The history is read back as totals rather than rows: {@code @Queryable(aggregate = true)} serves
 * {@code GET /play-events/aggregate}, and the generated multiplatform client's {@code aggregate} counts the plays and
 * takes the latest {@code playedAt} per {@link Groupable} track, typed by the {@link Aggregatable} and
 * {@link Groupable}
 * fields, in one request.
 * </p>
 *
 * {@snippet :
 *
 * PlayEvent event = new PlayEvent(null, "so-what", 1_760_000_000_000L);
 * }
 *
 * @param  id       the identifier, server-allocated on create.
 * @param  track    the track that was played.
 * @param  playedAt when it was played, in epoch milliseconds.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateStack
@GenerateClient(service = "play-event")
@GenerateFrontend(backends = "compose", offline = true, queueOnly = true)
@Bulk(operations = BulkOperation.SAVE_ALL)
@Queryable(aggregate = true)
public record PlayEvent(@Nullable UUID id, @Groupable @NotBlank String track, @Aggregatable @Nullable Long playedAt) {

}
