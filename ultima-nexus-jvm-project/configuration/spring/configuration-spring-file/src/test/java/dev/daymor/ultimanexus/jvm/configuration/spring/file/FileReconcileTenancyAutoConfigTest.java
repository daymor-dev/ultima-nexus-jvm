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

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentFileTables;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.DirectoryTenantRuns;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantRuns;
import dev.daymor.ultimanexus.jvm.infrastructure.file.local.LocalFileStorage;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.DanglingRow;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.FileReconciler;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.Orphan;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.ReconcileListener;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.ReconcileOptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for how {@link FileReconcileAutoConfig} reconciles the attachments of tenant-scoped entities whose
 * tables exist once in every tenant's schema: once per tenant of the application's directory, or not at all.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileReconcileTenancyAutoConfigTest {

    /** The first tenant of the directory. */
    private static final String ACME = "acme";

    /** The second tenant of the directory. */
    private static final String GLOBEX = "globex";

    /** The bucket of the schema-isolated attachment. */
    private static final String BUCKET = "receipt";

    /** The store's root, per test. */
    @TempDir
    private static Path root;

    /** The runner over the auto-configuration. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(FileReconcileAutoConfig.class))
            .withUserConfiguration(StoreConfig.class, SchemaAttachmentConfig.class);

    @Test
    void shouldReconcileEachTenantWhenTheApplicationPublishesItsTenants() {

        runner.withUserConfiguration(TenantsConfig.class).run(context -> {

            assertThat(context.getBean(FileReconciler.class).buckets()).containsExactly(BUCKET);
            assertThat(context.getBean(TenantRuns.class).tenants()).containsExactly(ACME, GLOBEX);
        });
    }

    @Test
    void shouldRefuseSchemaIsolatedAttachmentsWhenTheApplicationListsNoTenants() {

        runner.run(context -> {

            assertThat(context).doesNotHaveBean(TenantRuns.class);
            final FileReconciler reconciler = context.getBean(FileReconciler.class);

            assertThatThrownBy(() -> reconciler.run(ReconcileOptions.report(), new QuietListener()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("TenantDirectory");
        });
    }

    /** A listener that ignores everything. */
    private static final class QuietListener implements ReconcileListener {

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

    /** A local store and a database. */
    @Configuration(proxyBeanMethods = false)
    static class StoreConfig {

        @Bean
        FileStoragePort storage() {

            return new LocalFileStorage(root);
        }

        @Bean
        JdbcClient jdbc() {

            return JdbcClient.create(
                new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", ""));
        }
    }

    /** The tenants of the application. */
    @Configuration(proxyBeanMethods = false)
    static class TenantsConfig {

        @Bean
        TenantRuns tenantRuns() {

            return new DirectoryTenantRuns(() -> List.of(ACME, GLOBEX), new HeldTenant());
        }
    }

    /** An attachment whose tables exist in each tenant's schema. */
    @Configuration(proxyBeanMethods = false)
    static class SchemaAttachmentConfig {

        @Bean
        AttachmentFileTables schemaAttachment() {

            return new AttachmentFileTables() {

                @Override
                public String attachment() {

                    return "Receipt";
                }

                @Override
                public String bucket() {

                    return BUCKET;
                }

                @Override
                public List<FileKeyTable> tables() {

                    return List.of(new FileKeyTable("receipt_file", "id", "owner_id", "storage_key"));
                }

                @Override
                public boolean perTenantSchema() {

                    return true;
                }
            };
        }
    }

    /** A tenant holder that is not thread-bound. */
    private static final class HeldTenant implements TenantContext {

        /** The bound tenant. */
        private final AtomicReference<Object> tenant = new AtomicReference<>();

        @Override
        public void set(final Object value) {

            tenant.set(value);
        }

        @Override
        public Optional<Object> getCurrentTenant() {

            return Optional.ofNullable(tenant.get());
        }

        @Override
        public void clear() {

            tenant.set(null);
        }
    }
}
