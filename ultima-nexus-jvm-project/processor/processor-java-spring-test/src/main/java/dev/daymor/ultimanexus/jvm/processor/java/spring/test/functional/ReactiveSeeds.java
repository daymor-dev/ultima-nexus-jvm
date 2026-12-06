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

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * The statements that seed a row of a reactive (R2DBC) entity in a generated functional test.
 *
 * <p>
 * A reactive entity has no blocking repository bean and no entity manager, so a generated test writes to its store
 * only by calling the application. Every helper that seeds such an entity goes through here, so none of them names a
 * collaborator the generated class does not declare.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveSeeds.postAndReadIdPath(method);
 * // final byte[] body = requestClient().post()...; return HttpSeededIds.readIdPath(body);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveSeeds {

    private ReactiveSeeds() {

        // Not instantiable
    }

    /**
     * Completes a seed helper that POSTs a valid entity and returns the id the application assigned it.
     *
     * @param  method the seed helper being built, returning a {@code String}.
     * @return        the seed helper.
     */
    static MethodSpec postAndReadIdPath(final MethodSpec.Builder method) {

        return postAndReadIdPath(method, CodeBlock.of("getValidInputJson()"));
    }

    /**
     * Completes a seed helper that POSTs the given body and returns the id the application assigned it.
     *
     * @param  method the seed helper being built, returning a {@code String}.
     * @param  body   the expression of the request body.
     * @return        the seed helper.
     */
    static MethodSpec postAndReadIdPath(final MethodSpec.Builder method, final CodeBlock body) {

        return method
            .addStatement(
                "final $T body = requestClient().post().uri(getBasePath())"
                    + ".contentType($T.APPLICATION_JSON).body($L).exchange().expectStatus()"
                    + ".is2xxSuccessful().expectBody().returnResult().getResponseBodyContent()",
                ArrayTypeName.of(TypeName.BYTE), SpringTestClassNames.MEDIA_TYPE, body)
            .addStatement("return $T.readIdPath(body)", SpringTestClassNames.HTTP_SEEDED_IDS)
            .build();
    }
}
