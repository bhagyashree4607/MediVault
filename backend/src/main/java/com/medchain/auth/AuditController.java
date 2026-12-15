package com.medchain.auth;
import com.medchain.common.Db;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/admin")
public class AuditController {
    private final Db db;
    public AuditController(Db db){this.db=db;}
    @GetMapping("/audit") public List<Map<String,Object>> list(){
        return db.jdbc.queryForList("""
            SELECT a.id,a.action,a.entity_id,a.created_at,u.id AS actor_id,u.name AS actor_name
            FROM audit_logs a JOIN app_users u ON u.id=a.user_id ORDER BY a.id DESC LIMIT 500
            """);
    }
}
