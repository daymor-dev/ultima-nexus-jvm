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
 * Spring MVC controller seam for business-action endpoints.
 *
 * <p>
 * This package holds
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.action.MvcControllerAction},
 * the REST specialisation that binds an action's transport-generic input
 * adapter to {@code ResponseEntity<?>}. It carries no request mapping;
 * the generated controller method supplies the action-specific HTTP verb,
 * path, and body binding and delegates through this seam.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.action;

import org.jspecify.annotations.NullMarked;
