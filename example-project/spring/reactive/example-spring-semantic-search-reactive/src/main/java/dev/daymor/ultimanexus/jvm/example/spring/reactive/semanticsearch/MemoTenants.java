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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.semanticsearch;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantDirectory;

/**
 * The tenants of the example, the ones the embedding indexer sweeps the tenant-scoped memos for, one at a time.
 *
 * <p>
 * A real application lists them from its own tenant table; the example names them in
 * {@code semantic-search-example.tenants}.
 * </p>
 *
 * @param  tenants the tenant identifiers.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@ConfigurationProperties("semantic-search-example")
public record MemoTenants(List<String> tenants) implements TenantDirectory {

    /**
     * Copies the tenants.
     */
    public MemoTenants {

        tenants = List.copyOf(tenants);
    }
}
