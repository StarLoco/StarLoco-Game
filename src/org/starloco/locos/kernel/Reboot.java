package org.starloco.locos.kernel;

import java.time.DayOfWeek;
import java.util.Calendar;

public class Reboot {

    private static short remainingHours, remainingMinutes;

    public void initialize() {
        check();
    }

    public static boolean check() {
        Calendar calendar = Calendar.getInstance();
        DayOfWeek today = fromCalendarDay(calendar.get(Calendar.DAY_OF_WEEK));

        int actualHour = calendar.get(Calendar.HOUR_OF_DAY);
        int actualMinute = calendar.get(Calendar.MINUTE);
        int totalMinutes = actualHour * 60 + actualMinute;

        final int targetMinuteOfDay = (4 * 60) + 59;
        final int minutesPerDay = 24 * 60;

        int minutesUntilTarget = -1;
        for (int offset = 0; offset <= 7; offset++) {
            DayOfWeek candidate = today.plus(offset);
            if (!Config.autoRebootDays.contains(candidate)) {
                continue;
            }

            int candidateMinutes = targetMinuteOfDay - totalMinutes + (offset * minutesPerDay);
            if (offset == 0 && candidateMinutes < 0) {
                continue;
            }

            if (candidateMinutes >= 0) {
                minutesUntilTarget = candidateMinutes;
                break;
            }
        }

        if (minutesUntilTarget < 0) {
            minutesUntilTarget = ((targetMinuteOfDay - totalMinutes) % minutesPerDay + minutesPerDay) % minutesPerDay;
        }

        Reboot.remainingHours = (short) (minutesUntilTarget / 60);
        Reboot.remainingMinutes = (short) (minutesUntilTarget % 60);

        return Config.autoRebootDays.contains(today) && totalMinutes == targetMinuteOfDay;
    }

    private static DayOfWeek fromCalendarDay(int calendarDay) {
        return DayOfWeek.of(calendarDay == Calendar.SUNDAY ? 7 : calendarDay - 1);
    }

    public static String toStr() {
        String im = "Im115;";
        if (Reboot.remainingHours == 0) {
            im += Reboot.remainingMinutes + (Reboot.remainingMinutes > 1 ? " minutes" : " minute");
        } else {
            im += Reboot.remainingHours + (Reboot.remainingHours > 1 ? " heures et " : " heure et ");
            im += Reboot.remainingMinutes + (Reboot.remainingMinutes > 1 ? " minutes" : " minute");
        }
        return im;
    }
}