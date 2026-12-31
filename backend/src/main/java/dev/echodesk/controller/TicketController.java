package dev.echodesk.controller;

import static dev.echodesk.model.Domain.*;

import cn.dev33.satoken.stp.StpUtil;
import dev.echodesk.service.TicketPolicyAssistant;
import dev.echodesk.service.TicketService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {
  private final TicketService tickets;
  private final TicketPolicyAssistant assistant;

  public TicketController(TicketService tickets, TicketPolicyAssistant assistant) {
    this.tickets = tickets;
    this.assistant = assistant;
  }

  @GetMapping("/{id}")
  public Detail detail(@PathVariable long id) {
    return tickets.detail(id);
  }

  @GetMapping("/{id}/policy-chat")
  public List<PolicyTurn> policyHistory(@PathVariable long id) {
    return assistant.history(id);
  }

  @PostMapping("/{id}/policy-chat")
  @ResponseStatus(HttpStatus.CREATED)
  public List<PolicyTurn> askPolicy(@PathVariable long id, @RequestBody PolicyQuestion request) {
    StpUtil.checkPermission("ticket:write");
    return assistant.ask(id, StpUtil.getLoginIdAsString(), request.question());
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Detail create(@RequestBody NewTicket request) {
    StpUtil.checkPermission("ticket:write");
    return tickets.create(request);
  }

  @PostMapping("/{id}/{action}")
  public Detail command(@PathVariable long id, @PathVariable String action, @RequestBody Command request) {
    StpUtil.checkPermission("ticket:write");
    return tickets.command(id, action, request);
  }
}
