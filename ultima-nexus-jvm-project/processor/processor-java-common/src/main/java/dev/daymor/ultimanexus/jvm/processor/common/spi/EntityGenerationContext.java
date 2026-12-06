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

package dev.daymor.ultimanexus.jvm.processor.common.spi;

import org.jspecify.annotations.Nullable;

/**
 * The context passed to {@link EntityGenerationExtension} hooks.
 *
 * <p>
 * Carries an opaque generator-config payload. Extensions cast the
 * payload to the module-specific config type they expect (e.g., the
 * JPA module casts to {@code EntityGeneratorConfig} from
 * {@code processor-java-jpa}). The payload is opaque here so
 * {@code processor-java-common} does not depend on any
 * persistence-backend module.
 * </p>
 *
 * <p>
 * The payload is nullable because it is only populated by the hooks
 * that need it.
 * </p>
 *
 * {@snippet :
 *
 * EntityGenerationContext ctx = new EntityGenerationContext(config);
 *
 * // inside an extension:
 * EntityGeneratorConfig cfg = (EntityGeneratorConfig) ctx.generatorConfig();
 * }
 *
 * @param  generatorConfig the module-specific generator configuration
 *                         (opaque from the SPI's perspective), or
 *                         {@code null}
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record EntityGenerationContext(@Nullable Object generatorConfig) {}
