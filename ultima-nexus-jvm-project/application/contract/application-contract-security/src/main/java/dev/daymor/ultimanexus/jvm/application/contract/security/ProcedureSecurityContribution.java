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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.List;

/**
 * Vendor-neutral SPI carrying the per-procedure authorisation rules of a
 * remote-procedure endpoint, derived from its entity's {@code @Secured}
 * declaration at compile time.
 *
 * <p>
 * The peer of {@link EntitySecurityContribution} for transports that
 * dispatch on a procedure rather than on a route. A generated gRPC
 * service for a {@code @Secured} entity implements it, and the
 * framework's gRPC security configuration collects every implementation
 * and installs one rule per procedure ahead of its catch-all — so the
 * decision is taken by the transport's security interceptor before the
 * request message is even read, exactly as the HTTP filter chain decides
 * before a request body is parsed.
 * </p>
 *
 * <p>
 * The contract names no security library: the rules are plain data, and
 * how they are enforced belongs to whichever runtime collects them.
 * </p>
 *
 * {@snippet :
 * public class OrderGrpcService extends OrderServiceGrpc.OrderServiceImplBase
 *     implements ProcedureSecurityContribution {
 *
 *     @Override
 *     public List<ProcedureAccessRule> procedureAccessRules() {
 *
 *         return List.of(new ProcedureAccessRule("shop.OrderService/GetOrder", List.of("CLERK")),
 *             new ProcedureAccessRule("shop.OrderService/CreateOrder", List.of("MANAGER")));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ProcedureAccessRule
 * @see    EntitySecurityContribution
 * @since  0.9.0
 */
@FunctionalInterface
public interface ProcedureSecurityContribution {

    /**
     * The rules guarding each procedure the endpoint publishes.
     *
     * @return One rule per published procedure; never {@code null}.
     */
    List<ProcedureAccessRule> procedureAccessRules();
}
