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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.List;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * The per-entity facts every generated tier is shaped by.
 *
 * <p>
 * These are resolved once per entity and threaded to each tier, so a suite
 * and the application it exercises cannot disagree about which operations
 * exist, which roles guard them, or how the entity is keyed.
 * </p>
 *
 * {@snippet :
 * EntityTestInputs inputs = EntityTestInputs.resolve(element, metadata, queryConfig, bulkConfig, environment);
 *
 * if (inputs.flags().writes().hasAction()) {
 *
 *     System.out.println(inputs.securityRoles().readRoles());
 * }
 * }
 *
 * @param  flags                the resolved controller-surface flags
 * @param  securityRoles        the roles guarding the generated endpoints
 * @param  keyShapes            the resolved id shapes the suites seed with
 * @param  asyncConfig          the resolved async configuration
 * @param  filterRequiredPolicy the entity's {@code @Bulk(filterRequiredPolicy)},
 *                              or {@link BulkSafety#INHERIT} when it defers
 *                              to the runtime configuration
 * @author                      Malcolm Rozé
 * @since                       0.9.0
 */
record EntityTestInputs(
    ControllerSurfaceFlags flags, SecurityRolesResolver.SecurityRoles securityRoles,
    TestKeyShapeResolver.KeyShapes keyShapes, AsyncConfig asyncConfig, BulkSafety filterRequiredPolicy) {

    /**
     * Resolves every per-entity input from the declaration.
     *
     * @param  element            the entity declaration
     * @param  metadata           the resolved entity metadata
     * @param  queryConfig        the resolved query block
     * @param  bulkConfig         the resolved bulk block
     * @param  versioningStrategy the API versioning strategy
     * @param  environment        the source environment
     * @param  roundTypes         the declarations in the current round
     * @return                    the resolved inputs
     */
    static EntityTestInputs resolve(
        final SourceType element, final EntityMetadata metadata, final QueryConfig queryConfig,
        final BulkConfig bulkConfig, final String versioningStrategy, final SourceEnvironment environment,
        final List<? extends SourceType> roundTypes) {

        final ControllerSurfaceDetector.EntityHints hints
            = new ControllerSurfaceDetector.EntityHints(ControllerSurfaceDetector.hasSecuredAnnotation(element),
                ControllerSurfaceDetector.hasCachedAnnotation(element),
                ControllerSurfaceDetector.hasObservedAnnotation(element));
        return new EntityTestInputs(
            ControllerSurfaceDetector.detect(metadata, queryConfig, bulkConfig, hints, versioningStrategy, environment),
            SecurityRolesResolver.resolve(element, roundTypes, TenantResolverOption.from(environment.options())),
            TestKeyShapeResolver.resolveKeyShapes(element, environment), AsyncConfigResolver.resolve(element),
            bulkConfig.safety().filterRequired());
    }
}
