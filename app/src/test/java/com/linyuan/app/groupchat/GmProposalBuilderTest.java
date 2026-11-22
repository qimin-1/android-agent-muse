package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.groupchat.GmProposalBuilder.MemberSpec;

import org.junit.Test;

/** 提案构造：库内角色补全、自定义角色校验、可选字段传递。 */
public class GmProposalBuilderTest {

    @Test
    public void rejectsNullAndBlankName() {
        assertNull(GmProposalBuilder.resolve(null));
        assertNull(GmProposalBuilder.resolve(spec(null, null, null)));
        assertNull(GmProposalBuilder.resolve(spec("   ", null, null)));
    }

    @Test
    public void rejectsUnknownRoleWithoutDescAndPrompt() {
        assertNull(GmProposalBuilder.resolve(spec("不存在的角色", null, null)));
        assertNull(GmProposalBuilder.resolve(spec("半成品角色", "只有定位", null)));
        assertNull(GmProposalBuilder.resolve(spec("半成品角色", null, "只有提示词")));
    }

    @Test
    public void fillsFieldsFromLibrary() {
        MemberSpec out = GmProposalBuilder.resolve(spec("需求分析师", null, null));
        assertNotNull(out);
        assertEquals("需求分析师", out.name);
        assertTrue(out.fromLibrary);
        assertFalse(out.roleDesc.isEmpty());
        assertFalse(out.avatar.isEmpty());
        assertTrue(out.prompt.startsWith("@@ASSET:"));
    }

    @Test
    public void libraryWinsOverCallerSuppliedFields() {
        MemberSpec out = GmProposalBuilder.resolve(spec("需求分析师", "调用方写的定位", "调用方写的提示词"));
        assertNotNull(out);
        assertTrue(out.fromLibrary);
        assertTrue(out.roleDesc.contains("需求澄清"));
        assertTrue(out.prompt.startsWith("@@ASSET:"));
    }

    @Test
    public void keepsCustomRoleWhenBothFieldsGiven() {
        MemberSpec out = GmProposalBuilder.resolve(spec("自定义角色", "干活的", "你是干活的"));
        assertNotNull(out);
        assertFalse(out.fromLibrary);
        assertEquals("干活的", out.roleDesc);
        assertEquals("你是干活的", out.prompt);
        assertEquals("", out.avatar);
    }

    @Test
    public void trimsWhitespaceOnCustomRole() {
        MemberSpec out = GmProposalBuilder.resolve(spec("  自定义角色  ", "  定位  ", "  提示词  "));
        assertNotNull(out);
        assertEquals("自定义角色", out.name);
        assertEquals("定位", out.roleDesc);
        assertEquals("提示词", out.prompt);
    }

    @Test
    public void passesOptionalFieldsAndClampsThinkLevel() {
        MemberSpec in = spec("自定义角色", "d", "p");
        in.thinkLevel = 99;
        in.canSearch = false;
        in.model = " m1 ";
        in.provider = " p1 ";
        MemberSpec out = GmProposalBuilder.resolve(in);
        assertNotNull(out);
        assertTrue(out.thinkLevel <= 5);
        assertTrue(out.thinkLevel >= 0);
        assertFalse(out.canSearch);
        assertEquals("m1", out.model);
        assertEquals("p1", out.provider);
    }

    @Test
    public void absentOptionalFieldsStayAbsent() {
        MemberSpec out = GmProposalBuilder.resolve(spec("自定义角色", "d", "p"));
        assertNull(out.thinkLevel);
        assertNull(out.canSearch);
        assertEquals("", out.model);
        assertEquals("", out.provider);
    }

    @Test
    public void summaryDescribesSingleAndMultipleMembers() {
        assertEquals("添加角色「需求分析师」",
                GmProposalBuilder.summaryFor(1, "需求分析师", ""));
        assertEquals("添加 2 位角色：需求分析师、创意专家",
                GmProposalBuilder.summaryFor(2, "需求分析师、创意专家", ""));
        assertEquals("用户自定义摘要",
                GmProposalBuilder.summaryFor(3, "a、b、c", "用户自定义摘要"));
        assertEquals("添加角色「需求分析师」",
                GmProposalBuilder.summaryFor(1, "需求分析师", "   "));
    }

    @Test
    public void celebrityRolesAreRecognized() {
        assertTrue(GmProposalBuilder.isCelebrityRole("芒格式思维"));
        assertFalse(GmProposalBuilder.isCelebrityRole("需求分析师"));
        assertFalse(GmProposalBuilder.isCelebrityRole(null));
    }

    private static MemberSpec spec(String name, String desc, String prompt) {
        MemberSpec s = new MemberSpec();
        s.name = name;
        s.roleDesc = desc;
        s.prompt = prompt;
        return s;
    }
}
