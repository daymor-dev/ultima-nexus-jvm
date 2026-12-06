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

package dev.daymor.ultimanexus.jvm.test.functional.spring.frontend;

/**
 * The attachment a generated frontend test adds a file to through the htmx edit page, and what it sends.
 *
 * <p>
 * The generator picks an attachment that stores what it is sent when there is one, and sends a sample of the
 * type it declares; otherwise it picks the source of the record's picture and sends a small generated image,
 * since an attachment that derives renditions refuses bytes that are no image.
 * </p>
 *
 * {@snippet :
 *
 * FrontendUpload upload = new FrontendUpload("photo", "image/png", "attachment.png", true);
 * }
 *
 * @param  attachment  the attachment's name.
 * @param  contentType the content type sent.
 * @param  filename    the file name sent.
 * @param  image       whether the file must be a decodable image of that type.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record FrontendUpload(String attachment, String contentType, String filename, boolean image) {}
