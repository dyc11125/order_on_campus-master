package com.dyc.ooc.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * SlotParser 单测：正常、缺省、非法格式、跨零点、起止相同。
 */
class SlotParserTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 17);

    @Test
    void normalSlotEndsSameDay() {
        assertEquals(LocalDateTime.of(2026, 12, 17, 12, 0),
                SlotParser.parseEnd("11:30-12:00", DATE));
    }

    @Test
    void missingSlotReturnsNull() {
        assertNull(SlotParser.parseEnd(null, DATE));
        assertNull(SlotParser.parseEnd("", DATE));
        assertNull(SlotParser.parseEnd("   ", DATE));
        assertNull(SlotParser.parseEnd("11:30-12:00", null));
    }

    @Test
    void invalidFormatReturnsNull() {
        assertNull(SlotParser.parseEnd("11:30", DATE));
        assertNull(SlotParser.parseEnd("abc", DATE));
        assertNull(SlotParser.parseEnd("11:30-12:00-13:00", DATE));
        assertNull(SlotParser.parseEnd("25:00-26:00", DATE));
    }

    @Test
    void crossMidnightEndsNextDay() {
        assertEquals(LocalDateTime.of(2026, 12, 18, 1, 0),
                SlotParser.parseEnd("22:00-01:00", DATE));
    }

    @Test
    void sameStartAndEndReturnsNull() {
        assertNull(SlotParser.parseEnd("12:00-12:00", DATE));
    }
}