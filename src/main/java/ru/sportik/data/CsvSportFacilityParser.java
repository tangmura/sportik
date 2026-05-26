package ru.sportik.data;

import ru.sportik.model.Address;
import ru.sportik.model.Region;
import ru.sportik.model.SportFacility;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class CsvSportFacilityParser {
    private static final Charset WINDOWS_1251 = Charset.forName("windows-1251");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    public List<SportFacility> parse(Path csvPath) throws IOException {
        List<SportFacility> facilities = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(csvPath, WINDOWS_1251)) {
            String line = reader.readLine();
            int lineNumber = 1;

            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) {
                    continue;
                }
                facilities.add(parseLine(line, lineNumber));
            }
        }

        return facilities;
    }

    private SportFacility parseLine(String line, int lineNumber) {
        int firstComma = line.indexOf(',');
        if (firstComma < 1) {
            throw new IllegalArgumentException("Не удалось распарсить строку CSV " + lineNumber + ": " + line);
        }

        int registryNumber = Integer.parseInt(line.substring(0, firstComma));
        String rest = line.substring(firstComma + 1).trim();

        LocalDate registryDate = null;
        String dateSuffix = findDateSuffix(rest);
        if (dateSuffix != null) {
            registryDate = LocalDate.parse(dateSuffix, DATE_FORMAT);
            rest = rest.substring(0, rest.length() - dateSuffix.length() - 3);
        } else if (rest.endsWith(",")) {
            rest = rest.substring(0, rest.length() - 1);
        }

        FieldSplit addressSplit = splitLastField(rest);
        FieldSplit regionSplit = splitLastField(addressSplit.before());

        String name = valueOrDefault(stripOuterQuotes(regionSplit.before().trim()), "Без названия");
        String regionName = normalizeRegion(valueOrDefault(stripOuterQuotes(regionSplit.field().trim()), "Не указан"));
        String addressText = valueOrDefault(stripOuterQuotes(addressSplit.field().trim()), "Адрес не указан");

        return new SportFacility(
                registryNumber,
                name,
                new Region(regionName),
                new Address(addressText),
                registryDate
        );
    }

    private FieldSplit splitLastField(String value) {
        if (value.isEmpty()) {
            return new FieldSplit("", "");
        }

        int delimiter = value.lastIndexOf(",\"");
        if (delimiter >= 0) {
            return new FieldSplit(value.substring(0, delimiter), value.substring(delimiter + 1));
        }

        delimiter = value.lastIndexOf(',');
        if (delimiter >= 0) {
            return new FieldSplit(value.substring(0, delimiter), value.substring(delimiter + 1));
        }

        return new FieldSplit("", value);
    }

    private String stripOuterQuotes(String value) {
        if (value.length() >= 2 && value.charAt(0) == '"' && value.charAt(value.length() - 1) == '"') {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private String findDateSuffix(String value) {
        if (value.length() < 13 || !value.endsWith("\"")) {
            return null;
        }
        String suffix = value.substring(value.length() - 13);
        if (!suffix.matches(",\"\\d{2}\\.\\d{2}\\.\\d{4}\"")) {
            return null;
        }
        return suffix.substring(2, 12);
    }

    private String normalizeRegion(String region) {
        if (region.equals("г. Москва") || region.equals("город Москва")) {
            return "Москва";
        }
        return region;
    }

    private String valueOrDefault(String value, String defaultValue) {
        return value.isBlank() ? defaultValue : value;
    }

    private record FieldSplit(String before, String field) {
    }
}
