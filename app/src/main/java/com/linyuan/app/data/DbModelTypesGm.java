package com.linyuan.app.data;

import java.util.ArrayList;
import java.util.List;

/** 库模型第二批（群聊/任务/文档/感知，V3-016 从 DbModels 外提）。 */
public interface DbModelTypesGm extends DbModelTypes {

public static class GmRoom {
        public long id;
        public String title;
        public int contextLimit;
        public int maxOutputTokens;
        public int maxTotalMsgs;
        public int speakIntervalSec;
        public long blockedUntil;
        public String globalPrompt;
        public boolean started;

        public boolean goalMode;

        public String goalText;

        public String exportState = "idle";

        public String exportNote;

        public int lastRound;

        public long lastMemberId;

        public int speakIntervalMaxSec;

        public boolean noInterval;

        public int langMode;
        public long createdAt;
    }

    public static class GmMember {
        public long id;
        public long roomId;
        public String name;
        public String avatar;
        public String roleDesc;
        public String prompt;
        public String model;
        public String baseUrl;
        public String apiKey;
        public boolean canSearch;
        public int maxMsgs;
        public int usedMsgs;
        public long usedTokens;
        public long lastSpokeAt;
        public boolean injected;
        public int thinkLevel = 2;
        public boolean active = true;
        public boolean isDefault;
        public int phase = 0;

        public int sortOrder = 0;

        public boolean manualStandby;

        public int confirmedRound = 0;
        public long createdAt;
    }

    public static class GmMessage {
        public long id;
        public long roomId;
        public long memberId;
        public String speaker;
        public String avatar;
        public String content;
        public boolean isThought;
        public String kind;
        public int tokens;

        public int promptTokens;

        public int completionTokens;

        public long genMs;
        public long durationMs;
        public long createdAt;

        public boolean collapsed = true;

        public int seq;

    }

    public static final class PhoneEvent {
        public long ts;
        public String app;
        public String kind;
        public String detail;
    }

    public static final class PhoneBucketCell {
        public long bucketTs;
        public String app;
        public long fgMs;
        public int switches;
        public int clicks;
        public int scrolls;
    }

    public static final class PhoneAppTotal {
        public String app;
        public long fgMs;
        public int switches;
        public int clicks;
        public int scrolls;
    }

    public static final class PhoneSnapshot {
        public long ts;
        public int battery;
        public int charging;
        public String foreground;
        public double lat;
        public double lon;
        public String place;
    }

    public static final class PhoneCall {
        public long ts;
        public String name;
        public String number;
        public int type;
        public long dur;
    }

    public static final class PhoneNotification {
        public long ts;
        public String app;
        public String title;
        public String text;
        public String category;
        public boolean ongoing;
    }

    public static class GmInquiryItem {
        public String asker;
        public String question;
        public String answer;

        public List<String> options = new ArrayList<>();

        public boolean multi = false;

        public String clarifyLog = "";
        public GmInquiryItem() { }
        public GmInquiryItem(String asker, String question) {
            this.asker = asker;
            this.question = question;
        }
        public GmInquiryItem(String asker, String question, List<String> options, boolean multi) {
            this.asker = asker;
            this.question = question;
            if (options != null) {
                this.options = options;
            }
            this.multi = multi;
        }
        public boolean hasOptions() {
            return this.options != null && !this.options.isEmpty();
        }
    }

    public static class GmInquiry {
        public long id;
        public long roomId;
        public String title;
        public List<GmInquiryItem> items = new ArrayList<>();
        public String status = "pending";
        public long createdAt;
    }

    public static class GmAdminMessage {
        public long id;
        public long roomId;
        public String role;
        public String content;
        public String reasoning;

        public String toolLog;
        public long createdAt;
    }

    public static class GmAdminProposal {
        public long id;
        public long roomId;
        public String kind;
        public String payload;
        public String summary;
        public String status;
        public long createdAt;
    }

    public static class GmAdminConfig {
        public long roomId;
        public String baseUrl = "";
        public String apiKey = "";
        public String model = "";
        public int contextLimit = 0;
        public int thinkLevel = -1;

        public int repeatMinChars = 3000;

        public int repeatLen = 500;

        public int repeatWindow = 2000;

        public int repeatMax = 3;

        public int toolMaxIter = 37;

        public int repeatRetry = 3;
    }

    public static class GmAnomaly {
        public long id;
        public long roomId;
        public int round;
        public long memberId;
        public String memberName;
        public String kind;
        public String detail;
        public String sample;
        public long createdAt;
    }

    public static class GmFeedback {        public long id;
        public long roomId;
        public long memberId;
        public String author;
        public String avatar;
        public String category;
        public String title;
        public String detail;
        public String context;
        public String status;
        public long createdAt;
    }

    public static class GmBasicInfo {
        public long id;
        public String title;
        public String content;
        public String category;
        public int sortOrder;
        public long createdAt;
        public long updatedAt;
    }

    public static class GmQaPair {
        public long id;
        public long roomId;
        public String roomTitle;
        public String roomGoal;
        public String asker;
        public String question;
        public String answer;
        public boolean answered;
        public long createdAt;
        public long answeredAt;
    }

    public static class GmQaRoomBrief {
        public long roomId;
        public String roomTitle;
        public String roomGoal;
        public int pairCount;
        public int answeredCount;
        public long lastAt;
    }

    public static class GmCitation {
        public long id;
        public long roomId;
        public String memberName;
        public long demandRoomId;
        public String demandTitle;
        public String demandGoal;
        public long qaArchiveId;
        public String asker;
        public String question;
        public String answer;
        public long createdAt;
        public boolean isRead;
    }

    public static class GmAgentMemory {
        public String content = "";

        public boolean dropRaw = false;
    }

    public static class GmPoolItem {
        public long id;
        public long roomId;
        public String owner;
        public String sourceTag;
        public String content;
        public long contentLen;
        public int tokens;
        public long createdAt;
    }

    public static class ScheduledTask {
        public long id;
        public String title;
        public String prompt;
        public int scheduleType;
        public long timeMillis;
        public int dayOfWeek;
        public long conversationStart;
        public boolean enabled;
        public long lastRunAt;
        public int runCount;
        public int failCount;
        public boolean onlyIfImportant;
        public boolean notify;

        public String model = "";
        public String baseUrl = "";
        public String apiKey = "";
        public int thinkLevel = -1;
        public long createdAt;
    }

    public static class GmDoc {
        public long id;
        public long roomId;
        public String title;

        public String content;
        public String modelName;
        public long createdAt;

        public long contentLength;
    }

    public static class GmDocGroup {
        public long roomId;
        public String roomTitle;
        public java.util.List<GmDoc> docs = new java.util.ArrayList<>();
    }

    public static class GmProvider {
        public long id;
        public String name;
        public String baseUrl;
        public String apiKey;
        public String models;
        public long createdAt;
        public List<String> modelList() {
            List<String> out = new ArrayList<>();
            if (models == null) {
                return out;
            }
            for (String s : models.split("\n")) {
                String t = s.trim();
                if (!t.isEmpty()) {
                    out.add(t);
                }
            }
            return out;
        }
    }

    public static class GmCustomTemplate {
        public long id;
        public String title;
        public String avatar;
        public String membersJson;
        public String roomPrompt;
        public long createdAt;
    }

    public static class PerceptionNode {
        public long id;
        public long parentId;
        public String title;
        public String content;
        public long createdAt;
        public long updatedAt;
    }

    public static class PerceptionArchiveItem {
        public long id;
        public long nodeId;
        public long parentId;
        public String path;
        public String title;
        public String content;
        public String subtreeJson;
        public long deletedAt;
    }
}
