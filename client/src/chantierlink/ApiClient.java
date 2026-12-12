package chantierlink;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/** The only part of the applications that talks to the network. They never touch the database. */
public final class ApiClient {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final String base;
    private String token;

    public ApiClient(String base) {
        URI uri = URI.create(base);
        boolean local = "localhost".equals(uri.getHost()) || "127.0.0.1".equals(uri.getHost());
        if (!"https".equals(uri.getScheme()) && !(local && "http".equals(uri.getScheme())))
            throw new IllegalArgumentException("Use https:// (http only for localhost)");
        this.base = base.replaceAll("/+$", "");
    }

    public Map<?, ?> login(String login, String password) throws IOException, InterruptedException {
        Map<?, ?> answer = (Map<?, ?>) send("/api/login", Map.of("login", login, "password", password));
        token = (String) answer.get("token");
        return answer;
    }

    public List<Map<?, ?>> list(String path) throws IOException, InterruptedException {
        List<Map<?, ?>> rows = new ArrayList<>();
        for (Object row : (List<?>) send(path, null)) rows.add((Map<?, ?>) row);
        return rows;
    }

    public void post(String path, Map<String, String> form) throws IOException, InterruptedException {
        send(path, form);
    }

    private Object send(String path, Map<String, String> form) throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(15));
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (form != null) {
            String body = form.entrySet().stream()
                    .map(e -> encode(e.getKey()) + "=" + encode(e.getValue()))
                    .collect(Collectors.joining("&"));
            request.header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body));
        }
        HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        Object json;
        try {
            json = Json.parse(response.body());
        } catch (RuntimeException e) {
            throw new IOException("Unreadable server response (" + response.statusCode() + ")");
        }
        if (response.statusCode() >= 400)
            throw new IOException(json instanceof Map<?, ?> m ? String.valueOf(m.get("error")) : "Server error");
        return json;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
