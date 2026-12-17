/*
 * SPDX-License-Identifier: NONE
 *
 * Copyright (C) 2026-present Gecko Solutions OÜ
 * All rights reserved.
 *
 * This software is the proprietary and confidential property of Gecko Solutions OÜ.
 * Unauthorized copying, redistribution, or modification of this file, in whole or in part,
 * is strictly prohibited without prior written consent from Gecko Solutions OÜ.
 *
 * For licensing information, contact: licensing@geckosolutions.ee
 */
package ee.geckosolutions.mra.common.test;

import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.RequestExpectationManager;
import org.springframework.test.web.client.UnorderedRequestExpectationManager;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;

public class MockRestClientCustomizer implements RestClientCustomizer {

    private final RequestExpectationManager requestExpectationManager = new UnorderedRequestExpectationManager();
    private final MockRestServiceServer mockRestServiceServer = MockRestServiceServer.bindTo(RestClient.builder())
            .build(requestExpectationManager);

    @Override
    public void customize(RestClient.Builder restClientBuilder) {
        MockRestServiceServer.bindTo(restClientBuilder).build(requestExpectationManager);
    }

    public void bind(RestTemplate restTemplate) {
        MockRestServiceServer.bindTo(restTemplate).build(requestExpectationManager);
    }

    public MockRestServiceServer getMockRestServiceServer() {
        return mockRestServiceServer;
    }

}
