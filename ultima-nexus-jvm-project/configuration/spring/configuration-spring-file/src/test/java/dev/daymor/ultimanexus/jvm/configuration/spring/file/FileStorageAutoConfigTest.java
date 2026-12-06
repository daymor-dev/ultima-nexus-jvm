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

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.s3.S3Client;

import dev.daymor.ultimanexus.jvm.application.contract.file.ByteRange;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.file.local.LocalFileStorage;
import dev.daymor.ultimanexus.jvm.infrastructure.file.s3.S3FileStorage;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the servlet file-storage auto-config registers the
 * local-filesystem backend by default, switches to the S3 backend on request,
 * binds properties, and backs off when the application supplies its own port.
 *
 * <p>
 * The auto-configs are gated to a servlet web application, so the test drives
 * them through a {@link WebApplicationContextRunner}; the reactive peers are
 * covered by {@code ReactiveFileStorageAutoConfigTest}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileStorageAutoConfigTest {

    /** Sample base path. */
    private static final String BASE_PATH = "/var/lib/app/files";

    /** Property selecting the S3 backend. */
    private static final String PROVIDER_S3 = "ultima-nexus.file.provider=s3";

    /** Servlet boot-context runner with both file-storage auto-configs. */
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(FileStorageAutoConfig.class, S3FileStorageAutoConfig.class));

    @Test
    void shouldRegisterLocalBackendByDefault() {

        runner.run(context -> assertThat(context.getBean(FileStoragePort.class)).isInstanceOf(LocalFileStorage.class));
    }

    @Test
    void shouldBindBasePath() {

        runner.withPropertyValues("ultima-nexus.file.base-path=" + BASE_PATH)
            .run(context -> assertThat(context.getBean(FileStorageProperties.class).basePath()).isEqualTo(BASE_PATH));
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnPort() {

        runner.withUserConfiguration(CustomPortConfig.class)
            .run(context -> assertThat(context).hasSingleBean(FileStoragePort.class).hasBean("customPort"));
    }

    @Test
    void shouldRegisterS3BackendWhenProviderIsS3() {

        runner
            .withPropertyValues(PROVIDER_S3, "ultima-nexus.file.s3.endpoint=http://localhost:9000",
                "ultima-nexus.file.s3.access-key=key", "ultima-nexus.file.s3.secret-key=secret")
            .run(context -> {

                assertThat(context.getBean(FileStoragePort.class)).isInstanceOf(S3FileStorage.class);
                assertThat(context).hasSingleBean(S3Client.class).doesNotHaveBean(LocalFileStorage.class);
            });
    }

    @Test
    void shouldBuildS3ClientFromDefaultCredentialsChainWhenKeysAbsent() {

        runner.withPropertyValues(PROVIDER_S3, "ultima-nexus.file.s3.region=eu-west-1")
            .run(context -> assertThat(context).hasSingleBean(S3Client.class));
    }

    @Configuration
    static class CustomPortConfig {

        @Bean
        FileStoragePort customPort() {

            return new NoOpPort();
        }
    }

    private static final class NoOpPort implements FileStoragePort {

        @Override
        public FileRef store(final FileStorageRequest request) {

            return new FileRef(request.bucket(), request.key());
        }

        @Override
        public FileContent retrieve(final FileRef ref) {

            throw new UnsupportedOperationException();
        }

        @Override
        public FileContent retrieve(final FileRef ref, final ByteRange range) {

            throw new UnsupportedOperationException();
        }

        @Override
        public void delete(final FileRef ref) {

            // no-op stub
        }
    }
}
