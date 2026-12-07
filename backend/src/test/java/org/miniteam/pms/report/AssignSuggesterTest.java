package org.miniteam.pms.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.miniteam.pms.report.AssignSuggester.Item;
import org.miniteam.pms.report.AssignSuggester.Member;
import org.miniteam.pms.report.AssignSuggester.Result;

class AssignSuggesterTest {

    static Item task(long id, String title, List<String> skills, double hours) {
        return new Item(id, (int) id, title, null, skills, hours);
    }

    final List<Member> members = List.of(
            new Member(1L, "甲", List.of("Java", "MySQL"), 16),
            new Member(2L, "乙", List.of("java", "React"), 8),
            new Member(3L, "丙", List.of("React"), 0));

    @Test
    void picksLeastLoadedAmongSkillMatches() {
        Result r = AssignSuggester.suggest(List.of(task(10, "接口", List.of("Java"), 8)), members);
        assertEquals(2L, r.items().get(0).suggested().userId());
        assertEquals(
                List.of(2L, 1L),
                r.items().get(0).candidates().stream().map(Member::userId).toList());
    }

    @Test
    void laterTasksAvoidAlreadyFilledMember() {
        // 乙 8 小时、甲 16 小时：第一个 Java 任务给乙（8+16=24），第二个就轮到甲（16 < 24）
        Result r = AssignSuggester.suggest(
                List.of(task(10, "a", List.of("Java"), 16), task(11, "b", List.of("Java"), 8)), members);
        assertEquals(2L, r.items().get(0).suggested().userId());
        assertEquals(1L, r.items().get(1).suggested().userId());
        assertEquals(24.0, r.loadAfter().get(2L));
        assertEquals(24.0, r.loadAfter().get(1L));
    }

    @Test
    void fallsBackToSkillWordsInTitle() {
        Result r = AssignSuggester.suggest(List.of(task(10, "做 React 页面", List.of(), 8)), members);
        assertEquals(3L, r.items().get(0).suggested().userId());
    }

    @Test
    void unmatchedWhenNobodyHasTheSkill() {
        Result r = AssignSuggester.suggest(List.of(task(10, "画图", List.of("Blender"), 8)), members);
        assertNull(r.items().get(0).suggested());
        assertEquals(1, r.unmatched().size());
        assertEquals(r.varianceBefore(), r.varianceAfter());
    }

    @Test
    void varianceDropsWhenLightMemberTakesWork() {
        Result r = AssignSuggester.suggest(List.of(task(10, "页面", List.of("React"), 8)), members);
        assertEquals(3L, r.items().get(0).suggested().userId());
        assertTrue(r.varianceAfter() < r.varianceBefore());
    }
}
