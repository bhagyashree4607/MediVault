package com.medchain.auth;

import com.medchain.common.ApiException;
import com.medchain.common.Db;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    public record Profile(long id,String name,String email,String role,boolean reviewerEnabled) {}
    private final AccountRepository accounts;
    private final PasswordEncoder encoder;
    private final Db db;
    private final boolean reviewerEnabled;
    AuthService(AccountRepository accounts,PasswordEncoder encoder,Db db,@Value("${medchain.reviewer.enabled}") boolean reviewerEnabled){this.accounts=accounts;this.encoder=encoder;this.db=db;this.reviewerEnabled=reviewerEnabled;}
    public Profile profile(String email){
        var a=accounts.findByEmail(email).orElseThrow(()->ApiException.missing("Account not found"));
        return new Profile(a.id,a.name,a.email,a.role,reviewerEnabled);
    }
    public java.util.List<Profile> list(){return accounts.findAll().stream().map(a->new Profile(a.id,a.name,a.email,a.role,reviewerEnabled)).toList();}
    public static String email(String email){return email.strip().toLowerCase(Locale.ROOT);}
    private void checkPassword(String password) {
        if(password.length()<12 || password.getBytes(StandardCharsets.UTF_8).length>72)
            throw ApiException.bad("Password must have at least 12 characters and at most 72 UTF-8 bytes");
    }
    @Transactional
    public Profile register(String name,String email,String password,String role,String actor){
        checkPassword(password);
        if(!java.util.Set.of("ADMIN","PHARMACIST","REVIEWER").contains(role) || (role.equals("REVIEWER")&&!reviewerEnabled)) throw ApiException.bad("Role unavailable in this environment");
        long admin=db.adminId(actor);
        var a=accounts.saveAndFlush(new Account(name.strip(),email(email),encoder.encode(password),role));
        db.audit(admin,"USER_CREATED",a.id);
        return new Profile(a.id,a.name,a.email,a.role,reviewerEnabled);
    }
    @Bean ApplicationRunner bootstrap(@Value("${medchain.admin.name}") String name,@Value("${medchain.admin.email}") String email,@Value("${medchain.admin.password}") String password,
        @Value("${medchain.reviewer.name}") String reviewerName,@Value("${medchain.reviewer.email}") String reviewerEmail,@Value("${medchain.reviewer.password}") String reviewerPassword,
        org.springframework.transaction.support.TransactionTemplate transaction){
        return args -> transaction.executeWithoutResult(status -> {
            if(accounts.count()==0){
                if(name.isBlank()||email.isBlank()||password.isBlank()||!email.contains("@"))
                    throw new IllegalStateException("Set MEDCHAIN_ADMIN_NAME, MEDCHAIN_ADMIN_EMAIL and MEDCHAIN_ADMIN_PASSWORD for first startup");
                checkPassword(password);
                var a=accounts.saveAndFlush(new Account(name.strip(),email(email),encoder.encode(password),"ADMIN"));
                db.audit(a.id,"ADMIN_BOOTSTRAPPED",a.id);
            }
            if(!reviewerName.isBlank()||!reviewerEmail.isBlank()||!reviewerPassword.isBlank()){
                if(!reviewerEnabled)throw new IllegalStateException("Reviewer bootstrap allowed only in qa/review");
                if(reviewerName.isBlank()||reviewerEmail.isBlank()||reviewerPassword.isBlank()||!reviewerEmail.contains("@"))
                    throw new IllegalStateException("Provide all three reviewer bootstrap settings");
                checkPassword(reviewerPassword);
                var existing=accounts.findByEmail(email(reviewerEmail));
                if(existing.isPresent()){
                    if(!existing.get().role.equals("REVIEWER"))throw new IllegalStateException("Reviewer email belongs to another role");
                    return; // Never overwrite an existing password.
                }
                long admin=db.adminId(email(email));
                var a=accounts.saveAndFlush(new Account(reviewerName.strip(),email(reviewerEmail),encoder.encode(reviewerPassword),"REVIEWER"));
                db.audit(admin,"REVIEWER_BOOTSTRAPPED",a.id);
            }
        });
    }
}
