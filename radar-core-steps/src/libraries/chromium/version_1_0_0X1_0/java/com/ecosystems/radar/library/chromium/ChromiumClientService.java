/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.ecosystems.radar.library.chromium;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Minimal Chrome DevTools Protocol client. It intentionally does not use
 * Selenium or WebDriver: the runner speaks HTTP + WebSocket to Chromium.
 */
@Service
@RequiredArgsConstructor
public class ChromiumClientService {

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration LOAD_TIMEOUT = Duration.ofSeconds(15);

    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public ChromiumPage open(String browserUrl, String pageUrl) {
        JsonNode target = createTargetWithRetry(browserUrl, pageUrl);
        String targetId = target.path("id").asText();
        String websocketUrl = target.path("webSocketDebuggerUrl").asText();
        if (targetId.isBlank() || websocketUrl.isBlank()) {
            throw new TestFailureException("Chromium did not return a debug target");
        }
        CdpListener listener = new CdpListener();
        WebSocket socket = null;
        URI debuggerUri = normalizeWebsocketUrl(browserUrl, websocketUrl);
        try {
            socket = http.newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .buildAsync(debuggerUri, listener)
                    .get(10, TimeUnit.SECONDS);
            listener.socket = socket;
            CdpSession session = new CdpSession(socket, listener, mapper);
            session.command("Page.enable", Map.of());
            waitForReady(session);
            String html = session.evaluate("document.documentElement.outerHTML");
            String title = session.evaluate("document.title");
            String url = session.evaluate("window.location.href");
            return new ChromiumPage(url, title, html);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new TestFailureException("Chromium request interrupted", error);
        } catch (ExecutionException | TimeoutException error) {
            throw new TestFailureException("Chromium CDP connection failed: " + error.getMessage(), error);
        } finally {
            if (socket != null) {
                try { socket.sendClose(WebSocket.NORMAL_CLOSURE, "done").get(2, TimeUnit.SECONDS); }
                catch (Exception ignored) { /* best effort */ }
            }
            closeTarget(browserUrl, targetId);
        }
    }

    private JsonNode createTargetWithRetry(String browserUrl, String pageUrl) {
        TestFailureException last = null;
        for (int attempt = 1; attempt <= 5; attempt++) {
            try {
                return createTarget(browserUrl, pageUrl);
            } catch (TestFailureException error) {
                last = error;
                if (attempt == 5) {
                    throw error;
                }
                try {
                    Thread.sleep(300);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new TestFailureException("Chromium request interrupted", interrupted);
                }
            }
        }
        throw last;
    }

    private JsonNode createTarget(String browserUrl, String pageUrl) {
        String base = browserUrl.endsWith("/") ? browserUrl.substring(0, browserUrl.length() - 1) : browserUrl;
        String encoded = URLEncoder.encode(pageUrl, StandardCharsets.UTF_8);
        try {
            HttpResponse<String> response = sendNewTarget(base + "/json/new?" + encoded, "PUT");
            if (response.statusCode() == 405 || response.statusCode() == 404) {
                response = sendNewTarget(base + "/json/new?" + encoded, "GET");
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new TestFailureException("Chromium target creation failed: HTTP " + response.statusCode());
            }
            return mapper.readTree(response.body());
        } catch (Exception error) {
            if (error instanceof TestFailureException failure) throw failure;
            throw new TestFailureException("Chromium target creation failed: " + error.getMessage(), error);
        }
    }

    private HttpResponse<String> sendNewTarget(String url, String method) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/json");
        HttpRequest request = "PUT".equals(method)
                ? builder.PUT(HttpRequest.BodyPublishers.noBody()).build()
                : builder.GET().build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private void waitForReady(CdpSession session) {
        long deadline = System.nanoTime() + LOAD_TIMEOUT.toNanos();
        while (System.nanoTime() < deadline) {
            try {
                String state = session.evaluate("document.readyState");
                if ("complete".equals(state)) return;
            } catch (TestFailureException ignored) {
                // The target may still be starting.
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                throw new TestFailureException("Chromium load interrupted", error);
            }
        }
        throw new TestFailureException("Chromium page did not finish loading: " + session.url);
    }

    private URI normalizeWebsocketUrl(String browserUrl, String websocketUrl) {
        URI websocket = URI.create(websocketUrl);
        String host = websocket.getHost();
        if (!"127.0.0.1".equals(host) && !"localhost".equals(host)) {
            return websocket;
        }
        URI browser = URI.create(browserUrl);
        try {
            return new URI(websocket.getScheme(), null,
                    browser.getHost(), browser.getPort(),
                    websocket.getPath(), websocket.getQuery(), websocket.getFragment());
        } catch (Exception error) {
            throw new TestFailureException("invalid Chromium debugger URL: " + websocketUrl, error);
        }
    }

    private void closeTarget(String browserUrl, String targetId) {
        if (targetId.isBlank()) return;
        String base = browserUrl.endsWith("/") ? browserUrl.substring(0, browserUrl.length() - 1) : browserUrl;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(base + "/json/close/" + targetId))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            http.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {
            // Best effort.
        }
    }

    private static final class CdpSession {
        private final WebSocket socket;
        private final CdpListener listener;
        private final ObjectMapper mapper;
        private final AtomicInteger ids = new AtomicInteger();
        private String url;

        private CdpSession(WebSocket socket, CdpListener listener, ObjectMapper mapper) {
            this.socket = socket;
            this.listener = listener;
            this.mapper = mapper;
        }

        private JsonNode command(String method, Map<String, Object> params) {
            int id = ids.incrementAndGet();
            CompletableFuture<JsonNode> response = new CompletableFuture<>();
            listener.pending.put(id, response);
            try {
                String payload = mapper.writeValueAsString(Map.of("id", id, "method", method, "params", params));
                socket.sendText(payload, true).get(5, TimeUnit.SECONDS);
                return response.get(REQUEST_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                throw new TestFailureException("Chromium command interrupted", error);
            } catch (ExecutionException | TimeoutException error) {
                throw new TestFailureException("Chromium command failed: " + method, error);
            } catch (Exception error) {
                throw new TestFailureException("Chromium command failed: " + method, error);
            }
        }

        private String evaluate(String expression) {
            JsonNode response = command("Runtime.evaluate", Map.of(
                    "expression", expression,
                    "returnByValue", true));
            JsonNode exception = response.path("exceptionDetails");
            if (!exception.isMissingNode()) {
                throw new TestFailureException("Chromium JavaScript failed: " + exception.path("text").asText());
            }
            JsonNode value = response.path("result").path("result").path("value");
            if (value.isMissingNode() || value.isNull()) {
                throw new TestFailureException("Chromium returned no value for: " + expression);
            }
            if ("window.location.href".equals(expression)) url = value.asText();
            return value.asText();
        }
    }

    private static final class CdpListener implements WebSocket.Listener {
        private final StringBuilder partial = new StringBuilder();
        private final Map<Integer, CompletableFuture<JsonNode>> pending = new ConcurrentHashMap<>();
        private final ObjectMapper mapper = new ObjectMapper();
        private WebSocket socket;

        @Override
        public void onOpen(WebSocket webSocket) {
            this.socket = webSocket;
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            partial.append(data);
            if (last) {
                try {
                    JsonNode message = mapper.readTree(partial.toString());
                    int id = message.path("id").asInt(-1);
                    CompletableFuture<JsonNode> future = pending.remove(id);
                    if (future != null) future.complete(message);
                } catch (Exception error) {
                    pending.values().forEach(future -> future.completeExceptionally(error));
                    pending.clear();
                } finally {
                    partial.setLength(0);
                }
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            pending.values().forEach(future -> future.completeExceptionally(error));
            pending.clear();
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            pending.values().forEach(future -> future.completeExceptionally(
                    new IllegalStateException("Chromium socket closed")));
            pending.clear();
            return null;
        }
    }
}
