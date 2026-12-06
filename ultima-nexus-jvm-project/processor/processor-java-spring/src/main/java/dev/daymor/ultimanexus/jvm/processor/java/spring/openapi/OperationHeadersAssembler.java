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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.AnnotationSpec;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.OperationKind;

/**
 * Merges the per-operation {@code @Header} annotation specs that
 * the framework stamps on every generated {@code @ApiResponse}:
 * the precomputed RFC 9745 / RFC 8594 / RFC 8288 deprecation
 * headers and, when the application uses
 * {@link ApiInfoConfig.Metadata#STRATEGY_MEDIA_TYPE MEDIA_TYPE}
 * versioning and the operation is a versioned read,
 * a {@code Vary: Accept} header per RFC 9110 §12.5.5.
 *
 * <p>
 * Kept in a sibling helper so {@link ControllerOpenApiWeave} stays
 * under the framework's coupling / cyclomatic-complexity caps.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    DeprecationHeadersEmitter
 * @see    VaryAcceptHeaderEmitter
 * @since  0.9.0
 */
@Internal
public final class OperationHeadersAssembler {

    private OperationHeadersAssembler() {

        // Not instantiable
    }

    /**
     * Returns the merged header list for the supplied operation.
     * The deprecation list is returned unchanged when no
     * {@code Vary} header applies, avoiding an allocation on the
     * majority path.
     *
     * @param  deprecationHeaders the precomputed deprecation
     *                            headers (possibly empty).
     * @param  apiMeta            the resolved per-entity API
     *                            metadata.
     * @param  apiInfo            the resolved application-wide API
     *                            info, supplying the versioning
     *                            strategy.
     * @param  kind               the operation kind.
     * @return                    the merged header list.
     */
    public static List<AnnotationSpec> merge(
        final List<AnnotationSpec> deprecationHeaders, final ApiMetaConfig apiMeta, final ApiInfoConfig apiInfo,
        final OperationKind kind) {

        final AnnotationSpec varyHeader = VaryAcceptHeaderEmitter.build(apiMeta, apiInfo, kind);

        if (varyHeader == null) {

            return deprecationHeaders;
        }
        final List<AnnotationSpec> merged = new ArrayList<>(deprecationHeaders.size() + 1);
        merged.addAll(deprecationHeaders);
        merged.add(varyHeader);
        return merged;
    }
}
