package com.portafolio.saasventas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync; // 🔥 IMPORT HILOS
import org.springframework.scheduling.annotation.EnableScheduling; // 🔥 IMPORT CRON
import jakarta.annotation.PostConstruct;
import java.util.TimeZone;

@EnableAsync       // 🔥 ENCIENDE LOS HILOS SECUNDARIOS
@EnableScheduling  // 🔥 ENCIENDE EL RELOJ DEL CRON
@SpringBootApplication
public class SaasVentasApplication {

    @PostConstruct
    public void init() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Lima"));
    }

    public static void main(String[] args) {
        SpringApplication.run(SaasVentasApplication.class, args);
    }
}
