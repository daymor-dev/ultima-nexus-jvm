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
 * Spring Cache emission helpers for the framework's
 * {@code @Cached} weave on generated services.
 *
 * <p>
 * The classes here own the L3 (Spring Cache) annotation surface
 * the code generator emits on every service whose entity carries
 * {@code @Cached}: the {@code @Cacheable} / {@code @CachePut} /
 * {@code @CacheEvict} / {@code @Caching} annotations and the
 * three-region (by-id, all, count) eviction graph that pairs
 * write operations with the appropriate read-side invalidation.
 * </p>
 *
 * <p>
 * Symbols in this package are marked {@code @Internal} — they
 * are {@code public} only so the parent
 * {@code processor.java.spring} package can call them from
 * {@code ServiceClassGenerator}, and are not part of the
 * framework's supported API surface.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.spring.caching;

import org.jspecify.annotations.NullMarked;
