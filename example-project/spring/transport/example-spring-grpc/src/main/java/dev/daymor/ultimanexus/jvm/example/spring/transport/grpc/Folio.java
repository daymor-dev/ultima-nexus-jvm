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

package dev.daymor.ultimanexus.jvm.example.spring.transport.grpc;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;
import dev.daymor.ultimanexus.jvm.annotation.ExposeGrpc;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;

/**
 * A folio named by two properties together, over gRPC.
 *
 * <p>
 * Both {@code region} and {@code serial} carry {@code @BusinessKey}, so the pair is one natural identifier:
 * {@code GetFolioByBusinessKey} takes one request field per property and answers the folio holding that pair, and the
 * pair, not either half, is unique. An unset field is {@code INVALID_ARGUMENT} naming it.
 * </p>
 *
 * {@snippet :
 *
 * GetFolioByBusinessKeyRequest lookup = GetFolioByBusinessKeyRequest.newBuilder().setRegion("EU").setSerial(7).build();
 * }
 *
 * @param  id     the identifier, assigned on save.
 * @param  region the region the folio belongs to.
 * @param  serial the folio's serial number within its region.
 * @param  title  the folio's title.
 * @author        Malcolm Rozé
 * @see           Docket
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@ExposeGrpc
@GenerateTests
public record Folio(@Nullable UUID id, @BusinessKey String region, @BusinessKey Integer serial, String title) {}
