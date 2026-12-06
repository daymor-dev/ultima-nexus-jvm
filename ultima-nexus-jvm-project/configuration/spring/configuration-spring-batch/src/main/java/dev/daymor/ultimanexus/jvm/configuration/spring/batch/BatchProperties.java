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

package dev.daymor.ultimanexus.jvm.configuration.spring.batch;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration for the framework's batch runtime.
 *
 * <p>
 * Bound from the {@code ultima-nexus.batch.*} namespace. Toggles whether the
 * framework contributes its {@code SpringBatchJobPort} — the batch
 * infrastructure itself (the job repository, the operator) is Spring Boot's own
 * {@code spring.batch.*} configuration. Running batch jobs needs a
 * {@code DataSource} for the job repository; Spring Boot's batch
 * auto-configuration supplies the repository once one is present. The
 * {@code bucket} and {@code staging-directory} configure the file-staging
 * bridge a batch file job uses; they are ignored when no file job is present.
 * </p>
 *
 * {@snippet lang=properties :
 * # showing the defaults
 * ultima-nexus.batch.enabled = true
 * ultima-nexus.batch.bucket = ultima-nexus-batch
 * ultima-nexus.batch.staging-directory =
 * }
 *
 * @param  enabled          when {@code true} (the default), the framework's
 *                          batch port is registered; set {@code false} to
 *                          disable it without removing the dependency.
 * @param  bucket           the storage bucket a batch file job stages its
 *                          import / export under; defaults to
 *                          {@code ultima-nexus-batch}.
 * @param  stagingDirectory the local directory staged batch files are spooled
 *                          to; empty (the default) resolves to
 *                          {@code ${java.io.tmpdir}/ultima-nexus-batch-staging}.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
@ConfigurationProperties("ultima-nexus.batch")
public record BatchProperties(
    @DefaultValue("true") boolean enabled, @DefaultValue("ultima-nexus-batch") String bucket,
    @DefaultValue("") String stagingDirectory) {}
