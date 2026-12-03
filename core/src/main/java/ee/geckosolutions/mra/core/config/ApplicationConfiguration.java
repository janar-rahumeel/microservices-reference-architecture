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
package ee.geckosolutions.mra.core.config;

import ee.geckosolutions.mra.common.platform.feature.autoconfigure.FeatureAutoConfiguration;
import ee.geckosolutions.mra.common.platform.feature.client.FeatureServerRestClientBuilderFactory;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.boot.restclient.autoconfigure.RestClientSsl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.web.client.RestClient;

@Configuration
@EnableJpaAuditing
@EnableConfigurationProperties(ApplicationProperties.class)
public class ApplicationConfiguration {

    @Bean(FeatureAutoConfiguration.FEATURE_SERVICE_REST_CLIENT_BUILDER_BEAN_NAME)
    @ConditionalOnBooleanProperty(name = "application.feature.client.enabled", matchIfMissing = true)
    RestClient.Builder featureServiceRestClientBuilder(
            ApplicationProperties applicationProperties,
            RestClientBuilderConfigurer restClientBuilderConfigurer,
            RestClientSsl restClientSsl) {
        return FeatureServerRestClientBuilderFactory.create(
                applicationProperties.getInternalServices().getFeatureService(),
                restClientBuilderConfigurer,
                restClientSsl);
    }

}
