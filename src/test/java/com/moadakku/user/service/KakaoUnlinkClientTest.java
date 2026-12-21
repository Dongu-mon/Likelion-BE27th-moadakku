package com.moadakku.user.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class KakaoUnlinkClientTest {

    private static final String URL = "https://kapi.kakao.com/v1/user/unlink";
    private MockRestServiceServer server;
    private KakaoUnlinkClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new KakaoUnlinkClient("test-admin-key", builder.build());
    }

    @Test
    void sendsCorrectAdminKeyRequestAndChecksReturnedId() {
        server.expect(requestTo(URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "KakaoAK test-admin-key"))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
            .andExpect(content().string("target_id_type=user_id&target_id=123456789"))
            .andRespond(withSuccess("{\"id\":123456789}", MediaType.APPLICATION_JSON));

        client.unlink("123456789");

        server.verify();
    }

    @Test
    void differentReturnedIdFails() {
        server.expect(requestTo(URL))
            .andRespond(withSuccess("{\"id\":987654321}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.unlink("123456789"))
            .isInstanceOf(ResponseStatusException.class);

        server.verify();
    }

    @Test
    void unauthorizedAdminKeyFails() {
        server.expect(requestTo(URL))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> client.unlink("123456789"))
            .isInstanceOf(ResponseStatusException.class);

        server.verify();
    }

    @Test
    void alreadyUnlinkedCanCompleteLocalUnlink() {
        server.expect(requestTo(URL))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"code\":-101,\"msg\":\"not linked\"}"));

        client.unlink("123456789");

        server.verify();
    }

    @Test
    void missingKeyFailsWithoutNetworkRequest() {
        var missingKeyClient = new KakaoUnlinkClient("", RestClient.builder().build());

        assertThatThrownBy(() -> missingKeyClient.unlink("123456789"))
            .isInstanceOf(ResponseStatusException.class);
    }
}
