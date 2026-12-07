package org.miniteam.pms.task;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 关键路径法（CPM）：基于 Kahn 拓扑排序（O(V + E)）正推最早时间、逆拓扑序倒推最迟时间，
 * 总时差 = 最迟开始 − 最早开始，时差为 0 即在关键路径上。工期单位为工作日。
 * 环上及受环阻塞节点不参与计算、不写入半成品结果，Result.hasCycle() 标识是否检测到环。
 */
public final class CriticalPath {

    private CriticalPath() {}

    /** 一个节点：任务 id、计划工期（工作日，非负）、前置任务 id */
    public record Node(long id, int duration, List<Long> predecessors) {}

    /** 一行结果，从项目第 0 天算起 */
    public record Row(int es, int ef, int ls, int lf, int slack) {
        public boolean critical() {
            return slack == 0;
        }
    }

    public record Result(Map<Long, Row> rows, int total, boolean hasCycle) {
        public Result(Map<Long, Row> rows, int total) {
            this(rows, total, false);
        }
    }

    public static Result compute(List<Node> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return new Result(Map.of(), 0, false);
        }
        Map<Long, Node> byId = new LinkedHashMap<>(nodes.size());
        for (Node n : nodes) {
            if (n.duration() < 0) {
                throw new IllegalArgumentException("任务工期不能为负数: " + n.id());
            }
            byId.put(n.id(), n);
        }

        // 只认还在这批任务里的前置并去重，已删除或不在范围内的忽略
        Map<Long, List<Long>> preds = new HashMap<>(byId.size());
        for (Node n : byId.values()) {
            Set<Long> kept = new LinkedHashSet<>();
            if (n.predecessors() != null) {
                for (Long p : n.predecessors()) {
                    if (p != null && byId.containsKey(p)) {
                        kept.add(p);
                    }
                }
            }
            preds.put(n.id(), List.copyOf(kept));
        }

        DependencyGraph.TopoOrder topo = DependencyGraph.topologicalSort(byId.keySet(), preds);
        List<Long> order = topo.order();
        boolean hasCycle = topo.hasCycle();
        if (order.isEmpty()) {
            return new Result(Map.of(), 0, hasCycle);
        }

        // 按拓扑序正推 ES/EF（内部使用 long 防溢出）
        Map<Long, Long> es = new HashMap<>(order.size());
        Map<Long, Long> ef = new HashMap<>(order.size());
        long totalLong = 0L;
        for (long id : order) {
            long start = 0L;
            for (long p : preds.get(id)) {
                start = Math.max(start, ef.get(p));
            }
            long finish = start + (long) byId.get(id).duration();
            es.put(id, start);
            ef.put(id, finish);
            totalLong = Math.max(totalLong, finish);
        }
        int total = Math.toIntExact(totalLong);

        // 仅在无环拓扑子图内构建后继，按逆拓扑序逆推 LS/LF
        Map<Long, List<Long>> succs = new HashMap<>(order.size());
        for (long id : order) {
            for (long p : preds.get(id)) {
                succs.computeIfAbsent(p, k -> new ArrayList<>()).add(id);
            }
        }
        Map<Long, Long> ls = new HashMap<>(order.size());
        for (int i = order.size() - 1; i >= 0; i--) {
            long id = order.get(i);
            long finish = totalLong;
            for (long s : succs.getOrDefault(id, List.of())) {
                finish = Math.min(finish, ls.get(s));
            }
            ls.put(id, finish - (long) byId.get(id).duration());
        }

        Map<Long, Row> rows = new LinkedHashMap<>(order.size());
        for (long id : order) {
            long start = es.get(id);
            long earlyFinish = ef.get(id);
            long lateStart = ls.get(id);
            long lateFinish = lateStart + (long) byId.get(id).duration();
            long slack = lateStart - start;
            rows.put(
                    id,
                    new Row(
                            Math.toIntExact(start),
                            Math.toIntExact(earlyFinish),
                            Math.toIntExact(lateStart),
                            Math.toIntExact(lateFinish),
                            Math.toIntExact(slack)));
        }
        return new Result(rows, total, hasCycle);
    }
}
