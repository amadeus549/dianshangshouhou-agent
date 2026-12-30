package dev.echodesk.service;

import static dev.echodesk.model.Domain.*;

import dev.echodesk.integration.AgentClient;
import dev.echodesk.mapper.*;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class WorkspaceService {
  private final TicketMapper tickets;
  private final TicketEventMapper events;
  private final OrderMapper orders;
  private final PolicyMapper policies;
  private final PolicySearch search;
  private final AgentClient agent;

  WorkspaceService(TicketMapper tickets, TicketEventMapper events, OrderMapper orders, PolicyMapper policies,
                   PolicySearch search, AgentClient agent) {
    this.tickets = tickets;
    this.events = events;
    this.orders = orders;
    this.policies = policies;
    this.search = search;
    this.agent = agent;
  }

  public Workspace summary() {
    return new Workspace(tickets.findRows(), events.findRecent(), agent.label());
  }

  public List<Order> orders() { return orders.findAll(); }
  public List<Policy> policies() { return policies.findAll(); }
  public List<Hit> search(String query) { return search.search(query, policies()); }
  public Map<?, ?> index() { return agent.index(policies()); }
}
