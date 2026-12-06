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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.aiquota;

/**
 * Where the DDL of the usage table lives, for an application that provisions
 * its schema with its own migration tool instead of the initializer.
 *
 * {@snippet :
 *
 * settings.setSchemaLocations(List.of(AiUsageSchemaScript.LOCATION));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AiUsageSchemaScript {

    /** The classpath resource holding the idempotent {@code CREATE TABLE IF NOT EXISTS} statement. */
    public static final String RESOURCE = "dev/daymor/ultimanexus/jvm/infrastructure/r2dbc/aiquota/ai-usage-schema.sql";

    /** The resource as a Spring location. */
    public static final String LOCATION = "classpath:" + RESOURCE;

    private AiUsageSchemaScript() {

        // Not instantiable
    }
}
