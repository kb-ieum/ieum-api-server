package com.kbieum.backend.nlu.postprocess;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 2단계 중 날짜·시각 정규화. docs/backend/04-conversation-pipeline.md 2-4절 표의 예시
 * (화요일/다음 주 수요일/모레/글피/이번 달 말/3시(→오후)/아침·점심·저녁)를 처리한다.
 * "시각이 없으면 비워둔다" — 매칭되는 표현이 없으면 아무것도 치환하지 않는다.
 *
 * <p>{@link Clock}은 {@code conversation.session.SessionClockConfig}가 등록한 공유 빈을
 * 그대로 재사용한다 — 중복 빈 등록을 피하기 위함이다.
 */
@Component
class DateTimeNormalizer {

    private static final Map<Character, DayOfWeek> WEEKDAY_CHARS = Map.of(
            '월', DayOfWeek.MONDAY, '화', DayOfWeek.TUESDAY, '수', DayOfWeek.WEDNESDAY,
            '목', DayOfWeek.THURSDAY, '금', DayOfWeek.FRIDAY, '토', DayOfWeek.SATURDAY, '일', DayOfWeek.SUNDAY
    );

    private static final Pattern WEEKDAY = Pattern.compile("(다음\\s*주\\s*)?([월화수목금토일])요일");
    private static final Pattern RELATIVE_DAY = Pattern.compile("모레|글피|오늘|내일");
    private static final Pattern END_OF_MONTH = Pattern.compile("이번\\s*달\\s*말");
    private static final Pattern HOUR = Pattern.compile("(오전|오후)?\\s*(\\d{1,2})\\s*시");
    private static final Pattern TIME_OF_DAY = Pattern.compile("아침|점심(?:\\s*때)?|저녁");

    private static final Map<String, Integer> RELATIVE_DAY_OFFSETS = Map.of("오늘", 0, "내일", 1, "모레", 2, "글피", 3);
    private static final Map<String, Integer> TIME_OF_DAY_HOURS = Map.of("아침", 9, "점심", 12, "저녁", 18);

    private final Clock clock;

    DateTimeNormalizer(Clock clock) {
        this.clock = clock;
    }

    List<Normalization> normalize(StringBuilder text) {
        List<Normalization> normalizations = new ArrayList<>();
        LocalDate today = LocalDate.now(clock);

        applyPattern(text, WEEKDAY, matcher -> {
            DayOfWeek target = WEEKDAY_CHARS.get(matcher.group(2).charAt(0));
            boolean nextWeek = matcher.group(1) != null;
            LocalDate date = nextWeekDate(today, target, nextWeek);
            return date.toString();
        }, NormalizationType.DATE, normalizations);

        applyPattern(text, RELATIVE_DAY, matcher -> {
            Integer offset = RELATIVE_DAY_OFFSETS.get(matcher.group());
            return today.plusDays(offset).toString();
        }, NormalizationType.DATE, normalizations);

        applyPattern(text, END_OF_MONTH, matcher -> today.with(TemporalAdjusters.lastDayOfMonth()).toString(),
                NormalizationType.DATE, normalizations);

        applyPattern(text, TIME_OF_DAY, matcher -> String.format("%02d:00", TIME_OF_DAY_HOURS.get(
                matcher.group().startsWith("점심") ? "점심" : matcher.group())), NormalizationType.TIME, normalizations);

        applyPattern(text, HOUR, matcher -> {
            int hour = Integer.parseInt(matcher.group(2));
            if (hour < 1 || hour > 12) {
                return null;
            }
            String meridiem = matcher.group(1);
            boolean isAm = "오전".equals(meridiem);
            int hour24 = hour % 12 + (isAm ? 0 : 12); // 명시 없으면 오후로 해석.
            return String.format("%02d:00", hour24);
        }, NormalizationType.TIME, normalizations);

        return normalizations;
    }

    private LocalDate nextWeekDate(LocalDate today, DayOfWeek target, boolean nextWeek) {
        if (!nextWeek) {
            int diff = Math.floorMod(target.getValue() - today.getDayOfWeek().getValue(), 7);
            return today.plusDays(diff);
        }
        LocalDate thisWeekMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate nextWeekMonday = thisWeekMonday.plusWeeks(1);
        return nextWeekMonday.plusDays(target.getValue() - DayOfWeek.MONDAY.getValue());
    }

    private void applyPattern(StringBuilder text, Pattern pattern, java.util.function.Function<Matcher, String> toReplacement,
                               NormalizationType type, List<Normalization> normalizations) {
        Matcher matcher = pattern.matcher(text);
        StringBuilder result = new StringBuilder();
        int lastEnd = 0;
        while (matcher.find()) {
            String replacement = toReplacement.apply(matcher);
            if (replacement == null) {
                continue;
            }
            result.append(text, lastEnd, matcher.start());
            result.append(replacement);
            lastEnd = matcher.end();
            normalizations.add(new Normalization(type, matcher.group(), replacement));
        }
        result.append(text, lastEnd, text.length());
        text.setLength(0);
        text.append(result);
    }
}
