package com.example;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Pure JVM unit tests for Borrow Buddy utilities.
 */
public class ExampleUnitTest {

    @Test
    public void stringSanityCheck() {
        String email = "Student@College.edu";
        assertNotEquals(email, email.toLowerCase());
        assertTrue(email.contains("@"));
        assertFalse(email.trim().isEmpty());
    }
}
