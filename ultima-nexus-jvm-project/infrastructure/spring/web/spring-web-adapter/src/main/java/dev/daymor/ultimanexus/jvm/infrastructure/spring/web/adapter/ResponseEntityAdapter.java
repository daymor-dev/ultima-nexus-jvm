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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter;

import java.net.URI;
import java.util.function.Function;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.AdaptableResult;

/**
 * {@link Adaptable} implementation that wraps a source object into a
 * Spring {@link ResponseEntity}.
 *
 * <p>
 * {@code ResponseEntityAdapter} provides convenient factory methods
 * ({@link #ok()}, {@link #created(Function)}, {@link #noContent()},
 * etc.) for common HTTP status codes, and a generic
 * {@link #from(Function)} for custom mappings.
 * </p>
 *
 * {@snippet :
 *
 * ResponseEntityAdapter<Company> adapter = ResponseEntityAdapter.ok();
 *
 * ResponseEntity<?> response = adapter.adapt(company).result();
 * }
 *
 * @param  <T>     The type of the source.
 * @param  builder The function to build the response entity.
 * @author         Malcolm Rozé
 * @see            Adaptable
 * @since          0.9.0
 */
public record ResponseEntityAdapter<T>(Function<T, ResponseEntity<?>> builder)
    implements Adaptable<T, ResponseEntity<?>, ResponseEntity<?>> {

    @Override
    public AdaptableResult<ResponseEntity<?>, ResponseEntity<?>> adapt(final T source) {

        return AdaptableResult.continueWith(builder.apply(source));
    }

    /**
     * Creates a new ResponseEntityAdapter from a function.
     *
     * @param  <T>     The type of the source.
     * @param  builder The function to use.
     * @return         A new ResponseEntityAdapter.
     */
    public static <T> ResponseEntityAdapter<T> from(final Function<T, ResponseEntity<?>> builder) {

        return new ResponseEntityAdapter<>(builder);
    }

    /**
     * Creates a new ResponseEntityAdapter that always returns a
     * {@link ResponseEntity} with a status of {@link HttpStatus#OK}.
     *
     * @param  <T> The type of the source.
     * @return     A new ResponseEntityAdapter.
     */
    public static <T> ResponseEntityAdapter<T> ok() {

        return new ResponseEntityAdapter<>(ResponseEntity::ok);
    }

    /**
     * Creates a new ResponseEntityAdapter that always returns a
     * {@link ResponseEntity} with a status of {@link HttpStatus#NO_CONTENT}.
     *
     * @param  <T> The type of the source.
     * @return     A new ResponseEntityAdapter.
     */
    public static <T> ResponseEntityAdapter<T> noContent() {

        return new ResponseEntityAdapter<>(body -> ResponseEntity.noContent().build());
    }

    /**
     * Creates a new ResponseEntityAdapter that always returns a
     * {@link ResponseEntity} with status {@link HttpStatus#NO_CONTENT}
     * and {@code Cache-Control: no-store}. Used by the framework's
     * generated DELETE response path so intermediaries (proxies,
     * CDNs) do not cache the deletion reply.
     *
     * @param  <T> The type of the source.
     * @return     A new ResponseEntityAdapter.
     */
    public static <T> ResponseEntityAdapter<T> noContentNoStore() {

        return new ResponseEntityAdapter<>(
            body -> ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build());
    }

    /**
     * Creates a new ResponseEntityAdapter that always returns a
     * {@link ResponseEntity} with a status of {@link HttpStatus#CREATED}.
     *
     * @param  <T>              The type of the source.
     * @param  locationFunction The function to get the location of the created
     *                          resource.
     * @return                  A new ResponseEntityAdapter.
     */
    public static <T> ResponseEntityAdapter<T> created(final Function<T, URI> locationFunction) {

        return new ResponseEntityAdapter<>(body -> ResponseEntity.created(locationFunction.apply(body)).body(body));
    }

    /**
     * Creates a new ResponseEntityAdapter that always returns a
     * {@link ResponseEntity} with a status of {@link HttpStatus#NOT_FOUND}.
     *
     * @param  <T> The type of the source.
     * @return     A new ResponseEntityAdapter.
     */
    public static <T> ResponseEntityAdapter<T> notFound() {

        return new ResponseEntityAdapter<>(body -> ResponseEntity.notFound().build());
    }

    /**
     * Creates a new ResponseEntityAdapter that always returns a
     * {@link ResponseEntity} with a status of {@link HttpStatus#BAD_REQUEST}.
     *
     * @param  <T> The type of the source.
     * @return     A new ResponseEntityAdapter.
     */
    public static <T> ResponseEntityAdapter<T> badRequest() {

        return new ResponseEntityAdapter<>(body -> ResponseEntity.badRequest().build());
    }

    /**
     * Creates a new ResponseEntityAdapter that returns a
     * {@link ResponseEntity} with the given status.
     *
     * @param  <T>    The type of the source.
     * @param  status The status of the response.
     * @return        A new ResponseEntityAdapter.
     */
    public static <T> ResponseEntityAdapter<T> withStatus(final HttpStatusCode status) {

        return new ResponseEntityAdapter<>(body -> ResponseEntity.status(status).body(body));
    }

    /**
     * Creates a new ResponseEntityAdapter that returns a
     * {@link ResponseEntity} with the given status and headers.
     *
     * @param  <T>     The type of the source.
     * @param  status  The status of the response.
     * @param  headers The headers of the response.
     * @return         A new ResponseEntityAdapter.
     */
    public static <T> ResponseEntityAdapter<T> withHeaders(final HttpStatusCode status, final HttpHeaders headers) {

        return new ResponseEntityAdapter<>(body -> ResponseEntity.status(status).headers(headers).body(body));
    }

    /**
     * Creates a new ResponseEntityAdapter that returns an empty
     * {@link ResponseEntity} with the given status.
     *
     * @param  <T>    The type of the source.
     * @param  status The status of the response.
     * @return        A new ResponseEntityAdapter.
     */
    public static <T> ResponseEntityAdapter<T> empty(final HttpStatusCode status) {

        return new ResponseEntityAdapter<>(body -> ResponseEntity.status(status).build());
    }
}
