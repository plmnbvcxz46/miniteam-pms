package org.miniteam.pms.task;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 任务优先级评分（开题报告 4. 算法设计，式 3.1 到 3.3），已完成的任务不参与：
 * 时间紧迫度 u = 剩余工期（工作日）/ 距截止日剩余工作日，已到期或逾期取 1，没有截止日取 0，结果截断到 [0, 1]；
 * 阻塞影响度 b = 被依赖的未完成任务数 + α × 关键路径指示，再除以所有未完成任务里最大的值；
 * 综合得分 S = (w1·重要度 + w2·紧急度 + w3·u + w4·b) / (w1+w2+w3+w4) × 100，重要度和紧急度 1 到 5 映射到 0 到 1；
 * 当四项权重全为 0 或权重和为 0 时退化为等权（各占 1/4）。
 */
public final class PriorityCalculator {

    private PriorityCalculator() {}

    /** 评分用的系统参数 */
    public record Config(double importance, double urgency, double time, double block, double alpha) {

        public static final Config DEFAULT = new Config(0.3, 0.3, 0.25, 0.15, 0.5);

        /** 从系统参数（key → 字符串）读，缺了、不是数字或为负数时用默认值 */
        public static Config from(Map<String, String> values) {
            if (values == null) {
                return DEFAULT;
            }
            return new Config(
                    read(values, "priority.weight.importance", DEFAULT.importance),
                    read(values, "priority.weight.urgency", DEFAULT.urgency),
                    read(values, "priority.weight.time", DEFAULT.time),
                    read(values, "priority.weight.block", DEFAULT.block),
                    read(values, "priority.alpha", DEFAULT.alpha));
        }

        private static double read(Map<String, String> values, String key, double fallback) {
            String raw = values.get(key);
            if (raw == null || raw.isBlank()) {
                return fallback;
            }
            try {
                double v = Double.parseDouble(raw.trim());
                return Double.isFinite(v) && v >= 0 ? v : fallback;
            } catch (NumberFormatException e) {
                return fallback;
            }
        }
    }

    /** 一个任务参与评分的字段；planDays 为剩余工期（工作日），openSuccessors 是未完成的后续任务数 */
    public record Input(
            long id,
            boolean done,
            int importance,
            int urgency,
            int planDays,
            LocalDate dueDate,
            int openSuccessors,
            boolean critical) {}

    /** timeUrgency、blockImpact 是评分的两个中间值（0 到 1），优先级排名页要显示 */
    public record Priority(String label, int score, double timeUrgency, double blockImpact) {

        /** 已完成的任务没有得分 */
        public static final Priority NONE = new Priority("低", 0, 0, 0);
    }

    public static String label(int score) {
        if (score >= 70) return "高";
        if (score >= 40) return "中";
        return "低";
    }

    private static double clamp01(double n) {
        return Math.min(1, Math.max(0, n));
    }

    private static double sanitizeNonNegative(double n) {
        return Double.isFinite(n) && n >= 0 ? n : 0;
    }

    /** 已完成的任务没有得分，也不出现在结果里 */
    public static Map<Long, Priority> calculate(List<Input> tasks, LocalDate today, Config config) {
        if (tasks == null || tasks.isEmpty()) {
            return Map.of();
        }
        Config cfg = config == null ? Config.DEFAULT : config;
        double alpha = sanitizeNonNegative(cfg.alpha());
        double wImp = sanitizeNonNegative(cfg.importance());
        double wUrg = sanitizeNonNegative(cfg.urgency());
        double wTime = sanitizeNonNegative(cfg.time());
        double wBlock = sanitizeNonNegative(cfg.block());
        double weightSum = wImp + wUrg + wTime + wBlock;
        // 权重全为 0 或和为 0 时退化为等权
        if (weightSum <= 0) {
            wImp = 1;
            wUrg = 1;
            wTime = 1;
            wBlock = 1;
            weightSum = 4;
        }

        List<Input> open = tasks.stream().filter(t -> !t.done()).toList();
        double maxBlock = 0;
        for (Input t : open) {
            maxBlock = Math.max(maxBlock, rawBlock(t, alpha));
        }

        Map<Long, Priority> result = new HashMap<>(open.size());
        for (Input t : open) {
            double u;
            if (t.dueDate() == null) {
                u = 0;
            } else {
                int remainingWorkdays = WorkdayCalendar.remainingWorkdays(today, t.dueDate());
                u = remainingWorkdays <= 0 ? 1 : clamp01((double) Math.max(0, t.planDays()) / remainingWorkdays);
            }
            double b = maxBlock > 0 ? clamp01(rawBlock(t, alpha) / maxBlock) : 0;
            double weighted = wImp * clamp01((t.importance() - 1) / 4.0)
                    + wUrg * clamp01((t.urgency() - 1) / 4.0)
                    + wTime * u
                    + wBlock * b;
            int score = (int) Math.min(100L, Math.max(0L, Math.round(weighted / weightSum * 100)));
            result.put(t.id(), new Priority(label(score), score, u, b));
        }
        return result;
    }

    private static double rawBlock(Input t, double alpha) {
        return Math.max(0, t.openSuccessors()) + (t.critical() ? alpha : 0);
    }
}
