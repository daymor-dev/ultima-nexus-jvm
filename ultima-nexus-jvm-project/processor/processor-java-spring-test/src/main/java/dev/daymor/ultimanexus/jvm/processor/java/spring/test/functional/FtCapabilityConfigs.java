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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchConfig;
import dev.daymor.ultimanexus.jvm.processor.common.batch.SourceBatchConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheControlSpec;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.SourceEventsConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityResolver;
import dev.daymor.ultimanexus.jvm.processor.common.security.SourceOwnershipConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.SourceStoreFileConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScopeReader;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceDetector;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Bundle of the entity-level facts a functional-test mixin gates on, resolved
 * once from the source element and threaded into
 * {@link EntityFunctionalTestEmitter} as one parameter.
 *
 * <p>
 * These facts are declared by their own annotation, or read from the source
 * declaration itself, rather than carried on the entity metadata or the
 * structural surface flags, so the emitter cannot derive them. Resolving them
 * together keeps each new capability mixin from widening the emitter's
 * parameter list.
 * </p>
 *
 * @param  storeFile            the {@code @StoreFile} attachment the suite
 *                              exercises: the first one clients upload to
 *                              whose uploads are stored as sent
 * @param  events               the resolved {@code @Events} configuration
 * @param  cacheControl         the resolved HTTP {@code Cache-Control}
 *                              emission plan for a {@code @Cached} entity
 * @param  batch                the resolved {@code @BatchImport} /
 *                              {@code @BatchExport} configuration
 * @param  guardedModel         whether the domain model declares a
 *                              constructor of its own, which may reject a
 *                              value before it reaches the database
 * @param  filterRequiredPolicy the entity's
 *                              {@code @Bulk(filterRequiredPolicy)}, or
 *                              {@link BulkSafety#INHERIT} when it defers to
 *                              the runtime configuration
 * @param  apiSecurityDeclared  whether the application the entity belongs to
 *                              declares {@code @ApiSecurity}, which is what
 *                              gives a secured entity's operations a security
 *                              requirement in the OpenAPI document
 * @author                      Malcolm Rozé
 * @since                       0.9.0
 */
public record FtCapabilityConfigs(
    StoreFileConfig storeFile, EventsConfig events, CacheControlSpec cacheControl, BatchConfig batch,
    boolean guardedModel, BulkSafety filterRequiredPolicy, boolean apiSecurityDeclared) {

    /**
     * Resolves every capability configuration for the entity.
     *
     * @param  element              the entity source element
     * @param  environment          the host compiler environment
     * @param  filterRequiredPolicy the entity's resolved
     *                              {@code @Bulk(filterRequiredPolicy)}
     * @param  headerOnlyCache      whether the entity's stack has no service-tier cache (the reactive stack), so
     *                              {@code @Cached} is the {@code Cache-Control} header alone
     * @return                      the resolved capability bundle
     */
    public static FtCapabilityConfigs resolve(
        final SourceType element, final SourceEnvironment environment, final BulkSafety filterRequiredPolicy,
        final boolean headerOnlyCache) {

        // The suite uploads content it made up, which an inspector or a derivation would refuse, so it
        // exercises the first attachment that stores what it is sent.
        return new FtCapabilityConfigs(SourceStoreFileConfigReader.readAll(element).firstUnexamined(),
            SourceEventsConfigReader.read(element, null), cacheControl(element, headerOnlyCache),
            SourceBatchConfigReader.read(element), environment.declaresConstructor(element), filterRequiredPolicy,
            apiSecurityDeclared(element));
    }

    // The scope is derived exactly as the controller derives it: a secured entity, or one whose rows belong to a
    // caller or a tenant, is private, so the suite asserts the header the controller actually emits.
    static CacheControlSpec cacheControl(final SourceType element, final boolean headerOnlyCache) {

        final boolean requestScopedRows
            = SourceOwnershipConfigReader.read(element).enabled() || TenantScopeReader.read(element).enabled();
        final boolean callerScoped = ControllerSurfaceDetector.hasSecuredAnnotation(element) || requestScopedRows;

        if (headerOnlyCache) {

            return CacheControlSpec.resolveHeaderOnly(CachedConfigResolver.resolve(element), callerScoped);
        }
        return CacheControlSpec.resolveBlocking(CachedConfigResolver.resolve(element), callerScoped, requestScopedRows);
    }

    // The per-operation security requirement is woven from the @ApiSecurity of the application type the entity is
    // declared in, so the declaration is found on the entity's enclosing types, the way the application generator
    // hands it down.
    static boolean apiSecurityDeclared(final SourceType element) {

        for (Optional<SourceType> type = Optional.of(element); type.isPresent(); type = type.get().enclosingType()) {

            if (ApiSecurityResolver.resolve(type.get()).enabled()) {

                return true;
            }
        }
        return false;
    }
}
