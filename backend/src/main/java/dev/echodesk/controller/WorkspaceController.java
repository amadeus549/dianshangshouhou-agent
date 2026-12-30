package dev.echodesk.controller;

import static dev.echodesk.model.Domain.*;

import cn.dev33.satoken.stp.StpUtil;
import dev.echodesk.service.WorkspaceService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class WorkspaceController {
  private final WorkspaceService workspace;

  public WorkspaceController(WorkspaceService workspace) {
    this.workspace = workspace;
  }

  @GetMapping("/workspace")
  public Workspace summary() { return workspace.summary(); }

  @GetMapping("/orders")
  public List<Order> orders() { return workspace.orders(); }

  @GetMapping("/policies")
  public List<Policy> policies() { return workspace.policies(); }

  @GetMapping("/policies/search")
  public List<Hit> search(@RequestParam String q) { return workspace.search(q); }

  @PostMapping("/policies/index")
  public Map<?, ?> index() {
    StpUtil.checkPermission("knowledge:index");
    return workspace.index();
  }
}
