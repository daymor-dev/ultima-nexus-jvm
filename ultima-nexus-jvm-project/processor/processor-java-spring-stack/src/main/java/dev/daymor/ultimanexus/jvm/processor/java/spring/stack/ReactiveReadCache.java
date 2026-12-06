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

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheControlSpec;

/**
 * Weaves the HTTP cache policy of {@code @Cached} into a generated reactive controller.
 *
 * <p>
 * The reactive stack has no service-tier cache (a reactive service returns a publisher, not a value), so the
 * {@code Cache-Control} header is the whole of {@code @Cached} there. The controller overrides
 * {@code readCachePolicy()} with the resolved plan, and the read mixins apply it to the single-row, page and count
 * replies. The scope never widens past what the caller can see: a secured entity, or one whose rows belong to a
 * caller ({@code @OwnedBy}), is {@code private}, so a shared cache never serves one caller's rows to another.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveReadCache {

    /** The name of the hook the read mixins consult. */
    private static final String HOOK = "readCachePolicy";

    private ReactiveReadCache() {

        // Not instantiable
    }

    /**
     * Adds the {@code readCachePolicy()} override when the entity is cached; adds nothing otherwise.
     *
     * @param builder  the controller under construction.
     * @param metadata the entity the controller serves.
     */
    static void addTo(final TypeSpec.Builder builder, final EntityMetadata metadata) {

        final CacheControlSpec spec = CacheControlSpec.resolveHeaderOnly(metadata.dtoContext().cachedConfig(),
            metadata.dtoContext().securityConfig().enabled() || metadata.owned());

        if (!spec.enabled()) {

            return;
        }
        final MethodSpec.Builder method = MethodSpec.methodBuilder(HOOK)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ReactiveStackClassNames.READ_CACHE_POLICY);

        if (spec.suppressCaching()) {

            method.addStatement("return $T.noStore()", ReactiveStackClassNames.READ_CACHE_POLICY);
        } else if (CacheControlSpec.SCOPE_PUBLIC.equals(spec.scope())) {

            method.addStatement("return $T.shared($LL)", ReactiveStackClassNames.READ_CACHE_POLICY,
                spec.maxAgeSeconds());
        } else {

            method.addStatement("return $T.privateTo($LL)", ReactiveStackClassNames.READ_CACHE_POLICY,
                spec.maxAgeSeconds());
        }
        builder.addMethod(method.build());
    }
}
