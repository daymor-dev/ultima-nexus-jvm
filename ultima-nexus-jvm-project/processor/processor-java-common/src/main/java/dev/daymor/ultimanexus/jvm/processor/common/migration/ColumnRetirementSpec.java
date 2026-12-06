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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

/**
 * A column an entity declares retired: the column's name and the SQL condition every row satisfies once its data
 * was migrated away.
 *
 * {@snippet :
 *
 * ColumnRetirementSpec shared = new ColumnRetirementSpec("shared", "shared = false");
 * }
 *
 * @param  name       the column's name as the database holds it.
 * @param  unusedWhen the condition the generated script checks every row against before dropping the column.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record ColumnRetirementSpec(String name, String unusedWhen) {}
