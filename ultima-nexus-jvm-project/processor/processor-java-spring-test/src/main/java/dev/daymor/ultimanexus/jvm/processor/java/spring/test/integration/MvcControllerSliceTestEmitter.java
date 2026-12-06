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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration;

import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;

/**
 * Reserved emitter for {@code {Entity}ControllerSliceIT} — a
 * {@code @WebMvcTest} slice test for the generated
 * {@code <Entity>Controller} with the service layer mocked.
 *
 * <p>
 * Slice-test emission of the whole CRUD surface is currently a no-op. The
 * controller's constructor collaborators are resolvable — the action and
 * aggregate slices mock them through {@code ControllerSliceScaffold} — but the
 * {@code stub*Success} / {@code stub*NotFound} template methods of the CRUD
 * suites need per-operation Mockito recipes against the input adapter's
 * {@code Adaptable}-chained default methods, which the test resolver does not
 * yet produce.
 * </p>
 *
 * <p>
 * Meanwhile the generated {@code {Entity}FT} exercises the same controller
 * end to end via the live HTTP stack against Testcontainers Postgres, so
 * routing / status-code / serialisation coverage is not lost.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MvcControllerSliceTestEmitter {

    private MvcControllerSliceTestEmitter() {

        // Not instantiable
    }

    /**
     * Emission entry point — currently always returns
     * {@code null}. See the class Javadoc for the rationale.
     *
     * @param  metadata      the entity metadata
     * @param  flags         the resolved surface flags
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @return               {@code null} — slice emission reserved
     */
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile) {

        return null;
    }
}
