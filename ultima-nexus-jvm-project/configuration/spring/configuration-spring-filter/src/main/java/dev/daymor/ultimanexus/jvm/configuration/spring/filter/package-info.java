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
 * Spring Boot auto-configuration for the Specification-based
 * filter runtime.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.filter.FilterAutoConfig}
 * binds
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.filter.FilterConfigurationProperties}
 * from {@code ultima-nexus.filter.*} application properties and
 * registers the bridge holders that connect Spring's
 * {@link jakarta.persistence.EntityManagerFactory} to the static
 * accessors used by the framework's filter and filtered-write
 * runtime.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.filter;

import org.jspecify.annotations.NullMarked;
