package com.example;

import java.util.Objects;

/**
 * 代表一个具体的时间片（在特定周的特定天的特定一节课）。
 * 这是一个不可变对象。
 */
public final class TimeSlot {
    private final int week;          // 周次 (例如 1-18)
    private final int dayOfWeek;     // 星期几 (例如 1-7)
    private final int timeSegment;   // 当天的节次 (例如 1-10)

    public static final int TOTAL_WEEKS = 18;
    public static final int DAYS_PER_WEEK = 5;
    public static final int SLOTS_PER_DAY = 10;

    public TimeSlot(int week, int dayOfWeek, int timeSegment) {
        this.week = week;
        this.dayOfWeek = dayOfWeek;
        this.timeSegment = timeSegment;
    }

    public int getWeek() {
        return week;
    }

    public int getDayOfWeek() {
        return dayOfWeek;
    }

    public int getTimeSegment() {
        return timeSegment;
    }

    /**
     * 获取下一个连续的时间片（按节次→天数→周数的顺序递增）
     * @return 下一个时间片，如果当前是最后一个则返回null
     */
    public TimeSlot getNextSlot() {
        // 1. 先尝试递增节次
        if (timeSegment < SLOTS_PER_DAY) {
            return new TimeSlot(week, dayOfWeek, timeSegment + 1);
        }

        // 2. 节次已达上限，尝试递增天数（仅在工作日范围内）
        if (dayOfWeek < DAYS_PER_WEEK) {
            return new TimeSlot(week, dayOfWeek + 1, 1); // 新的一天从第1节开始
        }

        // 3. 天数已达上限，尝试递增周数
        if (week < TOTAL_WEEKS) {
            return new TimeSlot(week + 1, 1, 1); // 新的一周从周一第1节开始
        }

        // 4. 已到最后一个时间片
        return null;
    }
    /**
     * 生成一个用于哈希表键的唯一字符串表示。
     * 格式: "W{周}-D{天}-S{节}"，例如 "W1-D1-S1"
     */
    @Override
    public String toString() {
        return "W" + week + "-D" + dayOfWeek + "-S" + timeSegment;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TimeSlot timeSlot = (TimeSlot) o;
        return week == timeSlot.week && dayOfWeek == timeSlot.dayOfWeek && timeSegment == timeSlot.timeSegment;
    }

    @Override
    public int hashCode() {
        return Objects.hash(week, dayOfWeek, timeSegment);
    }
}