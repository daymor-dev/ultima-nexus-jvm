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
 * Integration test framework for read-side Spring Data
 * repositories.
 *
 * <p>
 * Provides test interfaces that verify
 * {@code RepositoryFindById} and {@code RepositoryExistsById}
 * implementations against a real JPA slice, as well as
 * {@code EntityIdentityTest} for verifying the {@code equals},
 * {@code hashCode}, and {@code compareTo} methods of JPA
 * entities. Implement these interfaces in your test class and
 * annotate with {@code @DataJpaTest} and {@code @Transactional}
 * to get ready-made integration tests for your repository and
 * entity layers.
 * Multiple interfaces can be composed in a single test class.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.integration.spring.data.readable;

import org.jspecify.annotations.NullMarked;
