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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyreactive;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantDirectory;

/**
 * The tenants the example application works for.
 *
 * <p>
 * Work that runs on a schedule over tenant-scoped rows runs once per tenant the application lists: the nightly expiry
 * of {@link Notice} visits each of them with that tenant in the context of its run. A real application lists its
 * tenants from its own tenant table; this example reads them from {@code example.tenancy.tenants}. A tenant left out
 * of the list is not swept.
 * </p>
 *
 * {@snippet :
 *
 * List<String> tenants = tenantDirectory.tenants();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
public class ExampleTenants {

    /**
     * Declares the tenant directory.
     *
     * @param  tenants the configured tenant identifiers.
     * @return         the directory listing them.
     */
    @Bean
    TenantDirectory tenantDirectory(@Value("${example.tenancy.tenants}") final List<String> tenants) {

        final List<String> listed = List.copyOf(tenants);

        return () -> listed;
    }
}
