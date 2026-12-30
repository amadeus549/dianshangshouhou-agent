package dev.echodesk.service;

import static dev.echodesk.model.Domain.*;

import java.time.LocalDateTime;
import org.springframework.stereotype.Service;

@Service
public class TicketService {
  private final TicketWorkflow workflow;
  private final TicketAnalysisService analysis;

  TicketService(TicketWorkflow workflow, TicketAnalysisService analysis) {
    this.workflow = workflow;
    this.analysis = analysis;
  }

  public Detail detail(long id) {
    return workflow.detail(id);
  }

  public Detail create(NewTicket request) {
    return workflow.detail(workflow.create(request));
  }

  public Detail command(long id, String action, Command request) {
    if ("analyze".equals(action)) {
      Ticket ticket = workflow.requireTicket(id);
      workflow.checkVersion(ticket, request);
      if (!"NEW".equals(ticket.status())) throw TicketWorkflow.conflict();

      // 远程模型调用发生在写事务外，写入时由 Mapper 再检查状态和版本。
      Analysis result = analysis.analyze(ticket, true);
      workflow.saveAnalysis(ticket, result, LocalDateTime.now());
    } else {
      workflow.transition(id, action, request);
    }
    return workflow.detail(id);
  }
}
