package com.linyuan.app.groupchat;

/** 角色编辑里服务商/模型选择器的文案。 */
final class GmProviderPickText {

   private GmProviderPickText() { }

   static String noProviders() {
      return "还没有服务商，先去「\ud83c\udfe2 服务商」添加";
   }

   static String pickerTitle() {
      return "切换服务商";
   }

   static String providerSubtitle(String baseUrl, int modelCount) {
      return baseUrl + " · " + modelCount + " 个模型";
   }

   static String noModels() {
      return "该服务商还没保存模型，可手动填写";
   }

   static String modelPickerTitle(String providerName) {
      return "选择模型（" + providerName + "）";
   }
}