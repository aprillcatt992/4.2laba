package org.cloud.service.repository;

import org.cloud.service.exception.DataAccessException;
import org.cloud.service.model.BackupOption;
import org.cloud.service.model.CloudStorage;
import org.cloud.service.model.CorporateCloudStorage;
import org.cloud.service.model.UserCloudStorage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * DAO-слой: хранение подписок в H2 через JDBC.
 * Все SQLException оборачиваются в непроверяемое DataAccessException,
 * чтобы бизнес-логика не зависела от SQL.
 */
public class CloudStorageRepository {

    /** Файловая БД рядом с рабочей директорией (создастся сама при первом запуске). */
    public static final String DEFAULT_URL = "jdbc:h2:./data/cloudservice_db";

    private final String jdbcUrl;

    public CloudStorageRepository() {
        this(DEFAULT_URL);
    }

    public CloudStorageRepository(String jdbcUrl) {
        this.jdbcUrl = jdbcUrl;
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, "sa", "");
    }

    /** Создаёт таблицы из schema.sql, если их ещё нет. */
    public void initDatabase() {
        try (Connection conn = getConnection();
             Statement st = conn.createStatement()) {
            String script = readResource("/schema.sql");
            for (String sql : script.split(";")) {
                String trimmed = sql.trim();
                if (!trimmed.isEmpty()) {
                    st.execute(trimmed);
                }
            }
        } catch (SQLException | IOException e) {
            throw new DataAccessException("Не удалось инициализировать схему БД", e);
        }
    }

    /** Сохранение (MERGE по email): сама подписка + её опции одной транзакцией. */
    public void save(String email, CloudStorage sub) {
        String merge = """
                MERGE INTO subscriptions (email, phone, owner_name, sub_type, tariff,
                                          plan_name, base_price, licenses_count, balance)
                KEY(email) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(merge)) {
                ps.setString(1, email);
                ps.setString(2, sub.getPhone());
                ps.setString(3, sub.getOwnerName());
                ps.setString(4, sub instanceof CorporateCloudStorage ? "CORPORATE" : "USER");
                ps.setString(5, sub.getTariff());
                ps.setString(6, sub.getName());
                ps.setDouble(7, sub.getBasePrice());
                ps.setInt(8, sub instanceof CorporateCloudStorage corp
                        ? corp.getActiveLicensesCount() : 1);
                ps.setDouble(9, sub.getBalance());
                ps.executeUpdate();
            }
            try (PreparedStatement del = conn.prepareStatement(
                    "DELETE FROM subscription_options WHERE email = ?")) {
                del.setString(1, email);
                del.executeUpdate();
            }
            try (PreparedStatement ins = conn.prepareStatement(
                    "INSERT INTO subscription_options (email, option_name, option_cost) VALUES (?, ?, ?)")) {
                for (BackupOption option : sub.getAppliedOptions()) {
                    ins.setString(1, email);
                    ins.setString(2, option.getName());
                    ins.setDouble(3, option.getCost());
                    ins.addBatch();
                }
                ins.executeBatch();
            }
            conn.commit();
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка сохранения подписки " + email, e);
        }
    }

    public Optional<CloudStorage> findByEmail(String email) {
        String sql = "SELECT * FROM subscriptions WHERE email = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    CloudStorage sub = mapRow(rs);
                    sub.setEmail(email);
                    loadOptions(conn, sub);
                    return Optional.of(sub);
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка поиска подписки " + email, e);
        }
    }

    public List<CloudStorage> findAll() {
        String sql = "SELECT * FROM subscriptions";
        List<CloudStorage> result = new ArrayList<>();
        try (Connection conn = getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                CloudStorage sub = mapRow(rs);
                sub.setEmail(rs.getString("email"));
                loadOptions(conn, sub);
                result.add(sub);
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка загрузки списка подписок", e);
        }
    }

    public List<String> findAllEmails() {
        String sql = "SELECT email FROM subscriptions";
        List<String> result = new ArrayList<>();
        try (Connection conn = getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                result.add(rs.getString("email"));
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка загрузки списка email", e);
        }
    }

    /** Восстанавливает объект подписки из строки таблицы по колонке sub_type. */
    private CloudStorage mapRow(ResultSet rs) throws SQLException {
        String type = rs.getString("sub_type");
        String planName = rs.getString("plan_name");
        double basePrice = rs.getDouble("base_price");
        String tariff = rs.getString("tariff");
        String owner = rs.getString("owner_name");
        String phone = rs.getString("phone");
        CloudStorage sub;
        if ("CORPORATE".equals(type)) {
            sub = new CorporateCloudStorage(planName, basePrice, tariff,
                    rs.getInt("licenses_count"), owner, phone);
        } else {
            sub = new UserCloudStorage(planName, basePrice, tariff, owner, phone);
        }
        sub.deposit(rs.getDouble("balance"));
        return sub;
    }

    private void loadOptions(Connection conn, CloudStorage sub) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT option_name, option_cost FROM subscription_options WHERE email = ?")) {
            ps.setString(1, sub.getEmail());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    sub.addOption(new BackupOption(rs.getString("option_name"), rs.getDouble("option_cost")));
                }
            }
        }
    }

    private String readResource(String name) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(name)) {
            if (in == null) {
                throw new IOException("Ресурс не найден: " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}