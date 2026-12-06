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

import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStoragePort;
import dev.daymor.ultimanexus.jvm.infrastructure.file.local.reactive.ReactiveLocalFileStorage;

/**
 * Spring Boot auto-configuration that wires the framework's non-blocking file
 * storage for the reactive (WebFlux) stack.
 *
 * <p>
 * The reactive twin of {@link FileStorageAutoConfig}: registers the
 * local-filesystem {@link ReactiveLocalFileStorage} as the default
 * {@link ReactiveFileStoragePort} so the generated reactive multipart endpoints
 * built through {@code @StoreFile} have a non-blocking backend to inject. The
 * bean is active only in a reactive application, while
 * {@code ultima-nexus.file.provider} is {@code local} (the default), and no
 * application-supplied reactive port is present, so switching the provider to
 * {@code s3} or declaring a custom {@code ReactiveFileStoragePort}
 * transparently takes over. The {@code ultima-nexus.file.base-path} property
 * supplies the local root directory.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FileStorageProperties
 * @see    ReactiveS3FileStorageAutoConfig
 * @see    FileStorageAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@EnableConfigurationProperties(FileStorageProperties.class)
public class ReactiveFileStorageAutoConfig {

    /**
     * Registers the default non-blocking local-filesystem file-storage backend
     * rooted at the configured base path.
     *
     * @param  properties the bound {@code ultima-nexus.file.*} properties.
     * @return            the default reactive file-storage port.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(
        prefix = "ultima-nexus.file",
        name = "provider",
        havingValue = "local",
        matchIfMissing = true)
    public ReactiveFileStoragePort ultimaNexusReactiveFileStorage(final FileStorageProperties properties) {

        return new ReactiveLocalFileStorage(Path.of(properties.basePath()));
    }
}
