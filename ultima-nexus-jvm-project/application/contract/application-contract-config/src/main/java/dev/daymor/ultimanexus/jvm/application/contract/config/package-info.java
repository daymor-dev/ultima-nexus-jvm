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
 * Vendor-neutral externalized-configuration contracts.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.application.contract.config.ConfigSourcePort}
 * is the single seam between application code that needs a setting and
 * whatever supplies it. The sources in this package —
 * {@link dev.daymor.ultimanexus.jvm.application.contract.config.EnvironmentConfigSource},
 * {@link dev.daymor.ultimanexus.jvm.application.contract.config.PropertiesConfigSource},
 * and the layering
 * {@link dev.daymor.ultimanexus.jvm.application.contract.config.CompositeConfigSource} —
 * depend on nothing but the JDK, so any JVM application reads externalized
 * configuration through them whether or not it runs on a framework.
 * </p>
 *
 * <p>
 * On Spring Boot the port is instead backed by Spring's own
 * {@code Environment}, which already resolves {@code spring.config.import}
 * sources such as a Config Server or Kubernetes ConfigMaps. That keeps
 * Spring applications on the mechanism their platform documents while the
 * capability itself stays available everywhere else.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.config;

import org.jspecify.annotations.NullMarked;
