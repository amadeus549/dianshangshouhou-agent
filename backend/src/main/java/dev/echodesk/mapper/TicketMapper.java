package dev.echodesk.mapper;

import static dev.echodesk.model.Domain.*;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import dev.echodesk.model.TicketEntity;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface TicketMapper extends BaseMapper<TicketEntity> {
  String ROW_COLUMNS = """
      SELECT t.id,t.order_id,o.customer,o.product,t.title,t.category,t.priority,t.status,t.version,t.created,t.updated
      FROM ticket t JOIN shop_order o ON o.id=t.order_id
      """;

  @Select("SELECT * FROM ticket WHERE id=#{id}")
  Ticket findTicket(long id);

  @Select(ROW_COLUMNS + " ORDER BY t.created DESC,t.id DESC")
  List<Row> findRows();

  @Select(ROW_COLUMNS + " WHERE t.id=#{id}")
  Row findRow(long id);

  @Select("""
      SELECT t.id, t.title, t.category, t.status FROM ticket t
      WHERE t.id<>#{id} AND t.order_id=#{orderId} AND t.status IN ('DONE','REJECTED')
      ORDER BY t.updated DESC,t.id DESC LIMIT 5
      """)
  List<HistoryCase> findHistory(@Param("id") long id, @Param("orderId") String orderId);

  @Update("""
      UPDATE ticket
      SET status=#{nextStatus}, category=#{category}, analysis=#{analysis,jdbcType=LONGVARCHAR},
          updated=#{updated}, version=version + 1
      WHERE id=#{current.id} AND status=#{current.status} AND version=#{current.version}
      """)
  int updateState(@Param("current") Ticket current, @Param("nextStatus") String nextStatus,
                  @Param("category") String category, @Param("analysis") String analysis,
                  @Param("updated") LocalDateTime updated);
}
