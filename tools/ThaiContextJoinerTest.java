package com.hearme.app;

public final class ThaiContextJoinerTest {
    private static void expect(String expected, String previous, String current, String contextual) {
        String actual = ThaiContextJoiner.choose(previous, current, contextual);
        if (!expected.equals(actual)) throw new AssertionError("Expected [" + expected + "] but got [" + actual + "]");
    }
    public static void main(String[] args) {
        expect("นครราชสีมาด้วยกัน", "วันนี้เราเดินทางไป", "นครราชศรีมาด้วยกัน", "เดินทางไปนครราชสีมาด้วยกัน");
        expect("นครราชสีมาด้วยกัน", "วันนี้เราเดินทางไป", "นครราชศรีมาด้วยกัน", "เดินทาง ไป นครราชสีมาด้วยกัน");
        expect("นครราชศรีมาด้วยกัน", "วันนี้เราเดินทางไป", "นครราชศรีมาด้วยกัน", "เมื่อวานไปนครราชสีมาด้วยกัน");
        expect("นครราชศรีมาด้วยกัน", "วันนี้เราเดินทางไป", "นครราชศรีมาด้วยกัน", "เดินทางไปเชียงใหม่เมื่อวาน");
        expect("ไป", "วันนี้เราเดินทาง", "ไป", "เราเดินทางไป");
        expect("นครราชศรีมาด้วยกัน", "วันนี้เราเดินทางไป", "นครราชศรีมาด้วยกัน", "เดินทางไปนครราชศรีมาด้วยกัน");
        System.out.println("ThaiContextJoiner checks passed");
    }
}
