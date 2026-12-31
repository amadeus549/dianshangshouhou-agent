package dev.echodesk.integration;

import static dev.echodesk.model.Domain.*;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class AgentClient {
  public record Payload(String title, String detail, String intent, String recommendation, Map<String,Object> order,
                 List<Policy> policies, List<HistoryCase> history) {}
  public record Reply(String intent, String draft, List<String> checks, List<Hit> citations, String retrieval) {}
  public record PolicyChatPayload(String question, List<String> previousQuestions, List<Policy> policies) {}
  public record PolicyChatReply(String answer, List<String> citationIds) {}

  private final RestClient http;
  private final boolean configured;
  private final AtomicLong retryAfter = new AtomicLong();
  private final Semaphore capacity = new Semaphore(4);

  AgentClient(@Value("${echo.agent.url:${ECHO_AGENT_URL:http://127.0.0.1:8000}}") String url,
              @Value("${ECHO_AGENT_TOKEN:}") String token,
              @Value("${ECHO_AGENT_TIMEOUT:35}") int seconds) {
    configured = !url.isBlank() && !token.isBlank();
    var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(2)).build());
    factory.setReadTimeout(Duration.ofSeconds(seconds));
    http = RestClient.builder().baseUrl(url).requestFactory(factory).defaultHeader("X-Agent-Token", token).build();
  }

  public String label() {
    if (!configured) return "本地规则";
    return System.currentTimeMillis() < retryAfter.get() ? "AI 暂不可用" : "FastAPI Agent";
  }
  public Optional<Reply> analyze(Payload payload) {
    if (!configured || System.currentTimeMillis() < retryAfter.get() || !capacity.tryAcquire()) return Optional.empty();
    try {
      return Optional.ofNullable(http.post().uri("/v1/analyze").body(payload).retrieve().body(Reply.class));
    } catch (org.springframework.web.client.RestClientException ex) {
      retryAfter.set(System.currentTimeMillis() + 10_000);
      return Optional.empty();
    } finally { capacity.release(); }
  }

  public Optional<PolicyChatReply> askPolicy(PolicyChatPayload payload) {
    if (!configured || System.currentTimeMillis() < retryAfter.get() || !capacity.tryAcquire()) return Optional.empty();
    try {
      return Optional.ofNullable(http.post().uri("/v1/policy-chat").body(payload).retrieve().body(PolicyChatReply.class));
    } catch (org.springframework.web.client.RestClientException ex) {
      return Optional.empty();
    } finally {
      capacity.release();
    }
  }

  public Map<?,?> index(List<Policy> policies) {
    if (!configured) throw unavailable();
    try {
      return http.post().uri("/v1/knowledge/index").body(Map.of("policies", policies)).retrieve().body(Map.class);
    } catch (org.springframework.web.client.RestClientException ex) { throw unavailable(); }
  }
  private org.springframework.web.server.ResponseStatusException unavailable() {
    return new org.springframework.web.server.ResponseStatusException(
        org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "向量入库失败，请检查 Agent、Milvus 与向量编码器");
  }
}
