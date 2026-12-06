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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiQuotaGovernor;

/**
 * Shows what is left of the AI quota, on the blocking stack.
 *
 * <p>
 * {@code 200} with the {@code QuotaStatus} (models, used, remaining, limit, reset instant, any block); {@code 401}
 * without a signed-in caller; {@code 403} without the configured role; {@code 503} with a typed body when the usage
 * ledger cannot be read.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/admin/quota
 * // -> 200 {"chat":[{"model":"m","used":3,"remaining":497,"limit":500,"resetsAt":"2026-11-01T07:00:00Z"}], ...}
 * }
 *
 * @author Malcolm Rozé
 * @see    AdminProperties
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.admin.path:/admin}/quota")
public class QuotaAdminController {

    /** Reports what could not be read. */
    private static final Logger LOG = LoggerFactory.getLogger(QuotaAdminController.class);

    /** The governor whose status is shown. */
    private final AiQuotaGovernor governor;

    /** The authority a caller needs. */
    private final String authority;

    /**
     * Creates the controller.
     *
     * @param quotaGovernor the governor whose status is shown.
     * @param properties    the settings, whose ai-quota group names the role.
     */
    public QuotaAdminController(final AiQuotaGovernor quotaGovernor, final AdminProperties properties) {

        this.governor = quotaGovernor;
        this.authority = Objects.requireNonNull(properties.aiQuota().authority(), "ai-quota role");
    }

    /**
     * Shows the quota status.
     *
     * @return the status, 401, 403 or 503.
     */
    @GetMapping
    public CompletionStage<ResponseEntity<Object>> quota() {

        final AdminDecision decision
            = AdminDecision.of(SecurityContextHolder.getContext().getAuthentication(), authority);

        if (decision != AdminDecision.ALLOWED) {

            return CompletableFuture.completedFuture(AdminResponses.refused(decision));
        }
        return governor.status()
            .toFuture()
            .<ResponseEntity<Object>>thenApply(ResponseEntity::ok)
            .exceptionally(failure -> {

                LOG.warn("The AI quota status could not be read.", failure);
                return AdminResponses.error(HttpStatus.SERVICE_UNAVAILABLE, AdminError.quotaUnavailable());
            });
    }
}
