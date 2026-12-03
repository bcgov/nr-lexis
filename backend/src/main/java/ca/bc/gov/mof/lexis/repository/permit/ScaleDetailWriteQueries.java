package ca.bc.gov.mof.lexis.repository.permit;

/**
 * LEXIS.UPDATE_SCALE's and INSERT_SCALE_DETAIL's writes without their full-permit fee recalc
 * (SET_FIL_CALULATED_VALUES); the save runs {@link PermitFeeRecalculator} once afterwards.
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

  public static final String NEXT_SCALE_DETAIL_ID =
      "SELECT THE.EXPORT_SCALE_DETAIL_SEQ.NEXTVAL FROM DUAL";

  /** LEXIS.INSERT_SCALE_DETAIL's insert; the override rate is bound twice and 0 stores null. */
  public static final String INSERT_SCALE_ROW =
      """
      INSERT INTO THE.EXPORT_SCALE_DETAIL (
        EXPORT_SCALE_DETAIL_ID,
        TIMBER_MARK,
        PIECES_COUNT,
        SPECIES_GRADE_VOLUME,
        ENTRY_USERID,
        ENTRY_TIMESTAMP,
        UPDATE_USERID,
        UPDATE_TIMESTAMP,
        PACKAGE_NUMBER,
        EXPORT_SPECIES_CODE,
        EXPORT_GRADE_CODE,
        EXPORT_PERMIT_DETAIL_NUMBER,
        EXEMPTION_OVERRIDE_RATE)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CASE WHEN ? = 0 THEN NULL ELSE ? END)
      """;

  /** The row LEXIS.INSERT_SCALE_DETAIL returned. */
  public static final String SCALE_ROW_BY_ID =
      """
      SELECT
        SD.EXPORT_SCALE_DETAIL_ID,
        SD.PIECES_COUNT,
        SD.SPECIES_GRADE_VOLUME,
        SD.ENTRY_USERID,
        SD.ENTRY_TIMESTAMP,
        SD.UPDATE_USERID,
        SD.UPDATE_TIMESTAMP,
        SD.TIMBER_MARK,
        SD.EXPORT_SPECIES_CODE,
        SD.EXPORT_GRADE_CODE,
        EP.APPLICATION_NUMBER,
        SD.PACKAGE_NUMBER,
        SD.EXPORT_PERMIT_DETAIL_NUMBER,
        TM.CASCADE_SPLIT_CODE,
        SD.ESTIMATED_WINNING_BID AS EWB,
        SD.FEE_IN_LIEU AS FIL,
        SD.MULTIPLICATION_FACTOR AS MF
      FROM THE.EXPORT_SCALE_DETAIL SD
      INNER JOIN THE.EXPORT_PACKAGE EP ON SD.PACKAGE_NUMBER = EP.PACKAGE_NUMBER
      LEFT JOIN THE.TIMBER_MARK TM ON TM.TIMBER_MARK = SD.TIMBER_MARK
      WHERE SD.EXPORT_SCALE_DETAIL_ID = ?
      """;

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
