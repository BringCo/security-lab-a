package com.lab.sec;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import com.lab.sec.util.SecurityProps;

@SpringBootApplication
@EnableConfigurationProperties(SecurityProps.class)
public class App {
    public static void main(String[] args) {
        SpringApplication.run(App.class, args);
    }
}
