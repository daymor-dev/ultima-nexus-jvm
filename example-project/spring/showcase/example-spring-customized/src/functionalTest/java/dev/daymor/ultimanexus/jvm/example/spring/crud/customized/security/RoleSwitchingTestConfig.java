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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * {@link TestConfiguration} that registers the test-only
 * {@link RoleSwitchingSecurityContextAccessor} as the
 * {@code @Primary} {@link SecurityContextAccessor} for the
 * functional-test classpath. Imported explicitly by
 * {@code PayrollRestrictedFieldFT} so the bean is visible to the
 * Spring Boot test context independently of component scanning.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@TestConfiguration
public class RoleSwitchingTestConfig {

    /**
     * Creates the role-switching accessor.
     *
     * @return the accessor
     */
    @Bean
    @Primary
    public RoleSwitchingSecurityContextAccessor roleSwitchingSecurityContextAccessor() {

        return new RoleSwitchingSecurityContextAccessor();
    }
}
