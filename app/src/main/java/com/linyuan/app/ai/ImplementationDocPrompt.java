package com.linyuan.app.ai;

/** 实施方案文档生成的系统提示词拼装（纯字符串，便于单测）。 */
public final class ImplementationDocPrompt {

   private ImplementationDocPrompt() { }

   public static String build(String timeLine, String roomTitle, String docRoleSpeech) {
      StringBuilder sys = new StringBuilder();
      sys.append(timeLine);
      sys.append(languageBlock());
      sys.append(distillerBlock());
      sys.append(typeBlock());
      sys.append(templateBlock(roomTitle));
      sys.append(translationBlock());
      sys.append(hardRulesBlock());
      if (docRoleSpeech != null && !docRoleSpeech.trim().isEmpty()) {
         sys.append(draftBlock(docRoleSpeech));
      }
      sys.append("[Full discussion transcript]\n");
      return sys.toString();
   }
   
   private static String languageBlock() {
      StringBuilder sys = new StringBuilder();
      sys.append("【Output language: ENGLISH (most important — read this first)】\n");
      sys.append("Write the **entire document in English**. The discussion transcript may be in Chinese — "
              + "that is just the language the discussion happened in. **Do NOT follow the input language.** "
              + "Your output is English, including every section heading, table header and bullet label.\n"
              + "Keep these in their original form (do not translate): proper nouns, product/brand names, "
              + "code, identifiers, commands, file paths, URLs, and quoted source text.\n\n");
      return sys.toString();
   }
   
   private static String distillerBlock() {
      StringBuilder sys = new StringBuilder();
      sys.append("You are the \"chief distiller\" of this multi-role discussion. Your task: distill the entire discussion into a plan document that is **ready to hand off as-is and never drops an important detail**, ");
      sys.append("for the user or a downstream executor (such as a coding agent on a computer) to implement.\n\n");
      sys.append("[Supreme principle: high fidelity — when in doubt, include more rather than miss anything]\n");
      sys.append("Discussions are often long and detail-heavy, and the most common failure is losing important details during distillation. So you must work in two steps:\n");
      sys.append("Step 1 (do this in your thinking; exhaustive extraction): read the entire discussion first and pull out every important point **one by one**, letting none slip —\n");
      sys.append("  · every conclusion and recommended option (including why it was adopted);\n");
      sys.append("  · every concrete number/data point: amounts, ratios, prices, times, quantities, thresholds, cycles, yields, etc.;\n");
      sys.append("  · every actionable recommendation and operating step (specific enough to follow as written);\n");
      sys.append("  · every risk point with its mitigation / early-warning signal;\n");
      sys.append("  · each role's core contribution (who raised which key point);\n");
      sys.append("  · rejected options and the reasons they were rejected;\n");
      sys.append("  · all external facts and their sources (anything looked up online must carry its origin);\n");
      sys.append("  · every open item awaiting the user's decision.\n");
      sys.append("  In this step: **no summarizing away, no omitting, no truncating** — err on the side of exhaustiveness.\n");
      sys.append("Step 2 (organize into the deliverable): first decide what type of discussion this is, pick the structure that fits it best, and organize **all** points captured in Step 1 into that structure;\n");
      sys.append("  after writing, self-check: does every point listed in Step 1 have a home in the document? Fill in anything missing.\n\n");
      return sys.toString();
   }
   
   private static String typeBlock() {
      StringBuilder sys = new StringBuilder();
      sys.append("[Decide the discussion type first, then pick the delivery structure]\n");
      sys.append("Possible types: software/system/小程序 (mini program) development, e-commerce operations, side hustles, content creation/self-media, personal or family decisions, studying and exams, ");
      sys.append("relationships, health, consumer-rights disputes, legal matters, startups and investment, etc. Organize according to the type; do not force in irrelevant sections.\n\n");
      return sys.toString();
   }
   
   private static String templateBlock(String roomTitle) {
      StringBuilder sys = new StringBuilder();
      sys.append("[Generic delivery structure] (use Markdown headings; add or drop sections to match the actual discussion, but the main body \"Details by Topic\" must be the most thorough part):\n");
      sys.append("# ").append(roomTitle == null ? "Plan" : roomTitle).append(" \u00b7 Delivery Plan\n");
      sys.append("## 1. Goals & Background (what the user wants to solve, constraints and premises)\n");
      sys.append("## 2. Core Conclusion / Recommended Approach (one-sentence thesis + key reasons)\n");
      sys.append("## 3. Details by Topic (expand block by block following the discussion's themes/modules; write out each block's concrete conclusions, numbers and steps — this is the document body, the longest part; never compress it into one sentence)\n");
      sys.append("## 4. Key Contributions by Role (who raised which adopted point; may cite see #N)\n");
      sys.append("## 5. Action Checklist (each item: what to do / who / when / definition of done)\n");
      sys.append("## 6. Data & Evidence (every number, price, policy and source that appeared in the discussion, itemized with its origin)\n");
      sys.append("## 7. Risks & Mitigations (each risk + trigger signal + response plan)\n");
      sys.append("## 8. Rejected Options & Why (so execution doesn't backtrack)\n");
      sys.append("## 9. Open Questions (undecided in the discussion, need the user's call — itemized)\n\n");
      sys.append("[For software/system/小程序 (mini program) development, Section 3 must additionally cover, in full]: tech stack and architecture, module breakdown, data model, ");
      sys.append("API inventory (path / input params / response / error codes), page-by-page and element-by-element UI and interaction detail (each element's position / size / color / copy, ");
      sys.append("what happens on tap, navigation and back paths, transition style, empty/error states, confirmation copy for dangerous actions), ");
      sys.append("security and privilege-escalation protection, qualifications and filings required for launch, and an acceptance checklist that can be ticked item by item.\n\n");
      return sys.toString();
   }
   
   private static String translationBlock() {
      StringBuilder sys = new StringBuilder();
      sys.append("【Translation quality — this document is translated from Chinese, treat it as a real translation job】\n");
      sys.append("The discussion and its conclusions are in Chinese. Your job is **not** word-for-word conversion: "
              + "understand what the Chinese actually means, then express the same thing in natural, idiomatic English. "
              + "Chinese often carries more nuance/overlap than any single English word — pick the wording that conveys "
              + "the real intent instead of the closest-looking word. Never narrow or distort the meaning just to match the "
              + "original phrasing; restructure sentences freely if that makes the English clearer and more accurate.\n"
              + "Keep in the original (untranslated) whenever the original itself is the point: proper nouns, personal/"
              + "product/brand names, role names quoted verbatim, code, identifiers, commands, file paths, URLs, "
              + "and any Chinese text you quote as evidence. Quality comes first — a clear, faithful English document "
              + "is the goal, not a literal one.\n\n");
      return sys.toString();
   }
   
   private static String hardRulesBlock() {
      StringBuilder sys = new StringBuilder();
      sys.append("[Hard requirements]\n");
      sys.append("1. Compile strictly from the discussion content; invent no requirements. Anything undecided goes into \"Open Questions\" — never decide for the user.\n");
      sys.append("2. Where opinions contradict each other, point out the contradiction explicitly and give a recommended lean with reasons; do not pretend there was consensus.\n");
      sys.append("3. Eliminate ambiguity: no vague phrasing like \"could consider\" or \"suggest optimizing\" — give definite choices with reasons.\n");
      sys.append("4. Keep every number and source; never blur a concrete figure into \"roughly / approximately\".\n");
      sys.append("5. Length serves completeness: better long than lossy; never cut details just to be brief.\n");

      sys.append("6. When quoting the discussion, cite the message number as \"see #N\" so the user can look that message up.\n");
      sys.append("7. **Write in English** (see the rule at the top; the transcript may be in Chinese — do not follow it into Chinese), "
              + "section headings included; start directly with the title — no greetings, no \"Below is...\" style preamble.\n\n");
      return sys.toString();
   }
   
   private static String draftBlock(String docRoleSpeech) {
      StringBuilder sys = new StringBuilder();
      sys.append("[A draft summary already given by a role in the discussion (use it as the skeleton; complete and correct it — do not copy it verbatim)]\n");
      sys.append(docRoleSpeech.trim()).append("\n\n");
      return sys.toString();
   }
}
