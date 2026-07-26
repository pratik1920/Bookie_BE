package com.bookswap;

import com.bookswap.config.JwtConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(JwtConfig.class)
public class BookswapApplication {

    public static void main(String[] args) {
        SpringApplication.run(BookswapApplication.class, args);
    }
}

