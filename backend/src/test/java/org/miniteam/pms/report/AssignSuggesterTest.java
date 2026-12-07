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

    @Test
    void prefersLowerLoadRatioAcrossDifferentCapacitiesAndDefaultsMissingCapacityTo40() {
        // 手算：
        // 甲 (load=8, cap=16) 接 8h 后负载率 = (8 + 8) / 16 = 1.00；
        // 乙 (load=12, cap=40) 接 8h 后负载率 = (12 + 8) / 40 = 0.50。
        // 尽管甲当前绝对工时 8 < 12，但乙负载率 0.50 < 1.00，应优先推荐乙，候选排序 [2L, 1L]。
        // 分配前方差（均值 10）：((8-10)^2 + (12-10)^2) / 2 = 4.0；
        // 分配后方差（甲 8, 乙 20，均值 14）：((8-14)^2 + (20-14)^2) / 2 = 36.0。
        List<Member> diffCap =
                List.of(new Member(1L, "甲", List.of("Java"), 8, 16), new Member(2L, "乙", List.of("Java"), 12, 40));
        Result r1 = AssignSuggester.suggest(List.of(task(10, "接口", List.of("Java"), 8)), diffCap);
        assertEquals(2L, r1.items().get(0).suggested().userId());
        assertEquals(
                List.of(2L, 1L),
                r1.items().get(0).candidates().stream().map(Member::userId).toList());
        assertEquals(8.0, r1.loadAfter().get(1L));
        assertEquals(20.0, r1.loadAfter().get(2L));
        assertEquals(4.0, r1.varianceBefore());
        assertEquals(36.0, r1.varianceAfter());

        // 手算：丙周容量为 0 时按 40 小时计，接 4h 后负载率 = (10 + 4) / 40 = 0.35；
        // 丁周容量 10，接 4h 后负载率 = (8 + 4) / 10 = 1.20 > 0.35，推荐丙且候选容量记录为 40。
        List<Member> zeroCap =
                List.of(new Member(3L, "丙", List.of("Java"), 10, 0), new Member(4L, "丁", List.of("Java"), 8, 10));
        Result r2 = AssignSuggester.suggest(List.of(task(11, "服务", List.of("Java"), 4)), zeroCap);
        assertEquals(3L, r2.items().get(0).suggested().userId());
        assertEquals(40, r2.items().get(0).suggested().weeklyCapacity());
    }

    @Test
    void candidatesCarryRollingLoadAcrossConsecutiveTasks() {
        // 手算：甲初始 16h/40h，乙初始 8h/40h。
        // 任务 10（16h）：决策时候选负载 甲=16, 乙=8；乙负载率 24/40=0.6 < 甲 32/40=0.8 -> 选乙（load=8），乙滚动至 24h。
        // 任务 11（8h）：决策时候选负载 甲=16, 乙=24；甲负载率 24/40=0.6 < 乙 32/40=0.8 -> 选甲（load=16），候选表乙也应显示 24。
        Result r = AssignSuggester.suggest(
                List.of(task(10, "任务A", List.of("Java"), 16), task(11, "任务B", List.of("Java"), 8)), members);
        var s1 = r.items().get(0);
        assertEquals(2L, s1.suggested().userId());
        assertEquals(8.0, s1.suggested().load());
        assertEquals(
                List.of(8.0, 16.0), s1.candidates().stream().map(Member::load).toList());

        var s2 = r.items().get(1);
        assertEquals(1L, s2.suggested().userId());
        assertEquals(16.0, s2.suggested().load());
        assertEquals(
                List.of(16.0, 24.0), s2.candidates().stream().map(Member::load).toList());
    }

    @Test
    void deduplicatesMemberSkillsAndIgnoresBlankSkillTags() {
        // 手算：甲技能 ["Java", "java", "JAVA", "  ", ""] 去重并忽略空白后仅 1 个有效技能；
        // 乙技能 ["Java", "MySQL"] 有 2 个有效技能。两人同为 load=8, cap=40。
        // 分配 8h 任务（要求 Java、MySQL）时，两人负载率同为 16/40 = 0.40，比较有效命中数：乙(2) > 甲(1)，推荐乙。
        List<Member> pool = List.of(
                new Member(1L, "甲", List.of("Java", "java", "JAVA", "  ", ""), 8, 40),
                new Member(2L, "乙", List.of("Java", "MySQL"), 8, 40),
                new Member(3L, "丙", List.of("  ", "Go"), 0, 40));
        Result r1 = AssignSuggester.suggest(List.of(task(10, "核心接口", List.of("Java", "MySQL", "  "), 8)), pool);
        assertEquals(2L, r1.items().get(0).suggested().userId());
        assertEquals(List.of("Java", "MySQL"), r1.items().get(0).hitSkills());

        // 任务所需技能仅含空白标签时应忽略并回退到标题/描述匹配，同时成员的空白技能不得误命中
        Result r2 = AssignSuggester.suggest(List.of(task(11, "编写 Go 接口", List.of("", "   "), 4)), pool);
        assertEquals(3L, r2.items().get(0).suggested().userId());
        assertEquals(List.of("Go"), r2.items().get(0).hitSkills());
    }

    @Test
    void wordBoundaryPreventsFalsePositiveForShortEnglishTags() {
        // 手算：标题 "create goal detail javascript" 分别含子串 c/go/ai/java，但均处于长单词内部；
        // 词边界匹配应全部不命中（进 unmatched）。而中英文混排 "用Go写接口" 等应精准命中对应成员。
        List<Member> pool = List.of(
                new Member(1L, "C开发", List.of("c"), 0, 40),
                new Member(2L, "Go开发", List.of("go"), 0, 40),
                new Member(3L, "AI开发", List.of("ai"), 0, 40),
                new Member(4L, "Java开发", List.of("java"), 0, 40));
        Result r = AssignSuggester.suggest(
                List.of(
                        task(10, "create goal detail javascript", List.of(), 8),
                        task(11, "用Go写接口", List.of(), 4),
                        task(12, "接入AI能力", List.of(), 4),
                        task(13, "使用C语言模块", List.of(), 4)),
                pool);
        assertNull(r.items().get(0).suggested());
        assertEquals(1, r.unmatched().size());
        assertEquals(2L, r.items().get(1).suggested().userId());
        assertEquals(3L, r.items().get(2).suggested().userId());
        assertEquals(1L, r.items().get(3).suggested().userId());
    }
}
