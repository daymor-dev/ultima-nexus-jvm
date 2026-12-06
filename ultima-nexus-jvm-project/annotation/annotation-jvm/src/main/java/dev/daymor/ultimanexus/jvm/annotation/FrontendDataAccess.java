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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * How a generated frontend reaches its data — the monorepo / multi-repo choice.
 *
 * <p>
 * Chosen on {@link GenerateFrontend#dataAccess()}. A {@link #SERVICE} frontend
 * binds to the entity's in-process input ports and is the default for a
 * fullstack application deployed as one unit. A {@link #CLIENT} frontend binds
 * to the entity's generated typed client over HTTP, so a frontend-only module
 * can render against a remote backend; it requires the entity to also carry
 * {@link GenerateClient}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    GenerateFrontend
 * @see    GenerateClient
 * @since  0.9.0
 */
public enum FrontendDataAccess {

    /**
     * Bind generated views to the in-process application ports — the fullstack,
     * monorepo topology with no network hop between frontend and backend.
     */
    SERVICE,

    /**
     * Bind generated views to the entity's generated typed client over HTTP —
     * the frontend-only, multi-repo topology against a remote backend. Requires
     * {@link GenerateClient} on the same entity.
     */
    CLIENT
}
