/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.account;

/**
 * Marks that the module's purge schedules were registered with the scheduling port.
 *
 * {@snippet :
 *
 * boolean purged = context.containsBean("ultimaNexusAccountRetention");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public record AccountRetentionRegistered() {}
