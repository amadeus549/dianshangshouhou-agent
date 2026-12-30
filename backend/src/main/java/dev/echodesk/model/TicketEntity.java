package dev.echodesk.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import dev.echodesk.model.Domain.NewTicket;
import java.time.LocalDateTime;

@TableName("ticket")
public class TicketEntity {
  @TableId(type = IdType.AUTO)
  private Long id;
  private String orderId;
  private String title;
  private String detail;
  private String category = "待识别";
  private String priority;
  private String status = "NEW";
  private Integer version = 0;
  private LocalDateTime created;
  private LocalDateTime updated;
  private String analysis;

  private TicketEntity() {}

  public TicketEntity(NewTicket request, LocalDateTime time) {
    this.orderId = request.orderId();
    this.title = request.title();
    this.detail = request.detail();
    this.priority = request.priority();
    this.created = time;
    this.updated = time;
  }

  public Long getId() { return id; }
}
