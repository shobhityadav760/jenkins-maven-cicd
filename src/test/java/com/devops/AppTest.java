package com.devops;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AppTest {

    @Test
    void testGetMessage() {
        String expected =
            "Hello from Jenkins + Maven + Docker CI/CD Pipeline!";

        String actual = App.getMessage();

        assertEquals(expected, actual);
    }
}
