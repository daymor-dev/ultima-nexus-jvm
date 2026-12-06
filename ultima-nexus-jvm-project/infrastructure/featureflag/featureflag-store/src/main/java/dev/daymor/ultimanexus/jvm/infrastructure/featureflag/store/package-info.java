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
 * Relational stores for the feature-flag runtime overrides.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.featureflag.store.JdbcFlagStore}
 * serves the blocking stack and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.featureflag.store.R2dbcFlagStore}
 * the reactive one; both keep one row per overridden flag in
 * {@code feature_flag_override}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.featureflag.store;

import org.jspecify.annotations.NullMarked;
