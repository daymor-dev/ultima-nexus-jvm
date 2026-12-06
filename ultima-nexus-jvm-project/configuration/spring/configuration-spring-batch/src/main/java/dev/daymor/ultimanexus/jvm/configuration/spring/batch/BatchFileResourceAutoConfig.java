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

import java.nio.file.Path;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.batch.file.BatchFileResource;

/**
 * Spring Boot auto-configuration wiring the batch file-staging bridge.
 *
 * <p>
 * Registers the {@link BatchFileResource} a generated batch file job stages its
 * import / export through, contributed only when the bridge is on the classpath
 * ({@code @ConditionalOnClass(BatchFileResource.class)}) and a
 * {@link FileStoragePort} is present. It runs after the file-storage
 * auto-configuration so that port has already been registered when the
 * {@code @ConditionalOnBean} is evaluated. Absent the bridge or a storage port,
 * batch runs without file support and this bridge is simply not contributed.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BatchFileResource
 * @see    BatchProperties
 * @since  0.9.0
 */
@AutoConfiguration
@AutoConfigureAfter(name = "dev.daymor.ultimanexus.jvm.configuration.spring.file.FileStorageAutoConfig")
@ConditionalOnClass(BatchFileResource.class)
@EnableConfigurationProperties(BatchProperties.class)
public class BatchFileResourceAutoConfig {

    /** The staging sub-directory appended to the temp dir when unset. */
    private static final String DEFAULT_STAGING_SUBDIR = "ultima-nexus-batch-staging";

    /**
     * Registers the file-staging bridge over the resolved storage port, bucket,
     * and staging directory.
     *
     * @param  fileStoragePort the vendor-neutral storage port.
     * @param  properties      the resolved batch properties.
     * @return                 the batch file-staging bridge.
     */
    @Bean
    @ConditionalOnBean(FileStoragePort.class)
    @ConditionalOnMissingBean
    public
        BatchFileResource batchFileResource(final FileStoragePort fileStoragePort, final BatchProperties properties) {

        return new BatchFileResource(fileStoragePort, properties.bucket(), stagingDirectory(properties));
    }

    private static Path stagingDirectory(final BatchProperties properties) {

        if (properties.stagingDirectory().isEmpty()) {

            return Path.of(System.getProperty("java.io.tmpdir"), DEFAULT_STAGING_SUBDIR);
        }
        return Path.of(properties.stagingDirectory());
    }
}
