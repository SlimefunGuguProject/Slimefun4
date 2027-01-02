package io.github.thebusybiscuit.slimefun4.utils;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class TestNumberUtils {

    @Test
    void testIntegerParsing() {
        Assertions.assertEquals(Integer.MAX_VALUE, NumberUtils.getInt("2147483647", 12));
        Assertions.assertEquals(12, NumberUtils.getInt("2147483648", 12));
        Assertions.assertEquals(12, NumberUtils.getInt("999999999999", 12));
    }
}
