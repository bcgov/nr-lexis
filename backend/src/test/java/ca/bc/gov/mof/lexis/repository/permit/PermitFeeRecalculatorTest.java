package ca.bc.gov.mof.lexis.repository.permit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.bc.gov.mof.lexis.repository.permit.PermitFeeRecalculator.FeeRow;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ParameterizedPreparedStatementSetter;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.RowMapper;

class PermitFeeRecalculatorTest {

  private static final Timestamp PERMIT_STAMP = Timestamp.valueOf("2026-11-02 09:15:00");

  private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
  private final PermitFeeRecalculator recalculator = new PermitFeeRecalculator(jdbcTemplate);

  @Test
  void generatedSqlShouldBindOnlyThePermitNumber() {
    assertThat(PermitFeeRecalculator.PERMIT_BIND_COUNT).isEqualTo(8);
    assertThat(PermitFeeRecalculator.RECALCULATION_SQL)
        .doesNotContain(";")
        .doesNotContainPattern("(?i)\\bLIKE\\b")
        .contains("WHERE epd.export_permit_detail_number = ?")
        .contains("THE.LEXIS_POLICY.GET_TWO_ELEVEN_FEE")
        .contains("THE.LEXIS_POLICY.GET_2004_FEE")
        // The procedure's own fee-in-lieu % query, and its fee call on fixed-rate lines.
        .contains("ORDER BY filp.effective_date DESC) WHERE ROWNUM = 1")
        .contains("line_policy_fees AS (\n  SELECT /*+ materialize */")
        .contains("'LINE_LIMIT'");
  }

  @Test
  @SuppressWarnings("unchecked")
  void recalculateShouldWriteEachLinePackageAndThePermitTotal() throws Exception {
    PreparedStatement query = mock(PreparedStatement.class);
    stubRows(
        query,
        List.of(
            new FeeRow(
                "LINE", "55", new BigDecimal("120.50"), new BigDecimal("41.20"),
                new BigDecimal("15"), new BigDecimal("5"), new BigDecimal("98.12"), null,
                "idir\\jsmith", PERMIT_STAMP, null),
            new FeeRow(
                "LINE", "56", new BigDecimal("1"), null, null, null, null, new BigDecimal("2.50"),
                "idir\\jsmith", PERMIT_STAMP, null),
            new FeeRow(
                "PACKAGE", "PKG-903  ", null, null, null, null, new BigDecimal("98.12"), null,
                "idir\\jsmith", PERMIT_STAMP, null),
            new FeeRow(
                "PERMIT", "7000123", null, null, null, null, new BigDecimal("98.12"), null,
                "idir\\jsmith", PERMIT_STAMP, null)));
    PreparedStatement line = mock(PreparedStatement.class);
    PreparedStatement overrideRate = mock(PreparedStatement.class);
    PreparedStatement pkg = mock(PreparedStatement.class);
    PreparedStatement permit = mock(PreparedStatement.class);
    stubBatch(PermitFeeRecalculator.UPDATE_SCALE_FEES, line);
    stubBatch(PermitFeeRecalculator.UPDATE_SCALE_OVERRIDE_RATE, overrideRate);
    stubBatch(PermitFeeRecalculator.UPDATE_PACKAGE_FEE, pkg);
    when(jdbcTemplate.update(
            eq(PermitFeeRecalculator.UPDATE_PERMIT_TOTAL_FEE), any(PreparedStatementSetter.class)))
        .thenAnswer(
            invocation -> {
              ((PreparedStatementSetter) invocation.getArgument(1)).setValues(permit);
              return 1;
            });

    recalculator.recalculate(7000123L);

    for (int index = 1; index <= PermitFeeRecalculator.PERMIT_BIND_COUNT; index++) {
      verify(query).setLong(index, 7000123L);
    }
    verify(line).setBigDecimal(1, new BigDecimal("120.50"));
    verify(line).setBigDecimal(2, new BigDecimal("41.20"));
    verify(line).setBigDecimal(3, new BigDecimal("15"));
    verify(line).setBigDecimal(4, new BigDecimal("5"));
    verify(line).setBigDecimal(5, new BigDecimal("98.12"));
    verify(line).setString(8, "55");
    verify(line).setBigDecimal(1, new BigDecimal("1"));
    verify(line).setNull(2, Types.NUMERIC);
    verify(line).setNull(5, Types.NUMERIC);
    verify(line).setString(8, "56");
    verify(line, times(2)).setString(6, "idir\\jsmith");
    verify(line, times(2)).setTimestamp(7, PERMIT_STAMP);
    // Only the fixed-rate line, and only where the stored rate differs (the WHERE clause).
    verify(overrideRate).setBigDecimal(1, new BigDecimal("2.50"));
    verify(overrideRate).setString(2, "56");
    verify(overrideRate).setBigDecimal(3, new BigDecimal("2.50"));
    verify(overrideRate, never()).setString(2, "55");
    assertThat(PermitFeeRecalculator.UPDATE_SCALE_FEES).doesNotContain("EXEMPTION_OVERRIDE_RATE");
    assertThat(PermitFeeRecalculator.UPDATE_SCALE_OVERRIDE_RATE)
        .contains("AND EXEMPTION_OVERRIDE_RATE <> ?");
    verify(pkg).setBigDecimal(1, new BigDecimal("98.12"));
    verify(pkg).setString(2, "idir\\jsmith");
    verify(pkg).setTimestamp(3, PERMIT_STAMP);
    verify(pkg).setString(4, "PKG-903  ");
    verify(permit).setBigDecimal(1, new BigDecimal("98.12"));
    verify(permit).setLong(2, 7000123L);
  }

  @Test
  void recalculateShouldFailLikeTheProcedureWhenAFixedRateLineIsGone() {
    stubRows(mock(PreparedStatement.class), twoLinesOneFixedRate());
    stubBatch(PermitFeeRecalculator.UPDATE_SCALE_FEES, mock(PreparedStatement.class), new int[] {1, 0});

    assertThatThrownBy(() -> recalculator.recalculate(7000123L))
        .isInstanceOf(DataRetrievalFailureException.class)
        .hasMessageContaining("56");
    verify(jdbcTemplate, never())
        .update(eq(PermitFeeRecalculator.UPDATE_PERMIT_TOTAL_FEE), any(PreparedStatementSetter.class));
  }

  @Test
  void recalculateShouldWriteTheTotalsLikeTheProcedureWhenAnOrdinaryLineIsGone() {
    stubRows(mock(PreparedStatement.class), twoLinesOneFixedRate());
    stubBatch(PermitFeeRecalculator.UPDATE_SCALE_FEES, mock(PreparedStatement.class), new int[] {0, 1});
    stubBatch(PermitFeeRecalculator.UPDATE_SCALE_OVERRIDE_RATE, mock(PreparedStatement.class));

    recalculator.recalculate(7000123L);

    verify(jdbcTemplate)
        .update(eq(PermitFeeRecalculator.UPDATE_PERMIT_TOTAL_FEE), any(PreparedStatementSetter.class));
  }

  @Test
  void recalculateShouldWritePackagesInPackageOrderLikeTheProcedure() throws Exception {
    stubRows(
        mock(PreparedStatement.class),
        List.of(
            new FeeRow(
                "PACKAGE", "PKG-B", null, null, null, null, BigDecimal.ONE, null,
                "idir\\jsmith", PERMIT_STAMP, null),
            new FeeRow(
                "PACKAGE", "PKG-A", null, null, null, null, BigDecimal.TEN, null,
                "idir\\jsmith", PERMIT_STAMP, null),
            new FeeRow(
                "PERMIT", "7000123", null, null, null, null, new BigDecimal("11"), null,
                "idir\\jsmith", PERMIT_STAMP, null)));
    PreparedStatement pkg = mock(PreparedStatement.class);
    stubBatch(PermitFeeRecalculator.UPDATE_PACKAGE_FEE, pkg);

    recalculator.recalculate(7000123L);

    var order = inOrder(pkg);
    order.verify(pkg).setString(4, "PKG-A");
    order.verify(pkg).setString(4, "PKG-B");
  }

  private static List<FeeRow> twoLinesOneFixedRate() {
    return List.of(
        new FeeRow(
            "LINE", "55", BigDecimal.ONE, null, null, null, BigDecimal.ONE, null,
            "idir\\jsmith", PERMIT_STAMP, null),
        new FeeRow(
            "LINE", "56", new BigDecimal("2.50"), null, null, null, new BigDecimal("25"),
            new BigDecimal("2.50"), "idir\\jsmith", PERMIT_STAMP, null),
        new FeeRow(
            "PERMIT", "7000123", null, null, null, null, new BigDecimal("26"), null,
            "idir\\jsmith", PERMIT_STAMP, null));
  }

  @Test
  void recalculateShouldWriteOnlyThePermitTotalWhenNoLineIsRecalculated() {
    stubRows(
        mock(PreparedStatement.class),
        List.of(
            new FeeRow(
                "PERMIT", "7000123", null, null, null, null, BigDecimal.ZERO, null,
                "idir\\jsmith", PERMIT_STAMP, null)));

    recalculator.recalculate(7000123L);

    verify(jdbcTemplate, never())
        .batchUpdate(anyString(), any(Collection.class), anyInt(), any());
    verify(jdbcTemplate)
        .update(
            eq(PermitFeeRecalculator.UPDATE_PERMIT_TOTAL_FEE), any(PreparedStatementSetter.class));
  }

  @Test
  void recalculateShouldFailWithoutWritingWhereTheProcedureRaised() {
    stubRows(
        mock(PreparedStatement.class),
        List.of(
            new FeeRow(
                "LINE", "55", null, null, null, null, BigDecimal.ONE, null, "idir\\jsmith",
                PERMIT_STAMP, null),
            new FeeRow("ERROR", "56", null, null, null, null, null, null, null, null, "TM001")));

    assertThatThrownBy(() -> recalculator.recalculate(7000123L))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("7000123")
        .hasMessageContaining("TM001");
    verifyNoWrites();
  }

  @Test
  void recalculateShouldFailWithoutWritingForAMissingPermit() {
    stubRows(mock(PreparedStatement.class), List.of());

    assertThatThrownBy(() -> recalculator.recalculate(7000123L))
        .isInstanceOf(DataRetrievalFailureException.class);
    verifyNoWrites();
  }

  @SuppressWarnings("unchecked")
  private void stubRows(PreparedStatement query, List<FeeRow> rows) {
    when(jdbcTemplate.query(
            eq(PermitFeeRecalculator.RECALCULATION_SQL),
            any(PreparedStatementSetter.class),
            any(RowMapper.class)))
        .thenAnswer(
            invocation -> {
              ((PreparedStatementSetter) invocation.getArgument(1)).setValues(query);
              return rows;
            });
  }

  private void stubBatch(String sql, PreparedStatement statement) {
    stubBatch(sql, statement, null);
  }

  /** One batch, as Spring returns it for a batch size of the whole list; 1 per row by default. */
  @SuppressWarnings("unchecked")
  private void stubBatch(String sql, PreparedStatement statement, int[] updatedRows) {
    when(jdbcTemplate.batchUpdate(
            eq(sql), any(Collection.class), anyInt(), any(ParameterizedPreparedStatementSetter.class)))
        .thenAnswer(
            invocation -> {
              Collection<FeeRow> rows = invocation.getArgument(1);
              ParameterizedPreparedStatementSetter<FeeRow> setter = invocation.getArgument(3);
              for (FeeRow row : rows) {
                setter.setValues(statement, row);
              }
              return new int[][] {
                updatedRows != null ? updatedRows : rows.stream().mapToInt(row -> 1).toArray()
              };
            });
  }

  @SuppressWarnings("unchecked")
  private void verifyNoWrites() {
    verify(jdbcTemplate, never())
        .batchUpdate(anyString(), any(Collection.class), anyInt(), any());
    verify(jdbcTemplate, never()).update(anyString(), any(PreparedStatementSetter.class));
  }
}
