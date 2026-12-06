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
 * Spring MVC plumbing for binding pagination query parameters
 * into framework-agnostic
 * {@link dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery}
 * values.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.pagination.PageRequestArgumentResolver}
 * is a
 * {@link org.springframework.web.method.support.HandlerMethodArgumentResolver}
 * that reads {@code ?page=&size=&sort=} query parameters and
 * produces a
 * {@link dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery}.
 * It is registered by the companion auto-configuration module
 * {@code configuration-spring-pagination}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.pagination;

import org.jspecify.annotations.NullMarked;
