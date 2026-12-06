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
 * Spring Boot auto-configuration for the framework's HATEOAS
 * surface.
 *
 * <p>
 * This package wires the per-request URL prefix resolver, the
 * link-contribution discovery, and Spring HATEOAS hypermedia
 * support (HAL + HAL-FORMS) into the application context. The
 * wiring is gated on the presence of Spring HATEOAS on the
 * classpath, so applications that do not opt in to the
 * hypermedia surface incur zero cost.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.hateoas;

import org.jspecify.annotations.NullMarked;
