package dev.echodesk.service;

import static dev.echodesk.model.Domain.*;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.echodesk.mapper.OrderMapper;
import dev.echodesk.mapper.TicketEventMapper;
import dev.echodesk.mapper.TicketMapper;
import dev.echodesk.model.TicketEntity;
import java.time.LocalDateTime;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class TicketWorkflow {
  private final TicketMapper tickets;
  private final TicketEventMapper events;
  private final OrderMapper orders;
  private final ObjectMapper json;

  TicketWorkflow(TicketMapper tickets, TicketEventMapper events, OrderMapper orders, ObjectMapper json) {
    this.tickets = tickets;
    this.events = events;
    this.orders = orders;
    this.json = json;
  }

  private static ResponseStatusException bad(String message) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
  }

  static ResponseStatusException conflict() {
    return new ResponseStatusException(HttpStatus.CONFLICT, "工单状态已变化，请刷新后重试");
  }

  private static <T> T found(T value) {
    if (value == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "记录不存在，请刷新后重试");
    return value;
  }

  private static String required(String value, int max, String field) {
    if (value == null || value.isBlank() || value.strip().length() > max) {
      throw bad(field + "不能为空且最多 " + max + " 字");
    }
    return value.strip();
  }

  Ticket requireTicket(long id) { return found(tickets.findTicket(id)); }
  Order requireOrder(String id) { return found(orders.findById(id)); }

  void checkVersion(Ticket ticket, Command request) {
    if (request == null || request.version() == null) throw bad("需要工单版本号");
    if (ticket.version() != request.version()) throw conflict();
  }

  String description(Ticket ticket) {
    var notes = events.findSupplementNotes(ticket.id());
    return notes.isEmpty() ? ticket.detail() : ticket.detail() + "\n补充：" + String.join("\n补充：", notes);
  }

  @Transactional
  public long create(NewTicket request) {
    String priority = request.priority() == null ? "NORMAL" : request.priority();
    if (!Set.of("NORMAL", "HIGH").contains(priority)) throw bad("未知优先级");
    var clean = new NewTicket(
        required(request.orderId(), 30, "订单号"),
        required(request.title(), 100, "标题"),
        required(request.detail(), 2000, "描述"),
        priority);
    requireOrder(clean.orderId());
    return createAt(clean, LocalDateTime.now());
  }

  long createAt(NewTicket request, LocalDateTime time) {
    var entity = new TicketEntity(request, time);
    tickets.insert(entity);
    long id = entity.getId();
    events.insert(id, "客服", "创建工单", request.title(), time);
    return id;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Detail detail(long id) {
    Ticket ticket = requireTicket(id);
    return new Detail(found(tickets.findRow(id)), description(ticket), requireOrder(ticket.orderId()),
        decode(ticket.analysis()), events.findByTicket(id));
  }

  @Transactional
  public void saveAnalysis(Ticket ticket, Analysis analysis, LocalDateTime time) {
    update(ticket, "REVIEW", analysis.intent(), encode(analysis), time);
    events.insert(ticket.id(), "Agent", "生成处理建议",
        analysis.recommendation() + " · 引用 " + analysis.citations().size() + " 条政策 · " + analysis.mode(), time);
  }

  @Transactional
  public void transition(long id, String action, Command request) {
    transitionAt(id, action, request, LocalDateTime.now());
  }

  void transitionAt(long id, String action, Command request, LocalDateTime time) {
    Ticket ticket = requireTicket(id);
    checkVersion(ticket, request);
    String from = "REVIEW";
    String to;
    String label;
    switch (action) {
      case "approve" -> { to = "DONE"; label = "审核通过"; }
      case "reject" -> { to = "REJECTED"; label = "驳回申请"; }
      case "request-info" -> { to = "INFO"; label = "请求补充材料"; }
      case "supplement" -> { from = "INFO"; to = "NEW"; label = "补充材料"; }
      default -> throw bad("未知操作");
    }
    if (!ticket.status().equals(from)) throw conflict();
    String note = required(request.note(), 1800, "处理说明");
    boolean supplement = "supplement".equals(action);
    String analysisJson = supplement ? null : ticket.analysis();
    Analysis analysis = decode(analysisJson);
    if (analysis != null && analysis.graph() != null) {
      GraphInfo old = analysis.graph();
      analysisJson = encode(analysis.withGraph(new GraphInfo(old.route(), old.thread(), action, old.plan())));
    }
    update(ticket, to, supplement ? "待识别" : ticket.category(), analysisJson, time);
    events.insert(id, "客服", label, note, time);
  }

  private void update(Ticket ticket, String status, String category, String analysis, LocalDateTime time) {
    if (tickets.updateState(ticket, status, category, analysis, time) != 1) throw conflict();
  }

  private String encode(Analysis analysis) {
    try {
      return json.writeValueAsString(analysis);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException(ex);
    }
  }

  private Analysis decode(String value) {
    try {
      return value == null ? null : json.readValue(value, Analysis.class);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException(ex);
    }
  }
}
