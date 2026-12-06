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
 * Vendor-neutral resolution of the {@code @Cached} annotation into a
 * {@link dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig}
 * the Spring service generator and the Hibernate entity processor
 * consume.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfigResolver#resolve(dev.daymor.ultimanexus.jvm.processor.source.SourceType)}
 * reads {@code @Cached} from a source entity and produces a
 * {@link dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig}.
 * {@link dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig#disabled()}
 * is returned when the annotation is absent.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.caching;

import org.jspecify.annotations.NullMarked;
