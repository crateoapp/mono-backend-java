package com.crateo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the Crateo modular monolith.
 *
 * <p>Lives in the root package {@code com.crateo} so component scanning picks up every
 * module under {@code com.crateo.<module>} and {@code com.crateo.platform}.
 * Business code goes in the modules, never here. See AGENTS.md.
 */
@SpringBootApplication
public class CrateoApplication {

    public static void main(String[] args) {
        SpringApplication.run(CrateoApplication.class, args);
    }
}
