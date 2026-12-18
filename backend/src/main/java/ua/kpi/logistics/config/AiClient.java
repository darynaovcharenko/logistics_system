package ua.kpi.logistics.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Base64;
import java.util.Map;

@Component
public class AiClient {

    private final RestClient client;

    public AiClient(@Value("${app.ai.url}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(240_000);    
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public Map<String, Object> extract(String text) {
        return post("/extract", Map.of("text", text));
    }

    public Map<String, Object> convert(String filename, byte[] content) {
        return post("/convert", Map.of("filename", filename == null ? "" : filename,
                "content_base64", Base64.getEncoder().encodeToString(content)));
    }

    public Map<String, Object> forecast(Map<String, Object> payload) {
        return post("/forecast", payload);
    }

    public Map<String, Object> routes(Map<String, Object> payload) {
        return post("/routes", payload);
    }

    public Map<String, Object> analyze(Map<String, Object> payload) {
        return post("/analyze", payload);
    }

    public Map<String, Object> ask(String question, Object facts) {
        return post("/ask", Map.of("question", question, "facts", facts));
    }

    private Map<String, Object> post(String path, Object body) {
        try {
            return client.post().uri(path).body(body).retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Сервіс ШІ недоступний або повернув помилку: " + e.getMessage());
        }
    }
}
