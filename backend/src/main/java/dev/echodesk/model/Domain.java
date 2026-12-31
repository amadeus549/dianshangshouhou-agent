package dev.echodesk.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class Domain {
  private Domain() {}

  public record Order(
    String id,
    String customer,
    String product,
    BigDecimal amount,
    LocalDate delivered,
    String logistics
  ) {}

  public record Policy(String id, String category, String title, String keywords, String body) {}

  public record Ticket(
    long id,
    String orderId,
    String title,
    String detail,
    String category,
    String priority,
    String status,
    int version,
    LocalDateTime created,
    LocalDateTime updated,
    String analysis
  ) {}

  public record Row(
    long id,
    String orderId,
    String customer,
    String product,
    String title,
    String category,
    String priority,
    String status,
    int version,
    LocalDateTime created,
    LocalDateTime updated
  ) {}

  public record Event(long id, long ticketId, String actor, String action, String note, LocalDateTime occurred) {}

  public record Hit(String id, String title, String excerpt, double score) {}

  public record PolicyQuestion(String question) {}

  public record PolicyCitation(String id, String title, String excerpt) {}

  public record PolicyTurn(long id, String author, String question, String answer, String retrieval,
                           List<PolicyCitation> citations, LocalDateTime created) {}

  public record Workspace(List<Row> tickets, List<Event> events, String model) {}

  public record UserAccount(String username, String passwordHash, String role) {}

  public record HistoryCase(long id, String title, String category, String status) {}

  public record GraphInfo(String route, String thread, String phase, List<String> plan) {}

  public record Analysis(
    String intent,
    String recommendation,
    List<String> checks,
    List<Hit> citations,
    String draft,
    String mode,
    GraphInfo graph,
    String retrieval
  ) {
    public Analysis withGraph(GraphInfo next) {
      return new Analysis(intent, recommendation, checks, citations, draft, mode, next, retrieval);
    }
  }

  public record Detail(Row ticket, String description, Order order, Analysis analysis, List<Event> events) {}

  public record NewTicket(String orderId, String title, String detail, String priority) {}

  public record Command(Integer version, String note) {}
}
