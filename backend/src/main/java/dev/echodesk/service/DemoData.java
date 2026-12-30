package dev.echodesk.service;

import static dev.echodesk.model.Domain.*;

import dev.echodesk.mapper.OrderMapper;
import dev.echodesk.mapper.PolicyMapper;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class DemoData implements ApplicationRunner {

  private final OrderMapper orders;
  private final PolicyMapper policyMapper;
  private final TicketAnalysisService agent;
  private final TicketWorkflow workflow;

  DemoData(OrderMapper orders, PolicyMapper policyMapper, TicketAnalysisService agent, TicketWorkflow workflow) {
    this.orders = orders;
    this.policyMapper = policyMapper;
    this.agent = agent;
    this.workflow = workflow;
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    if (orders.count() > 0) return;
    var policies = List.of(
      new Policy(
        "KB-001",
        "退货退款",
        "七天无理由退货",
        "退货 退款 无理由 不喜欢 尺码 买错 退货退款",
        "演示商城支持签收次日起七天内申请无理由退货。客服需核验商品完好、附件齐全，再告知退回方式。"
      ),
      new Policy(
        "KB-002",
        "质量换货",
        "商品质量问题换货",
        "质量 故障 换货 损坏 破损 无法开机 屏幕 磕碰 异响",
        "功能异常或到货损坏时，请收集故障描述、照片或视频，核验订单与换货库存后反馈。"
      ),
      new Policy(
        "KB-003",
        "物流异常",
        "配送延误与签收异常",
        "物流 快递 配送 未收到 停滞 丢失 签收 包裹 延误",
        "包裹停滞或显示签收但未收到时，客服应核对运单并联系承运方，记录查询结果后回复。"
      ),
      new Policy(
        "KB-004",
        "少件补发",
        "缺件核验与配件补发",
        "少件 缺件 漏发 补发 配件 少发 缺少 数据线",
        "缺少商品或配件时，核对商品清单、出库重量与开箱凭证，再确认补发内容及收件信息。"
      ),
      new Policy(
        "KB-005",
        "价保申请",
        "同款商品十五天价保",
        "价保 降价 差价 价格 活动 补差",
        "演示商城在签收后十五天内受理同款价保。需核实规格、成交价、活动范围和可补差金额。"
      )
    );
    policies.forEach(policyMapper::insert);
    String[] names = { "林晓", "陈默", "周宁", "苏晴", "顾言", "许知", "陆遥", "程一", "叶青", "沈舟" };
    String[] goods = {
      "云感降噪耳机",
      "轻羽机械键盘",
      "山野手冲咖啡壶",
      "漫游帆布包",
      "拾光阅读灯",
      "星迹运动手表",
      "折叠旅行水杯",
      "森野蓝牙音箱",
      "胶片相机",
      "轻行双肩包",
    };
    int[] prices = { 599, 429, 269, 159, 239, 1299, 99, 349, 1899, 329 };
    LocalDateTime now = LocalDateTime.now();
    for (int i = 0; i < names.length; i++) {
      orders.insert(new Order("EC-" + (82001 + i), names[i], goods[i], BigDecimal.valueOf(prices[i]),
          i == 6 ? null : now.toLocalDate().minusDays(i == 7 ? 20 : 6 + (i % 3)),
          i == 6 ? "运输中" : "已签收"));
    }
    String[][] examples = {
      { "申请七天无理由退货", "商品未使用，包装和附件完整，希望退货退款。" },
      { "到货后无法开机，申请换货", "尝试充电后仍无法开机，已提供故障视频，请协助换货。" },
      { "物流停滞，包裹尚未收到", "快递物流连续两天没有更新，希望核查配送进度。" },
      { "订单配件漏发，申请补发", "开箱检查时发现缺少配件，已备好开箱照片。" },
      { "同款商品降价，申请价保", "相同规格商品参与活动后降价，希望核实差价。" },
    };
    int[] hours = {
      152,
      148,
      126,
      110,
      99,
      95,
      76,
      74,
      72,
      53,
      50,
      48,
      46,
      28,
      25,
      23,
      21,
      19,
      7,
      5,
      4,
      3,
      2,
      1,
    };
    for (int i = 0; i < hours.length; i++) {
      LocalDateTime created = now.minusHours(hours[i]);
      int k = i % 5,
        orderIndex = i % 10;
      var req = new NewTicket(
        "EC-" + (82001 + orderIndex),
        goods[orderIndex] + " · " + examples[k][0],
        examples[k][1],
        i % 4 == 1 ? "HIGH" : "NORMAL"
      );
      long id = workflow.createAt(req, created);
      int stage = i % 7;
      if (stage == 0 || stage == 2) continue;
      var a = agent.analyze(workflow.requireTicket(id), false);
      workflow.saveAnalysis(workflow.requireTicket(id), a, created.plusMinutes(3));
      if (stage == 1 || stage == 6) continue;
      String action = stage == 4 ? "request-info" : "approve";
      workflow.transitionAt(
        id,
        action,
        new Command(1, stage == 4 ? "请补充相关凭证，方便进一步核验。" : a.draft()),
        created.plusMinutes(12)
      );
    }
  }
}
