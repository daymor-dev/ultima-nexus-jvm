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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Body-driven bulk record whose batch writes are driven by inbound broker
 * messages.
 *
 * <p>
 * {@code @Bulk(operations = { SAVE_ALL, DELETE_ALL_BY_ID })} enables the
 * body-driven bulk surface, and {@link ExposeMessaging} routes it over
 * messaging: the generated {@code ManifestMessageConsumers} configuration
 * carries a {@code manifestSaveAll} and a {@code manifestDeleteAll}
 * consumer that each drive the same bulk use case a REST
 * {@code POST /manifests/bulk} would. The default
 * {@code bulkDelivery = ATOMIC} runs each batch all-or-nothing, so a batch
 * with a failing item rolls back and the message is dead-lettered;
 * persistence stays the default JPA output, so the messages drive real
 * batch database writes with no HTTP surface.
 * </p>
 *
 * {@snippet :
 *
 * Manifest manifest = Manifest.builder().code("M-1").build();
 * }
 *
 * @param  id   The unique identifier.
 * @param  code The manifest code.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Bulk(operations = {
    BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID
})
@ExposeMessaging(destination = "manifest")
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record Manifest(@Nullable UUID id, String code) {

}
