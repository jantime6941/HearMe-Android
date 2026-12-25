package com.hearme.app;
public final class LiveCaptionTextTest {
    private static void expect(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }
    private static void check(boolean value) {
        if (!value) throw new AssertionError("Context boundary check failed");
    }
    public static void main(String[] args) {
        expect("아, 진짜요?", LiveCaptionText.clean("[끝] 아, 진짜요? (끝나는 중)"));
        expect("", LiveCaptionText.clean("(End)"));
        expect("끝", LiveCaptionText.clean("끝"));
        expect("[두 번째, 뱃살] (웃음)", LiveCaptionText.clean("[두 번째, 뱃살] (웃음)"));
        expect("오케이 오케이", LiveCaptionText.clean("오케이 오케이"));
        expect("你好", LiveCaptionText.clean("你好 [结束]"));
        check(LiveCaptionText.canJoin("오늘 우리", "같이 가자", 100));
        check(!LiveCaptionText.canJoin("오늘 우리.", "같이 가자", 100));
        check(!LiveCaptionText.canJoin("오늘 우리", "- 같이 가자", 100));
        check(!LiveCaptionText.canJoin("오늘 우리", "같이 가자", 600));
        check(LiveCaptionText.needsKoreanRecheck("[두 번째 요리는]"));
        check(LiveCaptionText.needsKoreanRecheck("[두 번째 요리"));
        check(!LiveCaptionText.needsKoreanRecheck("두 번째 요리는"));
        check(!LiveCaptionText.needsKoreanRecheck("[웃음] 아, 진짜요?"));
        check(LiveCaptionText.preferKoreanAlternative("[두 번째 요리는]", "두 번째 요리는 뭐야?"));
        check(!LiveCaptionText.preferKoreanAlternative("[두 번째 요리는]", "오늘 날씨가 좋아"));
        check(!LiveCaptionText.preferKoreanAlternative("[두 번째 요리는]", ""));
        check(LiveCaptionText.needsRecheck("[second course]"));
        check(LiveCaptionText.needsRecheck("【第二道菜】"));
        check(LiveCaptionText.needsRecheck("good morning good morning good morning"));
        check(!LiveCaptionText.needsRecheck("yes yes"));
        check(!LiveCaptionText.needsRecheck("오늘 같이 가자"));
        check(LiveCaptionText.preferAlternative("[second course]", "second course"));
        check(LiveCaptionText.preferAlternative("good morning good morning good morning", "good morning"));
        check(!LiveCaptionText.preferAlternative("[second course]", "I like apples"));
        check(!LiveCaptionText.preferAlternative("[second course]", ""));
        check(!LiveCaptionText.canJoin("مرحبا؟", "أهلا", 100));
        check(!LiveCaptionText.canJoinForTranslation("Where are you", "Where are you going", "en", 50));
        check(!LiveCaptionText.canJoinForTranslation("Where are you", "do you miss me", "en", 50));
        check(!LiveCaptionText.canJoinForTranslation("Do you miss me", "still have to ask", "en", 50));
        check(!LiveCaptionText.canJoinForTranslation("I miss", "you", "en", 200));
        check(LiveCaptionText.canJoinForTranslation("I miss", "you", "en", 50));
        check(LiveCaptionText.canJoinForTranslation("오늘 우리", "같이 가자", "ko", 100));
        expect("今日は晴れ", LiveCaptionText.joinSource("今日は", "晴れ", "ja"));
        expect("你好世界", LiveCaptionText.joinSource("你好", "世界", "zh"));
        expect("hello world", LiveCaptionText.joinSource("hello", "world", "en"));
        check(!LiveCaptionText.supportsInternalSource("eo"));
        check(!LiveCaptionText.supportsInternalSource("ga"));
        check(LiveCaptionText.supportsInternalSource("th"));
        check(LiveCaptionText.supportsInternalSource("ko"));
        check(LiveCaptionText.incompleteEnglish("How was"));
        check(LiveCaptionText.incompleteEnglish("Have a"));
        check(LiveCaptionText.incompleteEnglish("Have a safe trip. Have a"));
        check(!LiveCaptionText.incompleteEnglish("Have a safe trip."));
        check(!LiveCaptionText.incompleteEnglish("How was your weekend?"));
        check(LiveCaptionText.canCompleteEnglish("How was", "your weekend.", 400));
        check(LiveCaptionText.canCompleteEnglish("Have a", "Safe trip.", 250));
        check(!LiveCaptionText.canCompleteEnglish("Have a", "Have a safe trip.", 250));
        check(!LiveCaptionText.canCompleteEnglish("How was", "What are you doing?", 100));
        check(!LiveCaptionText.canCompleteEnglish("How was", "your weekend.", 1000));
        check(LiveCaptionText.incompleteEnglish("Her boyfriend is..."));
        check(LiveCaptionText.incompleteEnglish("Her boyfriend is…"));
        check(!LiveCaptionText.incompleteEnglish("I have nothing."));
        check(!LiveCaptionText.incompleteEnglish("Of course..."));
        check(LiveCaptionText.canCompleteEnglish("Her boyfriend is...", "So handsome.", 400));
        expect("Her boyfriend is So handsome.", LiveCaptionText.completeEnglish("Her boyfriend is...", "So handsome."));
        check(!LiveCaptionText.canCompleteEnglish("Her boyfriend is...", "Her boyfriend is...", 200));
        check(!LiveCaptionText.canCompleteEnglish("Her boyfriend is...", "Her boyfriend is nice.", 200));
        check(!LiveCaptionText.canCompleteEnglish("Her boyfriend is...", "What are you doing?", 200));
        check(LiveCaptionText.incompleteEnglish("It's been"));
        check(LiveCaptionText.incompleteEnglish("It's been..."));
        check(LiveCaptionText.incompleteEnglish("That is very"));
        check(!LiveCaptionText.incompleteEnglish("Where have you been"));
        check(!LiveCaptionText.incompleteEnglish("It's been a long day."));
        check(LiveCaptionText.canCompleteEnglish("It's been", "a long day.", 400));
        expect("It's been a long day.", LiveCaptionText.completeEnglish("It's been", "a long day."));
        check(!LiveCaptionText.canCompleteEnglish("It's been", "Do you have a pen?", 200));
        check(!LiveCaptionText.canCompleteEnglish("The", "Have a pen.", 200));
        check(LiveCaptionText.invalidArticleTranslation("The", "0"));
        check(LiveCaptionText.invalidArticleTranslation("the", "๐"));
        check(!LiveCaptionText.invalidArticleTranslation("zero", "0"));
        check(!LiveCaptionText.invalidArticleTranslation("The", "ที่"));
        System.out.println("LiveCaptionText checks passed");
    }
}
