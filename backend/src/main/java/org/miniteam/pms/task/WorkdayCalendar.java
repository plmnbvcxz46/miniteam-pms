package org.miniteam.pms.task;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** 工作日的计算：周六日不算，不考虑法定节假日。 */
public final class WorkdayCalendar {

    private WorkdayCalendar() {}

    public static boolean isWorkday(LocalDate date) {
        DayOfWeek day = date.getDayOfWeek();
        return day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY;
    }

    /** 从开始日算起第 days 个工作日（开始日是工作日时算第 1 个），days 小于 1 按 1 算 */
    public static LocalDate dueDate(LocalDate start, int days) {
        int left = Math.max(days, 1);
        int dow = start.getDayOfWeek().getValue();
        LocalDate firstWorkday = dow <= 5 ? start : start.plusDays(8L - dow);
        return plusWorkdays(firstWorkday, left - 1);
    }

    /** date 之后的第 n 个工作日，n 小于等于 0 返回 date 本身 */
    public static LocalDate plusWorkdays(LocalDate date, int n) {
        if (n <= 0) {
            return date;
        }
        int dow = date.getDayOfWeek().getValue();
        int workdaysLeftInWeek = Math.max(0, 5 - dow);
        if (n <= workdaysLeftInWeek) {
            return date.plusDays(n);
        }
        LocalDate sunday = date.plusDays(7L - dow);
        long remaining = (long) n - workdaysLeftInWeek;
        long weeks = (remaining - 1) / 5;
        long offset = (remaining - 1) % 5 + 1;
        return sunday.plusDays(weeks * 7 + offset);
    }

    /** 从开始日到今天（含）经过的工作日数 */
    public static int countWorkdays(LocalDate start, LocalDate today) {
        if (start == null || today == null || start.isAfter(today)) {
            return 0;
        }
        long totalDays = ChronoUnit.DAYS.between(start, today) + 1;
        long fullWeeks = totalDays / 7;
        int rem = (int) (totalDays % 7);
        int startDow = start.getDayOfWeek().getValue();
        int remWorkdays = 0;
        for (int i = 0; i < rem; i++) {
            int dow = (startDow - 1 + i) % 7 + 1;
            if (dow <= 5) {
                remWorkdays++;
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, fullWeeks * 5L + remWorkdays);
    }

    /** 从 today 次日起到 dueDate（含）的剩余工作日数；已到期或逾期返回 0 */
    public static int remainingWorkdays(LocalDate today, LocalDate dueDate) {
        if (today == null || dueDate == null || !dueDate.isAfter(today)) {
            return 0;
        }
        return countWorkdays(today.plusDays(1), dueDate);
    }

    /** 已逾期天数（自然日），未完成且超过截止日才算 */
    public static int overdueDays(LocalDate dueDate, LocalDate today, boolean done) {
        if (done || dueDate == null || today == null) {
            return 0;
        }
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, ChronoUnit.DAYS.between(dueDate, today)));
    }
}
