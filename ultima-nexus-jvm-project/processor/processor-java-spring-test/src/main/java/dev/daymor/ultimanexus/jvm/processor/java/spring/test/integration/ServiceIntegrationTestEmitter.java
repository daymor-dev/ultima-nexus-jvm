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
 * Reserved emitter for {@code {Entity}ServiceIT}.
 *
 * <p>
 * Service-layer integration emission is intentionally a no-op. An
 * integration test verifies <em>one</em> layer wired against its real
 * framework support while every other layer is mocked. The service
 * layer has no framework support of its own to integrate against —
 * a generated {@code <Entity>Service} is a thin orchestrator over its
 * output ports, so testing it in isolation means supplying mocked
 * ports and asserting orchestration logic, which is a <em>unit</em>
 * test (no Spring context) rather than an integration slice.
 * </p>
 *
 * <p>
 * The service's collaboration with the real persistence layer is
 * already covered by {@code {Entity}RepositoryIT} (the persistence
 * slice) and end-to-end by {@code {Entity}FT} (the full functional
 * stack). A dedicated mocked-port service unit test belongs in the
 * unit tier and is emitted there, not here.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ServiceIntegrationTestEmitter {

    private ServiceIntegrationTestEmitter() {

        // Not instantiable
    }

    /**
     * Emission entry point — always returns {@code null}. See the
     * class Javadoc for why the service layer has no integration
     * slice.
     *
     * @param  metadata      the entity metadata
     * @param  flags         the resolved surface flags
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @return               {@code null} — service IT emission reserved
     */
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile) {

        return null;
    }
}
