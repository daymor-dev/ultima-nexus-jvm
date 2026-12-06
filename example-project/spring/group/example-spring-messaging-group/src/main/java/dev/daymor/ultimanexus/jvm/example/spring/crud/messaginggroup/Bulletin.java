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

package dev.daymor.ultimanexus.jvm.example.spring.crud.messaginggroup;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;

/**
 * Bulletin entity composing bulk and events over the message transport.
 *
 * <p>
 * {@link ExposeMessaging} routes the write surface over Spring Cloud Stream in
 * place of REST while the entity keeps its default JPA persistence;
 * {@link Bulk} adds the body-driven {@code saveAll} / {@code deleteAllById}
 * commands, which a message-driven entity receives as batch messages because it
 * persists; and {@link Events} publishes a domain event after each committed
 * write. The three compose on one entity: a single or bulk command arrives as a
 * message, persists, and publishes its events. The generated messaging
 * functional test drives the write lifecycle, the bulk batch and the
 * after-commit events through the in-memory test binder against the real
 * table.
 * </p>
 *
 * {@snippet :
 *
 * Bulletin bulletin = new Bulletin(null, "service-window-change");
 * }
 *
 * @param  id    The unique identifier.
 * @param  topic The bulletin topic carried in the message payload.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.UPDATE_BY_ID,
    CrudOperation.DELETE_BY_ID
})
@Bulk(operations = {
    BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID
})
@Events(async = true)
@ExposeMessaging(destination = "bulletin")
@GenerateTests
public record Bulletin(@Nullable UUID id, String topic) {

}
