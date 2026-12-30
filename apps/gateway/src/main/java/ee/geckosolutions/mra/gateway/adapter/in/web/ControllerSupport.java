/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * Copyright (C) 2026-present Gecko Solutions OÜ
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ee.geckosolutions.mra.gateway.adapter.in.web;

import java.util.Objects;
import java.util.function.Supplier;

import ee.geckosolutions.mra.common.platform.web.ResourceHeaders;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ControllerSupport {

    public static ResponseEntity<byte[]> proxyHttpRequest(Supplier<ResponseEntity<byte[]>> clientRequestSupplier) {
        ResponseEntity<byte[]> responseEntity = clientRequestSupplier.get();
        ResponseEntity.BodyBuilder bodyBuilder = ResponseEntity.status(responseEntity.getStatusCode());

        if (responseEntity.getStatusCode().isSameCodeAs(HttpStatus.CREATED)) {
            String resourceId = responseEntity.getHeaders().getFirst(ResourceHeaders.RESOURCE_ID);

            if (resourceId == null) {
                throw new IllegalStateException(
                        "Downstream 201 response lacks the required %s header".formatted(ResourceHeaders.RESOURCE_ID));
            }

            String path = Objects.requireNonNull(ServletUriComponentsBuilder.fromCurrentRequestUri().build().getPath());
            bodyBuilder.location(UriComponentsBuilder.fromPath(path).pathSegment(resourceId).build().toUri());
        }

        MediaType contentType = responseEntity.getHeaders().getContentType();
        if (contentType != null) {
            bodyBuilder.contentType(contentType);
        }

        return bodyBuilder.body(responseEntity.getBody());
    }

}
