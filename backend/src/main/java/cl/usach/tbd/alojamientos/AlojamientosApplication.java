package cl.usach.tbd.alojamientos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;


@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class AlojamientosApplication {

    public static void main(String[] args) {
        SpringApplication.run(AlojamientosApplication.class, args);
    }
}
