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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataAccessException;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.exception.BaseException;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk.BulkItemErrors;

/**
 * Carries the position of the item a bulk create refused, so the runner can report it in its own slot after the
 * surrounding transaction has rolled back.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ItemRefused extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** The zero-based position of the refused item in the request. */
    private final int position;

    ItemRefused(final int position, final Throwable cause) {

        super(cause);
        this.position = position;
    }

    static boolean refuses(final Throwable error) {

        return error instanceof BaseException || error instanceof DataAccessException;
    }

    int index() {

        return position;
    }

    <M> BulkItemOutcome<M> failed(final BulkRequest<M> request) {

        return failed(request::clientIdAt);
    }

    <T> BulkItemOutcome<T> failed(final IntFunction<@Nullable String> clientIds) {

        return BulkItemOutcome.failure(position, clientIds.apply(position), BulkItemErrors.from(getCause()));
    }

    <M> List<BulkItemOutcome<M>> rolledBack(final BulkRequest<M> request) {

        return rolledBack(request.items().size(), request::clientIdAt);
    }

    <T> List<BulkItemOutcome<T>> rolledBack(final int size, final IntFunction<@Nullable String> clientIds) {

        final List<BulkItemOutcome<T>> outcomes = new ArrayList<>(size);

        for (int index = 0; index < size; index++) {

            if (index == position) {

                outcomes.add(failed(clientIds));
            } else {

                outcomes.add(BulkItemOutcome.success(index, clientIds.apply(index), BulkItemStatus.SKIPPED, null));
            }
        }
        return outcomes;
    }
}
