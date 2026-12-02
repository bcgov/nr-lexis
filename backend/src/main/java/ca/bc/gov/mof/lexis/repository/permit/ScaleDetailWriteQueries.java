package ca.bc.gov.mof.lexis.repository.permit;

/**
 * LEXIS.UPDATE_SCALE's audit row and update without its full-permit fee recalc
 * (SET_FIL_CALULATED_VALUES). An attach of several rows writes all but its last row this way and
 * that row through UPDATE_SCALE, so the permit is recalculated once.
 */
public final class ScaleDetailWriteQueries {

  // EXPORT_SCALE_DETAIL_ID is VARCHAR2: bind it as text, as UPDATE_SCALE does, to keep ESD_PK.

  /** The row before its update. UPDATE_SCALE takes the audit ID from EXPORT_SCALE_DETAIL_SEQ. */
  public static final String INSERT_SCALE_AUDIT_ROW =
      """
      INSERT INTO THE.EXPORT_SCALE_DETAIL_AUDIT (
        EXPORT_SCALE_DETAIL_AUDIT_ID,
        EXPORT_SCALE_DETAIL_ID,
        TIMBER_MARK,
        PIECES_COUNT,
        SPECIES_GRADE_VOLUME,
        PACKAGE_NUMBER,
        EXPORT_SPECIES_CODE,
        EXPORT_GRADE_CODE,
        ENTRY_USERID,
        ENTRY_TIMESTAMP,
        UPDATE_USERID,
        UPDATE_TIMESTAMP,
        DELETE_USERID,
        DELETE_TIMESTAMP,
        EXPORT_PERMIT_DETAIL_NUMBER,
        AVERAGE_MARKET_PRICE,
        ESTIMATED_WINNING_BID,
        FEE_IN_LIEU,
        MULTIPLICATION_FACTOR,
        SCALE_DETAIL_FEE)
      SELECT
        THE.EXPORT_SCALE_DETAIL_SEQ.NEXTVAL,
        ESD.EXPORT_SCALE_DETAIL_ID,
        ESD.TIMBER_MARK,
        ESD.PIECES_COUNT,
        ESD.SPECIES_GRADE_VOLUME,
        ESD.PACKAGE_NUMBER,
        ESD.EXPORT_SPECIES_CODE,
        ESD.EXPORT_GRADE_CODE,
        ESD.ENTRY_USERID,
        ESD.ENTRY_TIMESTAMP,
        ESD.UPDATE_USERID,
        ESD.UPDATE_TIMESTAMP,
        NULL,
        NULL,
        ESD.EXPORT_PERMIT_DETAIL_NUMBER,
        ESD.AVERAGE_MARKET_PRICE,
        ESD.ESTIMATED_WINNING_BID,
        ESD.FEE_IN_LIEU,
        ESD.MULTIPLICATION_FACTOR,
        ESD.SCALE_DETAIL_FEE
      FROM THE.EXPORT_SCALE_DETAIL ESD
      WHERE ESD.EXPORT_SCALE_DETAIL_ID = ?
      """;

  /** Binds in UPDATE_SCALE's parameter order after the ID, then the ID. */
  public static final String UPDATE_SCALE_ROW =
      """
      UPDATE THE.EXPORT_SCALE_DETAIL
      SET EXPORT_PERMIT_DETAIL_NUMBER = ?,
          TIMBER_MARK = ?,
          PIECES_COUNT = ?,
          SPECIES_GRADE_VOLUME = ?,
          PACKAGE_NUMBER = ?,
          EXPORT_SPECIES_CODE = ?,
          EXPORT_GRADE_CODE = ?,
          ENTRY_USERID = ?,
          ENTRY_TIMESTAMP = ?,
          UPDATE_USERID = ?,
          UPDATE_TIMESTAMP = ?
      WHERE EXPORT_SCALE_DETAIL_ID = ?
      """;

  public static final int UPDATE_SCALE_ROW_ID_INDEX = 12;

  /** The recalc refreshes one row per timber mark, species, grade and package on the permit. */
  public static final String SCALE_FEE_KEYS_ON_PERMIT =
      """
      SELECT ESD.EXPORT_SCALE_DETAIL_ID,
             ESD.TIMBER_MARK,
             ESD.EXPORT_SPECIES_CODE,
             ESD.EXPORT_GRADE_CODE,
             ESD.PACKAGE_NUMBER
      FROM THE.EXPORT_SCALE_DETAIL ESD
      WHERE ESD.EXPORT_PERMIT_DETAIL_NUMBER = ?
      """;

  private ScaleDetailWriteQueries() {}
}
