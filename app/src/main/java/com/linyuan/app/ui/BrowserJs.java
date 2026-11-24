package com.linyuan.app.ui;

/**
 * 浏览器面板的纯 JS 片段与转义工具（r630 从 BrowserPanel 外提）。
 *
 * <p>这些方法不碰 WebView / 线程 / 数据库，只把参数拼成注入脚本或把脚本回包翻成文案，
 * 因此可以完全独立地单测。
 */
final class BrowserJs {

    private BrowserJs() {
    }

    /** JSON 字符串转义（返回带引号的字面量）。 */
    static String jsonStr(String v) {
        if (v == null) {
            return "\"\"";
        }
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (c == '"' || c == '\\') {
                b.append('\\').append(c);
            } else if (c == '\n') {
                b.append("\\n");
            } else if (c == '\r') {
                b.append("\\r");
            } else if (c == '\t') {
                b.append("\\t");
            } else if (c < 0x20) {
                b.append(String.format("\\u%04x", (int) c));
            } else {
                b.append(c);
            }
        }
        return b.append('"').toString();
    }

    /** URL 编码；编码失败时原样返回。 */
    static String enc(String s) {
        try {
            return java.net.URLEncoder.encode(s, "UTF-8");
        } catch (Throwable t) {
            return s;
        }
    }

    /** 没写协议就补 https://。 */
    static String normalizeUrl(String url) {
        String u = url.trim();
        if (!u.matches("(?i)^[a-z][a-z0-9+.-]*://.*")) {
            u = "https://" + u;
        }
        return u;
    }

    /** 按可见文本找可点元素：完全匹配优先、其次是包含；同档优先链接/按钮、再取更短文案。 */
    static String clickByTextJs(String text) {
        return "(function(){try{"
                + "var want=" + jsString(text) + ".toLowerCase();"
                + "function visible(el){if(!el)return false;var r=el.getBoundingClientRect();"
                + "if(r.width<1||r.height<1)return false;var s=getComputedStyle(el);"
                + "return s.visibility!=='hidden'&&s.display!=='none'&&s.opacity!=='0';}"
                + "var cands=[];"
                + "var all=document.querySelectorAll('a,button,input[type=submit],input[type=button],"
                + "[role=button],[onclick],summary,label');"
                + "for(var i=0;i<all.length;i++){var el=all[i];if(!visible(el))continue;"
                + "var t=(el.innerText||el.value||el.getAttribute('aria-label')||el.title||'').trim();"
                + "if(!t)continue;cands.push({el:el,t:t,lt:t.toLowerCase()});}"
                + "function hit(c){return c.lt===want?0:(c.lt.indexOf(want)>=0?1:-1);}"

                + "function isLink(c){var n=c.el.tagName;return n==='A'||n==='BUTTON'"
                + "||(c.el.getAttribute&&c.el.getAttribute('role')==='button');}"
                + "var best=null,bi=-1;"
                + "for(var i=0;i<cands.length;i++){var k=hit(cands[i]);"
                + "if(k<0)continue;"
                + "if(best===null){best=cands[i];bi=i;continue;}"
                + "var kb=hit(best);"
                + "var better=false;"
                + "if(k<kb)better=true;"
                + "else if(k===kb){"
                + "  var cl=isLink(cands[i]),bl=isLink(best);"
                + "  if(cl&&!bl)better=true;"
                + "  else if(cl===bl&&cands[i].t.length<best.t.length)better=true;"
                + "}"
                + "if(better){best=cands[i];bi=i;}"
                + "if(bi<0)return JSON.stringify({ok:false,n:cands.length});"
                + "var el=cands[bi].el;"
                + "el.scrollIntoView({block:'center'});"
                + "el.click();"
                + "return JSON.stringify({ok:true,hit:cands[bi].t.slice(0,80),"
                + "href:(el.href||'').toString().slice(0,300),total:cands.length});"
                + "}catch(e){return JSON.stringify({ok:false,err:String(e)});}})()";
    }

    /** 点击失败的两条文案：脚本异常直说，找不到元素则报可点元素数量并指向 browser_read。 */
    static String clickFailureText(org.json.JSONObject o, String text) {
        if (o.has("err")) {
            return BrowserText.clickFailed(o.optString("err"));
        }
        return BrowserText.clickNotFound(text, o.optInt("n"));
    }

    static String typeIntoJs(String text, String into, boolean submit) {
        return "(function(){try{"
                + "var want=" + jsString(text) + ","
                + "hint=" + jsString(into == null ? "" : into) + ","
                + "submit=" + (submit ? "true" : "false") + ";"
                + "function visible(el){var r=el.getBoundingClientRect();"
                + "if(r.width<1||r.height<1)return false;var s=getComputedStyle(el);"
                + "return s.visibility!=='hidden'&&s.display!=='none';}"
                + "function labelOf(el){return ((el.placeholder||'')+' '+(el.getAttribute('aria-label')||'')"
                + "+' '+(el.name||'')+' '+(el.id||'')).toLowerCase();}"
                + "var all=document.querySelectorAll('input,textarea,[contenteditable=true]'),cands=[];"
                + "for(var i=0;i<all.length;i++){var el=all[i];"
                + "if(!visible(el))continue;"
                + "var t=(el.type||'').toLowerCase();"
                + "if(t==='hidden'||t==='submit'||t==='button'||t==='checkbox'||t==='radio'"
                + "||t==='file'||t==='image'||el.disabled||el.readOnly)continue;"
                + "if(t==='password'){cands.push({el:el,pw:true});continue;}"
                + "cands.push({el:el,pw:false,l:labelOf(el)});}"
                + "if(!cands.length)return JSON.stringify({ok:false,why:'no_field'});"
                + "var pick=null;"
                + "if(hint){var hl=hint.toLowerCase();"
                + "for(var i=0;i<cands.length;i++){if(!cands[i].pw&&cands[i].l.indexOf(hl)>=0){pick=cands[i];break;}}}"
                + "if(!pick){var fields=cands.filter(function(c){return !c.pw;});"
                + "if(fields.length===1)pick=fields[0];"
                + "else if(fields.length>1)return JSON.stringify({ok:false,why:'ambiguous',n:fields.length});}"
                + "if(!pick){var pw=cands.filter(function(c){return c.pw;}).length;"
                + "if(pw)return JSON.stringify({ok:false,why:'password_only'});"
                + "return JSON.stringify({ok:false,why:'no_field'});}"
                + "var el=pick.el;"
                + "el.focus();"
                + "if(el.getAttribute('contenteditable')==='true'){el.textContent=want;}"
                + "else{var proto=(el.tagName==='TEXTAREA')?window.HTMLTextAreaElement.prototype"
                + ":window.HTMLInputElement.prototype;"
                + "var d=Object.getOwnPropertyDescriptor(proto,'value');"
                + "if(d&&d.set)d.set.call(el,want);else el.value=want;}"
                + "el.dispatchEvent(new Event('input',{bubbles:true}));"
                + "el.dispatchEvent(new Event('change',{bubbles:true}));"
                + "var submitted=false;"
                + "if(submit){try{var f=el.form;"
                + "if(f&&f.requestSubmit){f.requestSubmit();submitted=true;}"
                + "else if(f&&f.submit){f.submit();submitted=true;}"
                + "}catch(e){}"
                + "if(!submitted){try{"
                + "['keydown','keypress','keyup'].forEach(function(ev){"
                + "el.dispatchEvent(new KeyboardEvent(ev,{key:'Enter',code:'Enter',"
                + "keyCode:13,which:13,bubbles:true,cancelable:true}));});"
                + "submitted=true;}catch(e){}}}"
                + "return JSON.stringify({ok:true,where:(el.placeholder||el.name||el.id||'').slice(0,60),"
                + "submitted:submitted});"
                + "}catch(e){return JSON.stringify({ok:false,why:'err',msg:String(e)});}})()";
    }

    static String typeIntoFailureText(org.json.JSONObject o) {
        String why = o.optString("why");
        if ("password_only".equals(why)) {
            return BrowserText.typePasswordOnly();
        }
        if ("ambiguous".equals(why)) {
            return BrowserText.typeAmbiguous(o.optInt("n"));
        }
        if ("no_field".equals(why)) {
            return BrowserText.typeNoField();
        }
        return BrowserText.typeFailed(o.optString("msg", why));
    }

    static String jsString(String s) {
        StringBuilder sb = new StringBuilder("'");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\'':
                    sb.append("\\'");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '<':
                    sb.append("\\u003c");
                    break;
                case '>':
                    sb.append("\\u003e");
                    break;
                default: sb.append(c);
            }
        }
        return sb.append("'").toString();
    }
}