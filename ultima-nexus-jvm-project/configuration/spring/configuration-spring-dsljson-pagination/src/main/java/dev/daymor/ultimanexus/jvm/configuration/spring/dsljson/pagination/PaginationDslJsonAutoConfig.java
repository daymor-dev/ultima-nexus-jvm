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

package dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.pagination;

import com.dslplatform.json.DslJson;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.pagination.PaginationDslJsonCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer;

/**
 * Spring Boot auto-configuration that registers a
 * {@link DslJsonCustomizer} adding writers for the framework's
 * pagination record types.
 *
 * <p>
 * Activates when DSL-JSON, the pagination contract, and the
 * customizer infrastructure are on the classpath. Backs off if the
 * application has already supplied a bean named
 * {@code paginationDslJsonCustomizer}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    PaginationDslJsonCustomizer
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass({
    DslJson.class, OffsetPage.class
})
public class PaginationDslJsonAutoConfig {

    /**
     * Provides the {@link DslJsonCustomizer} that contributes
     * pagination writers to the shared engine.
     *
     * @return the customizer
     */
    @Bean
    @ConditionalOnMissingBean(name = "paginationDslJsonCustomizer")
    public DslJsonCustomizer paginationDslJsonCustomizer() {

        return new PaginationDslJsonCustomizer();
    }
}
