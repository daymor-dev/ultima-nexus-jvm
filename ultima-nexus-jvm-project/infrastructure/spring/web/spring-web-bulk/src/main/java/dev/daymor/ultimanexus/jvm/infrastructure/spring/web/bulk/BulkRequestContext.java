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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;

/**
 * The resolved per-request preferences and effective limits a
 * controller forwards to its adapter, returned together by
 * {@link BulkControllerSupport#resolveRequest} so the controller
 * methods stay below the seven-parameter cap.
 *
 * @param  preferences The parsed per-request preferences.
 * @param  limits      The effective limits — the configured caps
 *                     narrowed by any {@code Prefer: max-affected=N}.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record BulkRequestContext(BulkPreferences preferences, BulkLimits limits) {}
