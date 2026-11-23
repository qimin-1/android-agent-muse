package com.linyuan.app.groupchat;

import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.assistant.DevRoleLibrary;
import com.linyuan.app.assistant.ExpertLibrary;
import com.linyuan.app.assistant.PersonaLibrary;

import org.json.JSONObject;

/** 把管理员提交的「添加角色」参数整理成提案 payload；只读角色库，不碰数据库。 */
final class GmProposalBuilder {

   private GmProposalBuilder() { }

   /** 一个待添加角色的原始输入；JSON 解析在调用方完成，这里只做判定。 */
   static final class MemberSpec {
      String name = "";
      String roleDesc = "";
      String prompt = "";
      String avatar = "";
      Integer thinkLevel;
      Boolean canSearch;
      String model = "";
      String provider = "";
      boolean fromLibrary;
   }

   /**
    * 校验并补全：库内角色用库里的定位/头像/提示词覆盖；自定义角色必须同时有定位和提示词。
    * 返回 null 表示这条输入不可用。
    */
   static MemberSpec resolve(MemberSpec in) {
      if (in == null) return null;
      String nm = in.name == null ? "" : in.name.trim();
      if (nm.isEmpty()) return null;

      String desc = in.roleDesc == null ? "" : in.roleDesc.trim();
      String prompt = in.prompt == null ? "" : in.prompt.trim();
      String[] lib = lookupRoleInLibraries(nm);

      MemberSpec out = new MemberSpec();
      out.name = nm;
      out.fromLibrary = lib != null;
      if (lib != null) {
         out.roleDesc = lib[0];
         out.avatar = lib[1] == null ? "" : lib[1].trim();
         out.prompt = lib[2];
      } else {
         if (desc.isEmpty() || prompt.isEmpty()) return null;
         out.roleDesc = desc;
         out.prompt = prompt;
         out.avatar = in.avatar == null ? "" : in.avatar.trim();
      }
      if (in.thinkLevel != null) out.thinkLevel = ReasoningNegotiator.clampLevel(in.thinkLevel);
      out.canSearch = in.canSearch;
      out.model = in.model == null ? "" : in.model.trim();
      out.provider = in.provider == null ? "" : in.provider.trim();
      return out;
   }

   static JSONObject toPayload(MemberSpec spec) {
      if (spec == null) return null;
      try {
         JSONObject o = new JSONObject();
         o.put("name", spec.name);
         o.put("roleDesc", spec.roleDesc);
         o.put("prompt", spec.prompt);
         o.put("fromLibrary", spec.fromLibrary);
         if (spec.avatar != null && !spec.avatar.isEmpty()) o.put("avatar", spec.avatar);
         if (spec.thinkLevel != null) o.put("thinkLevel", spec.thinkLevel);
         if (spec.canSearch != null) o.put("canSearch", spec.canSearch);
         if (!spec.model.isEmpty()) o.put("model", spec.model);
         if (!spec.provider.isEmpty()) o.put("provider", spec.provider);
         return o;
      } catch (Exception e) {
         return null;
      }
   }

   static MemberSpec fromJson(JSONObject src) {
      if (src == null) return null;
      MemberSpec s = new MemberSpec();
      s.name = src.optString("name", "");
      s.roleDesc = src.optString("roleDesc", "");
      s.prompt = src.optString("prompt", "");
      s.avatar = src.optString("avatar", "");
      if (src.has("thinkLevel")) s.thinkLevel = src.optInt("thinkLevel", 2);
      if (src.has("canSearch")) s.canSearch = src.optBoolean("canSearch", true);
      s.model = src.optString("model", "");
      s.provider = src.optString("provider", "");
      return s;
   }

   static String summaryFor(int count, String names, String userSummary) {
      String custom = userSummary == null ? "" : userSummary.trim();
      if (!custom.isEmpty()) return custom;
      if (count > 1) return GmProposalNotices.addedRoles(count, names);
      return GmProposalNotices.addedRole(names);
   }

   static boolean isCelebrityRole(String name) {
      if (name == null) return false;
      for (String[] p : PersonaLibrary.CELEBRITY_PERSONAS) {
         if (p != null && p.length >= 1 && name.equals(p[0])) return true;
      }
      return false;
   }

   static String[] lookupRoleInLibraries(String nm) {
      if (nm == null || nm.trim().isEmpty()) return null;

      for (String[] r : DevRoleLibrary.DEV_ROLES) {
         if (r != null && r.length >= 4 && nm.equals(r[0])) {
            return new String[]{r[2], r[1], "@@ASSET:" + r[3]};
         }
      }

      for (String[] p : PersonaLibrary.CELEBRITY_PERSONAS) {
         if (p != null && p.length >= 4 && nm.equals(p[0])) {
            return new String[]{p[2], p[1], "@@ASSET:" + p[3]};
         }
      }

      for (String[] e : ExpertLibrary.EXPERTS) {
         if (e != null && e.length >= 4 && nm.equals(e[0])) {
            return new String[]{e[2], e[1], e[3]};
         }
      }
      return null;
   }
}
