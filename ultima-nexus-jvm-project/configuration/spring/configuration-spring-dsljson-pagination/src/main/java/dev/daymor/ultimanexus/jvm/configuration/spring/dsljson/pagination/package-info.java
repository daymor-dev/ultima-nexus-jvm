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
 * Spring Boot auto-configuration that contributes a
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer}
 * for the framework's pagination record types.
 *
 * <p>
 * Activates automatically when both DSL-JSON and the pagination
 * contract are on the classpath. Backs off when the application
 * supplies its own customizer with the same bean name.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.pagination;

import org.jspecify.annotations.NullMarked;
