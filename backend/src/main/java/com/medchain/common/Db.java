package com.medchain.common;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;

@Component
public class Db {
    public final JdbcTemplate jdbc;
    private final Clock clock;
    public Db(JdbcTemplate jdbc, Clock clock) { this.jdbc = jdbc; this.clock = clock; }
    public LocalDateTime now() { return LocalDateTime.now(clock); }
    public java.time.LocalDate today() { return java.time.LocalDate.now(clock); }
    public long insert(String sql, Object... args) {
        var key = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i=0;i<args.length;i++) ps.setObject(i+1,args[i]);
            return ps;
        },key);
        return key.getKey().longValue();
    }
    public Map<String,Object> one(String sql, Object... args) {
        var rows = jdbc.queryForList(sql,args);
        if(rows.isEmpty()) throw ApiException.missing("Record not found");
        return rows.getFirst();
    }
    public void lockStock() { jdbc.queryForObject("SELECT id FROM stock_guard WHERE id=1 FOR UPDATE",Integer.class); }
    public long userId(String email) {
        return jdbc.queryForObject("SELECT id FROM app_users WHERE email=?",Long.class,email);
    }
    public long operatorId(String email){return authorizedId(email,java.util.Set.of("ADMIN","PHARMACIST"));}
    public long adminId(String email){return authorizedId(email,java.util.Set.of("ADMIN"));}
    private long authorizedId(String email,java.util.Set<String> roles){
        var rows=jdbc.queryForList("SELECT id,role FROM app_users WHERE email=? AND active=TRUE",email);
        if(rows.isEmpty()||!roles.contains(rows.getFirst().get("role")))
            throw new ApiException(org.springframework.http.HttpStatus.FORBIDDEN,"Permission denied");
        return ((Number)rows.getFirst().get("id")).longValue();
    }
    public void audit(long user, String action, long entity) {
        jdbc.update("INSERT INTO audit_logs(user_id,action,entity_id,created_at) VALUES (?,?,?,?)",user,action,entity,now());
    }
}
