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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CustomSpecResolverGenerator} verifying
 * the {@code {Entity}CustomSpecResolver} bean emission shape.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CustomSpecResolverGeneratorTest {

    /** Sample package the entity lives in. */
    private static final String PACKAGE = "com.example.company";

    /** Sample entity simple name. */
    private static final String ENTITY = "Company";

    /** Canonical processor name. */
    private static final String PROCESSOR_NAME = "test.Processor";

    @Test
    void shouldThrowWhenFilterDisabled() {

        final CustomSpecResolverGenerator gen = new CustomSpecResolverGenerator(QueryConfig.disabled(), PROCESSOR_NAME);

        assertThatThrownBy(gen::generate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldEmitComponentBeanWrappingObjectProvider() {

        final QueryableProperty nameProp
            = new QueryableProperty("name", ClassName.get(String.class), false, Set.of("EQ"));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(nameProp));

        final String code = new CustomSpecResolverGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).contains("public final class CompanyCustomSpecResolver");
        assertThat(code).contains("@Component");
        assertThat(code).contains("ObjectProvider<Specification<CompanyEntity>> provider");
        assertThat(code).contains("@Qualifier(\"companyCustomSpec\")");
        assertThat(code).contains("public Specification<CompanyEntity> resolve()");
        assertThat(code).contains("public static Specification<CompanyEntity> resolveCustomSpec()");
        assertThat(code).contains("provider.getIfAvailable()");
    }
}
