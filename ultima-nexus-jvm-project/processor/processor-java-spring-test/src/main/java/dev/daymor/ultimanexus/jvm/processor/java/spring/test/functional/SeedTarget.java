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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

/**
 * Where a generated functional test writes the rows its suites read: through the entity's output port, crossing the
 * entity mapper when the port speaks the domain model, or straight into the store when the application creates no
 * row.
 *
 * {@snippet :
 *
 * SeedTarget target = new SeedTarget(FtStoreSeeding.of(metadata, tablesPackage), false);
 * }
 *
 * @param  store   the store a row the application cannot create is written into.
 * @param  mapSeed whether a row saved through the output port crosses the entity mapper.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
public record SeedTarget(FtStoreSeeding.Store store, boolean mapSeed) {}
