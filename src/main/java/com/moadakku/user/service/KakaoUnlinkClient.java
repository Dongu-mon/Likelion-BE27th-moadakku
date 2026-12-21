package com.moadakku.user.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

@Component
public class KakaoUnlinkClient {

    private static final String UNLINK_URL = "https://kapi.kakao.com/v1/user/unlink";

    private final String adminKey;
    private final RestClient restClient;

    @Autowired
    public KakaoUnlinkClient(@Value("${KAKAO_ADMIN_KEY:}") String adminKey) {
        this(adminKey, createRestClient());
    }

    KakaoUnlinkClient(String adminKey, RestClient restClient) {
        this.adminKey = adminKey;
        this.restClient = restClient;
    }

    public void unlink(String socialUserId) {

        if (adminKey == null || adminKey.isBlank()) {
            throw failure();
        }

        long targetId;

        try {
            targetId = Long.parseLong(socialUserId);
            if (targetId <= 0) {
                throw failure();
            }
        } catch (NumberFormatException exception) {
            throw failure();
        }

        var body = new LinkedMultiValueMap<String, String>();
        body.add("target_id_type", "user_id");
        body.add("target_id", Long.toString(targetId));

        try {
            UnlinkResponse response = restClient.post()
                .uri(UNLINK_URL)
                .header(HttpHeaders.AUTHORIZATION, "KakaoAK " + adminKey)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(body)
                .retrieve()
                .body(UnlinkResponse.class);

            if (response == null || response.id() == null || response.id() != targetId) {
                throw failure();
            }

        } catch (RestClientResponseException exception) {

            // 이미 연결 해제된 사용자는 동일 앱의 연결 해제 상태로 간주
            if (isAlreadyUnlinked(exception)) {
                return;
            }

            // 원격 응답 및 인증 키를 오류 메시지에 노출하지 않음
            throw failure();

        } catch (RestClientException exception) {
            throw failure();
        }
    }

    private boolean isAlreadyUnlinked(RestClientResponseException exception) {
        if (exception.getStatusCode().value() != 400) {
            return false;
        }

        try {
            Map<?, ?> error = exception.getResponseBodyAs(Map.class);
            return error != null && Integer.valueOf(-101).equals(error.get("code"));
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static RestClient createRestClient() {
        HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(5));

        return RestClient.builder()
            .requestFactory(factory)
            .build();
    }

    private ResponseStatusException failure() {
        return new ResponseStatusException(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "카카오 연결 해제를 완료하지 못했습니다."
        );
    }

    public record UnlinkResponse(Long id) {}
}
