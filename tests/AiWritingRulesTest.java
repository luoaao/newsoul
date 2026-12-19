package dev.local.newsoul;

import java.util.Arrays;
import java.util.HashSet;

public final class AiWritingRulesTest {
    public static void main(String[] args) throws Exception {
        for (AiWritingRules.Mode mode : AiWritingRules.Mode.values()) {
            AiWritingRules.Style[] styles=AiWritingRules.styles(mode);
            require(styles.length>=9 && new HashSet<>(Arrays.asList(styles)).size()==styles.length,"unique styles");
            for (AiWritingRules.Style style:styles) {
                String prompt=AiWritingRules.systemRules("BASE_CONTRACT",mode,style);
                require(prompt.startsWith("BASE_CONTRACT\n"),"preserve original contract");
                require(prompt.contains(style.label)&&prompt.contains(style.instruction),"selected style delivered");
                require(prompt.contains("WAIT/STOP")&&prompt.contains("CAC"),"retain analysis constraints");
                if(mode==AiWritingRules.Mode.REWRITE)
                    require(prompt.contains("只改写 current_draft")&&prompt.contains("只返回一个候选")&&prompt.contains("否定、时间、数字")&&prompt.contains("不得把改写后的草稿视为已发送"),"rewrite boundaries");
            }
        }
        lengthAndCustom();
        require(AiWritingRules.styles(AiWritingRules.Mode.REPLY)[0]==AiWritingRules.Style.DEFAULT,"default reply");
        require(!Arrays.asList(AiWritingRules.styles(AiWritingRules.Mode.REWRITE)).contains(AiWritingRules.Style.DEFAULT),"rewrite styles");
        require(AiWritingRules.canApplyRewrite("明天不行\n周六可以", "明天不行\n周六可以"),"unchanged draft accepted");
        require(!AiWritingRules.canApplyRewrite("明天不行", "明天可以"),"new edit preserved");
        require(!AiWritingRules.canApplyRewrite("原话", ""),"cleared draft preserved");
        require(!AiWritingRules.canApplyRewrite("原话", "原话 "),"even whitespace edit preserved");
        require(!AiWritingRules.canApplyRewrite(null,null),"missing draft rejected");
        require(!AiWritingRules.canApplyRewrite(" \n", " \n"),"empty draft rejected");
        System.out.println("AiWritingRulesTest: reply/rewrite style contracts and stale draft protection passed");
    }
    private static void lengthAndCustom() throws Exception {
        // Every length is selectable and its guard reaches the prompt.
        for (AiWritingRules.Length length : AiWritingRules.lengths()) {
            String prompt = AiWritingRules.systemRules("BASE", AiWritingRules.Mode.REPLY,
                    AiWritingRules.Style.DEFAULT, length, null);
            require(prompt.startsWith("BASE\n"), "length keeps base prefix");
            if (!length.guard.isEmpty()) require(prompt.contains(length.guard), "guard delivered: " + length.name());
            if (!length.instruction.isEmpty()) require(prompt.contains("篇幅要求"), "length section delivered: " + length.name());
        }
        require(AiWritingRules.lengths().length == 5, "five length options");
        require(AiWritingRules.Length.AUTO.instruction.isEmpty(), "auto adds no length constraint");

        // The anti-AI guard is always present so presets also lose their machine tone.
        String plain = AiWritingRules.systemRules("BASE", AiWritingRules.Mode.REPLY,
                AiWritingRules.Style.CONSIDERATE, AiWritingRules.Length.AUTO, null);
        for (String banned : new String[]{"总分总", "排比", "总结对方情绪", "安慰式收尾", "宁短不长"})
            require(plain.contains(banned), "anti-AI guard present: " + banned);

        // A custom style replaces the preset sentence verbatim.
        AiWritingRules.Custom custom = new AiWritingRules.Custom("我的口吻", "短句，偶尔带点云南口头禅");
        String customPrompt = AiWritingRules.systemRules("BASE", AiWritingRules.Mode.REPLY,
                AiWritingRules.Style.DEFAULT, AiWritingRules.Length.ONE, custom);
        require(customPrompt.contains("自定义「我的口吻」——短句，偶尔带点云南口头禅。"), "custom style delivered verbatim");
        require(!customPrompt.contains("沿用用户真实的表达习惯"), "preset instruction replaced");

        // Invalid or blank custom values fall back to the preset.
        require(!new AiWritingRules.Custom("", "x").valid(), "blank label invalid");
        require(!new AiWritingRules.Custom("x", "   ").valid(), "blank instruction invalid");
        String fallback = AiWritingRules.systemRules("BASE", AiWritingRules.Mode.REPLY,
                AiWritingRules.Style.HUMOR, AiWritingRules.Length.AUTO, new AiWritingRules.Custom("", ""));
        require(fallback.contains("幽默风趣"), "invalid custom falls back to preset label");

        // Rewrite keeps its compaction and still carries both extras.
        String rewrite = AiWritingRules.systemRules("BASE_CONTRACT", AiWritingRules.Mode.REWRITE,
                AiWritingRules.Style.CONSIDERATE, AiWritingRules.Length.TWO, custom);
        require(rewrite.contains("只改写 current_draft") && rewrite.contains("篇幅要求"), "rewrite carries length");
        require(rewrite.contains("自定义「我的口吻」"), "rewrite carries custom style");
    }

    private static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
}
