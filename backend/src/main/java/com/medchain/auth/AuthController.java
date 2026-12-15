package com.medchain.auth;

import com.medchain.common.ApiException;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.*;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthController {
    public record Login(@NotBlank @Email @Size(max=190) String email,@NotBlank @Size(max=72) String password){}
    public record Registration(@NotBlank @Size(max=100) String name,@NotBlank @Email @Size(max=190) String email,
       @NotBlank @Size(min=12,max=72) String password,@NotNull @Pattern(regexp="ADMIN|PHARMACIST|REVIEWER") String role){}
    private final AuthenticationManager manager;
    private final HttpSessionSecurityContextRepository context;
    private final HttpSessionCsrfTokenRepository csrf;
    private final AuthService service;
    private final LoginThrottle throttle;
    AuthController(AuthenticationManager manager,HttpSessionSecurityContextRepository context,HttpSessionCsrfTokenRepository csrf,AuthService service,LoginThrottle throttle){
        this.manager=manager;this.context=context;this.csrf=csrf;this.service=service;this.throttle=throttle;
    }
    @GetMapping("/auth/csrf") Map<String,String> csrf(CsrfToken token){return Map.of("token",token.getToken(),"headerName",token.getHeaderName());}
    @PostMapping("/auth/login") AuthService.Profile login(@Valid @RequestBody Login body,HttpServletRequest request,HttpServletResponse response){
        String email=AuthService.email(body.email()),ip=request.getRemoteAddr();
        if(body.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)throw ApiException.bad("Invalid credential format");
        throttle.check(ip,email);
        try{
            var auth=manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(email,body.password()));
            throttle.success(ip,email);
            if(request.getSession(false)!=null) request.changeSessionId();
            var ctx=SecurityContextHolder.createEmptyContext();ctx.setAuthentication(auth);
            SecurityContextHolder.setContext(ctx);context.saveContext(ctx,request,response);
            csrf.saveToken(null,request,response);
            return service.profile(auth.getName());
        }catch(AuthenticationException e){throttle.failure(ip,email);throw new ApiException(HttpStatus.UNAUTHORIZED,"Invalid email or password");}
    }
    @GetMapping("/auth/me") AuthService.Profile me(Principal p){return service.profile(p.getName());}
    @GetMapping("/admin/users") java.util.List<AuthService.Profile> list(){return service.list();}
    @PostMapping("/admin/users") @ResponseStatus(HttpStatus.CREATED) AuthService.Profile register(@Valid @RequestBody Registration r,Principal p){
        return service.register(r.name(),r.email(),r.password(),r.role(),p.getName());
    }
}
