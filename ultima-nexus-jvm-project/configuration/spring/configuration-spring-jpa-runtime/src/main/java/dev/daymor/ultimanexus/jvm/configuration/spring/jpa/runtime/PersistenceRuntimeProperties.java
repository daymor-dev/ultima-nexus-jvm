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

package dev.daymor.ultimanexus.jvm.configuration.spring.jpa.runtime;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The persistence-runtime configuration of an application under the {@code ultima-nexus.persistence}
 * prefix: what happens to the schema at startup and two Hibernate session settings.
 *
 * <p>
 * Each key translates into the Spring-native setting named on its component, through
 * {@link PersistenceRuntimeWrapperPostProcessor}. The native keys keep working and win where an
 * application sets both. A key left unset contributes nothing, so the framework default (or Spring
 * Boot's) applies.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.persistence.schema-mode = validate
 * ultima-nexus.persistence.open-in-view = false
 * ultima-nexus.persistence.batch-fetch-size = 32
 * }
 *
 * @param  schemaMode     what Hibernate does with the schema at startup; translates into
 *                        {@code spring.jpa.hibernate.ddl-auto}.
 * @param  openInView     whether the persistence context stays open for the whole web request;
 *                        translates into {@code spring.jpa.open-in-view}.
 * @param  batchFetchSize how many pending lazy references Hibernate initialises per statement;
 *                        translates into {@code spring.jpa.properties.hibernate.default_batch_fetch_size}.
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
@ConfigurationProperties(prefix = PersistenceRuntimeProperties.PREFIX)
public record PersistenceRuntimeProperties(
    @Nullable SchemaMode schemaMode, @Nullable Boolean openInView, @Nullable Integer batchFetchSize) {

    /** The configuration-property prefix. */
    public static final String PREFIX = "ultima-nexus.persistence";

    /**
     * What Hibernate does with the database schema at startup.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum SchemaMode {

        /** Leaves the schema untouched. */
        NONE("none"),

        /** Checks the schema against the entities and fails the start on a mismatch. */
        VALIDATE("validate"),

        /** Adds what the entities need and keeps existing structures. */
        UPDATE("update"),

        /** Drops and recreates the schema at startup. */
        CREATE("create"),

        /** Creates the schema at startup and drops it at shutdown. */
        CREATE_DROP("create-drop");

        /** The value of {@code spring.jpa.hibernate.ddl-auto}. */
        private final String ddlAuto;

        SchemaMode(final String hibernateValue) {

            this.ddlAuto = hibernateValue;
        }

        /**
         * Returns the {@code spring.jpa.hibernate.ddl-auto} value of this mode.
         *
         * @return the Hibernate value.
         */
        public String hibernateValue() {

            return ddlAuto;
        }
    }
}
