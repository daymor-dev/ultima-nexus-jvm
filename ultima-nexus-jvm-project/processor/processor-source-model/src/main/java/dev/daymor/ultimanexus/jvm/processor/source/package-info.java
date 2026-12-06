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
 * A language-neutral view of annotated source declarations.
 *
 * <p>
 * The contracts here are the single input every metadata resolver reads, so the
 * generator stack is independent of the language a user writes their business
 * types in. One implementation wraps the Java annotation-processing element
 * model; another wraps Kotlin symbol processing. Neither is visible past this
 * package.
 * </p>
 *
 * <p>
 * Nothing here may depend on a compiler API — no {@code javax.lang.model}, no
 * symbol-processing types. That restriction is the whole point of the package:
 * it is what keeps the resolvers reusable across input languages.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.source;

import org.jspecify.annotations.NullMarked;
