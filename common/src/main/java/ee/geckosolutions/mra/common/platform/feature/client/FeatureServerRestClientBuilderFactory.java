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
package ee.geckosolutions.mra.common.platform.feature.client;

import ee.geckosolutions.mra.common.platform.http.HttpClientUtil;
import ee.geckosolutions.mra.common.platform.http.SecuredServiceProperties;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.boot.restclient.autoconfigure.RestClientSsl;
import org.springframework.web.client.RestClient;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class FeatureServerRestClientBuilderFactory {

    public static RestClient.Builder create(
            SecuredServiceProperties securedServiceProperties,
            RestClientBuilderConfigurer restClientBuilderConfigurer,
            RestClientSsl restClientSsl) {
        RestClient.Builder builder = restClientBuilderConfigurer.configure(RestClient.builder())
                .apply(HttpClientUtil.configure(securedServiceProperties));
        securedServiceProperties.getBundle().ifPresent(bundle -> builder.apply(restClientSsl.fromBundle(bundle)));
        return builder;
    }

}
