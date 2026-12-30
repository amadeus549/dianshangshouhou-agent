package dev.echodesk.service;

import static dev.echodesk.model.Domain.*;

import dev.echodesk.integration.AgentClient;
import dev.echodesk.mapper.PolicyMapper;
import dev.echodesk.mapper.TicketMapper;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
class TicketAnalysisService {

  private final TicketWorkflow workflow;
  private final TicketMapper tickets;
  private final PolicyMapper policyMapper;
  private final PolicySearch search;
  private final AgentClient client;

  TicketAnalysisService(TicketWorkflow workflow, TicketMapper tickets, PolicyMapper policyMapper, PolicySearch search, AgentClient client) {
    this.client = client;
    this.workflow = workflow;
    this.tickets = tickets;
    this.policyMapper = policyMapper;
    this.search = search;

  }

  Analysis analyze(Ticket t, boolean useModel) {
    Order order = workflow.requireOrder(t.orderId());
    var policies = policyMapper.findAll();
    String description = workflow.description(t);
    var hits = search.search(t.title() + " " + description, policies);
    var checks = new ArrayList<String>();
    checks.add("已匹配订单 " + order.id() + "，实付 ¥" + order.amount());
    long age = order.delivered() == null
      ? -1
      : ChronoUnit.DAYS.between(order.delivered(), t.created().toLocalDate());
    checks.add(age < 0 ? "申请时尚未签收，需核实履约进度" : "申请时已签收 " + age + " 天");
    String intent = "综合咨询",
      recommendation = "请客服补充核实诉求后处理";
    if (!hits.isEmpty() && hits.get(0).score() >= 3) {
      Policy best = policies
        .stream()
        .filter(p -> p.id().equals(hits.get(0).id()))
        .findFirst()
        .orElseThrow();
      intent = best.category();
      recommendation = switch (intent) {
        case "退货退款" -> age < 0
          ? "先核实能否拦截未签收包裹"
          : age <= 7
            ? "符合演示政策的时间条件，核对商品完好情况后受理退货"
            : "已超过七天退货期，转人工核查其他售后依据";
        case "质量换货" -> "核实商品故障及凭证，再确认换货库存";
        case "物流异常" -> "联系承运方核对物流轨迹与签收凭证";
        case "少件补发" -> "核对装箱记录、缺失配件和开箱凭证后安排补发";
        case "价保申请" -> age >= 0 && age <= 15
          ? "在价保核验期内，核对同款成交价与活动条件"
          : "人工核实成交价格及价保期限";
        default -> recommendation;
      };
    } else checks.add("政策匹配不足，需人工确认");
    if (order.amount().doubleValue() >= 1000) checks.add("订单金额达到 ¥1,000，需重点复核");
    String fallback =
      "您好，已收到您关于「" +
      order.product() +
      "」的反馈。我们会" +
      recommendation +
      "。处理进展将在此工单中更新。";
    if (useModel) {
      var facts = Map.<String,Object>of("id",order.id(),"product",order.product(),"amount",order.amount(),
          "logistics",order.logistics(),"delivered",Objects.toString(order.delivered(),"尚未签收"));
      var payload = new AgentClient.Payload(t.title(), description, intent, recommendation, facts, policies, tickets.findHistory(t.id(), t.orderId()));
      var result = client.analyze(payload);
      if (result.isPresent()) {
        var reply = result.get();
        if (reply.draft() != null && !reply.draft().isBlank() && reply.draft().length() <= 1800
            && reply.checks() != null && reply.citations() != null
            && reply.checks().size() <= 10 && reply.citations().size() <= 5) {
          checks.addAll(reply.checks());
          String modelIntent = Set.of("退货退款","质量换货","物流异常","少件补发","价保申请","综合咨询").stream()
              .filter(type -> type.equals(reply.intent())).findFirst().orElse(intent);
          return new Analysis(modelIntent, recommendation, checks, reply.citations(), reply.draft(),
              "模型生成", null, reply.retrieval());
        }
      }
      checks.add("Agent 不可用或未返回有效结果，已采用本地规则和政策检索");
    }
    return new Analysis(intent, recommendation, checks, hits, fallback,
        useModel && !client.label().equals("本地规则") ? "模型回退" : "本地模板", null, "BM25");
  }
}
