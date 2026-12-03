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
package ee.geckosolutions.mra.gateway.test;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import tools.jackson.databind.ObjectMapper;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = IntegrationTestConfiguration.class)
@AutoConfigureTestRestTemplate
public abstract class AbstractWebIntegrationTest {

    @Autowired
    protected TestRestTemplate testRestTemplate;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    @Qualifier(IntegrationTestConfiguration.CORE_SERVICE_MOCK_REST_SERVICE_SERVER_BEAN_NAME)
    protected MockRestServiceServer coreServiceMockRestServiceServer;

    protected void mockAuthenticatedUser() {
        mockAuthenticatedUser("ROLE_USER", "PERMISSION_CUSTOMER_READ", "PERMISSION_CUSTOMER_WRITE");
    }

    protected void mockAuthenticatedUser(String... authorities) {
        coreServiceMockRestServiceServer
                .expect(requestTo("http://core.test/internal/api/v1/users/04f47c28-9097-455e-806c-1ebc6a6295ed"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(
                        withSuccess(
                                objectMapper.writeValueAsString(
                                        Map.of(
                                                "id",
                                                "04f47c28-9097-455e-806c-1ebc6a6295ed",
                                                "authorities",
                                                List.of(authorities))),
                                MediaType.APPLICATION_JSON));
    }

}
