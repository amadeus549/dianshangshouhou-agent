package dev.echodesk.mapper;

import dev.echodesk.model.Domain.Policy;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface PolicyMapper {
  @Select("SELECT * FROM policy ORDER BY id")
  List<Policy> findAll();

  @Insert("INSERT INTO policy(id,category,title,keywords,body) VALUES(#{id},#{category},#{title},#{keywords},#{body})")
  void insert(Policy policy);
}
