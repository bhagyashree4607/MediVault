package com.medchain.common;

import java.net.URI;
import java.util.*;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;

/** Validate the DB target before Flyway or the data source can be constructed. */
@Configuration
public class EnvironmentGuard {
    public static void validate(String profile,String url,String user,boolean reviewer,boolean secureCookie,String migrationUser){
        if(!Set.of("dev","qa","review","prod").contains(profile))
            throw new IllegalStateException("Select exactly one MedChain profile: dev, qa, review, prod");
        if(reviewer != Set.of("qa","review").contains(profile))
            throw new IllegalStateException("Reviewer accounts are enabled only in qa/review profiles");
        if(profile.equals("qa") && url.matches("jdbc:h2:mem:medchain-test(?:;[A-Z_]+=[A-Za-z0-9_-]+)*") && "sa".equals(user)){
            if(migrationUser!=null&&!migrationUser.isBlank()&&!"sa".equals(migrationUser))throw new IllegalStateException("QA migration account must be isolated");
            return;
        }
        String db=switch(profile){case "dev"->"medchain";case "qa"->"medchain_test";case "review"->"medchain_review";default->"medchain_prod";};
        String expectedUser=switch(profile){case "dev"->"medchain_app";case "qa"->"medchain_test_app";case "review"->"medchain_review_app";default->"medchain_prod_app";};
        try{
            if(!url.startsWith("jdbc:mysql://"))throw new IllegalArgumentException();
            URI u=URI.create(url.substring(5));
            if(u.getHost()==null||u.getUserInfo()!=null||u.getFragment()!=null||!("/"+db).equals(u.getRawPath())||!expectedUser.equals(user))
                throw new IllegalArgumentException();
            // A fixed target (no multi-host, embedded credentials, alternate schema, or extra driver options).
            if(u.getRawQuery()!=null)throw new IllegalArgumentException();
        }catch(IllegalArgumentException e){
            throw new IllegalStateException("Database target/account does not match isolated "+profile+" profile");
        }
        if(profile.equals("prod") && (!secureCookie || !"medchain_prod_migrator".equals(migrationUser)))
            throw new IllegalStateException("Production requires secure session cookies and a separate migration account");
        if(!profile.equals("prod") && migrationUser!=null&&!migrationUser.isBlank()&&!migrationUser.equals(user))
            throw new IllegalStateException("Non-production migrations must use the isolated database account");
    }
    @Bean static BeanFactoryPostProcessor databaseIsolationGuard(Environment env){
        return factory -> {
            var profiles=env.getActiveProfiles();
            if(profiles.length==0)profiles=env.getDefaultProfiles();
            if(profiles.length!=1)throw new IllegalStateException("Exactly one MedChain profile is required");
            validate(profiles[0],env.getRequiredProperty("spring.datasource.url"),env.getRequiredProperty("spring.datasource.username"),
                env.getProperty("medchain.reviewer.enabled",Boolean.class,false),env.getProperty("server.servlet.session.cookie.secure",Boolean.class,false),
                env.getProperty("spring.flyway.user"));
            // Flyway must migrate the same data source, not a separately supplied URL.
            for(String property:List.of("spring.flyway.schemas","spring.flyway.default-schema","spring.datasource.hikari.schema","spring.datasource.hikari.catalog","spring.jpa.properties.hibernate.default_schema","spring.jpa.properties.hibernate.default_catalog")){
                if(env.getProperty(property)!=null&&!env.getProperty(property).isBlank())throw new IllegalStateException("Alternate schema override is not allowed");
            }
            String flywayUrl=env.getProperty("spring.flyway.url");
            if(flywayUrl!=null&&!flywayUrl.equals(env.getRequiredProperty("spring.datasource.url")))
                throw new IllegalStateException("Flyway target must match the application database");
        };
    }
}
