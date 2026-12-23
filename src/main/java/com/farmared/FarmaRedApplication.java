package com.farmared;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/** Los usuarios salen de la base de datos, así que se quita el usuario de prueba que crea Spring. */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class FarmaRedApplication {

    public static void main(String[] args) {
        SpringApplication.run(FarmaRedApplication.class, args);
    }
}
