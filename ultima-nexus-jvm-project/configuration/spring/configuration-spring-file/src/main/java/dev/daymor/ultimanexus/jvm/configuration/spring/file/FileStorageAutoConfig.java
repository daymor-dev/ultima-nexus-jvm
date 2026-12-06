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

package dev.daymor.ultimanexus.jvm.configuration.spring.file;

import java.nio.file.Path;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.infrastructure.file.local.LocalFileStorage;

/**
 * Spring Boot auto-configuration that wires the framework's file storage.
 *
 * <p>
 * Registers the local-filesystem {@link LocalFileStorage} as the default
 * {@link FileStoragePort} so the generated multipart endpoints built through
 * {@code @StoreFile} have a backend to inject. The bean is active only while
 * {@code ultima-nexus.file.provider} is {@code local} (the default) and no
 * application-supplied port is present, so switching the provider to
 * {@code s3} or declaring a custom {@code FileStoragePort} transparently takes
 * over. The {@code ultima-nexus.file.base-path} property supplies the local
 * root directory.
 * </p>
 *
 * <p>
 * Active only in a servlet ({@code Spring MVC}) application; the reactive
 * (WebFlux) stack wires the non-blocking
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStoragePort}
 * through {@link ReactiveFileStorageAutoConfig} instead.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FileStorageProperties
 * @see    S3FileStorageAutoConfig
 * @see    ReactiveFileStorageAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(FileStorageProperties.class)
public class FileStorageAutoConfig {

    /**
     * Registers the default local-filesystem file-storage backend rooted at
     * the configured base path.
     *
     * @param  properties the bound {@code ultima-nexus.file.*} properties.
     * @return            the default file-storage port.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(
        prefix = "ultima-nexus.file",
        name = "provider",
        havingValue = "local",
        matchIfMissing = true)
    public FileStoragePort ultimaNexusFileStorage(final FileStorageProperties properties) {

        return new LocalFileStorage(Path.of(properties.basePath()));
    }
}
