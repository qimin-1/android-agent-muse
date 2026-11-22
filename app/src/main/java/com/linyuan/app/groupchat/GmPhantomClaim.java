package com.linyuan.app.groupchat;

/** 管理员说「已经做了」但库里没有对应提案时，判断它假称完成了哪一类事。 */
final class GmPhantomClaim {
   private GmPhantomClaim() { }

   static final String[] DONE_WORDS = {"已提交", "提交了", "已经提交", "已生成", "已经生成",
           "已提交给你", "已为你提交", "已提案", "已经提案", "已排好", "排好了", "已调整", "已经调整",
           "已改好", "已切换", "已经切换", "已修改", "已经帮你改"};

   private static final String[] ORDER_WORDS = {"顺序", "发言次序", "排序"};
   private static final String[] CONFIG_WORDS = {"服务商", "供应商", "接口", "模型配置"};

   /** 返回假称的对象（提案/发言顺序/服务商配置）；没有假称或确有记录时返回 null。 */
   static String detect(String answer, String toolLog,
                        boolean hasPending, boolean hasOrder, boolean hasConfig) {
      if (answer == null || answer.isEmpty()) return null;
      if (!GroupChatRules.containsAnyWord(answer, DONE_WORDS)) return null;
      if (toolLog != null && toolLog.contains("propose_")) return null;
      if (hasPending && (hasOrder || hasConfig)) return null;
      if (answer.contains("提案") && !hasPending) return "提案";
      if (GroupChatRules.containsAnyWord(answer, ORDER_WORDS) && !hasOrder) return "发言顺序";
      if (GroupChatRules.containsAnyWord(answer, CONFIG_WORDS) && !hasConfig) return "服务商/配置";
      return null;
   }
}