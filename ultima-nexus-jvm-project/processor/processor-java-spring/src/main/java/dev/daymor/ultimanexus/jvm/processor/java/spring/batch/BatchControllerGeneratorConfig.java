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

package dev.daymor.ultimanexus.jvm.processor.java.spring.batch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobKind;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobSpec;

/**
 * The inputs the {@link BatchControllerGenerator} needs to emit a
 * {@code {Entity}BatchController}.
 *
 * <p>
 * Carries the entity's package and simple name, its REST base path (the batch
 * endpoints hang off {@code <parentRestPath>/batch}), the resolved job specs
 * (one trigger endpoint per spec), and the processor name stamped onto the
 * {@code @Generated} annotation. The {@code BatchFileResource} bridge is
 * injected only when a file job is present, which {@link #hasFileJob()}
 * reports.
 * </p>
 *
 * @param  packageName      the entity package the controller is emitted into.
 * @param  entitySimpleName the entity simple name the controller is named
 *                          after.
 * @param  parentRestPath   the entity's REST base path.
 * @param  jobs             the resolved job specs, one trigger per spec.
 * @param  processorName    the processor name for the {@code @Generated}
 *                          marker.
 * @author                  Malcolm Rozé
 * @see                     BatchControllerGenerator
 * @since                   0.9.0
 */
public record BatchControllerGeneratorConfig(
    String packageName, String entitySimpleName, String parentRestPath, List<BatchJobSpec> jobs, String processorName) {

    /**
     * Canonical constructor applying an order-preserving defensive copy of the
     * job specs and enforcing non-null required components.
     *
     * @param packageName      the entity package.
     * @param entitySimpleName the entity simple name.
     * @param parentRestPath   the entity's REST base path.
     * @param jobs             the resolved job specs.
     * @param processorName    the processor name.
     */
    public BatchControllerGeneratorConfig {

        Objects.requireNonNull(packageName, "packageName");
        Objects.requireNonNull(entitySimpleName, "entitySimpleName");
        Objects.requireNonNull(parentRestPath, "parentRestPath");
        Objects.requireNonNull(processorName, "processorName");
        jobs = Collections.unmodifiableList(new ArrayList<>(jobs));
    }

    /**
     * Reports whether any resolved job reads or writes a file — the controller
     * injects the {@code FileStoragePort} only in that case.
     *
     * @return {@code true} when a file import / export job is present.
     */
    public boolean hasFileJob() {

        return jobs.stream().anyMatch(BatchControllerGeneratorConfig::isFileJob);
    }

    private static boolean isFileJob(final BatchJobSpec spec) {

        return spec.kind() == BatchJobKind.FILE_IMPORT || spec.kind() == BatchJobKind.FILE_EXPORT;
    }
}
