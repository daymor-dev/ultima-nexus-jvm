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

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.security.RoleGatedEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.RoleRequirement;

/**
 * Declares who may use the hand-written approval route.
 *
 * <p>
 * A {@link RoleGatedEndpointContribution} only adds a requirement: every other route is judged as before, and the
 * generated {@code Invoice} routes keep the rule of their {@code @SecuredCrudApi}. The path is relative to the API
 * prefix, like the entity base paths, so changing the prefix does not break it.
 * </p>
 *
 * {@snippet :
 *
 * RoleRequirement.ofMethod("POST", "/invoices/{id}/approve", "ADMIN");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class InvoiceApprovalRoles {

    /**
     * Only an administrator approves an invoice.
     *
     * @return The contribution.
     */
    @Bean
    RoleGatedEndpointContribution approvalIsAdminOnly() {

        return () -> List.of(RoleRequirement.ofMethod("POST", "/invoices/{id}/approve", "ADMIN"));
    }
}
