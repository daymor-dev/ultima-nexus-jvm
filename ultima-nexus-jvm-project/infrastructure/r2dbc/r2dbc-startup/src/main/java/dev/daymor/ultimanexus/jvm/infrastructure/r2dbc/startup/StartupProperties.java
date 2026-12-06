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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The limit on every startup step that waits on the database.
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.startup.timeout=120s
 * }
 *
 * @param  timeout the longest a startup step waits on the database, such as a framework schema initializer, before
 *                 startup fails with a message naming the step and the database.
 * @author         Malcolm Rozé
 * @see            StartupBlocking
 * @since          0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.startup")
public record StartupProperties(@DefaultValue("60s") Duration timeout) {

}
