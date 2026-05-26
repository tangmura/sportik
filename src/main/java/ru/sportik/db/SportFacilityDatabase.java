package ru.sportik.db;

import ru.sportik.model.SportFacility;
import ru.sportik.model.RegionSportCount;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SportFacilityDatabase implements AutoCloseable {
    private static final String MERGED_REGION_EXPRESSION = """
            CASE
                WHEN r.name IN ('Москва', 'Московская область') THEN 'Москва и Московская область'
                ELSE r.name
            END
            """;

    private final Connection connection;

    public SportFacilityDatabase(Path databasePath) throws SQLException {
        this.connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath.toAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
    }

    public void recreateSchema() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE IF EXISTS sport_facilities");
            statement.execute("DROP TABLE IF EXISTS addresses");
            statement.execute("DROP TABLE IF EXISTS regions");

            statement.execute("""
                    CREATE TABLE regions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL UNIQUE
                    )
                    """);
            statement.execute("""
                    CREATE TABLE addresses (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        full_address TEXT NOT NULL,
                        region_id INTEGER NOT NULL,
                        UNIQUE(full_address, region_id),
                        FOREIGN KEY(region_id) REFERENCES regions(id)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE sport_facilities (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        registry_number INTEGER NOT NULL UNIQUE,
                        name TEXT NOT NULL,
                        region_id INTEGER NOT NULL,
                        address_id INTEGER NOT NULL,
                        registry_date TEXT,
                        FOREIGN KEY(region_id) REFERENCES regions(id),
                        FOREIGN KEY(address_id) REFERENCES addresses(id)
                    )
                    """);
        }
    }

    public void saveAll(List<SportFacility> facilities) throws SQLException {
        Map<String, Integer> regionIds = new HashMap<>();
        Map<String, Integer> addressIds = new HashMap<>();

        connection.setAutoCommit(false);
        try {
            for (SportFacility facility : facilities) {
                int regionId = regionIds.computeIfAbsent(
                        facility.getRegion().getName(),
                        name -> uncheckedGetOrCreateRegion(name)
                );

                String addressKey = regionId + "|" + facility.getAddress().getFullAddress();
                int addressId = addressIds.computeIfAbsent(
                        addressKey,
                        key -> uncheckedGetOrCreateAddress(facility.getAddress().getFullAddress(), regionId)
                );

                insertSportFacility(facility, regionId, addressId);
            }
            connection.commit();
        } catch (RuntimeException | SQLException exception) {
            connection.rollback();
            throw exception;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    public List<RegionSportCount> findRegionCountsWithMoscowMerged() throws SQLException {
        String sql = """
                SELECT %s AS region_name, COUNT(*) AS facility_count
                FROM sport_facilities sf
                JOIN regions r ON r.id = sf.region_id
                GROUP BY region_name
                ORDER BY facility_count DESC, region_name
                """.formatted(MERGED_REGION_EXPRESSION);
        return readRegionCounts(sql);
    }

    public double findAverageCountWithMoscowMerged() throws SQLException {
        String sql = """
                SELECT AVG(facility_count) AS average_count
                FROM (
                    SELECT %s AS region_name, COUNT(*) AS facility_count
                    FROM sport_facilities sf
                    JOIN regions r ON r.id = sf.region_id
                    GROUP BY region_name
                )
                """.formatted(MERGED_REGION_EXPRESSION);

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            return resultSet.next() ? resultSet.getDouble("average_count") : 0.0;
        }
    }

    public List<RegionSportCount> findTopRegionsWithMoscowMerged(int limit) throws SQLException {
        String sql = """
                SELECT %s AS region_name, COUNT(*) AS facility_count
                FROM sport_facilities sf
                JOIN regions r ON r.id = sf.region_id
                GROUP BY region_name
                ORDER BY facility_count DESC, region_name
                LIMIT ?
                """.formatted(MERGED_REGION_EXPRESSION);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            return readRegionCounts(statement);
        }
    }

    private List<RegionSportCount> readRegionCounts(String sql) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            return readRegionCounts(resultSet);
        }
    }

    private List<RegionSportCount> readRegionCounts(PreparedStatement statement) throws SQLException {
        try (ResultSet resultSet = statement.executeQuery()) {
            return readRegionCounts(resultSet);
        }
    }

    private List<RegionSportCount> readRegionCounts(ResultSet resultSet) throws SQLException {
        List<RegionSportCount> counts = new ArrayList<>();
        while (resultSet.next()) {
            counts.add(new RegionSportCount(
                    resultSet.getString("region_name"),
                    resultSet.getInt("facility_count")
            ));
        }
        return counts;
    }

    private int uncheckedGetOrCreateRegion(String name) {
        try {
            return getOrCreateRegion(name);
        } catch (SQLException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private int getOrCreateRegion(String name) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT OR IGNORE INTO regions(name) VALUES (?)"
        )) {
            insert.setString(1, name);
            insert.executeUpdate();
        }

        try (PreparedStatement select = connection.prepareStatement("SELECT id FROM regions WHERE name = ?")) {
            select.setString(1, name);
            try (ResultSet resultSet = select.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getInt("id");
                }
            }
        }
        throw new SQLException("Регион не найден после вставки: " + name);
    }

    private int uncheckedGetOrCreateAddress(String fullAddress, int regionId) {
        try {
            return getOrCreateAddress(fullAddress, regionId);
        } catch (SQLException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private int getOrCreateAddress(String fullAddress, int regionId) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT OR IGNORE INTO addresses(full_address, region_id) VALUES (?, ?)"
        )) {
            insert.setString(1, fullAddress);
            insert.setInt(2, regionId);
            insert.executeUpdate();
        }

        try (PreparedStatement select = connection.prepareStatement(
                "SELECT id FROM addresses WHERE full_address = ? AND region_id = ?"
        )) {
            select.setString(1, fullAddress);
            select.setInt(2, regionId);
            try (ResultSet resultSet = select.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getInt("id");
                }
            }
        }
        throw new SQLException("Адрес не найден после вставки: " + fullAddress);
    }

    private void insertSportFacility(SportFacility facility, int regionId, int addressId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO sport_facilities(registry_number, name, region_id, address_id, registry_date)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setInt(1, facility.getRegistryNumber());
            statement.setString(2, facility.getName());
            statement.setInt(3, regionId);
            statement.setInt(4, addressId);
            statement.setString(5, facility.getRegistryDate() == null ? null : facility.getRegistryDate().toString());
            statement.executeUpdate();
        }
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
