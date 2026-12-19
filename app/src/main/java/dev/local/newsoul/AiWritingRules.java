package dev.local.newsoul;

/** Stable UI choices and request semantics, independent of Soul's obfuscated Compose classes. */
final class AiWritingRules {
    enum Mode { REPLY, REWRITE }

    /**
     * How long a reply should be. Appended to the per-round task, so the bundled rule block
     * stays a byte-identical prefix for provider-side caching.
     */
    enum Length {
        AUTO("按对话", "", ""),
        ONE("一句话", "只写一句话。不要补充第二句、不要解释、不要追问，像随手回一条。",
                "长度硬约束：只允许一句话，不换行；超出即不合格。"),
        TWO("两句话", "写一到两句，最多两句。任何情况下不超过两句，不加第三句和额外追问。",
                "长度硬约束：最多两句，最多一个换行；超出即不合格。"),
        SHORT("简短", "控制在三十字以内，能省就省，只保留最有信息量的一小句。",
                "长度硬约束：不超过三十个汉字。"),
        MIX("混搭", "按内容自然决定：接话用短句一两句，需要说明时再补一句，不为凑长度也不强行拉长。",
                "长度：短句为主，确有必要才到三句。");

        final String label, instruction, guard;
        Length(String label, String instruction, String guard) {
            this.label = label; this.instruction = instruction; this.guard = guard;
        }
    }

    enum Style {
        DEFAULT("默认风格", "", "沿用用户真实的表达习惯，自然简短"),
        CONSIDERATE("高情商", "👍", "体贴、得体，把关心落在具体的事上，不总结情绪、不说教、不端水"),
        WARM("温柔暖男", "☕", "温和、真诚，说人话，不堆砌关心、不用书面词、不排比"),
        HUMOR("幽默风趣", "🤗", "轻松、有趣，用一句具体玩笑或自嘲，不解释笑点、不硬凑段子、不用网络烂梗"),
        FLIRT("暧昧拉扯", "🥰", "只有当前互动支持时才轻微暧昧，具体一句带过，不越界、不油腻、不土味情话"),
        PRAISE("夸夸大师", "🥹", "围绕可核实的具体细节夸一句，不空泛、不堆形容词、不用“太…了吧”"),
        PLAYFUL("发疯文学", "🤩", "用轻松夸张的一两句表达情绪，不编造事实、不刷屏、不连续感叹号"),
        MATURE("成熟小叔", "☕", "沉稳、松弛、话少，短句直给，不居高临下、不讲道理、不总结"),
        WITTY("高智商绅士", "🤓", "机智、清楚、礼貌，一个巧劲或反差即可，不炫知识、不抖机灵过头"),
        DRAMA("甄嬛文学", "🍹", "轻微古风和戏谑，意思清楚，一句到位，不阴阳攻击、不堆文言"),
        DIRECT("直球坦诚", "🎯", "直接说真实想法，坦率但不失分寸，不绕弯和反复试探"),
        TEASE("俏皮调侃", "😏", "轻松打趣逗对方，玩笑留台阶，不贬损、不冒犯"),
        CHILL("松弛随性", "🌿", "口气随性简短，不刻意用力或堆砌关心，像日常聊天"),
        LITERARY("文艺慢热", "📖", "用具体画面和克制的比喻表达，细腻但不矫情"),
        SUNNY("元气少年", "☀️", "明快有朝气，积极接话，热情但不油腻用力"),
        MEME("梗王网友", "🎮", "适度用网络梗和轻松吐槽，点到为止，不刷屏不堆梗");

        final String label, emoji, instruction;
        Style(String label, String emoji, String instruction) {
            this.label = label; this.emoji = emoji; this.instruction = instruction;
        }
    }

    /** A user-defined style: free text kept verbatim, independent of the enum list. */
    static final class Custom {
        final String label, instruction;
        Custom(String label, String instruction) { this.label = label; this.instruction = instruction; }
        boolean valid() {
            return label != null && !label.trim().isEmpty()
                    && instruction != null && !instruction.trim().isEmpty();
        }
    }

    static Style[] styles(Mode mode) {
        return mode == Mode.REPLY
                ? new Style[]{Style.DEFAULT, Style.CONSIDERATE, Style.WARM, Style.HUMOR, Style.FLIRT, Style.PRAISE, Style.PLAYFUL, Style.MATURE, Style.WITTY,
                        Style.DIRECT, Style.TEASE, Style.CHILL, Style.LITERARY, Style.SUNNY, Style.MEME}
                : new Style[]{Style.CONSIDERATE, Style.WARM, Style.HUMOR, Style.FLIRT, Style.PRAISE, Style.PLAYFUL, Style.MATURE, Style.WITTY, Style.DRAMA,
                        Style.DIRECT, Style.TEASE, Style.CHILL, Style.LITERARY, Style.SUNNY, Style.MEME};
    }

    /** One entry of the style picker: either a preset enum or one of the user's own styles. */
    static final class Choice {
        final Style preset;
        final AiStyleRules.Entry custom;
        private Choice(Style preset, AiStyleRules.Entry custom) { this.preset = preset; this.custom = custom; }
        static Choice preset(Style style) { return new Choice(style, null); }
        static Choice custom(AiStyleRules.Entry entry) { return new Choice(null, entry); }
        String label() { return preset != null ? preset.label : custom.label; }
        String emoji() { return preset != null ? preset.emoji : "✍️"; }
        String id() { return preset != null ? preset.name() : "custom:" + custom.id; }
        boolean isCustom() { return custom != null; }
    }

    /** Presets followed by the user's own styles, so both live in the same grid. */
    static java.util.List<Choice> choices(Mode mode, AiStyleRules.Library library) {
        java.util.List<Choice> out = new java.util.ArrayList<>();
        for (Style style : styles(mode)) out.add(Choice.preset(style));
        if (library != null) for (AiStyleRules.Entry entry : library.entries) out.add(Choice.custom(entry));
        return out;
    }

    /** Resolve a stored selection id back to a choice, or null when it no longer exists. */
    static Choice choice(String id, Mode mode, AiStyleRules.Library library) {
        if (id == null || id.isEmpty()) return null;
        if (id.startsWith("custom:")) {
            AiStyleRules.Entry entry = library == null ? null : library.find(id.substring(7));
            return entry == null ? null : Choice.custom(entry);
        }
        try {
            Style value = Style.valueOf(id);
            for (Style allowed : styles(mode)) if (allowed == value) return Choice.preset(value);
        } catch (IllegalArgumentException ignored) { /* Unknown name from an older build. */ }
        return null;
    }

    static Length[] lengths() { return Length.values(); }

    /**
     * Universal anti-AI-writing guard. The bundled rules already cover punctuation and
     * segmentation; this only names the habits that make a reply read as machine-written.
     */
    private static final String ANTI_AI =
            "像真人发微信：允许不完整句、口语词、省略主语；不要总分总、不要排比和对仗、不要“首先然后总之”、"
                    + "不要总结对方情绪、不要给建议、不要安慰式收尾、不要每句都带表情或语气词、不要反问式讨好、"
                    + "不要替对方补心理活动。宁短不长，一句话能说清就不写两句。";

    /** Mode task + style + length + anti-AI guard, appended after the bundled rules. */
    static String systemRules(String base, Mode mode, Style style, Length length, Custom custom) {
        if (mode == Mode.REWRITE) base = rewriteBase(base);
        String task = mode == Mode.REWRITE
                ? "本轮为帮我改写。只改写 current_draft，保持原意、事实、否定、时间、数字和承诺强度，不代替用户新增目标。可表达时只返回一个候选。草稿为空时不生成候选，询问要改写的内容。不得把改写后的草稿视为已发送消息。"
                : "本轮为帮我回复。按运行时决策顺序处理最新消息；不是每轮都要生成候选或两个选项。";
        StringBuilder out = new StringBuilder(base);
        out.append("\n\n## 本轮界面任务\n").append(task);
        out.append("\n表达风格：");
        if (custom != null && custom.valid()) {
            out.append("自定义「").append(custom.label.trim()).append("」——").append(custom.instruction.trim()).append("。");
        } else {
            Style chosen = style == null ? Style.DEFAULT : style;
            out.append(chosen.label).append("。").append(chosen.instruction).append("。");
        }
        out.append("风格只调整措辞，不改变 CAC 判断、事实依据或当前互动适宜程度。");
        out.append("\n").append(ANTI_AI);
        Length target = length == null ? Length.AUTO : length;
        if (!target.instruction.isEmpty()) out.append("\n篇幅要求：").append(target.instruction);
        if (!target.guard.isEmpty()) out.append("\n").append(target.guard);
        out.append("继续遵守原 JSON 格式、WAIT/STOP 和补充问题规则。");
        return out.toString();
    }

    static String systemRules(String base, Mode mode, Style style) {
        return systemRules(base, mode, style, Length.AUTO, null);
    }

    /** Only compact the bundled lesson commentary; custom rules remain byte-for-byte intact. */
    private static String rewriteBase(String base) {
        try {
            if (!AiReplyPrompt.systemPrompt().equals(base)) return base;
        } catch (Exception unavailable) { return base; }
        int start = base.indexOf("## 2. 课程逻辑：行动由具体情况决定");
        int end = base.indexOf("## 3. 宿主数据与会话安全", start);
        if (start < 0 || end < start) return base;
        return base.substring(0, start)
                + "## 2. 改写的行动与边界\n\n"
                + "本轮只润色用户草稿，不新增聊天目标、关系判断、行动或承诺。stage/confidence、trend、comfort、context、frame 只按已有证据填写；缺乏跨轮关系证据时 stage=unknown、confidence=low。主动、关心和道歉不等于低位。\n"
                + "明确拒绝与舒适度边界优先，不把短答、时间流逝、礼物、帮助或一次同意当作进一步许可；等待不是追发倒计时。只有真实新信息或对方新的明确意愿才重新判断。保持 WAIT/STOP 及发送状态限制，草稿和风格选择不能绕过。\n"
                + "不得通过欺骗、假承诺、贬损、心理控制或交换亲密实现目标；年龄不明保持普通交流，醉酒或不能自由表达时不升级。不得添加动机、经历、心理、已有爱慕、空闲时间、安排或承诺；已知事实保留主体、范围、否定和时间。保留用户观点和差异，不为讨好改意。\n"
                + "check.summary 只写可见事实及必要不确定性；action.goal 为本轮一个目标。reason/watch 无额外价值可为空，cycle 默认 {}；need_user_input 只向用户本人补必要事实，此时不预测聊天对象回答。指导和候选遵守相同事实标准。\n\n"
                + base.substring(end);
    }

    static boolean canApplyRewrite(String requestedDraft, String currentDraft) {
        return requestedDraft != null && !requestedDraft.trim().isEmpty() && requestedDraft.equals(currentDraft);
    }
}
