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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiQuotaGovernor;

/**
 * Shows what is left of the AI quota, on the reactive stack.
 *
 * <p>
 * The same route, statuses and body as {@link QuotaAdminController}.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/admin/quota
 * // -> 200 {"chat":[...],"embedding":{...},"exhausted":false,"resumeAt":null}
 * }
 *
 * @author Malcolm Rozé
 * @see    AdminProperties
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.admin.path:/admin}/quota")
public class ReactiveQuotaAdminController {

    /** Reports what could not be read. */
    private static final Logger LOG = LoggerFactory.getLogger(ReactiveQuotaAdminController.class);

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
    public ReactiveQuotaAdminController(final AiQuotaGovernor quotaGovernor, final AdminProperties properties) {

        this.governor = quotaGovernor;
        this.authority = Objects.requireNonNull(properties.aiQuota().authority(), "ai-quota role");
    }

    /**
     * Shows the quota status.
     *
     * @return the status, 401, 403 or 503.
     */
    @GetMapping
    public Mono<ResponseEntity<Object>> quota() {

        return ReactiveAdminDecisions.of(authority).flatMap(decision -> {

            if (decision != AdminDecision.ALLOWED) {

                return Mono.just(AdminResponses.refused(decision));
            }
            return governor.status().<ResponseEntity<Object>>map(ResponseEntity::ok).onErrorResume(failure -> {

                LOG.warn("The AI quota status could not be read.", failure);
                return Mono.just(AdminResponses.error(HttpStatus.SERVICE_UNAVAILABLE, AdminError.quotaUnavailable()));
            });
        });
    }
}
