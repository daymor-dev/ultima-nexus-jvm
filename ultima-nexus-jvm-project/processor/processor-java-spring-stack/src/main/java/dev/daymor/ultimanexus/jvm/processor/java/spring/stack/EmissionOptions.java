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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;
import java.util.Objects;
import java.util.Set;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchConfig;
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ChildlessConfig;
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ExpiryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.persistence.PersistencePolicyDirective;
import dev.daymor.ultimanexus.jvm.processor.common.resilience.ResilienceDirective;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.schedule.ScheduledAction;

/**
 * Bundles the optional trailing inputs of the CRUD stack generation — the
 * patch-request members, the application-wide OpenAPI declarations, and the
 * resolved {@code @Async}, {@code @StoreFile}, batch, persistence-policy, and
 * {@code @Export} configurations — so the generation call site stays under
 * the framework's parameter-count ceiling.
 *
 * @param  patchRequestMembers the field names present in the generated
 *                             {@code *PatchRequest} record, or {@code null}
 *                             for SAME / SINGLE mode (full-shape patch
 *                             applier)
 * @param  openApi             the resolved application-wide OpenAPI
 *                             declarations (the {@code @ApiSecurity} scheme
 *                             set and the {@code @ApiInfo} block). Pass
 *                             {@link OpenApiOptions#disabled()} when neither
 *                             is present.
 * @param  asyncConfig         the resolved {@code @Async} configuration;
 *                             drives the {@code 202 Accepted}
 *                             write-operation overrides on the generated
 *                             controller. Pass {@link AsyncConfig#disabled()}
 *                             when {@code @Async} is absent.
 * @param  storeFileConfigs    the resolved {@code @StoreFile} declarations;
 *                             drives the generated file metadata entity,
 *                             repository, and sub-resource controller. Pass
 *                             {@link StoreFileConfig#disabled()} when
 *                             {@code @StoreFile} is absent.
 * @param  batchConfig         the resolved batch configuration; drives the
 *                             generated {@code {Entity}BatchJob} configuration
 *                             and {@code {Entity}BatchController}. Pass
 *                             {@link BatchConfig#disabled()} when no batch
 *                             annotation is present.
 * @param  policies            the per-entity policy selections — the
 *                             {@code @PersistencePolicy} guarding the store
 *                             call and the {@code @Resilience} guarding the
 *                             request path. Pass
 *                             {@link PolicyOptions#none()} when neither
 *                             annotation is present.
 * @param  operations          the extra entry points onto the generated
 *                             stack — the {@code @Export} downloads and the
 *                             {@code @Schedule} clock-driven invocations.
 *                             Pass {@link OperationOptions#none()} when
 *                             neither annotation is present.
 * @author                     Malcolm Rozé
 * @since                      0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "patchRequestMembers accessor returns an immutable Set.copyOf result from the canonical"
        + " constructor — SpotBugs cannot statically verify the wrap")
public record EmissionOptions(
    @Nullable Set<String> patchRequestMembers, OpenApiOptions openApi, AsyncConfig asyncConfig,
    StoreFileConfigs storeFileConfigs, BatchConfig batchConfig, PolicyOptions policies, OperationOptions operations) {

    /**
     * Canonical constructor performing null-validation on the non-nullable
     * components.
     *
     * @param patchRequestMembers the patch-request members (may be
     *                            {@code null} for SAME / SINGLE mode)
     * @param openApi             the resolved OpenAPI declarations
     * @param asyncConfig         the resolved async configuration
     * @param storeFileConfigs    the resolved store-file declarations
     * @param batchConfig         the resolved batch configuration
     * @param policies            the per-entity policy selections
     * @param operations          the extra entry points onto the stack
     */
    public EmissionOptions {

        Objects.requireNonNull(openApi, "openApi");
        Objects.requireNonNull(asyncConfig, "asyncConfig");
        Objects.requireNonNull(storeFileConfigs, "storeFileConfigs");
        Objects.requireNonNull(batchConfig, "batchConfig");
        Objects.requireNonNull(policies, "policies");
        Objects.requireNonNull(operations, "operations");

        if (patchRequestMembers != null) {

            patchRequestMembers = Set.copyOf(patchRequestMembers);
        }
    }

    /**
     * Returns the resolved {@code @PersistencePolicy} selection.
     *
     * @return the persistence-policy directive.
     */
    public PersistencePolicyDirective persistencePolicy() {

        return policies.persistencePolicy();
    }

    /**
     * Returns the resolved {@code @Resilience} selection.
     *
     * @return the resilience directive.
     */
    public ResilienceDirective resilience() {

        return policies.resilience();
    }

    /**
     * Returns the resolved application-wide OpenAPI security declaration.
     *
     * @return the API security configuration.
     */
    public ApiSecurityConfig apiSecurity() {

        return openApi.apiSecurity();
    }

    /**
     * Returns the resolved application-wide {@code @ApiInfo} block.
     *
     * @return the API info configuration.
     */
    public ApiInfoConfig apiInfo() {

        return openApi.apiInfo();
    }

    /**
     * Returns the resolved {@code @Export} configuration.
     *
     * @return the export configuration.
     */
    public ExportConfig exportConfig() {

        return operations.exportConfig();
    }

    /**
     * Returns the scheduled actions in declaration order.
     *
     * @return the scheduled actions, possibly empty.
     */
    public List<ScheduledAction> schedules() {

        return operations.schedules();
    }

    /**
     * Returns the {@code @Expires} purge declaration.
     *
     * @return the declaration, or {@code null} when the entity declares none.
     */
    public @Nullable ExpiryConfig expiry() {

        return operations.expiryConfig();
    }

    /**
     * Returns the {@code @PurgeChildless} purge declaration.
     *
     * @return the declaration, or {@code null} when the entity declares none.
     */
    public @Nullable ChildlessConfig childless() {

        return operations.childlessConfig();
    }

    /**
     * Returns the fully-disabled options — no patch-request members and the
     * OpenAPI, async, store-file, and batch configurations at their disabled
     * defaults. Used by the standalone test path.
     *
     * @return the disabled emission options.
     */
    public static EmissionOptions disabled() {

        return new EmissionOptions(null, OpenApiOptions.disabled(), AsyncConfig.disabled(), StoreFileConfigs.none(),
            BatchConfig.disabled(), PolicyOptions.none(), OperationOptions.none());
    }

    /**
     * Returns options for the standalone {@code @GenerateStack} path — the
     * resolved patch-request members, {@code @Async}, {@code @StoreFile}, and
     * batch configurations, with the OpenAPI configurations at their disabled
     * defaults.
     *
     * @param  patchRequestMembers the patch-request members, or {@code null}
     *                             for SAME / SINGLE mode.
     * @param  asyncConfig         the resolved async configuration.
     * @param  storeFileConfigs    the resolved store-file declarations.
     * @param  batchConfig         the resolved batch configuration.
     * @param  policies            the per-entity policy selections.
     * @param  operations          the extra entry points onto the stack.
     * @return                     the emission options.
     */
    public static EmissionOptions standalone(
        final @Nullable Set<String> patchRequestMembers, final AsyncConfig asyncConfig,
        final StoreFileConfigs storeFileConfigs, final BatchConfig batchConfig, final PolicyOptions policies,
        final OperationOptions operations) {

        return new EmissionOptions(patchRequestMembers, OpenApiOptions.disabled(), asyncConfig, storeFileConfigs,
            batchConfig, policies, operations);
    }
}
