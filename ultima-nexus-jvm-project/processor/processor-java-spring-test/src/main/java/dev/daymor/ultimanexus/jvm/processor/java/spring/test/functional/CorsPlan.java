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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

/**
 * Seed recipe for the {@code FTCorsPreflightTest} suite.
 *
 * <p>
 * Carries the CORS-enabled collection path, a concrete origin the
 * entity's {@code @Cors(origins = ...)} allows, and a method its
 * {@code @Cors(methods = ...)} permits — the three values the generated
 * preflight test issues its {@code OPTIONS} requests with.
 * </p>
 *
 * @param  path          the CORS-enabled collection path (e.g.
 *                       {@code /notifications})
 * @param  allowedOrigin a concrete allowed origin (e.g.
 *                       {@code https://admin.example.com})
 * @param  allowedMethod an allowed HTTP method (e.g. {@code GET})
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
record CorsPlan(String path, String allowedOrigin, String allowedMethod) {}
