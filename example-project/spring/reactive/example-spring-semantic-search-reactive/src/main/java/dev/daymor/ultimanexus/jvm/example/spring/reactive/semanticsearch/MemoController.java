/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.semanticsearch;

import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

/**
 * Writes a team memo into the tenant of the caller's token: {@code POST /api/memos}.
 *
 * <p>
 * The tenant is never taken from the request body or a header: it is the one the framework bound from the verified
 * token, so a caller can only write into their own tenant, and a request bound to no tenant writes nothing.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/memos {"text":"rain on the roof"} -> 201 {"id":"..."}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// Mapped without the API prefix: the framework's WebFlux configurer prepends it to every application REST
// controller.
@RestController
@RequestMapping("/memos")
public class MemoController {

    /** Inserts a memo of a tenant. */
    private static final String INSERT_SQL = "INSERT INTO memo (id, tenant, text) VALUES (:id, :tenant, :text)";

    /** The reactive client. */
    private final DatabaseClient client;

    /**
     * Creates the controller.
     *
     * @param databaseClient the reactive client.
     */
    public MemoController(final DatabaseClient databaseClient) {

        this.client = databaseClient;
    }

    /**
     * Writes a memo into the caller's tenant.
     *
     * @param  memo the memo, its text under {@code text}.
     * @return      the identifier of the memo; {@code 400} for a memo without text.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<Map<String, String>> write(@RequestBody final MemoText memo) {

        if (memo.text() == null || memo.text().isBlank()) {

            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, "A memo needs a text"));
        }

        final UUID id = UUID.randomUUID();
        return CallerTenant.current()
            .flatMap(tenant -> client.sql(INSERT_SQL)
                .bind("id", id)
                .bind("tenant", tenant)
                .bind("text", memo.text())
                .fetch()
                .rowsUpdated())
            .thenReturn(Map.of("id", id.toString()));
    }

    /**
     * The body of a memo to write.
     *
     * @param text the memo's text, {@code null} when the body names none.
     */
    public record MemoText(@Nullable String text) {}
}
