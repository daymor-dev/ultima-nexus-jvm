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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

/**
 * Reads a related entity's rows from a generated frontend class: through its own service in process, or through its
 * typed client over the same transport.
 *
 * <p>
 * The related entity is reached the way the listing entity is, so the rows are the ones its service or client lets
 * the caller read — a list filter and a form's picker offer exactly that, never the rows of a raw repository.
 * </p>
 *
 * {@snippet :
 *
 * FrontendRelatedRows.declare(type, constructor, binding, "teamRows", teamType);
 *
 * CodeBlock rows = FrontendRelatedRows.read(binding, "teamRows", teamType); // teamRows.findAll()
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendRelatedRows {

    /** The subpackage of a generated typed client. */
    private static final String CLIENT_SUBPACKAGE = ".client";

    /** The suffix of a generated typed client. */
    private static final String CLIENT_SUFFIX = "Client";

    /** The suffix of a generated service. */
    private static final String SERVICE_SUFFIX = "Service";

    /** The suffix of a generated typed filter record. */
    private static final String FILTER_REQUEST_SUFFIX = "FilterRequest";

    private FrontendRelatedRows() {

        // Not instantiable
    }

    /**
     * Declares the field reaching a related entity and wires it in the constructor.
     *
     * <p>
     * A client-bound class is built from the transport parameter the binding gives it, so the constructor must
     * already take it.
     * </p>
     *
     * @param type        the class being generated.
     * @param constructor its constructor.
     * @param binding     how the views reach entities.
     * @param field       the field's name.
     * @param target      the related entity's source type.
     */
    static void declare(
        final TypeSpec.Builder type, final MethodSpec.Builder constructor, final FrontendBinding binding,
        final String field, final ClassName target) {

        if (binding.clientBound()) {

            final ClassName client = clientOf(target);
            type.addField(client, field, Modifier.PRIVATE, Modifier.FINAL);
            constructor.addStatement("this.$N = new $T($N)", field, client, FrontendBinding.TRANSPORT_PARAM);
            return;
        }
        final ClassName service = ClassName.get(target.packageName(), target.simpleName() + SERVICE_SUFFIX);
        type.addField(service, field, Modifier.PRIVATE, Modifier.FINAL);
        constructor.addParameter(service, field, Modifier.FINAL).addStatement("this.$N = $N", field, field);
    }

    /**
     * Returns the expression reading every row of the related entity the caller may read.
     *
     * @param  binding how the views reach entities.
     * @param  field   the field declared for the related entity.
     * @param  target  the related entity's source type.
     * @return         the expression, yielding a list.
     */
    static CodeBlock read(final FrontendBinding binding, final String field, final ClassName target) {

        if (binding.clientBound()) {

            return CodeBlock.of("$N.findAll($T.empty(), null, null, null).content()", field, filterRequestOf(target));
        }

        if (binding.reactiveBound()) {

            return CodeBlock.of("$T.collect($N.findAll($T.empty(), $T.of($T.ofPage(1), $T.unsorted())))",
                FrontendClassNames.REACTIVE_FRONTEND_BRIDGE, field, FrontendClassNames.FILTER_REQUEST,
                FrontendClassNames.FIND_ALL_QUERY, FrontendClassNames.PAGE_REQUEST, FrontendClassNames.ORDER);
        }
        return CodeBlock.of("$N.findAll()", field);
    }

    /**
     * Returns the typed filter record of a related entity, which its client takes.
     *
     * @param  target the related entity's source type.
     * @return        the record's type.
     */
    static ClassName filterRequestOf(final ClassName target) {

        return ClassName.get(target.packageName(), target.simpleName() + FILTER_REQUEST_SUFFIX);
    }

    private static ClassName clientOf(final ClassName target) {

        return ClassName.get(target.packageName() + CLIENT_SUBPACKAGE, target.simpleName() + CLIENT_SUFFIX);
    }
}
