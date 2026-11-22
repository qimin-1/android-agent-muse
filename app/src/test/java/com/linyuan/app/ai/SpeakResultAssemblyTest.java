package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 群聊发言结果装配：思考/发言切分累积、token 元信息、提问/反馈/拉人的落点。 */
public class SpeakResultAssemblyTest {

    @Test public void appendParsedRoundSplitsThoughtAndSpeech() {
        StringBuilder speech = new StringBuilder();
        StringBuilder thought = new StringBuilder();
        AiClient.appendParsedRound(speech, thought, "思考：先想\n发言：后说");
        assertTrue(speech.toString().contains("后说"));
        assertFalse(speech.toString().contains("先想"));
        assertTrue(thought.toString().contains("先想"));
    }

    @Test public void appendParsedRoundJoinsRoundsWithBlankLine() {
        StringBuilder speech = new StringBuilder();
        StringBuilder thought = new StringBuilder();
        AiClient.appendParsedRound(speech, thought, "发言：第一段");
        AiClient.appendParsedRound(speech, thought, "发言：第二段");
        assertEquals("第一段\n\n第二段", speech.toString());
    }

    @Test public void appendParsedRoundIgnoresEmptyParts() {
        StringBuilder speech = new StringBuilder();
        StringBuilder thought = new StringBuilder();
        AiClient.appendParsedRound(speech, thought, "   ");
        assertEquals("", speech.toString());
        assertEquals("", thought.toString());
    }

    @Test public void fillSpeakMetaCopiesCounters() {
        AiClient.GmSpeakResult r = new AiClient.GmSpeakResult();
        AiClient.fillSpeakMeta(r, 100, 20, 120, 95, 1500L, false, null, 3);
        assertEquals(100, r.promptTokens);
        assertEquals(20, r.completionTokens);
        assertEquals(120, r.tokens);
        assertEquals(95, r.contextTokens);
        assertEquals(1500L, r.genMs);
        assertFalse(r.repeatAborted);
        assertEquals(3, r.toolFailCount);
    }

    @Test public void fillSpeakMetaSkipsRepeatDetailsWhenNotTripped() {
        AiClient.GmSpeakResult r = new AiClient.GmSpeakResult();
        AiClient.fillSpeakMeta(r, 1, 1, 2, 1, 0L, false, new RepeatGuard(new RepeatGuard.Params(500, 100, 0, 3)), 0);
        assertEquals("", r.repeatSample == null ? "" : r.repeatSample);
        assertEquals(0, r.repeatCount);
    }

    @Test public void fillQuestionsNumbersWhenMultiple() {
        AiClient.GmSpeakResult r = new AiClient.GmSpeakResult();
        java.util.List<AiClient.GmQuestion> qs = new java.util.ArrayList<>();
        AiClient.GmQuestion a = new AiClient.GmQuestion("先做哪个模块？");
        a.options.add("A");
        a.options.add("B");
        qs.add(a);
        qs.add(new AiClient.GmQuestion("排期多久？"));
        AiClient.fillQuestions(r, qs, true);
        assertEquals(2, r.questions.size());
        assertEquals("1. 先做哪个模块？\n2. 排期多久？", r.question);
        assertEquals(2, r.questionOptions.size());
        assertFalse(r.questionMulti);
    }

    @Test public void fillQuestionsOmitsNumbersWhenSingle() {
        AiClient.GmSpeakResult r = new AiClient.GmSpeakResult();
        java.util.List<AiClient.GmQuestion> qs = new java.util.ArrayList<>();
        qs.add(new AiClient.GmQuestion("只有一个问题"));
        AiClient.fillQuestions(r, qs, true);
        assertEquals("只有一个问题", r.question);
    }

    @Test public void fillQuestionsNeverNumbersInFallbackPath() {
        AiClient.GmSpeakResult r = new AiClient.GmSpeakResult();
        java.util.List<AiClient.GmQuestion> qs = new java.util.ArrayList<>();
        qs.add(new AiClient.GmQuestion("一"));
        qs.add(new AiClient.GmQuestion("二"));
        AiClient.fillQuestions(r, qs, false);
        assertEquals("一\n二", r.question);
    }

    @Test public void fillQuestionsIgnoresEmptyList() {
        AiClient.GmSpeakResult r = new AiClient.GmSpeakResult();
        r.questions.add(new AiClient.GmQuestion("已有"));
        AiClient.fillQuestions(r, new java.util.ArrayList<>(), true);
        assertEquals(1, r.questions.size());
        assertEquals("已有", r.questions.get(0).text);
    }

    @Test public void fillFeedbackReplacesContents() {
        AiClient.GmSpeakResult r = new AiClient.GmSpeakResult();
        r.feedback.add(new AiClient.GmFeedbackItem("issue", "旧", "", ""));
        java.util.List<AiClient.GmFeedbackItem> fb = new java.util.ArrayList<>();
        fb.add(new AiClient.GmFeedbackItem("bug", "新", "细节", "ctx"));
        AiClient.fillFeedback(r, fb);
        assertEquals(1, r.feedback.size());
        assertEquals("新", r.feedback.get(0).title);
    }

    @Test public void fillFeedbackKeepsExistingWhenEmpty() {
        AiClient.GmSpeakResult r = new AiClient.GmSpeakResult();
        r.feedback.add(new AiClient.GmFeedbackItem("issue", "旧", "", ""));
        AiClient.fillFeedback(r, new java.util.ArrayList<>());
        assertEquals(1, r.feedback.size());
    }

    @Test public void fillPulledCopiesNamesAndReasons() {
        AiClient.GmSpeakResult r = new AiClient.GmSpeakResult();
        java.util.List<String> pulled = new java.util.ArrayList<>();
        pulled.add("张三");
        java.util.Map<String, String> reasons = new java.util.HashMap<>();
        reasons.put("张三", "他负责这块");
        AiClient.fillPulled(r, pulled, reasons);
        assertEquals(1, r.pulledExperts.size());
        assertEquals("张三", r.pulledExperts.get(0));
        assertEquals("他负责这块", r.pulledReasons.get("张三"));
    }
}
