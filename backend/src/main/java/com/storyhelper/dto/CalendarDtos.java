package com.storyhelper.dto;

import java.time.LocalDateTime;
import java.util.List;

/** A series' custom calendar: weeks, months and years for reading its day numbers as dates. */
public final class CalendarDtos {

    private CalendarDtos() {
    }

    public record Month(String name, Integer days) {
    }

    /** A date in the calendar; month and day count from 1. */
    public record DateParts(Integer year, Integer month, Integer day) {
    }

    /**
     * Months are in order through the year and every year has the same months. The week is the list of
     * weekday names. dayZero is the date of day 0 (the first chapter that isn't a prelude), and
     * dayZeroWeekday the index into weekdays of the day of the week it falls on.
     */
    public record CalendarRequest(String name, String yearSuffix, List<Month> months, List<String> weekdays,
                                  DateParts dayZero, Integer dayZeroWeekday) {
    }

    public record CalendarResponse(Long id, Long seriesId, String name, String yearSuffix, List<Month> months,
                                   List<String> weekdays, DateParts dayZero, int dayZeroWeekday, int daysPerYear,
                                   LocalDateTime createdAt, LocalDateTime updatedAt) {
    }
}
