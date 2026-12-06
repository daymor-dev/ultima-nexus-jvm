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

package dev.daymor.ultimanexus.jvm.example.spring.crud.cli;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;
import dev.daymor.ultimanexus.jvm.annotation.ExposeCli;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;

/**
 * Consignment entity showcasing the lookup by business key from the command line.
 *
 * <p>
 * {@link BusinessKey} adds a second way of naming one consignment: besides its identifier, the
 * {@code find-by-business-key} subcommand takes the waybill and prints the consignment as one line of JSON, in the
 * shape a
 * {@code save} body accepts. A waybill no row holds ends the command with exit code {@code 4} and one line on the error
 * stream.
 * </p>
 *
 * {@snippet :
 *
 * // $ app consignment save --body '{"waybill":"WB-1001","destination":"Rotterdam"}'
 * // $ app consignment find-by-business-key WB-1001
 * // {"id":"7f0c...","waybill":"WB-1001","destination":"Rotterdam"}
 * }
 *
 * @param  id          The unique identifier.
 * @param  waybill     The waybill number, unique across every consignment.
 * @param  destination Where the consignment is going.
 * @author             Malcolm Rozé
 * @see                Courier
 * @since              0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@GenerateTests
@ExposeCli(command = "consignment")
public record Consignment(@Nullable UUID id, @BusinessKey String waybill, String destination) {}
