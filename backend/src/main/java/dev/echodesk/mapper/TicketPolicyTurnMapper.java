package dev.echodesk.mapper;

import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TicketPolicyTurnMapper {
  record SavedTurn(long id, String author, String question, String answer, String retrieval,
                   String citationsJson, LocalDateTime created) {}

  @Select("""
      SELECT id,author,question,answer,retrieval,citations_json,created
      FROM ticket_policy_turn WHERE ticket_id=#{ticketId} ORDER BY id DESC LIMIT #{limit}
      """)
  List<SavedTurn> recent(@Param("ticketId") long ticketId, @Param("limit") int limit);

  @Insert("""
      INSERT INTO ticket_policy_turn(ticket_id,author,question,answer,retrieval,citations_json,created)
      VALUES(#{ticketId},#{author},#{question},#{answer},#{retrieval},#{citationsJson},#{created})
      """)
  void insert(@Param("ticketId") long ticketId, @Param("author") String author,
              @Param("question") String question, @Param("answer") String answer,
              @Param("retrieval") String retrieval, @Param("citationsJson") String citationsJson,
              @Param("created") LocalDateTime created);
}
