package com.medchain.common;
import com.medchain.auth.LoginThrottle;
import com.medchain.report.*;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
class SecurityPolicyTest {
 @Test void databaseTargetsAreSeparated(){
  EnvironmentGuard.validate("qa","jdbc:h2:mem:medchain-test;MODE=MySQL","sa",true,false,null);
  EnvironmentGuard.validate("review","jdbc:mysql://localhost:3306/medchain_review","medchain_review_app",true,false,null);
  EnvironmentGuard.validate("prod","jdbc:mysql://localhost:3306/medchain_prod","medchain_prod_app",false,true,"medchain_prod_migrator");
  assertThrows(IllegalStateException.class,()->EnvironmentGuard.validate("qa","jdbc:mysql://localhost:3306/medchain_prod","medchain_prod_app",true,false,null));
  assertThrows(IllegalStateException.class,()->EnvironmentGuard.validate("prod","jdbc:mysql://localhost:3306/medchain_prod","medchain_prod_app",true,true,"medchain_prod_migrator"));
  assertThrows(IllegalStateException.class,()->EnvironmentGuard.validate("prod","jdbc:mysql://localhost:3306/medchain_prod","medchain_prod_app",false,false,"medchain_prod_migrator"));
  assertThrows(IllegalStateException.class,()->EnvironmentGuard.validate("review","jdbc:mysql://localhost:3306/medchain_review?user=root","medchain_review_app",true,false,null));
 }
 @Test void throttleExpires() {
  Clock clock=mock(Clock.class);Instant start=Instant.parse("2026-01-01T00:00:00Z");
  when(clock.instant()).thenReturn(start);var throttle=new LoginThrottle(clock);
  for(int i=0;i<5;i++){throttle.check("test","account");throttle.failure("test","account");}
  assertEquals(429,assertThrows(ApiException.class,()->throttle.check("test","account")).status.value());
  when(clock.instant()).thenReturn(start.plusSeconds(301));assertDoesNotThrow(()->throttle.check("test","account"));
 }
 @Test void simulatedDatabaseFailureHasSafe503()throws Exception{
  var service=mock(ReportService.class);when(service.dashboard()).thenThrow(new DataAccessResourceFailureException("internal connection hostname and diagnostic"));
  MockMvcBuilders.standaloneSetup(new ReportController(service)).setControllerAdvice(new ApiErrors()).build()
    .perform(get("/api/dashboard")).andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.message").value("Database temporarily unavailable"));
 }
}
