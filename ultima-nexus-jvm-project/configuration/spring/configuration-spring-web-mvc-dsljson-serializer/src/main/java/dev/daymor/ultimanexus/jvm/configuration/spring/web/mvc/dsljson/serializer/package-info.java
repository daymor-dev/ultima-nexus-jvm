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
 * Provides Spring Boot auto-configuration for DSL-JSON integration
 * with Spring MVC.
 *
 * <p>
 * This package contains
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.dsljson.serializer.DslJsonAutoConfiguration},
 * a {@link org.springframework.web.servlet.config.annotation.WebMvcConfigurer}
 * that registers the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer.DslJsonHttpMessageConverter}
 * in the Spring MVC converter chain.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.dsljson.serializer;

import org.jspecify.annotations.NullMarked;
