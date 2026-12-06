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
 * Spring MVC controller interfaces for paginated read-only
 * endpoints.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.pagination.MvcControllerFindAll}
 * exposes a {@code GET /} endpoint that delegates to an
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.pagination.InputAdapterFindAll}.
 * The {@link dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery}
 * parameter is expected to be bound from {@code ?page=&size=&sort=}
 * query parameters by a {@code PageRequestArgumentResolver}
 * registered from the companion {@code spring-web-pagination}
 * module.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.pagination;

import org.jspecify.annotations.NullMarked;
