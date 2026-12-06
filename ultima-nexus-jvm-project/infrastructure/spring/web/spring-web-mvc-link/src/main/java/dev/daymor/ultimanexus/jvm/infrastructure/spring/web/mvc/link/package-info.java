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
 * Spring MVC controller interface for the link / unlink endpoints
 * on a join entity.
 *
 * <p>
 * The single controller type
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.link.MvcControllerLink}
 * binds the link / unlink / existsLink endpoints to the
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.link.InputAdapterLink}
 * pipeline using {@code @PutMapping("/{targetId}")},
 * {@code @DeleteMapping("/{targetId}")} and
 * {@code @RequestMapping(method = HEAD, value = "/{targetId}")}
 * respectively. The companion record
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.link.LinkPathParams}
 * carries the {@code (ownerId, targetId)} pair extracted from the
 * URI path so the adapter pipelines can construct the framework
 * {@link dev.daymor.ultimanexus.jvm.application.contract.link.LinkRequest}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.link;

import org.jspecify.annotations.NullMarked;
