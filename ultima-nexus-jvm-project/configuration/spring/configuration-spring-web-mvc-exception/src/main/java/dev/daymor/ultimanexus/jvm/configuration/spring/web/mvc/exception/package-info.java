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
 * Provides the Spring Boot auto-configuration that wires the
 * RFC 9457 problem-detail surface.
 *
 * <p>
 * Binds {@code ultima-nexus.errors.*} application properties to
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ErrorResponseConfigurationProperties}
 * and exposes a
 * {@code dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ProblemTypeResolver}
 * and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory}
 * as singleton beans for the global exception handler to consume.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.exception;

import org.jspecify.annotations.NullMarked;
