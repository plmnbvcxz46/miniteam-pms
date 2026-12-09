package org.miniteam.pms.task;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 依赖图的成环检查与 Kahn 拓扑排序。next 是 前置任务 id → 它的后续任务 id 列表。 */
public final class DependencyGraph {

    private DependencyGraph() {}

    /** Kahn 拓扑排序结果：order 为入度归零的节点拓扑序；hasCycle 表示存在环或受环阻塞的节点。 */
    public record TopoOrder(List<Long> order, boolean hasCycle) {}

    /** 从 from 顺着后续任务能不能走到 to（from 等于 to 也算） */
    public static boolean reaches(Map<Long, List<Long>> next, long from, long to) {
        if (next == null) {
            return from == to;
        }
        Set<Long> seen = new HashSet<>();
        Deque<Long> stack = new ArrayDeque<>();
        stack.push(from);
        while (!stack.isEmpty()) {
            long current = stack.pop();
            if (current == to) {
                return true;
            }
            if (seen.add(current)) {
                List<Long> succs = next.get(current);
                if (succs != null) {
                    succs.forEach(stack::push);
                }
            }
        }
        return false;
    }

    /**
     * Kahn 拓扑排序（O(V + E)）：只保留 nodeIds 内部的有效前驱并自动去重；
     * 若输出节点数少于总节点数，则 hasCycle 为 true，环上及受环阻塞节点不会出现在 order 中。
     */
    public static TopoOrder topologicalSort(Collection<Long> nodeIds, Map<Long, List<Long>> predsById) {
        if (nodeIds == null || nodeIds.isEmpty()) {
            return new TopoOrder(List.of(), false);
        }
        Set<Long> nodeSet = new LinkedHashSet<>(nodeIds);
        Map<Long, Integer> inDegree = new LinkedHashMap<>(nodeSet.size());
        Map<Long, List<Long>> succs = new HashMap<>(nodeSet.size());
        for (Long id : nodeSet) {
            inDegree.put(id, 0);
        }
        for (Long id : nodeSet) {
            List<Long> rawPreds = predsById == null ? null : predsById.get(id);
            if (rawPreds == null || rawPreds.isEmpty()) {
                continue;
            }
            Set<Long> seenPreds = new LinkedHashSet<>();
            for (Long pre : rawPreds) {
                if (pre != null && nodeSet.contains(pre) && seenPreds.add(pre)) {
                    succs.computeIfAbsent(pre, k -> new ArrayList<>()).add(id);
                    inDegree.put(id, inDegree.get(id) + 1);
                }
            }
        }
        Deque<Long> queue = new ArrayDeque<>();
        for (Map.Entry<Long, Integer> entry : inDegree.entrySet()) {
            if (entry.getValue() == 0) {
                queue.offer(entry.getKey());
            }
        }
        List<Long> order = new ArrayList<>(nodeSet.size());
        while (!queue.isEmpty()) {
            long current = queue.poll();
            order.add(current);
            for (Long next : succs.getOrDefault(current, List.of())) {
                int deg = inDegree.get(next) - 1;
                inDegree.put(next, deg);
                if (deg == 0) {
                    queue.offer(next);
                }
            }
        }
        return new TopoOrder(List.copyOf(order), order.size() < nodeSet.size());
    }
}
