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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;
import java.util.Map;

import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests which {@code @PreAuth} expressions the HATEOAS controller overrides carry.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HateoasControllerSupportPreAuthTest {

    /** The role every operation of the fixture entity requires. */
    private static final String ADMIN_ROLE = "ADMIN";

    /** The delete expression under test. */
    private static final String DELETE_EXPRESSION = "hasRole('ADMIN') and #id != null";

    /** How JavaPoet renders the start of a {@code @PreAuthorize} on a type built without imports. */
    private static final String PRE_AUTHORIZE = "@org.springframework.security.access.prepost.PreAuthorize(\"";

    /** The start of the delete override's declaration. */
    private static final String DELETE_OVERRIDE = "deleteById(";

    private static String overrides(final SecurityPreAuthConfig preAuth) {

        final SecurityConfig security = new SecurityConfig(true,
            new SecurityRoleMatrix(List.of(ADMIN_ROLE), List.of(ADMIN_ROLE), List.of(ADMIN_ROLE)), preAuth, false,
            CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Map.of());
        final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, security,
            ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled());
        final EntityMetadata metadata
            = GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), context);
        final TypeSpec.Builder builder = TypeSpec.classBuilder("CompanyController");

        HateoasControllerSupport.addHandlerOverrides(builder, metadata, CrudOperationSet.all(), false,
            WriteOverrideClaims.resolve(AsyncConfig.disabled(), CrudOperationSet.all()));
        return builder.build().toString();
    }

    @Test
    void shouldCarryDeleteExpressionWhenPreAuthNamesOneForDelete() {

        final String code = overrides(new SecurityPreAuthConfig("", "", "", "", "", DELETE_EXPRESSION));

        assertThat(code).contains(PRE_AUTHORIZE + DELETE_EXPRESSION + "\")").contains(DELETE_OVERRIDE);
    }

    @Test
    void shouldLeaveDeleteToTheInheritedHandlerWhenNoDeleteExpressionIsGiven() {

        final String code = overrides(SecurityPreAuthConfig.none());

        assertThat(code).doesNotContain(DELETE_OVERRIDE);
    }
}
