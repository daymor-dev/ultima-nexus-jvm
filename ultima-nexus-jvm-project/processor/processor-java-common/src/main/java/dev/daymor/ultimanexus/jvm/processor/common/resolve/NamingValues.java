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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

/**
 * Naming values (table name, entity suffix, target
 * package) resolved from an {@code @EntityConfig}
 * annotation.
 *
 * @param tableName    the table name, or empty
 * @param entitySuffix the entity suffix, or empty for
 *                     default ({@code "Entity"})
 * @param packageName  the target package, or empty
 */
public record NamingValues(String tableName, String entitySuffix, String packageName) {

    /** Empty naming values. */
    public static final NamingValues EMPTY = new NamingValues("", "", "");
}
