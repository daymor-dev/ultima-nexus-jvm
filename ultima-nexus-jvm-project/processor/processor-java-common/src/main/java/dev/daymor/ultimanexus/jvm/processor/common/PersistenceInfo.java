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

package dev.daymor.ultimanexus.jvm.processor.common;

/**
 * Bundled physical-persistence configuration — table name,
 * source kind, flags, inheritance, and backend runtime-tuning
 * knobs.
 *
 * {@snippet :
 *
 * PersistenceInfo info = new PersistenceInfo("company", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
 *     PersistenceConfig.EMPTY);
 * }
 *
 * @param  tableName   the database table name
 * @param  sourceKind  the source kind of the type
 * @param  flags       the persistence behaviour flags
 *                     (versioned, auditable, softDelete)
 * @param  inheritance the inheritance info
 * @param  config      the backend runtime-tuning configuration
 *                     ({@code @Persistence} annotation — immutable,
 *                     dynamicInsert, dynamicUpdate)
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record PersistenceInfo(
    String tableName, SourceKind sourceKind, PersistenceFlags flags, InheritanceInfo inheritance,
    PersistenceConfig config) {}
