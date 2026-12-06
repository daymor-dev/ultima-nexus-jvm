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

package dev.daymor.ultimanexus.jvm.example.spring.crud.batch;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BatchDrain;
import dev.daymor.ultimanexus.jvm.annotation.BatchSource;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;

/**
 * Pallet entity showcasing a batch drain of a Kafka topic.
 *
 * <p>
 * {@link BatchDrain} generates a Spring Batch job, and the
 * {@code POST /pallets/batch/palletdrain} trigger that launches it, which
 * ingests the backlog of pallet records published to the
 * {@code example-batch-pallets} topic as JSON, one row per message. The drain
 * remembers how far it read, so the next run ingests only what was published
 * since.
 * </p>
 *
 * {@snippet :
 *
 * Pallet pallet = new Pallet(null, "PAL-1", "Rotterdam");
 * }
 *
 * @param  id    The unique identifier.
 * @param  label The pallet label (non-nullable).
 * @param  depot The depot holding the pallet (non-nullable).
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@BatchDrain(source = BatchSource.KAFKA, destination = "example-batch-pallets")
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@GenerateTests(performance = true)
public record Pallet(@Nullable UUID id, @NotBlank String label, @NotBlank String depot) {}
