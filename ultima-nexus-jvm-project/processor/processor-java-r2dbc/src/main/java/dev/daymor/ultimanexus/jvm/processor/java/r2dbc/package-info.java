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
 * Plain-POJO entity emission for the reactive R2DBC persistence backend.
 *
 * <p>
 * Holds
 * {@link dev.daymor.ultimanexus.jvm.processor.java.r2dbc.R2dbcEntityClassGenerator},
 * which shapes a {@code @PersistR2dbc} entity as a plain Lombok-style POJO
 * carrying Spring Data R2DBC's {@code @Table} / {@code @Id} / {@code @Column}
 * mapping annotations — but no JPA mapping annotations and no
 * Hibernate-proxy-aware identity methods — so {@code R2dbcEntityTemplate}
 * maps the table reactively without an ORM. Keeping this generator in its
 * own module is the clean separation that prevents the reactive backend
 * from leaning on the JPA processor's mapping-aware entity generation.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.r2dbc;

import org.jspecify.annotations.NullMarked;
