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

import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.s3.S3AsyncClient;

import dev.daymor.ultimanexus.jvm.application.contract.file.ByteRange;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStorageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.file.local.reactive.ReactiveLocalFileStorage;
import dev.daymor.ultimanexus.jvm.infrastructure.file.s3.reactive.ReactiveS3FileStorage;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the reactive file-storage auto-config registers the
 * non-blocking local-filesystem backend by default, switches to the reactive S3
 * backend on request, binds properties, and backs off when the application
 * supplies its own reactive port.
 *
 * <p>
 * The auto-configs are gated to a reactive web application, so the test drives
 * them through a {@link ReactiveWebApplicationContextRunner}; the servlet peers
 * are covered by {@code FileStorageAutoConfigTest}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFileStorageAutoConfigTest {

    /** Sample base path. */
    private static final String BASE_PATH = "/var/lib/app/files";

    /** Property selecting the S3 backend. */
    private static final String PROVIDER_S3 = "ultima-nexus.file.provider=s3";

    /** Reactive boot-context runner with both reactive file-storage auto-configs. */
    private final ReactiveWebApplicationContextRunner runner
        = new ReactiveWebApplicationContextRunner().withConfiguration(
            AutoConfigurations.of(ReactiveFileStorageAutoConfig.class, ReactiveS3FileStorageAutoConfig.class));

    @Test
    void shouldRegisterLocalBackendByDefault() {

        runner.run(context -> assertThat(context.getBean(ReactiveFileStoragePort.class))
            .isInstanceOf(ReactiveLocalFileStorage.class));
    }

    @Test
    void shouldBindBasePath() {

        runner.withPropertyValues("ultima-nexus.file.base-path=" + BASE_PATH)
            .run(context -> assertThat(context.getBean(FileStorageProperties.class).basePath()).isEqualTo(BASE_PATH));
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnPort() {

        runner.withUserConfiguration(CustomPortConfig.class)
            .run(context -> assertThat(context).hasSingleBean(ReactiveFileStoragePort.class).hasBean("customPort"));
    }

    @Test
    void shouldRegisterS3BackendWhenProviderIsS3() {

        runner
            .withPropertyValues(PROVIDER_S3, "ultima-nexus.file.s3.endpoint=http://localhost:9000",
                "ultima-nexus.file.s3.access-key=key", "ultima-nexus.file.s3.secret-key=secret")
            .run(context -> {

                assertThat(context.getBean(ReactiveFileStoragePort.class)).isInstanceOf(ReactiveS3FileStorage.class);
                assertThat(context).hasSingleBean(S3AsyncClient.class).doesNotHaveBean(ReactiveLocalFileStorage.class);
            });
    }

    @Test
    void shouldBuildS3ClientFromDefaultCredentialsChainWhenKeysAbsent() {

        runner.withPropertyValues(PROVIDER_S3, "ultima-nexus.file.s3.region=eu-west-1")
            .run(context -> assertThat(context).hasSingleBean(S3AsyncClient.class));
    }

    @Configuration
    static class CustomPortConfig {

        @Bean
        ReactiveFileStoragePort customPort() {

            return new NoOpPort();
        }
    }

    private static final class NoOpPort implements ReactiveFileStoragePort {

        @Override
        public Flow.Publisher<FileRef> store(final ReactiveFileStorageRequest request) {

            throw new UnsupportedOperationException();
        }

        @Override
        public Flow.Publisher<ReactiveFileContent> retrieve(final FileRef ref) {

            throw new UnsupportedOperationException();
        }

        @Override
        public Flow.Publisher<ReactiveFileContent> retrieve(final FileRef ref, final ByteRange range) {

            throw new UnsupportedOperationException();
        }

        @Override
        public Flow.Publisher<Void> delete(final FileRef ref) {

            throw new UnsupportedOperationException();
        }
    }
}
