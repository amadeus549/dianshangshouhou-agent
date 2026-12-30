package dev.echodesk.mapper;

import dev.echodesk.model.Domain.Event;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface TicketEventMapper {
  @Select("SELECT * FROM ticket_event WHERE ticket_id=#{id} ORDER BY id DESC")
  List<Event> findByTicket(long id);

  @Select("SELECT * FROM ticket_event ORDER BY occurred DESC,id DESC LIMIT 80")
  List<Event> findRecent();

  @Select("SELECT note FROM ticket_event WHERE ticket_id=#{id} AND action='补充材料' ORDER BY id")
  List<String> findSupplementNotes(long id);

  @Insert("INSERT INTO ticket_event(ticket_id,actor,action,note,occurred) VALUES(#{id},#{actor},#{action},#{note},#{time})")
  void insert(@Param("id") long id, @Param("actor") String actor, @Param("action") String action,
              @Param("note") String note, @Param("time") LocalDateTime time);
}
