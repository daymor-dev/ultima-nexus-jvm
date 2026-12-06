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
 * Auto-configuration backing the neutral configuration port with Spring's
 * environment.
 *
 * <p>
 * Application code reads settings through the vendor-neutral
 * {@code ConfigSourcePort}; on Spring Boot that port resolves to the
 * application's own {@code Environment}, so every source Spring has resolved
 * — profiles, environment variables, and anything imported through
 * {@code spring.config.import} — is visible through the neutral contract
 * with Spring's precedence intact.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.config;

import org.jspecify.annotations.NullMarked;
