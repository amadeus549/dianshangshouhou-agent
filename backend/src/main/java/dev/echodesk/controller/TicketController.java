package dev.echodesk.controller;

import static dev.echodesk.model.Domain.*;

import cn.dev33.satoken.stp.StpUtil;
import dev.echodesk.service.TicketService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {
  private final TicketService tickets;

  public TicketController(TicketService tickets) {
    this.tickets = tickets;
  }

  @GetMapping("/{id}")
  public Detail detail(@PathVariable long id) {
    return tickets.detail(id);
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
