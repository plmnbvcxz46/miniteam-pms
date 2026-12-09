package org.miniteam.pms.report;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 分配建议（成员负载均衡）：先满足技能匹配，再按“计入本任务后的负载率 = (当前负载 + 本任务工时) / 周容量”最小优先推荐。
 * 任务按传入顺序依次分配，每分配一个就把它的预估工时滚动记到那个人名下，候选人列表与推荐均使用滚动后的当前负载。
 * 纯函数，不读库。
 */
public final class AssignSuggester {

    /** 成员周容量缺失或为 0 时的默认周容量（小时），与系统默认参数 member.weekly_capacity=40 对齐。 */
    public static final int DEFAULT_CAPACITY = 40;

    /** 回退文本匹配时按词边界匹配的纯英文短标签最大长度。 */
    private static final int SHORT_ENGLISH_MAX_LEN = 4;

    private AssignSuggester() {}

    /** 待分配的任务。requiredSkills 为空或全为空白标签时，用任务标题和描述里出现的成员技能标签代替。 */
    public record Item(
            Long id, Integer taskNo, String title, String description, List<String> requiredSkills, double estHours) {}

    /** 候选成员，load 是当前未完成任务的预估工时之和，weeklyCapacity 为每周可用工时（缺失或 <= 0 时按 40 小时计）。 */
    public record Member(Long userId, String name, List<String> skills, double load, int weeklyCapacity) {

        /** 兼容未显式传入周容量的调用，默认按 40 小时/周计。 */
        public Member(Long userId, String name, List<String> skills, double load) {
            this(userId, name, skills, load, DEFAULT_CAPACITY);
        }
    }

    /** 一个任务的建议。suggested 为 null 表示没有技能匹配的人；candidates 是技能匹配的人，按建议顺序且携带滚动后的当前负载。 */
    public record Suggestion(Item item, Member suggested, List<Member> candidates, List<String> hitSkills) {}

    public record Result(
            List<Suggestion> items,
            List<Item> unmatched,
            Map<Long, Double> loadBefore,
            Map<Long, Double> loadAfter,
            double varianceBefore,
            double varianceAfter) {}

    public static int effectiveCapacity(int capacity) {
        return capacity > 0 ? capacity : DEFAULT_CAPACITY;
    }

    public static double loadRatio(double currentLoad, double taskHours, int weeklyCapacity) {
        return (currentLoad + taskHours) / effectiveCapacity(weeklyCapacity);
    }

    public static Result suggest(List<Item> tasks, List<Member> members) {
        Map<Long, Double> before = new HashMap<>();
        Map<Long, Double> running = new HashMap<>();
        for (Member m : members) {
            before.put(m.userId(), round2(m.load()));
            running.put(m.userId(), m.load());
        }
        List<Suggestion> items = new ArrayList<>();
        List<Item> unmatched = new ArrayList<>();
        for (Item task : tasks) {
            Set<String> required = requiredSkills(task, members);
            Map<Long, List<String>> hits = new HashMap<>();
            for (Member m : members) {
                List<String> hit = matchSkills(m, required);
                if (!hit.isEmpty()) {
                    hits.put(m.userId(), hit);
                }
            }
            if (hits.isEmpty()) {
                unmatched.add(task);
                items.add(new Suggestion(task, null, List.of(), List.of()));
                continue;
            }
            double taskHours = Math.max(0.0, task.estHours());
            Comparator<Member> order = Comparator.<Member>comparingDouble(
                            m -> loadRatio(running.get(m.userId()), taskHours, m.weeklyCapacity()))
                    .thenComparingInt(m -> -hits.get(m.userId()).size())
                    .thenComparingDouble(m -> running.get(m.userId()))
                    .thenComparing(Member::userId);
            // 候选人快照携带到此任务为止的滚动负载和有效周容量，保证推荐理由与候选表一致
            List<Member> candidates = members.stream()
                    .filter(m -> hits.containsKey(m.userId()))
                    .sorted(order)
                    .map(m -> new Member(
                            m.userId(),
                            m.name(),
                            m.skills(),
                            round2(running.get(m.userId())),
                            effectiveCapacity(m.weeklyCapacity())))
                    .toList();
            Member pick = candidates.get(0);
            items.add(new Suggestion(task, pick, candidates, hits.get(pick.userId())));
            running.merge(pick.userId(), taskHours, Double::sum);
        }
        Map<Long, Double> after = new HashMap<>();
        running.forEach((id, v) -> after.put(id, round2(v)));
        return new Result(items, unmatched, before, after, variance(before), variance(after));
    }

    /**
     * 各成员负载工时（小时）的总体方差，保留两位小数。
     * 依据：按工时而非负载率计算，以与 loadBefore/loadAfter（单位：小时）及 WorkloadVO.variance 保持同一口径，
     * 且负载率在 [0,1] 区间时方差通常仅 0.00x~0.03，保留两位小数易坍缩为 0.00 而丧失对均衡效果的区分度。
     */
    public static double variance(Map<Long, Double> load) {
        double mean = load.values().stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0);
        double v = load.values().stream()
                .mapToDouble(x -> Math.pow(x - mean, 2))
                .average()
                .orElse(0);
        return round2(v);
    }

    private static List<String> matchSkills(Member member, Set<String> required) {
        if (member.skills() == null || member.skills().isEmpty() || required.isEmpty()) {
            return List.of();
        }
        // 成员技能按归一化结果去重并忽略空白标签，防止大小写重复标签刷高命中数
        Map<String, String> matched = new LinkedHashMap<>();
        for (String raw : member.skills()) {
            String key = normalize(raw);
            if (!key.isEmpty() && required.contains(key)) {
                matched.putIfAbsent(key, raw.trim());
            }
        }
        return List.copyOf(matched.values());
    }

    private static Set<String> requiredSkills(Item task, List<Member> members) {
        Set<String> out = new LinkedHashSet<>();
        if (task.requiredSkills() != null) {
            for (String s : task.requiredSkills()) {
                String key = normalize(s);
                if (!key.isEmpty()) {
                    out.add(key);
                }
            }
        }
        if (out.isEmpty()) {
            String text = normalize((task.title() == null ? "" : task.title()) + " "
                    + (task.description() == null ? "" : task.description()));
            for (Member m : members) {
                if (m.skills() == null) {
                    continue;
                }
                for (String s : m.skills()) {
                    String key = normalize(s);
                    if (!key.isEmpty() && matchesText(text, key)) {
                        out.add(key);
                    }
                }
            }
        }
        return out;
    }

    private static boolean matchesText(String text, String key) {
        if (isShortEnglishTag(key)) {
            return containsWord(text, key);
        }
        return text.contains(key);
    }

    private static boolean isShortEnglishTag(String key) {
        if (key.isEmpty() || key.length() > SHORT_ENGLISH_MAX_LEN) {
            return false;
        }
        for (int i = 0; i < key.length(); i++) {
            char ch = key.charAt(i);
            if (ch < 'a' || ch > 'z') {
                return false;
            }
        }
        return true;
    }

    /** 按 ASCII 词边界匹配英文短词，避免 c/go/ai 误命中 create/goal/detail，同时支持中英文混排。 */
    private static boolean containsWord(String text, String key) {
        int from = 0;
        int len = key.length();
        while (true) {
            int idx = text.indexOf(key, from);
            if (idx < 0) {
                return false;
            }
            boolean leftOk = idx == 0 || !isAsciiWordChar(text.charAt(idx - 1));
            int end = idx + len;
            boolean rightOk = end == text.length() || !isAsciiWordChar(text.charAt(end));
            if (leftOk && rightOk) {
                return true;
            }
            from = idx + 1;
        }
    }

    private static boolean isAsciiWordChar(char ch) {
        return (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9') || ch == '_';
    }

    private static double round2(double n) {
        return Math.round(n * 100) / 100.0;
    }

    private static String normalize(String s) {
        return s == null
                ? ""
                : Normalizer.normalize(s, Normalizer.Form.NFKC).trim().toLowerCase(Locale.ROOT);
    }
}
