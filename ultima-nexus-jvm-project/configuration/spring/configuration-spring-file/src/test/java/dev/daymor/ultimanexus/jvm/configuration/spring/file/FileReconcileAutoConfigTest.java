/*
 * Copyright (C) 2026 daymor.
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import io.r2dbc.h2.H2ConnectionConfiguration;
import io.r2dbc.h2.H2ConnectionFactory;
import io.r2dbc.h2.H2ConnectionOption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentFileTables;
import dev.daymor.ultimanexus.jvm.application.contract.file.ByteRange;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.file.local.LocalFileStorage;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.DanglingRow;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.FileReconciler;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.FilesCommand;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.JdbcStoredFileReferences;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.Orphan;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.R2dbcStoredFileReferences;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.ReconcileListener;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.ReconcileOptions;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.ReconcileSummary;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.StoredFileReferences;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FileReconcileAutoConfig}: the command is wired from the application's own store and
 * database client, backs off for an application's own beans and can be switched off.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileReconcileAutoConfigTest {

    /** Property switching the command off. */
    private static final String DISABLED = "ultima-nexus.file.reconcile.enabled=false";

    /** The orphan the store test plants, as bucket/key. */
    private static final String ORPHAN_PATH = "track/old-orphan";

    /** The file the table names, as bucket/key. */
    private static final String KEPT_PATH = "track/kept";

    /** Older than the default grace period. */
    private static final Duration THREE_DAYS = Duration.ofDays(3);

    /** The store's root, per test. */
    @TempDir
    private static Path root;

    /** The runner over the auto-configuration. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(FileReconcileAutoConfig.class));

    @Test
    void wiresTheCommandOverTheBlockingStack() {

        runner.withUserConfiguration(LocalStoreConfig.class, JdbcConfig.class, AttachmentConfig.class).run(context -> {

            assertThat(context).hasSingleBean(FileReconciler.class).hasSingleBean(FilesCommand.class);
            assertThat(context.getBean(StoredFileReferences.class)).isInstanceOf(JdbcStoredFileReferences.class);
        });
    }

    @Test
    void wiresTheCommandOverTheReactiveStack() {

        runner.withUserConfiguration(LocalStoreConfig.class, R2dbcConfig.class, AttachmentConfig.class).run(context -> {

            assertThat(context.getBean(StoredFileReferences.class)).isInstanceOf(R2dbcStoredFileReferences.class);
            assertThat(context).hasSingleBean(FilesCommand.class);
        });
    }

    @Test
    void worksInAnApplicationWithoutAnyAttachment() {

        runner.withUserConfiguration(LocalStoreConfig.class, JdbcConfig.class).run(context -> {

            assertThat(context.getBean(FileReconciler.class).buckets()).isEmpty();
        });
    }

    @Test
    void backsOffForTheApplicationsOwnReader() {

        runner.withUserConfiguration(LocalStoreConfig.class, JdbcConfig.class, OwnReferencesConfig.class)
            .run(context -> assertThat(context).hasSingleBean(StoredFileReferences.class).hasBean("ownReferences"));
    }

    @Test
    void isAbsentWithoutDatabaseClient() {

        runner.withUserConfiguration(LocalStoreConfig.class)
            .run(context -> assertThat(context).doesNotHaveBean(FileReconciler.class)
                .doesNotHaveBean(FilesCommand.class));
    }

    @Test
    void canBeSwitchedOff() {

        runner.withPropertyValues(DISABLED)
            .withUserConfiguration(LocalStoreConfig.class, JdbcConfig.class)
            .run(context -> assertThat(context).doesNotHaveBean(FileReconciler.class)
                .doesNotHaveBean(FilesCommand.class));
    }

    @Test
    void aBackendThatCannotListSaysSoWhenTheCommandRuns() {

        runner.withUserConfiguration(OpaqueStoreConfig.class, JdbcConfig.class, AttachmentConfig.class).run(context -> {

            assertThat(context).hasSingleBean(FilesCommand.class);
            assertThatThrownBy(
                () -> context.getBean(FileReconciler.class).run(ReconcileOptions.report(), new NoListener()))
                .isInstanceOf(FileStorageException.class)
                .hasMessageContaining("cannot list its objects");
        });
    }

    @Test
    void reconcilesTheLocalStoreAgainstTheTablesTheApplicationOwns() throws Exception {

        final Path orphan = root.resolve(ORPHAN_PATH);

        Files.createDirectories(orphan.getParent());
        Files.writeString(orphan, "x");
        Files.writeString(root.resolve(KEPT_PATH), "y");
        final FileTime old = FileTime.from(Instant.now().minus(THREE_DAYS));

        Files.setLastModifiedTime(orphan, old);
        Files.setLastModifiedTime(root.resolve(KEPT_PATH), old);

        runner.withUserConfiguration(LocalStoreConfig.class, JdbcConfig.class, AttachmentConfig.class).run(context -> {

            final List<String> found
                = reconcile(context.getBean(JdbcClient.class), context.getBean(FileReconciler.class));

            assertThat(found).containsExactly(ORPHAN_PATH);
            assertThat(orphan).exists();
        });
    }

    // Records the one file the tables name, reconciles, and returns the orphans found as bucket/key.
    private static List<String> reconcile(final JdbcClient jdbc, final FileReconciler reconciler) {

        jdbc.sql("CREATE TABLE track_file (id UUID PRIMARY KEY, owner_id UUID, storage_key VARCHAR(500))").update();
        jdbc.sql("INSERT INTO track_file VALUES (?, ?, ?)")
            .params(UUID.randomUUID(), UUID.randomUUID(), "kept")
            .update();
        final List<String> found = new ArrayList<>();
        final ReconcileSummary summary = reconciler.run(ReconcileOptions.report(), new NoListener() {

            @Override
            public void orphan(final Orphan orphan) {

                found.add(orphan.bucket() + '/' + orphan.key());
            }
        });

        assertThat(summary.referenced()).isEqualTo(1);
        return found;
    }

    /** A listener that ignores everything. */
    static class NoListener implements ReconcileListener {

        @Override
        public void orphan(final Orphan orphan) {

            // ignored
        }

        @Override
        public void refused(final String bucket) {

            // ignored
        }

        @Override
        public void dangling(final DanglingRow row) {

            // ignored
        }
    }

    /** A local store. */
    @Configuration(proxyBeanMethods = false)
    static class LocalStoreConfig {

        @Bean
        FileStoragePort storage() {

            return new LocalFileStorage(root);
        }
    }

    /** A store that cannot list. */
    @Configuration(proxyBeanMethods = false)
    static class OpaqueStoreConfig {

        @Bean
        FileStoragePort storage() {

            return new FileStoragePort() {

                @Override
                public FileRef store(final FileStorageRequest request) {

                    throw new UnsupportedOperationException();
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

                    throw new UnsupportedOperationException();
                }
            };
        }
    }

    /** A blocking database client. */
    @Configuration(proxyBeanMethods = false)
    static class JdbcConfig {

        @Bean
        JdbcClient jdbc() {

            return JdbcClient.create(
                new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", ""));
        }
    }

    /** A reactive database client. */
    @Configuration(proxyBeanMethods = false)
    static class R2dbcConfig {

        @Bean
        DatabaseClient database() {

            return DatabaseClient.create(new H2ConnectionFactory(H2ConnectionConfiguration.builder()
                .inMemory(UUID.randomUUID().toString())
                .username("sa")
                .password("")
                .property(H2ConnectionOption.DB_CLOSE_DELAY, "-1")
                .build()));
        }
    }

    /** One attachment. */
    @Configuration(proxyBeanMethods = false)
    static class AttachmentConfig {

        @Bean
        AttachmentFileTables attachment() {

            return new AttachmentFileTables() {

                @Override
                public String attachment() {

                    return "Track";
                }

                @Override
                public String bucket() {

                    return "track";
                }

                @Override
                public List<FileKeyTable> tables() {

                    return List.of(new FileKeyTable("track_file", "id", "owner_id", "storage_key"));
                }
            };
        }
    }

    /** The application's own reader. */
    @Configuration(proxyBeanMethods = false)
    static class OwnReferencesConfig {

        @Bean
        StoredFileReferences ownReferences() {

            return new JdbcStoredFileReferences(
                JdbcClient.create(new DriverManagerDataSource("jdbc:h2:mem:own", "sa", "")));
        }
    }
}
