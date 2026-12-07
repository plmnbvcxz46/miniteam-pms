package org.miniteam.pms.report;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 分配建议（成员负载均衡）：技能匹配，匹配的人里谁当前负载最小就推荐谁。
 * 任务按传入顺序依次分配，每分配一个就把它的预估工时记到那个人名下，所以后面的任务会避开已经被排满的人。
 * 纯函数，不读库。
 */
public final class AssignSuggester {

    private AssignSuggester() {}

    /** 待分配的任务。requiredSkills 为空时用任务标题和描述里出现的成员技能标签代替。 */
    public record Item(
            Long id, Integer taskNo, String title, String description, List<String> requiredSkills, double estHours) {}

    /** 候选成员，load 是现有未完成任务的预估工时之和。 */
    public record Member(Long userId, String name, List<String> skills, double load) {}

    /** 一个任务的建议。suggested 为 null 表示没有技能匹配的人；candidates 是技能匹配的人，按建议顺序（分配前负载）。 */
    public record Suggestion(Item item, Member suggested, List<Member> candidates, List<String> hitSkills) {}

    public record Result(
            List<Suggestion> items,
            List<Item> unmatched,
            Map<Long, Double> loadBefore,
            Map<Long, Double> loadAfter,
            double varianceBefore,
            double varianceAfter) {}

    public static Result suggest(List<Item> tasks, List<Member> members) {
        Map<Long, Double> before = new HashMap<>();
        Map<Long, Double> running = new HashMap<>();
        for (Member m : members) {
            before.put(m.userId(), m.load());
            running.put(m.userId(), m.load());
        }
        List<Suggestion> items = new ArrayList<>();
        List<Item> unmatched = new ArrayList<>();
        for (Item task : tasks) {
            Set<String> required = requiredSkills(task, members);
            Map<Long, List<String>> hits = new HashMap<>();
            for (Member m : members) {
                List<String> hit = m.skills() == null
                        ? List.of()
                        : m.skills().stream()
                                .filter(s -> required.contains(normalize(s)))
                                .toList();
                if (!hit.isEmpty()) {
                    hits.put(m.userId(), hit);
                }
            }
            if (hits.isEmpty()) {
                unmatched.add(task);
                items.add(new Suggestion(task, null, List.of(), List.of()));
                continue;
            }
            Comparator<Member> order = Comparator.<Member>comparingDouble(m -> running.get(m.userId()))
                    .thenComparing(m -> -hits.get(m.userId()).size())
                    .thenComparing(Member::userId);
            List<Member> candidates = members.stream()
                    .filter(m -> hits.containsKey(m.userId()))
                    .sorted(order)
                    .toList();
            Member pick = candidates.get(0);
            items.add(new Suggestion(task, pick, candidates, hits.get(pick.userId())));
            running.merge(pick.userId(), task.estHours(), Double::sum);
        }
        return new Result(items, unmatched, before, running, variance(before), variance(running));
    }

    /** 各成员负载的总体方差，保留两位小数。 */
    public static double variance(Map<Long, Double> load) {
        double mean = load.values().stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0);
        double v = load.values().stream()
                .mapToDouble(x -> Math.pow(x - mean, 2))
                .average()
                .orElse(0);
        return Math.round(v * 100) / 100.0;
    }

    private static Set<String> requiredSkills(Item task, List<Member> members) {
        Set<String> out = new LinkedHashSet<>();
        if (task.requiredSkills() != null) {
            task.requiredSkills().forEach(s -> out.add(normalize(s)));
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
                    if (!key.isEmpty() && text.contains(key)) {
                        out.add(key);
                    }
                }
            }
        }
        return out;
    }

    private static String normalize(String s) {
        return s == null
                ? ""
                : java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFKC)
                        .trim()
                        .toLowerCase(Locale.ROOT);
    }
}
