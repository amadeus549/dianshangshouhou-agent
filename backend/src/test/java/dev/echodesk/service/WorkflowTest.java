package dev.echodesk.service;

import static dev.echodesk.model.Domain.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.echodesk.mapper.OrderMapper;
import dev.echodesk.mapper.TicketMapper;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(
  properties = {
    "spring.datasource.url=jdbc:h2:mem:flow;MODE=MySQL;DB_CLOSE_DELAY=-1", "echo.agent.url=", "ECHO_ADMIN_PASSWORD=TestingAdmin", "ECHO_VIEWER_PASSWORD=TestingViewer", "sa-token.jwt-secret-key=test-only-key-with-sufficient-length-12345",
  }
)
@AutoConfigureMockMvc
class WorkflowTest {

  @Autowired
  TicketService tickets;

  @Autowired
  TicketAnalysisService agent;

  @Autowired
  TicketMapper ticketMapper;

  @Autowired
  OrderMapper orders;

  @Autowired
  WorkspaceService workspace;

  @Autowired
  ObjectMapper json;

  @Autowired
  MockMvc mvc;

  private long ticket() {
    return tickets.create(
      new NewTicket("EC-82001", "耳机无法开机", "确认充电后仍有功能故障，申请换货。", "NORMAL")
    ).ticket().id();
  }

  @Test
  void supplementReanalysisAndAudit() throws Exception {
    String admin = login("admin", "TestingAdmin");
    var request = new NewTicket("EC-82001", "耳机无法开机", "确认充电后仍有功能故障，申请换货。", "NORMAL");
    var created = mvc.perform(post("/api/tickets").header("Authorization", admin)
          .contentType("application/json").content(json.writeValueAsString(request)))
        .andExpect(status().isCreated()).andExpect(jsonPath("$.ticket.status").value("NEW"))
        .andReturn().getResponse().getContentAsByteArray();
    long id = json.readTree(created).at("/ticket/id").asLong();

    command(admin, id, "analyze", 0, "")
        .andExpect(status().isOk()).andExpect(jsonPath("$.analysis.citations[0].id").value("KB-002"))
        .andExpect(jsonPath("$.analysis.mode").value("本地模板"))
        .andExpect(jsonPath("$.ticket.status").value("REVIEW"));
    command(admin, id, "request-info", 1, "请补充故障视频")
        .andExpect(status().isOk()).andExpect(jsonPath("$.ticket.status").value("INFO"));
    command(admin, id, "supplement", 2, "已提供视频")
        .andExpect(status().isOk()).andExpect(jsonPath("$.ticket.status").value("NEW"))
        .andExpect(jsonPath("$.description").value(org.hamcrest.Matchers.containsString("已提供视频")))
        .andExpect(jsonPath("$.analysis").doesNotExist());
    command(admin, id, "analyze", 3, "").andExpect(status().isOk());
    command(admin, id, "approve", 4, "已人工复核换货方案")
        .andExpect(status().isOk()).andExpect(jsonPath("$.ticket.status").value("DONE"))
        .andExpect(jsonPath("$.events.length()").value(6));
    command(admin, id, "approve", 5, "再次审核").andExpect(status().isConflict());
  }

  private org.springframework.test.web.servlet.ResultActions command(
      String token, long id, String action, int version, String note) throws Exception {
    return mvc.perform(post("/api/tickets/" + id + "/" + action).header("Authorization", token)
        .contentType("application/json").content(json.writeValueAsString(new Command(version, note))));
  }

  @Test
  void supplementAcceptsFullLengthOriginalDescription() {
    String original = "故障".repeat(1000);
    long id = tickets.create(new NewTicket("EC-82001", "耳机故障", original, "NORMAL")).ticket().id();
    tickets.command(id, "analyze", new Command(0, ""));
    tickets.command(id, "request-info", new Command(1, "请补充凭证"));
    var result = tickets.command(id, "supplement", new Command(2, "已提供凭证"));
    assertThat(result.description()).startsWith(original).endsWith("已提供凭证");
    assertThat(ticketMapper.findTicket(id).detail()).isEqualTo(original);
  }

  @Test
  void concurrentReviewWritesOnce() throws Exception {
    long id = ticket();
    tickets.command(id, "analyze", new Command(0, ""));
    var pool = Executors.newFixedThreadPool(2);
    var trigger = new CountDownLatch(1);
    Callable<Integer> run = () -> {
      trigger.await();
      try {
        tickets.command(id, "approve", new Command(1, "复核通过"));
        return 200;
      } catch (ResponseStatusException e) {
        return e.getStatusCode().value();
      }
    };
    try {
      var first = pool.submit(run);
      var second = pool.submit(run);
      trigger.countDown();
      assertThat(
        List.of(first.get(5, TimeUnit.SECONDS), second.get(5, TimeUnit.SECONDS))
      ).containsExactlyInAnyOrder(200, 409);
      assertThat(tickets.detail(id).events()).hasSize(3);
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void httpGuardsAndNoSideEffects() throws Exception {
    long id = ticket();
    String admin = login("admin", "TestingAdmin");
    String viewer = login("viewer", "TestingViewer");
    mvc.perform(get("/api/workspace")).andExpect(status().isUnauthorized());
    mvc.perform(options("/api/tickets").header("Origin", "http://127.0.0.1:5173")
        .header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "Authorization"))
        .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://127.0.0.1:5173"));
    mvc.perform(options("/api/tickets").header("Origin", "https://other.example")
        .header("Access-Control-Request-Method", "POST"))
        .andExpect(status().isForbidden());
    mvc.perform(post("/api/auth/login").header("Origin", "http://127.0.0.1:5174")
        .contentType("application/json").content("{\"username\":\"admin\",\"password\":\"TestingAdmin\"}"))
        .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://127.0.0.1:5174"))
        .andExpect(jsonPath("$.role").value("ADMIN"));
    mvc.perform(post("/api/tickets").header("Authorization", viewer).contentType("application/json").content("{}"))
        .andExpect(status().isForbidden());
    mvc
      .perform(
        post("/api/tickets/" + id + "/approve")
          .header("Authorization", admin).contentType("application/json")
          .content("{\"version\":0,\"note\":\"通过\"}")
      )
      .andExpect(status().isConflict());
    mvc
      .perform(
        post("/api/tickets")
          .header("Authorization", admin).contentType("application/json")
          .content("{\"orderId\":\"missing\",\"title\":\"标题\",\"detail\":\"测试\"}")
      )
      .andExpect(status().isNotFound());
    mvc
      .perform(post("/api/tickets").header("Authorization", admin).contentType("application/json").content("{}"))
      .andExpect(status().isBadRequest());
    mvc
      .perform(get("/api/tickets/" + id).header("Authorization", viewer))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.events.length()").value(1));
  }

  private String login(String username, String password) throws Exception {
    var json = new com.fasterxml.jackson.databind.ObjectMapper();
    var response = mvc.perform(post("/api/auth/login").contentType("application/json")
        .content(json.writeValueAsString(Map.of("username",username,"password",password))))
        .andExpect(status().isOk()).andReturn().getResponse();
    return "Bearer " + json.readTree(response.getContentAsByteArray()).path("token").asText();
  }

  @Test
  void rejectRequiresReasonAndEndsWorkflow() {
    long id = ticket();
    tickets.command(id, "analyze", new Command(0, ""));
    assertThatThrownBy(() -> tickets.command(id, "reject", new Command(1, " "))).isInstanceOf(
      ResponseStatusException.class
    );
    assertThat(tickets.command(id, "reject", new Command(1, "凭证与订单不符")).ticket().status()).isEqualTo(
      "REJECTED"
    );
  }

  @Test
  void policyChatPersistsCitationsWithoutChangingTheTicket() throws Exception {
    long id = ticket();
    long other = ticket();
    String admin = login("admin", "TestingAdmin");
    String viewer = login("viewer", "TestingViewer");
    String endpoint = "/api/tickets/" + id + "/policy-chat";
    mvc.perform(get(endpoint)).andExpect(status().isUnauthorized());
    mvc.perform(post(endpoint).header("Authorization", viewer).contentType("application/json")
        .content("{\"question\":\"什么是质量换货\"}")).andExpect(status().isForbidden());
    mvc.perform(post(endpoint).header("Authorization", admin).contentType("application/json")
        .content("{\"question\":\"  \"}")).andExpect(status().isBadRequest());
    mvc.perform(post(endpoint).header("Authorization", admin).contentType("application/json")
        .content("{\"question\":\"质量问题换货需要哪些故障凭证\"}"))
        .andExpect(status().isCreated()).andExpect(jsonPath("$[0].author").value("admin"))
        .andExpect(jsonPath("$[0].retrieval").value("BM25"))
        .andExpect(jsonPath("$[0].citations[0].id").value("KB-002"));
    mvc.perform(post(endpoint).header("Authorization", admin).contentType("application/json")
        .content("{\"question\":\"那还要带什么呢？\"}"))
        .andExpect(status().isCreated()).andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[1].citations[0].id").value("KB-002"));
    mvc.perform(get(endpoint).header("Authorization", viewer))
        .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[1].question").value("那还要带什么呢？"));
    mvc.perform(get("/api/tickets/" + other + "/policy-chat").header("Authorization", admin))
        .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    assertThat(tickets.detail(id).ticket().version()).isZero();
    assertThat(tickets.detail(id).ticket().status()).isEqualTo("NEW");
    assertThat(tickets.detail(id).events()).hasSize(1);
  }

  @Test
  void retrievalAndPolicyBoundaries() {
    Map<String, String> examples = Map.of(
      "商品买错想退货退款",
      "KB-001",
      "屏幕损坏希望换货",
      "KB-002",
      "快递配送延误",
      "KB-003",
      "缺少配件需要补发",
      "KB-004",
      "降价了希望申请价保",
      "KB-005"
    );
    examples.forEach((query, id) -> assertThat(workspace.search(query).get(0).id()).isEqualTo(id));
    assertThat(workspace.search("xyzxyz")).isEmpty();
    for (int age : List.of(7, 8)) {
      var time = orders.findById("EC-82001").delivered().plusDays(age).atStartOfDay();
      var t = new Ticket(
        0,
        "EC-82001",
        "七天无理由退货",
        "商品完好，申请退货退款",
        "",
        "NORMAL",
        "NEW",
        0,
        time,
        time,
        null
      );
      assertThat(agent.analyze(t, false).recommendation()).contains(age == 7 ? "符合" : "超过");
    }
  }
}
