package com.storyhelper.service;

import com.storyhelper.dto.CalendarDtos.DateParts;
import com.storyhelper.dto.CalendarDtos.Month;

import java.util.List;

/**
 * Date arithmetic in a custom calendar whose years all have the same months. Dates are counted as a
 * single day index from the first day of year 0, so negative years work the same way as positive ones.
 */
public final class CalendarMath {

    private CalendarMath() {
    }

    public static long dayIndex(List<Month> months, DateParts date) {
        long daysPerYear = daysPerYear(months);
        long index = date.year() * daysPerYear;
        for (int m = 0; m < date.month() - 1; m++) {
            index += months.get(m).days();
        }
        return index + date.day() - 1;
    }

    public static DateParts fromIndex(List<Month> months, long index) {
        long daysPerYear = daysPerYear(months);
        long year = Math.floorDiv(index, daysPerYear);
        long rest = Math.floorMod(index, daysPerYear);
        int month = 0;
        while (rest >= months.get(month).days()) {
            rest -= months.get(month).days();
            month++;
        }
        return new DateParts(Math.toIntExact(year), month + 1, (int) rest + 1);
    }

    public static DateParts plusDays(List<Month> months, DateParts date, long days) {
        return fromIndex(months, dayIndex(months, date) + days);
    }

    public static long daysPerYear(List<Month> months) {
        return months.stream().mapToLong(Month::days).sum();
    }
}
