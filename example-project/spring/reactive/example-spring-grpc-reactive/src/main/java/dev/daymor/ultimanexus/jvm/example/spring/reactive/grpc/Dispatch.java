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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.grpc;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeGrpc;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Secured;

/**
 * A dispatch served over gRPC from a reactive stack.
 *
 * <p>
 * {@code @ExposeGrpc} paired with {@code @PersistR2dbc} publishes exactly
 * the same {@code .proto} a blocking entity would — the wire contract does
 * not change with the persistence backend, so a client cannot tell the two
 * apart.
 * </p>
 *
 * <p>
 * What differs is the generated procedure body: a reactive service answers
 * with a publisher rather than a value, so each procedure hands that
 * publisher to the framework's pump, which drains it onto the response
 * observer under the caller's own demand instead of buffering it.
 * </p>
 *
 * <p>
 * Security does not differ either: dispatchers and drivers may read
 * dispatches and only dispatchers may write them, enforced per procedure
 * by the same interceptor that guards a blocking service, before the
 * reactive pipeline is ever assembled.
 * </p>
 *
 * <p>
 * Nor does the DTO topology: the dispatch declares separate request and
 * response records, and each procedure converts its messages through them
 * and the generated mappers, exactly as the reactive REST controller does,
 * before the reactive use case receives the entity it works on.
 * </p>
 *
 * {@snippet :
 *
 * Dispatch dispatch = Dispatch.builder().route("RTE-1").build();
 * }
 *
 * @param  id    the identifier, assigned on save.
 * @param  route the route the dispatch travels.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.SPLIT)
@GenerateStack
@PersistR2dbc
@ExposeGrpc
@Secured(readRoles = {
    "DISPATCHER", "DRIVER"
}, writeRoles = "DISPATCHER")
@GenerateTests
public record Dispatch(@Nullable UUID id, String route) {}
