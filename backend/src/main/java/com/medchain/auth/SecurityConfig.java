package com.medchain.auth;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

@Configuration @EnableWebSecurity
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder(){ return new BCryptPasswordEncoder(12); }
    @Bean UserDetailsService userDetailsService(AccountRepository repo,@Value("${medchain.reviewer.enabled}") boolean reviewerEnabled){
        return email -> repo.findByEmail(email).map(a -> User.withUsername(a.email)
            .password(a.passwordHash).roles(a.role).disabled(!a.active || ("REVIEWER".equals(a.role) && !reviewerEnabled)).build())
            .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
    }
    @Bean AuthenticationManager authenticationManager(UserDetailsService users,PasswordEncoder encoder){
        var p=new DaoAuthenticationProvider(users); p.setPasswordEncoder(encoder);
        return new ProviderManager(p);
    }
    @Bean HttpSessionSecurityContextRepository contextRepository(){return new HttpSessionSecurityContextRepository();}
    @Bean HttpSessionCsrfTokenRepository csrfRepository(){return new HttpSessionCsrfTokenRepository();}
    @Bean SecurityFilterChain filterChain(HttpSecurity http,HttpSessionSecurityContextRepository context,HttpSessionCsrfTokenRepository csrf) throws Exception {
        http.securityContext(c -> c.securityContextRepository(context))
            .csrf(c -> c.csrfTokenRepository(csrf))
            .authorizeHttpRequests(a -> a
                .requestMatchers(HttpMethod.GET,"/api/auth/csrf").permitAll()
                .requestMatchers(HttpMethod.POST,"/api/auth/login").permitAll()
                .requestMatchers(HttpMethod.GET,"/api/auth/me").hasAnyRole("ADMIN","PHARMACIST","REVIEWER")
                .requestMatchers(HttpMethod.GET,"/api/admin/users","/api/admin/audit").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST,"/api/admin/users").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET,"/api/medicines","/api/batches","/api/inventory/transactions",
                    "/api/suppliers","/api/purchases","/api/invoices","/api/invoices/{id}","/api/invoices/{id}/pdf",
                    "/api/dashboard","/api/reports").hasAnyRole("ADMIN","PHARMACIST","REVIEWER")
                .requestMatchers(HttpMethod.POST,"/api/medicines","/api/suppliers","/api/purchases",
                    "/api/billing/quote","/api/invoices").hasAnyRole("ADMIN","PHARMACIST")
                .requestMatchers(HttpMethod.PUT,"/api/medicines/{id}","/api/suppliers/{id}").hasAnyRole("ADMIN","PHARMACIST")
                .requestMatchers(HttpMethod.DELETE,"/api/medicines/{id}").hasAnyRole("ADMIN","PHARMACIST")
                .anyRequest().denyAll())
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req,res,ex)->error(res,401,"Please sign in"))
                .accessDeniedHandler((req,res,ex)->error(res,403,"Request forbidden or CSRF token invalid")))
            .logout(l -> l.logoutUrl("/api/auth/logout").logoutSuccessHandler((req,res,auth)->res.setStatus(204))
                .invalidateHttpSession(true).deleteCookies("JSESSIONID"))
            .headers(h -> h.referrerPolicy(r -> r.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
            .requestCache(c -> c.disable())
            .formLogin(c -> c.disable()).httpBasic(c -> c.disable());
        return http.build();
    }
    private static void error(HttpServletResponse res,int status,String message) throws java.io.IOException{
        res.setStatus(status); res.setContentType("application/json"); res.getWriter().write("{\"message\":\""+message+"\"}");
    }
}
