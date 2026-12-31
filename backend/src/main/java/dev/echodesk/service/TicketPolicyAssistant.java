package dev.echodesk.service;

import static dev.echodesk.model.Domain.*;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.echodesk.integration.AgentClient;
import dev.echodesk.mapper.PolicyMapper;
import dev.echodesk.mapper.TicketPolicyTurnMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TicketPolicyAssistant {
  private static final int HISTORY_LIMIT = 30;
  private static final int CONTEXT_LIMIT = 4;
  private static final String NO_MATCH = "没有查到足够相关的政策，请补充售后类型或想核实的条件。";

  private final TicketWorkflow tickets;
  private final TicketPolicyTurnMapper turns;
  private final PolicyMapper policies;
  private final PolicySearch search;
  private final AgentClient agent;
  private final ObjectMapper json;

  TicketPolicyAssistant(TicketWorkflow tickets, TicketPolicyTurnMapper turns, PolicyMapper policies,
                        PolicySearch search, AgentClient agent, ObjectMapper json) {
    this.tickets = tickets;
    this.turns = turns;
    this.policies = policies;
    this.search = search;
    this.agent = agent;
    this.json = json;
  }

  public List<PolicyTurn> history(long ticketId) {
    tickets.requireTicket(ticketId);
    return loadHistory(ticketId);
  }

  public List<PolicyTurn> ask(long ticketId, String author, String input) {
    tickets.requireTicket(ticketId);
    String question = input == null ? "" : input.strip();
    if (question.isBlank() || question.length() > 500) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "问题不能为空且最多 500 字");
    }

    var previous = new ArrayList<>(turns.recent(ticketId, CONTEXT_LIMIT).stream()
        .map(TicketPolicyTurnMapper.SavedTurn::question).toList());
    Collections.reverse(previous);
    List<Policy> corpus = policies.findAll();
    var payload = new AgentClient.PolicyChatPayload(question, previous, corpus);
    Answer answer = agent.askPolicy(payload).flatMap(reply -> validate(reply, corpus))
        .orElseGet(() -> fallback(question, previous, corpus));
    try {
      turns.insert(ticketId, author, question, answer.text(), answer.retrieval(),
          json.writeValueAsString(answer.citations()), LocalDateTime.now());
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("Cannot serialize policy citations", ex);
    }
    return loadHistory(ticketId);
  }

  private List<PolicyTurn> loadHistory(long ticketId) {
    var history = new ArrayList<>(turns.recent(ticketId, HISTORY_LIMIT));
    Collections.reverse(history);
    return history.stream().map(turn -> {
      try {
        List<PolicyCitation> citations = json.readValue(turn.citationsJson(), new TypeReference<>() {});
        return new PolicyTurn(turn.id(), turn.author(), turn.question(), turn.answer(), turn.retrieval(),
            citations, turn.created());
      } catch (JsonProcessingException ex) {
        throw new IllegalStateException("Cannot read saved policy citations", ex);
      }
    }).toList();
  }

  private Optional<Answer> validate(AgentClient.PolicyChatReply reply, List<Policy> corpus) {
    if (reply.answer() == null || reply.answer().isBlank() || reply.answer().length() > 2000
        || reply.citationIds() == null || reply.citationIds().isEmpty() || reply.citationIds().size() > 3) {
      return Optional.empty();
    }
    List<PolicyCitation> citations = new ArrayList<>();
    for (String id : new LinkedHashSet<>(reply.citationIds())) {
      var policy = corpus.stream().filter(p -> p.id().equals(id)).findFirst();
      if (policy.isEmpty()) return Optional.empty();
      Policy match = policy.get();
      citations.add(new PolicyCitation(match.id(), match.title(), match.body()));
    }
    return Optional.of(new Answer(reply.answer().strip(), "Milvus", citations));
  }

  private Answer fallback(String question, List<String> previous, List<Policy> corpus) {
    var hits = search.search(question, corpus);
    boolean needsContext = hits.isEmpty() || (question.length() <= 20 && hits.get(0).score() < 3);
    if (needsContext && !previous.isEmpty()) {
      hits = search.search(previous.get(previous.size() - 1) + " " + question, corpus);
    }
    var citations = hits.stream().map(hit -> new PolicyCitation(hit.id(), hit.title(), hit.excerpt())).toList();
    String answer = citations.isEmpty() ? NO_MATCH : "查到以下相关政策。请展开原文，核对适用条件后再处理工单。";
    return new Answer(answer, "BM25", citations);
  }

  private record Answer(String text, String retrieval, List<PolicyCitation> citations) {}
}
