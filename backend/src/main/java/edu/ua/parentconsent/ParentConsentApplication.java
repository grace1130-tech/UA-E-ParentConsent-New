package edu.ua.parentconsent;

import edu.ua.parentconsent.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Entry point for the UA E-ParentConsent backend application.
 */
@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class ParentConsentApplication {

    public static void main(String[] args) {
        SpringApplication.run(ParentConsentApplication.class, args);
    }
}
