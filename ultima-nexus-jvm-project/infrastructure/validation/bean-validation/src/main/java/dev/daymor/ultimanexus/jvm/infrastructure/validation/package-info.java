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
 * Jakarta Bean Validation for the transports that receive their payload
 * outside a REST controller.
 *
 * <p>
 * A REST body is validated by Spring's {@code @Validated} binding; a gRPC
 * procedure, a message consumer and a command-line command are not, so they
 * validate through {@code BeanValidation} and {@code BeanCommandValidation}
 * with the same groups, and report a violation as the framework's
 * {@code InvalidInputException} naming each offending field.
 * </p>
 *
 * <p>
 * Nothing here depends on an application framework: the package names only
 * the standard validation API and the framework's neutral contracts.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.validation;

import org.jspecify.annotations.NullMarked;
