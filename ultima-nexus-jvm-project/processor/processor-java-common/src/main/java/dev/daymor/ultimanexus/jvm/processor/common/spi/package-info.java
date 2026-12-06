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
 * Service Provider Interface for annotation-processor extensions.
 *
 * <p>
 * Persistence-backend and framework modules ({@code processor-java-jpa},
 * {@code processor-java-hibernate}, {@code processor-java-spring}, etc.)
 * contribute to code generation by implementing
 * {@link EntityGenerationExtension} and registering it via
 * {@link java.util.ServiceLoader}. The base processor discovers and
 * invokes registered extensions; no direct dependency on a vendor
 * module is required from the base processor.
 * </p>
 *
 * <p>
 * The package is persistence-agnostic — it contains no references to
 * JPA, Hibernate, or Spring. Extension implementations own all
 * vendor-specific emission.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.spi;

import org.jspecify.annotations.NullMarked;
