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

import java.time.Clock;
import java.util.Optional;
import java.util.stream.Stream;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.r2dbc.core.DatabaseClient;
import picocli.CommandLine;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentFileTables;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileInventoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileInventorySource;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantRuns;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.FileReconciler;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.FilesCommand;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.JdbcStoredFileReferences;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.R2dbcStoredFileReferences;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.StoredFileReferences;

/**
 * Wires the {@code files reconcile} command: the store's inventory, the reader of the file tables, the
 * {@link FileReconciler} and the {@link FilesCommand} group.
 *
 * <p>
 * The inventory is the one the active storage backend offers (the local and S3 backends do); a custom
 * backend that does not gets an inventory that says so when the command runs, instead of the command being absent
 * and the administrator guessing why. The tables are read through the application's {@link DatabaseClient} on a
 * reactive stack and its {@link JdbcClient} on a blocking one; an application declaring its own
 * {@link StoredFileReferences} replaces both. The command itself is registered with the framework's command-line
 * transport and runs only when the application is started with it. Turn it off with
 * {@code ultima-nexus.file.reconcile.enabled=false}.
 * </p>
 *
 * {@snippet :
 *
 * // java -jar app.jar files reconcile lists
 * // java -jar app.jar files reconcile --delete removes orphans older than 24 hours
 * }
 *
 * @author Malcolm Rozé
 * @see    FileReconciler
 * @since  0.9.0
 */
@AutoConfiguration(after = {
    FileStorageAutoConfig.class, S3FileStorageAutoConfig.class, ReactiveFileStorageAutoConfig.class,
    ReactiveS3FileStorageAutoConfig.class
}, afterName = {
    "org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration",
    "org.springframework.boot.r2dbc.autoconfigure.R2dbcAutoConfiguration",
    "org.springframework.boot.data.r2dbc.autoconfigure.DataR2dbcAutoConfiguration"
})
@ConditionalOnClass({
    FileReconciler.class, CommandLine.class
})
@ConditionalOnProperty(
    prefix = "ultima-nexus.file.reconcile",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class FileReconcileAutoConfig {

    /**
     * The reconciler.
     *
     * @param  inventories the inventories the application declares, when any.
     * @param  blocking    the blocking storage port, when the application has one.
     * @param  reactive    the reactive storage port, when the application has one.
     * @param  references  the reader of the file tables.
     * @param  attachments the attachments the processor generated.
     * @param  tenantRuns  runs the reconciliation once per tenant, when the application has tenants.
     * @return             the reconciler, measuring age with the system clock, over the application's own inventory or
     *                     else over the active storage backend when it can list its objects.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(StoredFileReferences.class)
    public FileReconciler ultimaNexusFileReconciler(
        final ObjectProvider<FileInventoryPort> inventories, final ObjectProvider<FileStoragePort> blocking,
        final ObjectProvider<ReactiveFileStoragePort> reactive, final StoredFileReferences references,
        final ObjectProvider<AttachmentFileTables> attachments, final ObjectProvider<TenantRuns> tenantRuns) {

        final FileInventoryPort inventory = Optional.ofNullable(inventories.getIfUnique())
            .or(() -> Stream.of(blocking.getIfAvailable(), reactive.getIfAvailable())
                .map(FileReconcileAutoConfig::inventoryOf)
                .flatMap(Optional::stream)
                .findFirst())
            .orElseGet(UnsupportedInventory::new);

        return new FileReconciler(inventory, references, attachments.orderedStream().toList(), Clock.systemUTC(),
            tenantRuns.getIfAvailable());
    }

    /**
     * The {@code files} command group.
     *
     * @return the group, picked up by the command-line transport.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(FileReconciler.class)
    public FilesCommand ultimaNexusFilesCommand() {

        return new FilesCommand();
    }

    // The inventory a storage backend offers: its own source (the shipped backends), or the backend itself.
    private static Optional<FileInventoryPort> inventoryOf(final Object storage) {

        if (storage instanceof FileInventorySource source) {

            return Optional.of(source.inventory());
        }

        if (storage instanceof FileInventoryPort port) {

            return Optional.of(port);
        }
        return Optional.empty();
    }

    /** The reader of the file tables on a reactive stack. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(DatabaseClient.class)
    static class R2dbcReferences {

        /**
         * The R2DBC reader. Each query carries the tenant bound to the calling thread in its context, which a
         * command-line reconciliation of tenant schemas relies on; without a tenancy runtime none is bound.
         *
         * @param  database the application's R2DBC client.
         * @param  context  the tenant holder, when the tenancy runtime is enabled.
         * @return          the reader.
         */
        @Bean
        @ConditionalOnBean(DatabaseClient.class)
        @ConditionalOnMissingBean(StoredFileReferences.class)
        public StoredFileReferences ultimaNexusR2dbcStoredFileReferences(
            final DatabaseClient database, final ObjectProvider<TenantContext> context) {

            return new R2dbcStoredFileReferences(database,
                () -> Optional.ofNullable(context.getIfAvailable())
                    .map(TenantContext::getCurrentTenantId)
                    .orElse(null));
        }
    }

    /** The reader of the file tables on a blocking stack. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(JdbcClient.class)
    static class JdbcReferences {

        /**
         * The JDBC reader.
         *
         * @param  jdbc the application's JDBC client.
         * @return      the reader.
         */
        @Bean
        @ConditionalOnBean(JdbcClient.class)
        @ConditionalOnMissingBean(StoredFileReferences.class)
        public StoredFileReferences ultimaNexusJdbcStoredFileReferences(final JdbcClient jdbc) {

            return new JdbcStoredFileReferences(jdbc);
        }
    }
}
