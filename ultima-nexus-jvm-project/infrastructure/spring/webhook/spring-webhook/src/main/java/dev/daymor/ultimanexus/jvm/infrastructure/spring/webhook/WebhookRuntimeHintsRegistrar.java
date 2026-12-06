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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook;

import org.jspecify.annotations.Nullable;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * Registers the webhook schema script so it survives into a native image.
 *
 * <p>
 * The schema initializers load the script through a {@code classpath:}
 * location built from a string constant. A native image includes only the
 * resources it is told about — a path assembled at runtime is invisible to
 * the closed-world analysis — so without this hint the script is absent from
 * the image and the application fails at start-up with {@code No schema
 * scripts found at location ...}, having worked on the JVM.
 * </p>
 *
 * <p>
 * Registered through {@code META-INF/spring/aot.factories}, so Spring Boot's
 * AOT processing invokes it while the image is being built, whichever store
 * backend runs the script.
 * </p>
 *
 * {@snippet :
 *
 * new WebhookRuntimeHintsRegistrar().registerHints(hints, classLoader);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookSchemaScript
 * @since  0.9.0
 */
public final class WebhookRuntimeHintsRegistrar implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(final RuntimeHints hints, final @Nullable ClassLoader classLoader) {

        hints.resources().registerPattern(WebhookSchemaScript.RESOURCE);
    }
}
