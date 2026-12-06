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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook;

/**
 * Names the one schema script provisioning the subscription registry and
 * delivery record.
 *
 * <p>
 * Every store backend runs the same idempotent script — the blocking one over
 * a {@code DataSource}, the reactive one over an R2DBC connection factory —
 * so the tables a consumer's subscriptions live in never differ with the
 * stack the application runs on.
 * </p>
 *
 * {@snippet :
 *
 * settings.setSchemaLocations(List.of(WebhookSchemaScript.LOCATION));
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookRuntimeHintsRegistrar
 * @since  0.9.0
 */
public final class WebhookSchemaScript {

    /**
     * The script's path inside the jar, as a resource hint names it.
     */
    public static final String RESOURCE = "dev/daymor/ultimanexus/jvm/infrastructure/spring/webhook/webhook-schema.sql";

    /**
     * The script's Spring resource location, as a script initializer loads
     * it.
     */
    public static final String LOCATION = "classpath:" + RESOURCE;

    private WebhookSchemaScript() {

        // Not instantiable
    }
}
