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

import java.net.URI;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3AsyncClient;
import software.amazon.awssdk.services.s3.S3AsyncClientBuilder;

import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStoragePort;
import dev.daymor.ultimanexus.jvm.infrastructure.file.s3.reactive.ReactiveS3FileStorage;

/**
 * Spring Boot auto-configuration that wires the non-blocking S3-compatible
 * file-storage backend for the reactive (WebFlux) stack when
 * {@code ultima-nexus.file.provider} is {@code s3}.
 *
 * <p>
 * The reactive twin of {@link S3FileStorageAutoConfig}: builds an
 * {@link S3AsyncClient} from {@code ultima-nexus.file.s3.*} — an endpoint
 * override, region, optional static credentials, and path-style access — and
 * registers a {@link ReactiveS3FileStorage} over it as the
 * {@link ReactiveFileStoragePort}. Because one async S3 client speaks to any
 * S3-compatible store, the same configuration targets AWS S3, Google Cloud
 * Storage, Oracle Cloud, MinIO, or Backblaze B2. Both beans are conditional on
 * the absence of an application-supplied equivalent, so a hand-tuned client or
 * a custom port transparently takes over. When no static credentials are
 * configured the SDK's default credentials chain is used.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FileStorageProperties
 * @see    ReactiveFileStorageAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(S3AsyncClient.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@ConditionalOnProperty(prefix = "ultima-nexus.file", name = "provider", havingValue = "s3")
@EnableConfigurationProperties(FileStorageProperties.class)
public class ReactiveS3FileStorageAutoConfig {

    /**
     * Builds the async S3 client the reactive storage backend issues requests
     * through.
     *
     * @param  properties the bound {@code ultima-nexus.file.*} properties.
     * @return            the configured async S3 client.
     */
    @Bean
    @ConditionalOnMissingBean
    public S3AsyncClient ultimaNexusReactiveS3Client(final FileStorageProperties properties) {

        final FileStorageProperties.S3Properties s3 = properties.s3();
        final S3AsyncClientBuilder builder
            = S3AsyncClient.builder().region(Region.of(s3.region())).forcePathStyle(s3.pathStyle());

        if (!s3.endpoint().isBlank()) {

            builder.endpointOverride(URI.create(s3.endpoint()));
        }

        if (s3.accessKey() != null && s3.secretKey() != null) {

            builder.credentialsProvider(
                StaticCredentialsProvider.create(AwsBasicCredentials.create(s3.accessKey(), s3.secretKey())));
        }
        return builder.build();
    }

    /**
     * Registers the non-blocking S3-compatible file-storage backend over the
     * async S3 client.
     *
     * @param  client the async S3 client requests are issued through.
     * @return        the reactive S3-compatible file-storage port.
     */
    @Bean
    @ConditionalOnMissingBean
    public ReactiveFileStoragePort ultimaNexusReactiveFileStorage(final S3AsyncClient client) {

        return new ReactiveS3FileStorage(client);
    }
}
