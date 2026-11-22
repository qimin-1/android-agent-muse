package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class GmMinorityNoticeTest {

   private static AppDatabase.GmMember member(long id, String name) {
      AppDatabase.GmMember m = new AppDatabase.GmMember();
      m.id = id;
      m.name = name;
      m.active = true;
      return m;
   }

   @Test
   public void namesOfKeepsOrderAndSkipsBlank() {
      List<String> names = GmMinorityNotice.namesOf(Arrays.asList(
              member(3, "丙"), member(1, "  "), member(2, null), member(4, " 丁 ")));
      assertEquals(Arrays.asList("丙", "丁"), names);
   }

   @Test
   public void activatedListsMinorityNames() {
      String s = GmMinorityNotice.activated(6, 10,
              Arrays.asList(member(1, "甲"), member(2, "乙")));
      assertTrue(s.contains("已有过半角色（6/10）确认了当前方案"));
      assertTrue(s.contains("剩下的 2 位（甲、乙）按原顺序继续讨论"));
      assertTrue(s.contains("pull_expert"));
   }

   @Test
   public void activatedWithEmptyMinorityHasEmptyParens() {
      String s = GmMinorityNotice.activated(3, 4, java.util.Collections.<AppDatabase.GmMember>emptyList());
      assertTrue(s.contains("剩下的 0 位（）"));
   }

   @Test
   public void doneAfterCountsRounds() {
      assertTrue(GmMinorityNotice.doneAfter(2).contains("续议的 2 轮内"));
      assertTrue(GmMinorityNotice.doneAfter(-3).contains("续议的 0 轮内"));
      assertTrue(GmMinorityNotice.doneAfter(1).contains("导出"));
   }
}