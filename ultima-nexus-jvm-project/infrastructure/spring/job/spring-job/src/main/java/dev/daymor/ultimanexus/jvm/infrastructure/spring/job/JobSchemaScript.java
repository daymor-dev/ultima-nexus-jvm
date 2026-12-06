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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

/**
 * Names the one schema script provisioning the background-job table.
 *
 * <p>
 * Every store backend runs the same idempotent script — the blocking one over
 * a {@code DataSource}, the reactive one over an R2DBC connection factory —
 * so the queue's table never differs with the stack the application runs on.
 * </p>
 *
 * {@snippet :
 *
 * settings.setSchemaLocations(List.of(JobSchemaScript.LOCATION));
 * }
 *
 * @author Malcolm Rozé
 * @see    JobRuntimeHintsRegistrar
 * @since  0.9.0
 */
public final class JobSchemaScript {

    /** The script's path inside the jar, as a resource hint names it. */
    public static final String RESOURCE = "dev/daymor/ultimanexus/jvm/infrastructure/spring/job/job-schema.sql";

    /** The script's Spring resource location, as a script initializer loads it. */
    public static final String LOCATION = "classpath:" + RESOURCE;

    private JobSchemaScript() {

        // Not instantiable
    }
}
