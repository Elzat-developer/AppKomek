package app.komek.appkomek.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class HalykEpayClient {


    @Value("${halyk.epay.oauthUrl}")
    private String oauthUrl;

    @Value("${halyk.epay.clientId}")
    private String clientId;

    @Value("${halyk.epay.clientSecret}")
    private String clientSecret;

    private final RestTemplate restTemplate;
    /**
     * Получение OAuth access_token от Halyk ePay
     */
    public String getAccessToken() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("grant_type", "client_credentials");
        body.add("scope", "payment");
        body.add("client_id", clientId);
        body.add("client_secret", clientSecret);

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(body, headers);

        Map<String, Object> response = restTemplate.postForObject(
                oauthUrl,
                request,
                Map.class
        );

        return response != null ? (String) response.get("access_token") : null;
    }
}
