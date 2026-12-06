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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

/**
 * Adds the hook overrides a generated functional test needs for the capabilities an entity opts into — events,
 * cache headers, batch jobs, bulk partial failures, the filter-required policy, stored files and HTTP
 * downstreams — each switching on the mixin tests that apply to it.
 *
 * {@snippet :
 *
 * FtCapabilityHooks.addAll(typeBuilder, metadata, flags, queryConfig, capabilities, asyncConfig, target);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FtCapabilityHooks {

    private FtCapabilityHooks() {

        // Not instantiable
    }

    /**
     * Adds every capability hook the entity's configuration calls for.
     *
     * @param typeBuilder  the functional test class under construction.
     * @param metadata     the entity metadata.
     * @param flags        the resolved surface flags.
     * @param queryConfig  the entity's query configuration.
     * @param capabilities the resolved capability configurations.
     * @param asyncConfig  the entity's async-operation configuration.
     * @param target       where the rows the write suites name are seeded.
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final QueryConfig queryConfig, final FtCapabilityConfigs capabilities, final AsyncConfig asyncConfig,
        final SeedTarget target) {

        EventsAccessMethods.addAll(typeBuilder, metadata, flags, capabilities.events());
        CacheAccessMethods.addExpectedCacheControlValue(typeBuilder, flags, capabilities.cacheControl());
        BatchAccessMethods.addAll(typeBuilder, metadata, flags, capabilities.batch());
        BulkDeferredFailureAccessMethods.addAll(typeBuilder, metadata, flags, capabilities.guardedModel(), asyncConfig,
            target);
        UnfilteredWriteAccessMethods.addOutcomes(typeBuilder, metadata, flags, queryConfig,
            capabilities.filterRequiredPolicy());
        StoreFileAccessMethods.addAll(typeBuilder, metadata, flags, capabilities.storeFile());
        HttpDownstreamAccessMethods.addAll(typeBuilder, metadata, flags);
    }
}
