package dev.echodesk.controller;

import cn.dev33.satoken.exception.*;
import java.util.Map;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
class ApiErrors {
  private static final org.slf4j.Logger LOG = LoggerFactory.getLogger(ApiErrors.class);
  private ResponseEntity<Map<String,Object>> error(HttpStatusCode status, String message) {
    return ResponseEntity.status(status).body(Map.of("code", status.value(), "message", message));
  }
  @ExceptionHandler(NotLoginException.class)
  ResponseEntity<Map<String,Object>> login() { return error(HttpStatus.UNAUTHORIZED, "请登录或重新登录"); }
  @ExceptionHandler({NotPermissionException.class, NotRoleException.class})
  ResponseEntity<Map<String,Object>> forbidden() { return error(HttpStatus.FORBIDDEN, "当前账号没有操作权限"); }
  @ExceptionHandler(ResponseStatusException.class)
  ResponseEntity<Map<String,Object>> business(ResponseStatusException ex) {
    return error(ex.getStatusCode(), ex.getReason() == null ? "请求失败" : ex.getReason());
  }
  @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
      org.springframework.web.bind.MissingServletRequestParameterException.class})
  ResponseEntity<Map<String,Object>> invalid() { return error(HttpStatus.BAD_REQUEST, "请求参数格式错误"); }
  @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
  ResponseEntity<Map<String,Object>> missing() { return error(HttpStatus.NOT_FOUND, "接口不存在"); }
  @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
  ResponseEntity<Map<String,Object>> method() { return error(HttpStatus.METHOD_NOT_ALLOWED, "请求方法不受支持"); }
  @ExceptionHandler(Exception.class)
  ResponseEntity<Map<String,Object>> unexpected(Exception ex) {
    LOG.error("Unhandled REST error: {}", ex.getClass().getSimpleName());
    return error(HttpStatus.INTERNAL_SERVER_ERROR, "系统异常，请稍后重试");
  }
}
