package com.example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

public class AppTest {
    @Test
    public void testSquare() {
        assertEquals(25, App.square(5));
        assertEquals(0, App.square(0));
        assertEquals(1, App.square(1));
        assertEquals(4, App.square(-2));
    }
}
