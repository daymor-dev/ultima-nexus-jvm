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
 * Vendor-neutral resolution of the {@code @StoreFile} annotation into a
 * {@link dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig}
 * the file entity, repository, and controller generators consume.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.processor.common.storefile.SourceStoreFileConfigReader#read(dev.daymor.ultimanexus.jvm.processor.source.SourceType)}
 * reads {@code @StoreFile} from a source entity and produces a
 * {@link dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig}.
 * {@link dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig#disabled()}
 * is returned when the annotation is absent.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.storefile;

import org.jspecify.annotations.NullMarked;
