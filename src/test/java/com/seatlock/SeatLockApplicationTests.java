package com.seatlock;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class SeatLockApplicationTests {

    /** Fails if the application context cannot start. */
    @Test
    void contextLoads() {
    }
}
