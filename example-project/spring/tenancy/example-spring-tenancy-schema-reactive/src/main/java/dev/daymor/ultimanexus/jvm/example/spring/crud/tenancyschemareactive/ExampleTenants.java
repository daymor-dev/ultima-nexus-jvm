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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyschemareactive;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantDirectory;

/**
 * The tenants of the example, which the stored-file reconciliation visits one schema at a time.
 *
 * <p>
 * A real application lists its onboarded tenants from a table of its own; the example names the two its tests act as.
 * </p>
 *
 * {@snippet :
 *
 * List<String> tenants = directory.tenants();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class ExampleTenants {

    /**
     * The tenants the reconciliation visits.
     *
     * @return the directory.
     */
    @Bean
    TenantDirectory tenantDirectory() {

        return () -> List.of("acme", "globex");
    }
}
