package dev.echodesk.mapper;

import dev.echodesk.model.Domain.UserAccount;
import org.apache.ibatis.annotations.*;

@Mapper
public interface UserMapper {
  @Select("SELECT username, password_hash, app_role AS role FROM app_user WHERE username=#{username}")
  UserAccount findByUsername(String username);

  @Insert("INSERT INTO app_user(username,password_hash,app_role) VALUES(#{username},#{passwordHash},#{role})")
  void insert(UserAccount user);
}
