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

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * A carton that must sit on a {@link Pallet}.
 *
 * <p>
 * The pallet is required, so the generated migration gives the reference a
 * restricting foreign key: the store refuses to delete a pallet a carton still
 * sits on, rather than leaving the carton on nothing. Cartons are recorded by
 * the warehouse's own process, so the API reads and removes them but does not
 * create them.
 * </p>
 *
 * {@snippet :
 *
 * Carton carton = new Carton(null, "CTN-1", pallet);
 * }
 *
 * @param  id      The unique identifier.
 * @param  barcode The carton barcode.
 * @param  pallet  The pallet the carton sits on.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(operations = {
    CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.EXISTS_BY_ID, CrudOperation.DELETE_BY_ID
})
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Carton(@Nullable UUID id, String barcode, @Relationship Pallet pallet) {}
