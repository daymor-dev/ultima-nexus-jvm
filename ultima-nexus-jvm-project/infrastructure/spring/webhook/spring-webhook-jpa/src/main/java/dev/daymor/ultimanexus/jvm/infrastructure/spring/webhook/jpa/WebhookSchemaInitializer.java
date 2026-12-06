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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.jpa;

import java.util.List;
import java.util.Objects;

import javax.sql.DataSource;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.jdbc.init.DataSourceScriptDatabaseInitializer;
import org.springframework.boot.sql.init.DatabaseInitializationMode;
import org.springframework.boot.sql.init.DatabaseInitializationSettings;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookSchemaScript;

/**
 * Provisions the subscription-registry and delivery tables at startup.
 *
 * <p>
 * The script is idempotent, so an application that already manages these
 * tables through its own migrations keeps that definition and this
 * initializer becomes a no-op.
 * </p>
 *
 * {@snippet :
 *
 * WebhookSchemaInitializer initializer = new WebhookSchemaInitializer(dataSource);
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcWebhookSubscriptionStore
 * @since  0.9.0
 */
public class WebhookSchemaInitializer implements SmartInitializingSingleton {

    /** The data source the table is provisioned on. */
    private final DataSource dataSource;

    /**
     * Creates an initializer over the application's data source.
     *
     * @param dataSource the data source the tables are provisioned in.
     */
    public WebhookSchemaInitializer(final DataSource dataSource) {

        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    /**
     * Runs the schema script once the container's singletons exist.
     */
    @Override
    public void afterSingletonsInstantiated() {

        new DataSourceScriptDatabaseInitializer(dataSource, settings()).initializeDatabase();
    }

    private static DatabaseInitializationSettings settings() {

        final DatabaseInitializationSettings settings = new DatabaseInitializationSettings();
        settings.setSchemaLocations(List.of(WebhookSchemaScript.LOCATION));
        settings.setContinueOnError(false);
        // ALWAYS, not the EMBEDDED default: subscriptions and their pending deliveries live on a real database, so
        // the default would skip the script on every deployment that matters and leave the tables absent.
        settings.setMode(DatabaseInitializationMode.ALWAYS);
        return settings;
    }
}
