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
 * Provides DSL-JSON integration for Spring Web, including an
 * {@link org.springframework.http.converter.HttpMessageConverter}
 * and RFC 9457 {@link org.springframework.http.ProblemDetail}
 * serialization support.
 *
 * <p>
 * This package contains
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer.DslJsonHttpMessageConverter}
 * for reading and writing JSON payloads via DSL-JSON, as well as
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer.ProblemDetailDslJsonCustomizer},
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer.ProblemDetailWriter},
 * and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer.ProblemDetailReader}
 * for problem-detail serialization and deserialization.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer;

import org.jspecify.annotations.NullMarked;
