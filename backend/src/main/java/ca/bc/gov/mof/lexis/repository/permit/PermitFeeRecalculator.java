package ca.bc.gov.mof.lexis.repository.permit;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.Comparator;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * THE.LEXIS.SET_FIL_CALULATED_VALUES in app SQL: the same values on the same rows, from one query
 * and batched updates.
 */
public final class PermitFeeRecalculator {

  static final String RECALCULATION_SQL = loadSql("sql/permit-fee-recalculation.sql");
  static final int PERMIT_BIND_COUNT = countBinds(RECALCULATION_SQL);

  static final String UPDATE_SCALE_FEES =
      """
      UPDATE THE.EXPORT_SCALE_DETAIL
         SET AVERAGE_MARKET_PRICE = ?,
             ESTIMATED_WINNING_BID = ?,
             FEE_IN_LIEU = ?,
             MULTIPLICATION_FACTOR = ?,
             SCALE_DETAIL_FEE = ?,
             UPDATE_USERID = ?,
             UPDATE_TIMESTAMP = ?
       WHERE EXPORT_SCALE_DETAIL_ID = ?
      """;

  // The procedure's own rule, checked against the row as it is now: a null rate stays null.
  static final String UPDATE_SCALE_OVERRIDE_RATE =
      """
      UPDATE THE.EXPORT_SCALE_DETAIL
         SET EXEMPTION_OVERRIDE_RATE = ?
       WHERE EXPORT_SCALE_DETAIL_ID = ?
         AND EXEMPTION_OVERRIDE_RATE <> ?
      """;

  static final String UPDATE_PACKAGE_FEE =
      """
      UPDATE THE.EXPORT_PACKAGE
         SET PACKAGE_FEE = ?,
             UPDATE_USERID = ?,
             UPDATE_TIMESTAMP = ?
       WHERE PACKAGE_NUMBER = ?
      """;

  static final String UPDATE_PERMIT_TOTAL_FEE =
      """
      UPDATE THE.EXPORT_PERMIT_DETAIL
         SET PERMIT_TOTAL_FEE = ?
       WHERE EXPORT_PERMIT_DETAIL_NUMBER = ?
      """;

  private static final String KIND_LINE = "LINE";
  private static final String KIND_PACKAGE = "PACKAGE";
  private static final String KIND_PERMIT = "PERMIT";
  private static final String KIND_ERROR = "ERROR";

  private final JdbcTemplate jdbcTemplate;

  public PermitFeeRecalculator(JdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  public void recalculate(long permitNumber) {
    List<FeeRow> rows =
        jdbcTemplate.query(
            RECALCULATION_SQL,
            ps -> {
              for (int index = 1; index <= PERMIT_BIND_COUNT; index++) {
                ps.setLong(index, permitNumber);
              }
            },
            (rs, rowNum) ->
                new FeeRow(
                    rs.getString("KIND"),
                    rs.getString("ITEM_KEY"),
                    rs.getBigDecimal("AMV"),
                    rs.getBigDecimal("EWB"),
                    rs.getBigDecimal("FIL"),
                    rs.getBigDecimal("MF"),
                    rs.getBigDecimal("FEE"),
                    rs.getBigDecimal("OVERRIDE_RATE"),
                    rs.getString("UPDATE_USERID"),
                    rs.getTimestamp("UPDATE_TIMESTAMP"),
                    rs.getString("ERROR_DETAIL")));

    // The procedure raised in these cases (NO_DATA_FOUND, ORA-01722 or ORA-06502), failing the save.
    if (rows.isEmpty()) {
      throw new DataRetrievalFailureException(
          "Permit " + permitNumber + " was not found for its fee recalculation.");
    }
    rows.stream()
        .filter(row -> KIND_ERROR.equals(row.kind()))
        .findFirst()
        .ifPresent(
            row -> {
              throw new DataIntegrityViolationException(
                  "Fees can't be calculated for permit "
                      + permitNumber
                      + " ("
                      + row.errorDetail()
                      + ").");
            });

    List<FeeRow> lines = rows.stream().filter(row -> KIND_LINE.equals(row.kind())).toList();
    // In package order, as the procedure's cursor wrote them, so concurrent saves lock alike.
    List<FeeRow> packages =
        rows.stream()
            .filter(row -> KIND_PACKAGE.equals(row.kind()))
            .sorted(
                Comparator.comparing(
                    FeeRow::itemKey, Comparator.nullsFirst(Comparator.naturalOrder())))
            .toList();
    FeeRow permit =
        rows.stream()
            .filter(row -> KIND_PERMIT.equals(row.kind()))
            .findFirst()
            .orElseThrow(
                () ->
                    new DataRetrievalFailureException(
                        "Permit " + permitNumber + " returned no fee total."));

    if (!lines.isEmpty()) {
      int[][] updatedRows =
          jdbcTemplate.batchUpdate(
              UPDATE_SCALE_FEES,
              lines,
              lines.size(),
              (ps, line) -> {
                setDecimal(ps, 1, line.amv());
                setDecimal(ps, 2, line.ewb());
                setDecimal(ps, 3, line.fil());
                setDecimal(ps, 4, line.mf());
                setDecimal(ps, 5, line.fee());
                ps.setString(6, line.updateUserId());
                ps.setTimestamp(7, line.updateTimestamp());
                ps.setString(8, line.itemKey());
              });
      failIfAFixedRateLineIsGone(lines, updatedRows);
    }
    List<FeeRow> fixedRateLines = lines.stream().filter(line -> line.overrideRate() != null).toList();
    if (!fixedRateLines.isEmpty()) {
      jdbcTemplate.batchUpdate(
          UPDATE_SCALE_OVERRIDE_RATE,
          fixedRateLines,
          fixedRateLines.size(),
          (ps, line) -> {
            ps.setBigDecimal(1, line.overrideRate());
            ps.setString(2, line.itemKey());
            ps.setBigDecimal(3, line.overrideRate());
          });
    }
    if (!packages.isEmpty()) {
      jdbcTemplate.batchUpdate(
          UPDATE_PACKAGE_FEE,
          packages,
          packages.size(),
          (ps, pkg) -> {
            setDecimal(ps, 1, pkg.fee());
            ps.setString(2, pkg.updateUserId());
            ps.setTimestamp(3, pkg.updateTimestamp());
            ps.setString(4, pkg.itemKey());
          });
    }
    jdbcTemplate.update(
        UPDATE_PERMIT_TOTAL_FEE,
        ps -> {
          setDecimal(ps, 1, permit.fee());
          ps.setLong(2, permitNumber);
        });
  }

  /**
   * The procedure re-read each fixed-rate line before writing it, so a line deleted mid-save failed
   * the save (NO_DATA_FOUND). It updated any other missing line silently.
   */
  private static void failIfAFixedRateLineIsGone(List<FeeRow> lines, int[][] updatedRows) {
    int index = 0;
    for (int[] batch : updatedRows) {
      for (int updated : batch) {
        FeeRow line = lines.get(index++);
        if (updated == 0 && line.overrideRate() != null) {
          throw new DataRetrievalFailureException(
              "Scale detail " + line.itemKey() + " was not found for its fee recalculation.");
        }
      }
    }
  }

  private static void setDecimal(PreparedStatement ps, int index, BigDecimal value)
      throws SQLException {
    if (value == null) {
      ps.setNull(index, Types.NUMERIC);
    } else {
      ps.setBigDecimal(index, value);
    }
  }

  private static String loadSql(String path) {
    try (InputStream input = new ClassPathResource(path).getInputStream()) {
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException ex) {
      throw new UncheckedIOException("Unable to load " + path, ex);
    }
  }

  // The generated SQL holds no literal question mark, so every one is the permit number.
  private static int countBinds(String sql) {
    return (int) sql.chars().filter(ch -> ch == '?').count();
  }

  record FeeRow(
      String kind,
      String itemKey,
      BigDecimal amv,
      BigDecimal ewb,
      BigDecimal fil,
      BigDecimal mf,
      BigDecimal fee,
      BigDecimal overrideRate,
      String updateUserId,
      Timestamp updateTimestamp,
      String errorDetail) {}
}
