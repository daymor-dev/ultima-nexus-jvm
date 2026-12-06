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

package org.springframework.fixture.apiprefix;

import org.springframework.web.bind.annotation.RestController;

/**
 * A {@code @RestController} fixture in an {@code org.springframework} package,
 * standing in for a framework-infrastructure REST controller (such as the OpenAPI
 * document resource) that owns its own path and must not be prefixed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
public final class InfrastructureRestControllerFixture {}
