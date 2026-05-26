package ru.sportik;

import ru.sportik.data.CsvSportFacilityParser;
import ru.sportik.db.SportFacilityDatabase;
import ru.sportik.model.RegionSportCount;
import ru.sportik.model.SportFacility;
import ru.sportik.report.ReportImageWriter;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public class Main {
    private static final Path CSV_PATH = Path.of("Объекты спорта.csv");
    private static final Path DATABASE_PATH = Path.of("sport_facilities.db");
    private static final Path SCREENSHOTS_DIR = Path.of("screenshots");

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.forLanguageTag("ru-RU"));

        CsvSportFacilityParser parser = new CsvSportFacilityParser();
        List<SportFacility> facilities = parser.parse(CSV_PATH);

        try (SportFacilityDatabase database = new SportFacilityDatabase(DATABASE_PATH)) {
            database.recreateSchema();
            database.saveAll(facilities);

            List<RegionSportCount> counts = database.findRegionCountsWithMoscowMerged();
            double average = database.findAverageCountWithMoscowMerged();
            List<RegionSportCount> topThree = database.findTopRegionsWithMoscowMerged(3);

            String report = buildConsoleReport(facilities.size(), counts, average, topThree);
            System.out.print(report);

            ReportImageWriter imageWriter = new ReportImageWriter(SCREENSHOTS_DIR);
            imageWriter.writeConsoleScreenshot("console_output.png", report);
            imageWriter.writeHistogram("histogram_regions.png", counts);
        }
    }

    private static String buildConsoleReport(
            int importedRows,
            List<RegionSportCount> counts,
            double average,
            List<RegionSportCount> topThree
    ) {
        StringBuilder report = new StringBuilder();
        report.append("Отчет по CSV-файлу \"Объекты спорта.csv\"").append(System.lineSeparator());
        report.append("========================================").append(System.lineSeparator());
        report.append("Импортировано объектов спорта: ").append(importedRows).append(System.lineSeparator());
        report.append("Регионов после объединения Москвы и Московской области: ")
                .append(counts.size())
                .append(System.lineSeparator())
                .append(System.lineSeparator());

        report.append("Среднее количество объектов спорта в регионах: ")
                .append(String.format(Locale.forLanguageTag("ru-RU"), "%.2f", average))
                .append(System.lineSeparator())
                .append(System.lineSeparator());

        report.append("Топ-3 региона по количеству объектов спорта:").append(System.lineSeparator());
        for (int i = 0; i < topThree.size(); i++) {
            RegionSportCount item = topThree.get(i);
            report.append(i + 1)
                    .append(". ")
                    .append(item.regionName())
                    .append(" - ")
                    .append(item.count())
                    .append(System.lineSeparator());
        }

        report.append(System.lineSeparator());
        report.append("Диаграмма сохранена: screenshots/histogram_regions.png").append(System.lineSeparator());
        report.append("Скриншот консольного вывода сохранен: screenshots/console_output.png").append(System.lineSeparator());
        return report.toString();
    }
}
