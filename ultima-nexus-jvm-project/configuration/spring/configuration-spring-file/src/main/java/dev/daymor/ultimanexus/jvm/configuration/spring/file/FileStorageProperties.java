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

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Runtime configuration for the framework's file storage, bound from
 * {@code ultima-nexus.file.*}.
 *
 * <p>
 * Whether an entity exposes file endpoints at all is decided by the
 * {@code @StoreFile} annotation on its source record — these properties govern
 * only the storage backend. {@code provider} selects the backend:
 * {@code local} (the default) streams objects to a directory tree under
 * {@code base-path}, one subdirectory per logical bucket; {@code s3} streams
 * them through an S3-compatible object store configured under
 * {@code ultima-nexus.file.s3.*}. Either way a custom
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort}
 * bean supplied by the application takes precedence over both.
 * </p>
 *
 * {@snippet lang=properties :
 * # local (default)
 * ultima-nexus.file.base-path=/var/lib/app/files
 *
 * # S3-compatible (works with AWS, GCS, OCI, MinIO, Backblaze)
 * ultima-nexus.file.provider=s3
 * ultima-nexus.file.s3.endpoint=https://s3.us-west-1.amazonaws.com
 * ultima-nexus.file.s3.region=us-west-1
 * ultima-nexus.file.s3.access-key=AKIA...
 * ultima-nexus.file.s3.secret-key=...
 * }
 *
 * @param  basePath the root directory the local-filesystem backend stores
 *                  buckets under; when blank it defaults to an
 *                  {@code ultima-nexus-files} directory under the JVM's temp
 *                  directory.
 * @param  provider the storage backend to activate, {@code local} or
 *                  {@code s3}.
 * @param  s3       the S3-compatible backend settings, used when
 *                  {@code provider} is {@code s3}.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.file")
public record FileStorageProperties(
    @DefaultValue("") String basePath, @DefaultValue("local") String provider,
    @DefaultValue @NestedConfigurationProperty S3Properties s3) {

    /** The subdirectory of the system temp directory used when no base path is set. */
    private static final String DEFAULT_SUBDIRECTORY = "ultima-nexus-files";

    /**
     * Canonical constructor that defaults a blank {@code basePath} to a
     * {@code ultima-nexus-files} directory under the JVM's temp directory.
     *
     * <p>
     * The temp directory is resolved here rather than through a
     * {@code ${java.io.tmpdir}} placeholder in {@code @DefaultValue}: the
     * configuration-property binder does not run placeholder resolution over
     * {@code @DefaultValue}, so a placeholder there would be bound as a
     * literal directory name.
     * </p>
     *
     * @param basePath the configured base path, or blank for the temp-directory
     *                 default.
     * @param provider the storage backend to activate.
     * @param s3       the S3-compatible backend settings.
     */
    public FileStorageProperties {

        if (basePath == null || basePath.isBlank()) {

            basePath = Path.of(System.getProperty("java.io.tmpdir"), DEFAULT_SUBDIRECTORY).toString();
        }
    }

    /**
     * Settings for the S3-compatible object-store backend.
     *
     * <p>
     * An endpoint override plus path-style access lets one client speak to any
     * S3-compatible store — AWS S3, Google Cloud Storage, Oracle Cloud, MinIO,
     * or Backblaze B2. When {@code endpoint} is blank the SDK's default AWS
     * endpoint for the region is used; when {@code access-key} is blank the
     * SDK's default credentials chain (environment, profile, instance role)
     * supplies credentials.
     * </p>
     *
     * @param  endpoint  the S3 endpoint URL, or blank for the AWS default.
     * @param  region    the region identifier.
     * @param  accessKey the access key, or blank for the default credentials
     *                   chain.
     * @param  secretKey the secret key, or blank for the default credentials
     *                   chain.
     * @param  pathStyle whether to use path-style bucket addressing.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    public record S3Properties(
        @DefaultValue("") String endpoint, @DefaultValue("us-east-1") String region, @Nullable String accessKey,
        @Nullable String secretKey, @DefaultValue("true") boolean pathStyle) {

    }
}
