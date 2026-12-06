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
 * Spring Boot auto-configuration for the framework's generated frontend.
 *
 * <p>
 * Exposes the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ui.UiTheme} the
 * generated Vaadin and htmx views render with, resolved from
 * {@code ultima-nexus.frontend.*} over the framework default palette. A monorepo
 * application themes its generated frontend with no code, while a custom
 * {@code UiTheme} bean takes over wholesale.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.frontend;

import org.jspecify.annotations.NullMarked;
