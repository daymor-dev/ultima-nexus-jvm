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
 * The stack-neutral core of the pgvector store.
 *
 * <p>
 * Holds everything the blocking JDBC adapter and the reactive R2DBC adapter
 * share, so a table written by one is read by the other: the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings},
 * the DDL in {@link dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSchema},
 * the statements in {@link dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSql}
 * and the {@link dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorCodec}.
 * It touches no database driver. pgvector exists only on PostgreSQL; another
 * database is served by another implementation of the vector-store ports.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector;

import org.jspecify.annotations.NullMarked;
