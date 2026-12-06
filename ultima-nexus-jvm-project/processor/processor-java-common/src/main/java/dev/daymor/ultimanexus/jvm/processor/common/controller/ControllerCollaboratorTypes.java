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

package dev.daymor.ultimanexus.jvm.processor.common.controller;

import com.squareup.javapoet.ClassName;

/**
 * Carrier of the framework (Spring) {@link ClassName}s the
 * {@link ControllerCollaboratorResolver} needs for the vendor-specific
 * collaborator beans.
 *
 * <p>
 * {@code processor-java-common} is vendor-neutral and must not name any
 * {@code org.springframework.*} type (enforced by the module's layering
 * guard). The resolver therefore owns only the vendor-neutral decisions —
 * <em>which</em> collaborators, in <em>what order</em>, with which field
 * names and conditions — while the Spring types are passed in through this
 * carrier. Each caller builds the carrier from its own constant pool:
 * the controller generator from {@code SpringClassNames}, the test
 * emitter from {@code SpringTestClassNames}. Because both pools point at
 * the same runtime types, the resolver stays a single source of truth.
 * </p>
 *
 * @param  patchPayloadParser         {@code PatchPayloadParser}.
 * @param  mergeDtoPatchParser        raw {@code MergeDtoPatchParser} (the
 *                                    resolver parameterises it with a wildcard).
 * @param  bulkProperties             {@code BulkProperties}.
 * @param  bulkPreferHeaderParser     {@code BulkPreferHeaderParser}.
 * @param  bulkSafetyValidator        {@code BulkSafetyValidator}.
 * @param  bulkResponseEncoder        {@code BulkResponseEncoder}.
 * @param  patchContentTypeNegotiator {@code PatchContentTypeNegotiator}.
 * @param  bodyDeserializer           {@code BodyDeserializer}.
 * @param  bulkRequestParser          {@code BulkRequestParser}.
 * @param  conversionService          Spring {@code ConversionService}.
 * @param  onTheFlyProjectionResolver {@code OnTheFlyProjectionResolver}.
 * @param  projectionLeafRegistries   {@code ProjectionLeafRegistries}.
 * @param  entityManager              Jakarta {@code EntityManager}.
 * @param  onTheFlyFilterSpecBuilder  raw {@code OnTheFlyFilterSpecBuilder}
 *                                    (the resolver parameterises it with the
 *                                    entity type).
 * @param  restrictedFieldRegistry    {@code RestrictedFieldRegistry}.
 * @param  securityContextAccessor    {@code SecurityContextAccessor}.
 * @param  hateoasLinkContextResolver {@code HateoasLinkContextResolver}.
 * @param  cursorEncoder              {@code CursorEncoder}.
 * @param  asyncOperationResponder    {@code AsyncOperationResponder}.
 * @param  exportColumns              {@code ExportColumns}.
 * @param  exportPort                 {@code ExportPort}.
 * @author                            Malcolm Rozé
 * @since                             0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record ControllerCollaboratorTypes(
    ClassName patchPayloadParser, ClassName mergeDtoPatchParser, ClassName bulkProperties,
    ClassName bulkPreferHeaderParser, ClassName bulkSafetyValidator, ClassName bulkResponseEncoder,
    ClassName patchContentTypeNegotiator, ClassName bodyDeserializer, ClassName bulkRequestParser,
    ClassName conversionService, ClassName onTheFlyProjectionResolver, ClassName projectionLeafRegistries,
    ClassName entityManager, ClassName onTheFlyFilterSpecBuilder, ClassName restrictedFieldRegistry,
    ClassName securityContextAccessor, ClassName hateoasLinkContextResolver, ClassName cursorEncoder,
    ClassName asyncOperationResponder, ClassName exportColumns, ClassName exportPort) {}
