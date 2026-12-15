package com.medchain;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class MedChainApplication {
    public static void main(String[] args) { SpringApplication.run(MedChainApplication.class, args); }
    @Bean Clock businessClock(@Value("${medchain.zone}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
