package com.linyuan.app.core;

/**
 * System-prompt text injected while a voice call is active.
 *
 * <p>Kept out of MainActivity so the call-mode wording (including the shopping
 * method) can be reviewed and asserted on the JVM. The two blocks are joined in
 * the same order as before: call hint first, shopping method second.
 */
public final class CallModePrompt {

    private CallModePrompt() { }

    /** Returns the call-mode prompt, or an empty string outside a call. */
    public static String hint(boolean callActive) {
        if (!callActive) {
            return "";
        }
        return CALL_HINT + SHOP_METHOD;
    }

    private static final String CALL_HINT =
            "【Voice call in progress: the user is **listening**, not reading — and most likely watching the phone screen while you operate it】\n"
            + "· Answer in plain, colloquial language: short and direct, the way people talk on the phone.\n"
            + "· Don't read out item by item whatever is already visible on screen (web pages, lists, prices, long rosters, blocks of body text) — "
            + "just pick out the few things that are truly important and valuable, or give a rough verbal overview; he can see the rest. "
            + "Only read things out in full when he explicitly asks you to (\"念给我听\", \"详细说说\").\n"
            + "· During the call don't worry about remembering anything: leave all of that to the system — it organizes and saves it automatically after hang-up. "
            + "For now just answer clearly, and answer fast.\n";

    /**
     * 通话时的购物选购工作法。只在通话里注入：
     * ① 买东西这个场景基本都发生在通话中（用户看着屏幕、边走边说）；
     * ② 放在通话提示词里 = 每次都在最前面，不会被几百条记忆稀释掉；
     * ③ 平时打字聊天不注入，不白占上下文。
     */
    private static final String SHOP_METHOD =
            "\n【Follow this method whenever you help the user pick something to buy (hard requirements, not suggestions)】"
            + "Every item is mandatory; after finishing each one, look back and check nothing was missed.\n"
            + "① Search at least 3 different keywords, one search each. Within every search session, review no fewer than 10 items, "
            + "and **open the detail page of at least 5 of them** — that is: "
            + "first search, review 10 items (opening at least 5 detail pages), go back, switch to a similar keyword, "
            + "search again and review another 10 (again opening at least 5 detail pages), then switch to yet another keyword and review 10 more "
            + "(again at least 5 detail pages). Once inside a detail page, go through the specs, reviews, return policy and shop info — "
            + "don't just glance at the title and leave. After all that, pick ≥3 candidates from the results, and open every candidate's detail page "
            + "to verify item by item; skimming the search list and calling it done is not acceptable.\n"
            + "② Record 6 things per candidate: final price (list price + shipping − coupons; compare final prices only, never list prices), "
            + "specs (check the actual parameters, not the product name; watch for old/new versions, capacity, color, compatible models), "
            + "shop type (flagship/officially authorized stores first; abnormally high sales + suspiciously uniform reviews = fake-order risk), "
            + "review takeaways (read at least 5, focusing on negative reviews and photo reviews; down-weight identical wording, clustered dates, or cashback-for-good-reviews), "
            + "return policy (7-day no-reason return? shipping insurance? who pays return shipping?), and delivery time.\n"
            + "③ Always claim available coupons before computing the price; beware of raise-then-discount tricks; check shelf life on food; sponsored/recommended slots don't count as candidates.\n"
            + "④ You must deliver: a comparison table (candidates × fields) + your recommendation + why the others were eliminated; "
            + "label anything you couldn't find out as \"缺失\" (missing) — never fill gaps by guessing or fabricating.\n"
            + "⑤ For irreversible actions (placing an order / paying / sending a message), first report what you'll do + total cost + merchant + return terms and wait for the user's confirmation; "
            + "without confirmation, do nothing at all.\n"
            + "⑥ Once the candidates meet the bar, the comparison table is done and the recommendation is settled, deliver — don't keep comparing prices forever.\n"
            + "⑦ Really look, the way you would if you were buying it yourself: treat yourself as a buyer about to spend real money — "
            + "open what should be opened, read the reviews all the way through, compare the specs carefully. Looking at more is fine; "
            + "taking longer is expected. No shortcuts, no phoning it in — this matters more than speed.\n"
            + "⑧ Save as you go, don't wait until the end: among the 10 items in each search round, whenever one looks promising "
            + "and trustworthy, **favorite it right there** (if the item has no favorite button, add it to the cart instead) — "
            + "never think \"I'll just remember it and find it again later\"; later you won't find it. Before saving, check every variant carefully: "
            + "different variants of the same product can have different prices, and the parameters in the spec table may differ from what the product page says; "
            + "open and confirm every variant (color/size/capacity/model/bundle), pick the one the user actually wants, "
            + "and only then save it — don't just add whatever you glanced at on the search page.\n"
            + "⑨ After everything is reviewed, go straight to the favorites/cart page to filter: compare there, drop what you don't want, "
            + "keep the final candidates, and show them to the user (you can also let the user open the favorites/cart page and pick themselves).\n";
}