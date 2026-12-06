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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Contributes the template-method overrides the {@code FTHttpDownstreamTest}
 * mixin needs: the running downstream service, autowired from the test
 * context, and the path the entity's create is sent to on it.
 *
 * <p>
 * The suite applies to an entity whose writes call a downstream service —
 * through the blocking client ({@code @CallHttp}) or the reactive one
 * ({@code @CallHttpReactive}) — and whose REST surface creates one, so it can
 * create through the API, read what reached the service, and prove a refused
 * call answers {@code 502 Bad Gateway}.
 * </p>
 *
 * {@snippet :
 * HttpDownstreamAccessMethods.addAll(typeBuilder, metadata, flags);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class HttpDownstreamAccessMethods {

    /** The field holding the running downstream service. */
    private static final String DOWNSTREAM_FIELD = "downstream";

    private HttpDownstreamAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the downstream suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the entity's creates call a
     *                  downstream service over a REST surface
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        final AdapterPlan plan = metadata.adapterPlan();
        return (plan.hasHttpOutput() || plan.hasReactiveHttpOutput())
            && (plan.hasRestInput() || plan.hasReactiveRestInput())
            && flags.writes().hasSave();
    }

    /**
     * Adds the downstream field and accessors to the FT builder when the suite
     * applies.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!applies(metadata, flags)) {

            return;
        }
        typeBuilder
            .addField(FieldSpec.builder(DownstreamTestClassNames.HTTP_DOWNSTREAM, DOWNSTREAM_FIELD, Modifier.PRIVATE)
                .addAnnotation(SpringTestClassNames.AUTOWIRED)
                .build());
        typeBuilder.addMethod(MethodSpec.methodBuilder("getDownstream")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(DownstreamTestClassNames.HTTP_DOWNSTREAM)
            .addStatement("return $N", DOWNSTREAM_FIELD)
            .build());
        typeBuilder
            .addMethod(FtOverrideMethods.stringReturn("getDownstreamPath", downstreamPath(metadata.adapterPlan())));
    }

    // An adapter with no path sends to the service's base URL, which the server receives as the root.
    private static String downstreamPath(final AdapterPlan plan) {

        final String path = plan.httpPath();

        if (path == null || path.isEmpty()) {

            return "/";
        }
        return path;
    }
}
