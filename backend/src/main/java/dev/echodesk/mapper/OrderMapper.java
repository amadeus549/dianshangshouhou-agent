package dev.echodesk.mapper;

import dev.echodesk.model.Domain.Order;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface OrderMapper {
  @Select("SELECT * FROM shop_order WHERE id=#{id}")
  Order findById(String id);

  @Select("SELECT * FROM shop_order ORDER BY id")
  List<Order> findAll();

  @Select("SELECT COUNT(*) FROM shop_order")
  int count();

  @Insert("""
      INSERT INTO shop_order(id,customer,product,amount,delivered,logistics)
      VALUES(#{id},#{customer},#{product},#{amount},#{delivered,jdbcType=DATE},#{logistics})
      """)
  void insert(Order order);
}
