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
 * Provides Spring Boot environment post-processing that applies
 * Hibernate JDBC batching defaults.
 *
 * <p>
 * This package contains
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.jpa.batching.JpaBatchingDefaultsPostProcessor},
 * which contributes sensible defaults for
 * {@code hibernate.jdbc.batch_size}, {@code order_inserts},
 * {@code order_updates}, and {@code batch_versioned_data} at
 * lowest precedence so user-provided values always win.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.jpa.batching;

import org.jspecify.annotations.NullMarked;
