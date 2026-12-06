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
 * The blocking runtime of an {@code @Expires} purge.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.jdbc.expiry.JdbcExpiryPurger} deletes the expired rows of one
 * table in bounded batches over a Spring {@code JdbcClient}. It is the same for every blocking persistence stack:
 * the purge is a keyed delete on the table the migration created, so it does not depend on how the entity is
 * mapped.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.jdbc.expiry;

import org.jspecify.annotations.NullMarked;
