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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

/**
 * Emits how a reactive attachment service names the objects of a {@code @TenantScoped} entity.
 *
 * <p>
 * The tenant is resolved where the object is written, from the context of the subscriber (the tenant filter puts it
 * there at the edge, and a job's worker puts the tenant the job was enqueued under), so a request naming no tenant
 * stores nothing and fails with {@code TenantRequiredException}. Every key then starts with the tenant's prefix.
 * An attachment no tenant owns keys its objects by the file's identifier and name, exactly as before.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveTenantKeys.inject(service, constructor, shape.tenantScoped());
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFileAttachmentsGenerator
 * @since  0.9.0
 */
final class ReactiveTenantKeys {

    /** The field holding the reactive tenant seam of a tenant-scoped entity's attachment. */
    static final String TENANCY_FIELD = "tenancy";

    /** The constructor parameter receiving the tenant holder. */
    private static final String TENANT_CONTEXT_PARAM = "tenantContext";

    /** Separates the generated identifier from the filename in a storage key. */
    private static final String KEY_SEPARATOR = "-";

    /** Records an object before it is written. */
    private static final String LOG_OBJECT = "$N.object($N, key)";

    /** Returns the chain writing the object. */
    private static final String RETURN_CHAIN = "return $L";

    private ReactiveTenantKeys() {

        // Not instantiable
    }

    /**
     * Injects the reactive tenant seam into a generated attachment service or background derivation of a
     * tenant-scoped entity's attachment; nothing for an attachment no tenant owns.
     *
     * @param builder      the generated class.
     * @param constructor  its constructor.
     * @param tenantScoped whether a tenant owns the attachment.
     */
    static
        void inject(final TypeSpec.Builder builder, final MethodSpec.Builder constructor, final boolean tenantScoped) {

        if (!tenantScoped) {

            return;
        }
        builder.addField(
            FieldSpec.builder(ReactiveFileClassNames.R2DBC_TENANCY, TENANCY_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build());
        constructor
            .addParameter(ParameterSpec.builder(ReactiveFileClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("this.$N = $T.rowLevel($N)", TENANCY_FIELD, ReactiveFileClassNames.R2DBC_TENANCY,
                TENANT_CONTEXT_PARAM);
    }

    /**
     * The statements naming an object's key, recording it and returning the chain that writes it.
     *
     * @param  tenantScoped whether a tenant owns the attachment.
     * @param  nameOfFile   the expression naming the file.
     * @param  bucket       the constant naming the object's bucket.
     * @param  chain        the publisher writing the object and its row.
     * @return              the statements.
     */
    static CodeBlock keyedChain(
        final boolean tenantScoped, final String nameOfFile, final String bucket, final CodeBlock chain) {

        final CodeBlock.Builder code = CodeBlock.builder();

        if (!tenantScoped) {

            return code.addStatement("final $T key = fileId + $S + $L", String.class, KEY_SEPARATOR, nameOfFile)
                .addStatement(LOG_OBJECT, ReactiveFileAttachmentsGenerator.LOG_PARAM, bucket)
                .addStatement(RETURN_CHAIN, chain)
                .build();
        }
        return code.add("return $N.tenant().flatMap(tenant -> {\n", TENANCY_FIELD)
            .indent()
            .addStatement("final $T key = $T.prefixOf(tenant) + fileId + $S + $L", String.class,
                ReactiveFileClassNames.TENANT_OBJECT_KEY, KEY_SEPARATOR, nameOfFile)
            .addStatement(LOG_OBJECT, ReactiveFileAttachmentsGenerator.LOG_PARAM, bucket)
            .addStatement(RETURN_CHAIN, chain)
            .unindent()
            .addStatement("})")
            .build();
    }
}
