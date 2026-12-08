// SPDX-License-Identifier: GPL-3.0-or-later
package wasteschedule;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the response of Home Assistant's calendar.get_events and formats dates. Plain Java without java.time, so it
 * runs on Android 7 and in the JVM tests.
 */
final class Agenda {
    static final Locale GERMAN = Locale.GERMANY;

    /** One calendar event. Times are epoch milliseconds, an all-day end is exclusive like in Home Assistant. */
    static final class Event implements Comparable<Event> {
        final String summary;
        final String location;
        final long start;
        final long end;
        final boolean allDay;

        Event(String summary, String location, long start, long end, boolean allDay) {
            this.summary = summary;
            this.location = location;
            this.start = start;
            this.end = Math.max(start, end);
            this.allDay = allDay;
        }

        @Override public int compareTo(Event other) {
            if (start != other.start) return start < other.start ? -1 : 1;
            if (allDay != other.allDay) return allDay ? -1 : 1;
            return summary.compareToIgnoreCase(other.summary);
        }
    }

    private static final Pattern DATE = Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})");
    private static final Pattern DATE_TIME = Pattern.compile(
        "(\\d{4})-(\\d{2})-(\\d{2})[T ](\\d{2}):(\\d{2})(?::(\\d{2})(?:\\.\\d+)?)?\\s*(Z|[+-]\\d{2}:?\\d{2})?");

    private Agenda() {}

    // ---- Request -------------------------------------------------------------------------------------------------

    /** Midnight at the start of the local day that holds {@code time}, plus {@code days} days. */
    static long startOfDay(long time, int days, TimeZone zone) {
        Calendar calendar = Calendar.getInstance(zone, GERMAN);
        calendar.setTimeInMillis(time);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        calendar.add(Calendar.DAY_OF_MONTH, days);
        return calendar.getTimeInMillis();
    }

    /** ISO 8601 with the zone's offset, the form calendar.get_events accepts, such as 2026-12-08T19:31:00+01:00. */
    static String iso(long time, TimeZone zone) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);
        format.setTimeZone(zone);
        int offset = zone.getOffset(time) / 60000;
        char sign = offset < 0 ? '-' : '+';
        offset = Math.abs(offset);
        return format.format(new Date(time)) + String.format(Locale.ROOT, "%c%02d:%02d", sign, offset / 60, offset % 60);
    }

    static String dayKey(long time, TimeZone zone) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        format.setTimeZone(zone);
        return format.format(new Date(time));
    }

    // ---- Parsing -------------------------------------------------------------------------------------------------

    /**
     * Reads the events of {@code entity} from a call_service result: {@code {response: {calendar.x: {events: [...]}}}}.
     * Events that cannot be read are skipped. Returns them sorted.
     */
    static List<Event> parse(Object result, String entity, TimeZone zone) {
        Map<?, ?> response = map(map(result).get("response"));
        Object events = map(response.get(entity)).get("events");
        if (!(events instanceof List)) {
            // Some versions answer for the only calendar asked without naming it twice.
            if (response.size() == 1) events = map(response.values().iterator().next()).get("events");
        }
        List<Event> parsed = new ArrayList<>();
        if (!(events instanceof List)) return parsed;
        for (Object item : (List<?>) events) {
            Map<?, ?> event = map(item);
            String startText = text(event.get("start"));
            String endText = text(event.get("end"));
            boolean allDay = DATE.matcher(startText).matches();
            Long start = parseTime(startText, zone);
            if (start == null) continue;
            Long end = parseTime(endText, zone);
            if (end == null) end = allDay ? startOfDay(start, 1, zone) : start;
            String summary = text(event.get("summary")).trim();
            if (summary.isEmpty()) summary = "(Ohne Titel)";
            parsed.add(new Event(summary, text(event.get("location")).trim(), start, end, allDay));
        }
        Collections.sort(parsed);
        return parsed;
    }

    /** A date (local midnight) or a date and time with or without an offset (local when none). Null if unreadable. */
    static Long parseTime(String text, TimeZone zone) {
        if (text == null) return null;
        text = text.trim();
        Matcher date = DATE.matcher(text);
        if (date.matches()) {
            Calendar calendar = Calendar.getInstance(zone, GERMAN);
            calendar.clear();
            calendar.set(num(date.group(1)), num(date.group(2)) - 1, num(date.group(3)), 0, 0, 0);
            return calendar.getTimeInMillis();
        }
        Matcher time = DATE_TIME.matcher(text);
        if (!time.matches()) return null;
        String offset = time.group(7);
        TimeZone parsedZone = zone;
        if (offset != null) {
            if (offset.equals("Z")) parsedZone = TimeZone.getTimeZone("UTC");
            else {
                String digits = offset.replace(":", "");
                parsedZone = TimeZone.getTimeZone("GMT" + digits.substring(0, 3) + ":" + digits.substring(3));
            }
        }
        Calendar calendar = Calendar.getInstance(parsedZone, GERMAN);
        calendar.clear();
        calendar.set(num(time.group(1)), num(time.group(2)) - 1, num(time.group(3)),
            num(time.group(4)), num(time.group(5)), time.group(6) == null ? 0 : num(time.group(6)));
        return calendar.getTimeInMillis();
    }

    // ---- Formatting ----------------------------------------------------------------------------------------------

    static String clock(long time, TimeZone zone) {
        SimpleDateFormat format = new SimpleDateFormat("HH:mm", GERMAN);
        format.setTimeZone(zone);
        return format.format(new Date(time));
    }

    static String shortDate(long time, TimeZone zone) {
        SimpleDateFormat format = new SimpleDateFormat("EE d.M.", GERMAN);
        format.setTimeZone(zone);
        return format.format(new Date(time));
    }

    // ---- Helpers -------------------------------------------------------------------------------------------------

    static Map<?, ?> map(Object value) {
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }

    static String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static int num(String text) {
        return Integer.parseInt(text);
    }
}
