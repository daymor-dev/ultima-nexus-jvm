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
 * Spring Data repository fragments implementing the paginated
 * output port contract.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination.RepositoryFindAll}
 * extends Spring Data {@code Repository} and implements
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.pagination.OutputPortFindAll}
 * by delegating to Spring Data's native {@code findAll(Pageable)}
 * and translating the input {@link dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest}
 * + {@link dev.daymor.ultimanexus.jvm.application.contract.pagination.Order}
 * and the output {@code Page<E>} through
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination.SpringDataPaginationBridge}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination;

import org.jspecify.annotations.NullMarked;
