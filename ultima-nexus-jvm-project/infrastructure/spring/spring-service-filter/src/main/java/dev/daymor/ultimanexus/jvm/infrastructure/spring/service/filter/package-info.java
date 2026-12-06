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
 * Transactional Spring service interfaces for filtered read-side
 * and predicate-driven bulk-write use cases.
 *
 * <p>
 * The read-side mixins —
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.service.filter.ServiceFindAllFiltered},
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.service.filter.ServiceCountFiltered},
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.service.filter.ServiceAggregateFiltered}
 * — bind their {@code InputPort*} contracts with a read-only
 * {@link org.springframework.transaction.annotation.Transactional}
 * boundary. The write-side mixins —
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.service.filter.ServiceUpdateFiltered},
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.service.filter.ServicePatchFiltered},
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.service.filter.ServiceDeleteFiltered}
 * — override their filtered-write verb with a writable
 * {@code @Transactional} so the {@code UPDATE ... WHERE} /
 * {@code DELETE ... WHERE} statement (or its cascade-safe
 * load-and-apply fallback) runs inside one read-write
 * transaction.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.filter;

import org.jspecify.annotations.NullMarked;
