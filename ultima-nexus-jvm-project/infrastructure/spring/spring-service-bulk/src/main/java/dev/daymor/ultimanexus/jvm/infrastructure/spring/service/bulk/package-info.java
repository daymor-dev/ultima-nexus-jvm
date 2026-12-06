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

/**
 * Transactional service-layer mixins for the body-driven bulk
 * write use cases (bulk create, bulk full-replacement update,
 * bulk partial-update, bulk delete-by-IDs).
 *
 * <p>
 * Each {@code Service*} interface in this package binds the
 * matching {@code InputPort*} contract from
 * {@code application-port-input-bulk} with a default
 * implementation of the three-phase pipeline: validate the request
 * against the resolved {@code BulkLimits}, run the per-item work
 * under the transaction boundary dictated by the effective
 * {@code BulkStrategy} (delegated to the {@link
 * dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk.BulkTransactionExecutor}
 * the generated service injects and exposes through its
 * {@code getBulkTransactionExecutor()} accessor), and wrap the
 * per-item outcomes in a {@code BulkResult} envelope.
 * Every strategy writes each item through the single-row writable
 * ports; the strategy decides only the transaction boundary around
 * them, so under the partial-success strategies one failure does
 * not abort its siblings.
 * </p>
 *
 * <p>
 * The {@code *Owned} peers serve entities declaring row ownership.
 * They decide every item's owner and whether the caller may change
 * every addressed row before the first write, so a request carrying
 * one row outside the caller's scope is refused as a whole — with
 * the same {@code 404} or {@code 403} the single-row write answers —
 * and writes nothing.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import org.jspecify.annotations.NullMarked;
