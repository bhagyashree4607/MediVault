package com.medchain.auth;
import com.medchain.common.ApiException;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Single-instance throttling, bounded memory; do not trust client-supplied forwarding headers. */
@Component
public class LoginThrottle {
    private final Clock clock;
    private final Map<String,Attempt> attempts=new HashMap<>();
    private record Attempt(int failures,Instant until){}
    public LoginThrottle(Clock clock){this.clock=clock;}
    public synchronized void check(String ip,String email){
        Instant now=clock.instant();
        attempts.entrySet().removeIf(e->!e.getValue().until().isAfter(now));
        if(attempts.size()>=10000||blocked("ip:"+ip,25)||blocked("account:"+ip+"|"+email,5))
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,"Too many login attempts; try again later");
    }
    private boolean blocked(String key,int limit){var a=attempts.get(key);return a!=null&&a.failures()>=limit;}
    public synchronized void failure(String ip,String email){
        if(attempts.size()>=10000)return;
        increment("ip:"+ip);increment("account:"+ip+"|"+email);
    }
    private void increment(String key){
        var a=attempts.get(key);Instant now=clock.instant();
        attempts.put(key,a==null||!a.until().isAfter(now)?new Attempt(1,now.plusSeconds(300)):new Attempt(a.failures()+1,a.until()));
    }
    public synchronized void success(String ip,String email){attempts.remove("account:"+ip+"|"+email);}
}
