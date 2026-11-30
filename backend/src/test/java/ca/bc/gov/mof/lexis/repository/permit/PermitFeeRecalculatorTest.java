package ca.bc.gov.mof.lexis.repository.permit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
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
    assertThat(PermitFeeRecalculator.PERMIT_BIND_COUNT).isEqualTo(7);
    assertThat(PermitFeeRecalculator.RECALCULATION_SQL)
        .doesNotContain(";")
        .doesNotContainPattern("(?i)\\bLIKE\\b")
        .contains("WHERE epd.export_permit_detail_number = ?")
        .contains("THE.LEXIS_POLICY.GET_TWO_ELEVEN_FEE")
        .contains("THE.LEXIS_POLICY.GET_2004_FEE");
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
    PreparedStatement pkg = mock(PreparedStatement.class);
    PreparedStatement permit = mock(PreparedStatement.class);
    stubBatch(PermitFeeRecalculator.UPDATE_SCALE_FEES, line);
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
    verify(line).setString(9, "55");
    verify(line).setBigDecimal(1, new BigDecimal("1"));
    verify(line).setNull(2, Types.NUMERIC);
    verify(line).setNull(5, Types.NUMERIC);
    verify(line).setBigDecimal(6, new BigDecimal("2.50"));
    verify(line).setString(9, "56");
    verify(line, times(2)).setString(7, "idir\\jsmith");
    verify(line, times(2)).setTimestamp(8, PERMIT_STAMP);
    verify(pkg).setBigDecimal(1, new BigDecimal("98.12"));
    verify(pkg).setString(2, "idir\\jsmith");
    verify(pkg).setTimestamp(3, PERMIT_STAMP);
    verify(pkg).setString(4, "PKG-903  ");
    verify(permit).setBigDecimal(1, new BigDecimal("98.12"));
    verify(permit).setLong(2, 7000123L);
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

  @SuppressWarnings("unchecked")
  private void stubBatch(String sql, PreparedStatement statement) {
    when(jdbcTemplate.batchUpdate(
            eq(sql), any(Collection.class), anyInt(), any(ParameterizedPreparedStatementSetter.class)))
        .thenAnswer(
            invocation -> {
              Collection<FeeRow> rows = invocation.getArgument(1);
              ParameterizedPreparedStatementSetter<FeeRow> setter = invocation.getArgument(3);
              for (FeeRow row : rows) {
                setter.setValues(statement, row);
              }
              return new int[][] {};
            });
  }

  @SuppressWarnings("unchecked")
  private void verifyNoWrites() {
    verify(jdbcTemplate, never())
        .batchUpdate(anyString(), any(Collection.class), anyInt(), any());
    verify(jdbcTemplate, never()).update(anyString(), any(PreparedStatementSetter.class));
  }
}
