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

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AsyncMode;
import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;
import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ControllerClassGenerator.OnTheFlyMode;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ControllerClassGenerator.WeaveOptions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the contract that a {@code @PreAuth} expression can reach the request body as {@code #body} and the path
 * identifier as {@code #id} on every generated single-resource write handler, whichever weave emits it (plain
 * security weave, HATEOAS weave, async weave), and that the deprecated {@code #request} spelling is rewritten to
 * {@code #body}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PreAuthBindingNamesTest {

    /** Role granted every operation. */
    private static final String ADMIN = "ADMIN";

    /** The save expression, written with the deprecated spelling. */
    private static final String SAVE_SPEL = "#request.save == 1";

    /** The updateById expression, written with the canonical spelling. */
    private static final String UPDATE_SPEL = "#body.update == 1 and #id != null";

    /** The patchById expression, written with the canonical spelling. */
    private static final String PATCH_SPEL = "#body != null and #id != null";

    /** The deleteById expression. */
    private static final String DELETE_SPEL = "#id != null and #request == null";

    /** The save expression as emitted. */
    private static final String SAVE_EMITTED = "#body.save == 1";

    /** The delete expression as emitted. */
    private static final String DELETE_EMITTED = "#id != null and #body == null";

    /** Parameter declaration fragment for the request body. */
    private static final String BODY_PARAM = " body";

    /** Parameter declaration fragment for the path identifier. */
    private static final String ID_PARAM = " id";

    private static EntityMetadata secured() {

        final SecurityPreAuthConfig preAuth
            = new SecurityPreAuthConfig("", "", SAVE_SPEL, UPDATE_SPEL, PATCH_SPEL, DELETE_SPEL);
        final SecurityConfig security
            = new SecurityConfig(true, new SecurityRoleMatrix(List.of(ADMIN), List.of(ADMIN), List.of(ADMIN)), preAuth,
                false, CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Map.of());
        final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, security,
            ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled());
        return GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), context);
    }

    private static String controller(final boolean hateoas, final AsyncConfig async) {

        final WeaveOptions options = new WeaveOptions(BulkConfig.disabled(), OnTheFlyMode.DISABLED, hateoas,
            ApiSecurityConfig.disabled(), ApiInfoConfig.disabled(), async, ExportConfig.disabled());
        return new ControllerClassGenerator(secured(), GeneratorTestHelper.PROCESSOR_NAME, false, false, false, options)
            .generate()
            .toString();
    }

    /**
     * The handler declaration that follows the {@code @PreAuthorize} carrying the given expression.
     *
     * @param  code       the generated controller source.
     * @param  expression the expression as emitted.
     * @return            the declaration, from the annotation to the opening brace of the body.
     */
    private static String signatureAfter(final String code, final String expression) {

        final int at = code.indexOf("@PreAuthorize(\"" + expression);

        assertThat(at).as("a @PreAuthorize carrying %s", expression).isNotNegative();
        return code.substring(at, code.indexOf(") {", at));
    }

    private static void assertEveryWriteHandlerBindsCanonicalNames(final String code) {

        assertThat(code).doesNotContain("#request");
        assertThat(signatureAfter(code, SAVE_EMITTED)).contains(BODY_PARAM);
        assertThat(signatureAfter(code, UPDATE_SPEL)).contains(BODY_PARAM).contains(ID_PARAM);
        assertThat(signatureAfter(code, PATCH_SPEL)).contains(BODY_PARAM).contains(ID_PARAM);
        assertThat(signatureAfter(code, DELETE_EMITTED)).contains(ID_PARAM);
    }

    @Test
    void shouldBindBodyAndIdOnTheSecurityWeave() {

        assertEveryWriteHandlerBindsCanonicalNames(controller(false, AsyncConfig.disabled()));
    }

    @Test
    void shouldBindBodyAndIdOnTheHateoasWeave() {

        assertEveryWriteHandlerBindsCanonicalNames(controller(true, AsyncConfig.disabled()));
    }

    @Test
    void shouldBindBodyAndIdOnTheAsyncWeave() {

        final AsyncConfig async = new AsyncConfig(true, EnumSet.of(AsyncOperation.SAVE, AsyncOperation.UPDATE_BY_ID,
            AsyncOperation.PATCH_BY_ID, AsyncOperation.DELETE_BY_ID), AsyncMode.POLL);

        assertEveryWriteHandlerBindsCanonicalNames(controller(false, async));
    }
}
