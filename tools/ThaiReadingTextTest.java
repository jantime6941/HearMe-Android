package com.hearme.app;

public final class ThaiReadingTextTest {
    private static void expect(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected [" + expected + "] but got [" + actual + "]");
    }
    public static void main(String[] args) {
        expect("นครราชสีมา", ThaiReadingText.join("นคร", "ราชศรีมา"));
        expect("จังหวัดนครราชสีมา", ThaiReadingText.normalize("จังหวัดนคร ราชศรี มา"));
        expect("เสียชีวิต", ThaiReadingText.join("เสีย", "ชีวิต"));
        expect("ความคืบหน้า", ThaiReadingText.join("ความคืบ", "หน้า"));
        expect("Hello world", ThaiReadingText.join("Hello", "world"));
        expect("วันนี้ ไปเที่ยว", ThaiReadingText.normalize("วันนี้ ไปเที่ยว"));
        expect("กดตะกร้าสินค้า", ThaiReadingText.correctSpeech("กดตะก้าสินค้า"));
        expect("ใส่ตะกร้าแล้ว", ThaiReadingText.correctSpeech("ใส่ตะก้าแล้ว"));
        expect("ตะกร้า", ThaiReadingText.correctSpeech("ตะก้า"));
        expect("ปลูกต้นไม้ในสวน", ThaiReadingText.correctSpeech("ปลูกต้นไม้ในสวด"));
        expect("จัดสวนหน้าบ้าน", ThaiReadingText.correctSpeech("จัดสวดหน้าบ้าน"));
        expect("สวนผลไม้", ThaiReadingText.correctSpeech("สวดผลไม้"));
        expect("สวดมนต์", ThaiReadingText.correctSpeech("สวดมนต์"));
        expect("จัดสวดพระอภิธรรม", ThaiReadingText.correctSpeech("จัดสวดพระอภิธรรม"));
        expect("จัดสวด", ThaiReadingText.correctSpeech("จัดสวด"));
        expect("ไปสวด", ThaiReadingText.correctSpeech("ไปสวด"));
        expect("เดินเล่นในสวดมนต์", ThaiReadingText.correctSpeech("เดินเล่นในสวดมนต์"));
        expect("กดตะกร้าแล้วไปสวดมนต์", ThaiReadingText.correctSpeech("กดตะก้าแล้วไปสวดมนต์"));
        System.out.println("ThaiReadingText checks passed");
    }
}
