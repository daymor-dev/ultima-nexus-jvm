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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.bulk;

import java.io.Serializable;
import java.util.List;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import dev.daymor.ultimanexus.jvm.adapter.input.bulk.InputAdapterDeleteAllById;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkControllerSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;

/**
 * Spring MVC controller interface for the body-driven
 * {@code DELETE_ALL_BY_ID} endpoint —
 * {@code DELETE /entities/${ultima-nexus.bulk.path-segment}} with
 * {@code {"items":[id1, id2, …]}} in the body.
 *
 * <p>
 * The endpoint accepts a {@link BulkRequest} whose items are the
 * adapted identifier values, resolves the per-request preferences
 * and effective limits, and delegates to the generated
 * {@link InputAdapterDeleteAllById} and encodes the returned
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult} into the response via
 * {@link BulkControllerSupport#bodyDrivenResponse}. An identifier
 * that does not match a row produces a {@code SKIPPED} per-item
 * outcome rather than a failure.
 * </p>
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @author             Malcolm Rozé
 * @see                InputAdapterDeleteAllById
 * @since              0.9.0
 */
public interface MvcControllerDeleteAllById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable> extends BulkControllerSupport {

    /**
     * Returns the input adapter that runs the bulk delete-by-IDs
     * through the service layer.
     *
     * @return The input adapter (never {@code null}).
     */
    InputAdapterDeleteAllById<I, I_ADAPTED, BulkResponseBody> getInputAdapterDeleteAllById();

    /**
     * {@code DELETE} endpoint removing every row whose identifier
     * appears in {@code request.items()}.
     *
     * @param  request       The parsed bulk envelope of identifiers;
     *                       bound by Spring from the JSON body.
     * @param  preferHeaders The raw {@code Prefer:} header values,
     *                       or {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters.
     * @return               A {@link ResponseEntity} carrying the
     *                       encoded {@code BulkResult}.
     */
    @DeleteMapping(value = "/${ultima-nexus.bulk.path-segment:bulk}", consumes = MediaType.APPLICATION_JSON_VALUE)
    default ResponseEntity<?> deleteAllById(
        @Valid @RequestBody final BulkRequest<I_ADAPTED> request,
        @RequestHeader(value = BulkPreferHeaderParser.PREFER_HEADER, required = false)
        @Nullable final List<String> preferHeaders, @ModelAttribute final BulkQueryParams queryParams) {

        final BulkRequestContext context = resolveRequest(BulkOperation.DELETE_ALL_BY_ID, preferHeaders, queryParams);
        final BulkResponseBody body = getInputAdapterDeleteAllById().deleteAllById(request.items(), context.limits(),
            context.preferences().returnRepresentation());
        return bodyDrivenResponse(body, context.preferences());
    }
}
