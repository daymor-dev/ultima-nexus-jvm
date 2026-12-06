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

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

/**
 * How a jOOQ-persisted entity's generated functional test reaches its
 * store.
 *
 * <p>
 * The generated suite writes SQL against the code generator's
 * {@code Tables} — whose package the build chooses — and seeds through
 * the entity's output port, which speaks the domain model while the
 * test-data builder produces the entity. Both facts travel together, so
 * they are one value rather than two parameters threaded side by side.
 * </p>
 *
 * {@snippet :
 *
 * JooqSeeding seeding = new JooqSeeding("com.example.jooq", entityMapperType);
 * }
 *
 * @param  tablesPackage the package holding the jOOQ code generator's
 *                       {@code Tables} class.
 * @param  entityMapper  the entity mapper the seed is mapped through
 *                       when the domain model and the entity differ, or
 *                       {@code null} when they are one type.
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
public record JooqSeeding(String tablesPackage, @Nullable ClassName entityMapper) {}
