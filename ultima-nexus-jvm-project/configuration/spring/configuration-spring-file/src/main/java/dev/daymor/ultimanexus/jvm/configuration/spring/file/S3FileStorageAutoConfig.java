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
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.infrastructure.file.s3.S3FileStorage;

/**
 * Spring Boot auto-configuration that wires the S3-compatible file-storage
 * backend when {@code ultima-nexus.file.provider} is {@code s3}.
 *
 * <p>
 * Builds an {@link S3Client} from {@code ultima-nexus.file.s3.*} — an endpoint
 * override, region, optional static credentials, and path-style access — and
 * registers an {@link S3FileStorage} over it as the {@link FileStoragePort}.
 * Because one S3 client speaks to any S3-compatible store, the same
 * configuration targets AWS S3, Google Cloud Storage, Oracle Cloud, MinIO, or
 * Backblaze B2. Both beans are conditional on the absence of an
 * application-supplied equivalent, so a hand-tuned client or a custom port
 * transparently takes over. When no static credentials are configured the
 * SDK's default credentials chain is used.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FileStorageProperties
 * @see    FileStorageAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(S3Client.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "ultima-nexus.file", name = "provider", havingValue = "s3")
@EnableConfigurationProperties(FileStorageProperties.class)
public class S3FileStorageAutoConfig {

    /**
     * Builds the S3 client the storage backend issues requests through.
     *
     * @param  properties the bound {@code ultima-nexus.file.*} properties.
     * @return            the configured S3 client.
     */
    @Bean
    @ConditionalOnMissingBean
    public S3Client ultimaNexusS3Client(final FileStorageProperties properties) {

        final FileStorageProperties.S3Properties s3 = properties.s3();
        final S3ClientBuilder builder = S3Client.builder()
            .region(Region.of(s3.region()))
            .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(s3.pathStyle()).build());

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
     * Registers the S3-compatible file-storage backend over the S3 client.
     *
     * @param  client the S3 client requests are issued through.
     * @return        the S3-compatible file-storage port.
     */
    @Bean
    @ConditionalOnMissingBean
    public FileStoragePort ultimaNexusFileStorage(final S3Client client) {

        return new S3FileStorage(client);
    }
}
