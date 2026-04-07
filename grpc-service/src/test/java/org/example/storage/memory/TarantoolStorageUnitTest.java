package org.example.storage.memory;

import org.example.storage.tarantool.TarantoolStorage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TarantoolStorageUnitTest {

    @Test
    void constructor_shouldThrow_whenHostIsNull() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new TarantoolStorage(null, 3301, "user", "pass", "kv")
        );

        assertEquals("host must not be null or blank", exception.getMessage());
    }

    @Test
    void constructor_shouldThrow_whenHostIsBlank() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new TarantoolStorage("   ", 3301, "user", "pass", "kv")
        );

        assertEquals("host must not be null or blank", exception.getMessage());
    }

    @Test
    void constructor_shouldThrow_whenPortIsNotPositive() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new TarantoolStorage("localhost", 0, "user", "pass", "kv")
        );

        assertEquals("port must be positive", exception.getMessage());
    }

    @Test
    void constructor_shouldThrow_whenUsernameIsNull() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new TarantoolStorage("localhost", 3301, null, "pass", "kv")
        );

        assertEquals("username must not be null or blank", exception.getMessage());
    }

    @Test
    void constructor_shouldThrow_whenUsernameIsBlank() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new TarantoolStorage("localhost", 3301, "   ", "pass", "kv")
        );

        assertEquals("username must not be null or blank", exception.getMessage());
    }
}