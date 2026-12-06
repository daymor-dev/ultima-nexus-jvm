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
 * Focused example showing federated (social) sign-in on the reactive stack,
 * resolved to the application's own accounts without blocking the event loop.
 *
 * <p>
 * Providers are configured entirely through Spring Boot properties. The single
 * piece of code an application must write is the account link, which says which
 * of its accounts an outside identity corresponds to and which roles that
 * account carries — here a non-blocking one, answering with a publisher.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.reactive.federated;

import org.jspecify.annotations.NullMarked;
