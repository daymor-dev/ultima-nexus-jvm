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

package dev.daymor.ultimanexus.jvm.application.contract.event;

import java.util.Objects;

/**
 * Two bound scopes released together: the later one first, then the earlier
 * one. Releasing a scope only puts a previous binding back, so it does not
 * fail.
 *
 * @param  tenant    the scope bound first.
 * @param  principal the scope bound second.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
record CombinedScope(InboundTenantBinder.Scope tenant, InboundTenantBinder.Scope principal)
    implements InboundTenantBinder.Scope {

    CombinedScope {

        Objects.requireNonNull(tenant, "tenant");
        Objects.requireNonNull(principal, "principal");
    }

    @Override
    public void close() {

        principal.close();
        tenant.close();
    }
}
