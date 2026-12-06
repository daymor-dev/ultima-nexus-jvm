/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import org.jspecify.annotations.Nullable;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * Registers the background-job schema script so it survives into a native
 * image.
 *
 * <p>
 * The schema initializers load the script through a {@code classpath:}
 * location built from a string constant, which the closed-world analysis of
 * a native image cannot see; without this hint the script is absent from the
 * image and the application fails at start-up having worked on the JVM.
 * Registered through {@code META-INF/spring/aot.factories}, whichever store
 * backend runs the script.
 * </p>
 *
 * {@snippet :
 *
 * new JobRuntimeHintsRegistrar().registerHints(hints, classLoader);
 * }
 *
 * @author Malcolm Rozé
 * @see    JobSchemaScript
 * @since  0.9.0
 */
public final class JobRuntimeHintsRegistrar implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(final RuntimeHints hints, final @Nullable ClassLoader classLoader) {

        hints.resources().registerPattern(JobSchemaScript.RESOURCE);
    }
}
