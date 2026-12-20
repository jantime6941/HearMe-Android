package com.hearme.app;
public final class CaptionQualityTest {
    private static void eq(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }
    public static void main(String[] args) {
        eq("", CaptionQuality.clean("[blank_audio]"));
        eq("", CaptionQuality.clean("[BLANK AUDIO]"));
        eq("", CaptionQuality.clean("(ไม่ได้ยิน)"));
        eq("", CaptionQuality.clean("(สิ้นสุด)"));
        eq("ไม่ได้ยิน", CaptionQuality.clean("ไม่ได้ยิน"));
        eq("ขอบคุณ", CaptionQuality.clean("ขอบคุณ"));
        eq("การประชุมสิ้นสุดแล้ว", CaptionQuality.clean("การประชุมสิ้นสุดแล้ว"));
        eq("안녕하세요", CaptionQuality.clean("[blank_audio] 안녕하세요 <|endoftext|>"));
        if (!CaptionQuality.hasKorean("안녕하세요") || CaptionQuality.hasKorean("ภาษาไทย")) throw new AssertionError("script");
        System.out.println("CaptionQuality tests passed");
    }
}
