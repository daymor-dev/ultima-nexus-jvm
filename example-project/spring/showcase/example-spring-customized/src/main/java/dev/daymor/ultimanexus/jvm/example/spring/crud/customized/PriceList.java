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

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record whose persistence stack is split into a CQRS read
 * model and write model.
 *
 * <p>
 * {@link Queryable#cqrs()} makes the generator emit a read-only
 * {@code PriceListReadRepository} / {@code PriceListReadOutputPort} carrying
 * the query operations and a write-only {@code PriceListWriteRepository} /
 * {@code PriceListWriteOutputPort} carrying the command operations. The
 * generated {@code PriceListService} injects both ports — queries flow
 * through the read model and commands through the write model. Both
 * target the same database, so a read always observes a committed write.
 * </p>
 *
 * {@snippet :
 *
 * PriceList priceList = PriceList.builder().name("Spring priceList").build();
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The priceList name (non-nullable).
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Queryable(cqrs = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record PriceList(@Nullable UUID id, String name) {}
