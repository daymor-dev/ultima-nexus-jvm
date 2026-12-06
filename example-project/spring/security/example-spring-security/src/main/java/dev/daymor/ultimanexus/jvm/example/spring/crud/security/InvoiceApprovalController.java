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

package dev.daymor.ultimanexus.jvm.example.spring.crud.security;

import java.util.Map;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A hand-written route beside the generated {@code Invoice} controller: approving an invoice is an
 * administrator's decision.
 *
 * <p>
 * The role is not checked here, and no method security is switched on. {@link InvoiceApprovalRoles} declares it, and
 * the
 * framework's filter chain refuses the request before this controller runs: {@code 401} without a token, {@code 403}
 * without the role. The handler therefore holds only what approving means.
 * </p>
 *
 * {@snippet :
 *
 * POST /api/invoices/{id}/approve  // ADMIN only
 * GET  /api/invoices/{id}/approval // any signed-in caller
 * }
 *
 * @param  approvals Records what was approved, so a refused request can be shown to have changed nothing.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@RestController
@RequestMapping("/invoices")
record InvoiceApprovalController(Approvals approvals) {

    /** The member naming the invoice. */
    private static final String INVOICE = "invoice";

    /** The member telling whether it was approved. */
    private static final String APPROVED = "approved";

    /**
     * Approves an invoice.
     *
     * @param  id The invoice.
     * @return    What was approved.
     */
    @PostMapping("/{id}/approve")
    Map<String, Object> approve(@PathVariable final UUID id) {

        approvals.approve(id);

        return Map.of(INVOICE, id, APPROVED, true);
    }

    /**
     * Reports whether an invoice was approved; open to any signed-in caller.
     *
     * @param  id The invoice.
     * @return    Whether it was approved.
     */
    @GetMapping("/{id}/approval")
    Map<String, Object> approval(@PathVariable final UUID id) {

        return Map.of(INVOICE, id, APPROVED, approvals.isApproved(id));
    }
}
