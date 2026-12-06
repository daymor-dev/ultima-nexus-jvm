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

/**
 * Group example demonstrating composed API annotations.
 *
 * <p>
 * {@code @CrudApi} and {@code @ReadOnlyApi} each bundle a generation trigger with the query, persistence, and caching
 * configuration a typical stack wants, so an entity declares one annotation instead of four. The two entities here show
 * the full-CRUD and read-only bundles side by side.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.crud.apigroup;

import org.jspecify.annotations.NullMarked;
