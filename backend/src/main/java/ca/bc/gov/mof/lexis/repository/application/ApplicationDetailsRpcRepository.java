package ca.bc.gov.mof.lexis.repository.application;

import static ca.bc.gov.mof.lexis.util.ValueUtils.positiveOrNull;

import ca.bc.gov.mof.lexis.repository.oracle.OracleRepositorySupport;
import ca.bc.gov.mof.lexis.repository.permit.ScaleDetailWriteQueries;
import ca.bc.gov.mof.lexis.repository.reference.LexisCodeQueries;
import ca.bc.gov.mof.lexis.util.LegacyExcolSort;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.CallableStatement;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.CallableStatementCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

@Repository
@Profile("oracle")
public class ApplicationDetailsRpcRepository extends OracleRepositorySupport {

  /** Size of the stored remark column in bytes. */
  private static final int REMARK_MAX_BYTES = 254;

  private static final Pattern STORED_REMARK_ENTITY = Pattern.compile("&(amp|lt|gt);");

  private static final String FIND_APPLICATION_FILE_DETAILS =
      LEXIS_GROUP_5_PACKAGE + "FIND_APPL_FILE_DETAILS(?,?)";
  private static final String FIND_PERMIT_FILE_DETAILS =
      LEXIS_GROUP_5_PACKAGE + "FIND_PERMIT_FILE_DETAILS(?,?)";
  private static final String FIND_FILE_ATTACHMENT = LEXIS_GROUP_5_PACKAGE + "FIND_FILE_ATTACHMENT(?,?)";
  private static final String FIND_SCALE_DETAIL_BY_APPLICATION =
      LEXIS_GROUP_5_PACKAGE + "FIND_SCALE_DETAIL_BY_APP(?,?)";
  private static final String FIND_SCALE_DETAIL_BY_PACKAGE =
      LEXIS_GROUP_5_PACKAGE + "FIND_SCALE_DETAIL_BY_PKG(?,?)";
  private static final String FIND_SCALE_DETAIL_BY_ID =
      LEXIS_GROUP_5_PACKAGE + "FIND_SCALE_DETAIL_BY_ID(?,?)";
  private static final String FIND_PERMIT_DETAIL_BY_APPLICATION =
      LEXIS_GROUP_5_PACKAGE + "FIND_PERMIT_DET_BY_APP(?,?)";
  private static final String FIND_PERMIT_DETAIL_BY_OIC_APPLICATION =
      LEXIS_GROUP_5_PACKAGE + "FIND_PERMIT_DET_BY_OIC_APP(?,?)";
  private static final String FIND_PERMIT_DETAIL_BY_ID =
      LEXIS_GROUP_5_PACKAGE + "FIND_PERMIT_DET_BY_ID(?,?)";
  private static final String FIND_PACKAGE_BY_NUMBER =
      LEXIS_GROUP_5_PACKAGE + "FIND_PACKAGE_BY_NUMBER(?,?)";
  private static final String FIND_PACKAGES_BY_APPLICATION =
      LEXIS_GROUP_5_PACKAGE + "FIND_PACKAGES_BY_APP(?,?)";
  private static final String FIND_PURCHASE_OFFERS_BY_APPLICATION =
      LEXIS_GROUP_5_PACKAGE + "FIND_PURCHASE_OFFERS_BY_APP(?,?)";
  private static final String FIND_APPLICATION_BY_NUMBER =
      LEXIS_GROUP_5_PACKAGE + "FIND_APPLICATION_BY_NUMBER(?,?)";
  private static final String FIND_END_USE_BY_APPLICATION =
      LEXIS_GROUP_5_PACKAGE + "FIND_END_USE_BY_APP(?,?)";
  private static final String FIND_END_USE_BY_PACKAGE =
      LEXIS_GROUP_5_PACKAGE + "FIND_END_USE_BY_PACK(?,?)";
  private static final String FIND_TIMBER_MARK = LEXIS_CODES_PACKAGE + "FIND_TIMBER_MARK(?,?)";
  private static final String FIND_TIMBER_MARK_BY_ORG_UNIT =
      LEXIS_CODES_PACKAGE + "FIND_TIMBER_MARK_BY_ORG_UNITS(?,?,?)";
  private static final String FIND_GROWTH_TYPE_CODE =
      LEXIS_CODES_PACKAGE + "FIND_GROWTH_TYPE_CODE(?,?)";
  private static final String FIND_PACKAGE_STATUS_CODE =
      LEXIS_CODES_PACKAGE + "FIND_PACKAGE_STATUS_CODE(?,?)";
  private static final String FIND_PRODUCT_TYPE_CODE =
      LEXIS_CODES_PACKAGE + "FIND_PRODUCT_TYPE_CODE(?,?)";
  private static final String FIND_CANDIDATE_END_USES =
      LEXIS_CODES_PACKAGE + "FIND_CANDIDATE_END_USES(?,?,?,?)";
  private static final String FIND_CANDIDATE_EXCOL_VALUES =
      LEXIS_CODES_PACKAGE + "FIND_CANDIDATE_EXCOL_VALUES(?,?,?,?,?)";
  private static final String FIND_CANDIDATE_EXCOL_COMBINATIONS =
      LEXIS_CODES_PACKAGE + "FIND_CANDIDATE_EXCOL_COMBOS(?,?,?,?)";
  private static final String DELETE_APPLICATION_FILE_ATTACHMENT =
      LEXIS_GROUP_9_PACKAGE + "DELETE_APPL_FILE_ATTACHMENT(?)";
  private static final String INSERT_REMARK =
      LEXIS_GROUP_14_PACKAGE + "INSERT_EXEMPTION_APP_REMARK(?,?,?,?,?,?)";
  private static final String UPDATE_REMARK =
      LEXIS_GROUP_14_PACKAGE + "UPDATE_EXEMPTION_APP_REMARK(?,?,?,?,?,?)";
  private static final String DELETE_SCALE_DETAIL =
      LEXIS_GROUP_9_PACKAGE + "DELETE_SCALE_DETAIL(?,?)";
  private static final String DELETE_PACKAGE =
      LEXIS_GROUP_9_PACKAGE + "DELETE_PACKAGE(?,?)";
  private static final String INSERT_PACKAGE =
      LEXIS_GROUP_9_PACKAGE + "INSERT_PACKAGE(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
  private static final String UPDATE_PACKAGE =
      LEXIS_GROUP_9_PACKAGE + "UPDATE_PACKAGE(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
  private static final String INSERT_SCALE_DETAIL =
      LEXIS_GROUP_9_PACKAGE + "INSERT_SCALE_DETAIL(?,?,?,?,?,?,?,?,?,?,?,?,?)";
  private static final String UPDATE_SCALE =
      LEXIS_GROUP_9_PACKAGE + "UPDATE_SCALE(?,?,?,?,?,?,?,?,?,?,?,?)";
  private static final String INSERT_END_USE =
      LEXIS_GROUP_14_PACKAGE + "INSERT_END_USE(?,?,?)";
  private static final String DELETE_END_USE =
      LEXIS_GROUP_14_PACKAGE + "DELETE_END_USE(?)";
  private static final String INSERT_END_USE_PACKAGE =
      LEXIS_GROUP_14_PACKAGE + "INSERT_END_USE_PACKAGE(?,?,?)";
  private static final String DELETE_END_USE_PACKAGE =
      LEXIS_GROUP_14_PACKAGE + "DELETE_END_USE_PACKAGE(?)";
  private static final String INSERT_EXEMPTION_APPLICATION =
      LEXIS_GROUP_13_PACKAGE
          + "INSERT_EXEMPTION_APPLICATION(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
  private static final String UPDATE_EXEMPTION_APPLICATION =
      LEXIS_GROUP_14_PACKAGE + "UPDATE_EXEMPTION_APPLICATION(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";

  // The permits FIND_PERMIT_DET_BY_APP and FIND_PERMIT_DET_BY_OIC_APP return, as numbers only.
  private static final String PERMIT_NUMBERS_FOR_APPLICATIONS =
      """
      SELECT EPD.EXPORT_PERMIT_DETAIL_NUMBER
        FROM EXPORT_PERMIT_DETAIL EPD
       INNER JOIN EXPORT_PERMIT_STATUS_CODE EPSC
          ON EPD.EXPORT_PERMIT_STATUS_CODE = EPSC.EXPORT_PERMIT_STATUS_CODE
       INNER JOIN EXPORT_EXEMPTION_APPLICATION EEA ON EPD.EXEMPTION_NUMBER = EEA.EXEMPTION_NUMBER
       INNER JOIN EXPORT_PACKAGE EP ON EP.APPLICATION_NUMBER = EEA.APPLICATION_NUMBER
       INNER JOIN EXPORT_SCALE_DETAIL ESD
          ON ESD.PACKAGE_NUMBER = EP.PACKAGE_NUMBER
         AND ESD.EXPORT_PERMIT_DETAIL_NUMBER = EPD.EXPORT_PERMIT_DETAIL_NUMBER
       WHERE EEA.APPLICATION_NUMBER IN (%1$s)
      UNION
      SELECT EPD.EXPORT_PERMIT_DETAIL_NUMBER
        FROM EXPORT_PERMIT_DETAIL EPD
       INNER JOIN EXPORT_PERMIT_STATUS_CODE EPSC
          ON EPD.EXPORT_PERMIT_STATUS_CODE = EPSC.EXPORT_PERMIT_STATUS_CODE
       WHERE EPD.OIC_APPLICATION_NUMBER IN (%1$s)
         AND EXISTS (
             SELECT 1
               FROM EXPORT_EXEMPTION_APPLICATION EEA
              WHERE EEA.EXEMPTION_NUMBER = EPD.EXEMPTION_NUMBER)
      """;
  // Each statement repeats the list twice, so this keeps each IN list under Oracle's 1,000.
  private static final int PERMIT_NUMBER_LOOKUP_BATCH_SIZE = 500;

  public ApplicationDetailsRpcRepository(@Qualifier("oracleJdbcTemplate") JdbcTemplate jdbcTemplate) {
    super(jdbcTemplate);
  }

  /** Permit numbers linked to any of the applications, ordinarily or as their OIC application. */
  public SortedSet<Long> findPermitNumbersForApplications(Collection<Long> applicationNumbers) {
    SortedSet<Long> distinctNumbers = new TreeSet<>();
    for (Long number : applicationNumbers) {
      if (number == null || number < 1) {
        throw new IllegalArgumentException("Application number must be positive.");
      }
      distinctNumbers.add(number);
    }
    List<Long> numbers = List.copyOf(distinctNumbers);
    SortedSet<Long> permitNumbers = new TreeSet<>();
    for (int start = 0; start < numbers.size(); start += PERMIT_NUMBER_LOOKUP_BATCH_SIZE) {
      List<Long> batch =
          numbers.subList(start, Math.min(numbers.size(), start + PERMIT_NUMBER_LOOKUP_BATCH_SIZE));
      String placeholders = String.join(",", Collections.nCopies(batch.size(), "?"));
      Object[] arguments = new Object[batch.size() * 2];
      for (int index = 0; index < batch.size(); index++) {
        arguments[index] = batch.get(index);
        arguments[batch.size() + index] = batch.get(index);
      }
      jdbcTemplate.query(
          String.format(PERMIT_NUMBERS_FOR_APPLICATIONS, placeholders),
          resultSet -> {
            long permitNumber = resultSet.getLong(1);
            if (resultSet.wasNull() || permitNumber < 1) {
              throw new DataRetrievalFailureException(
                  "An application permit relationship returned an invalid permit number.");
            }
            permitNumbers.add(permitNumber);
          },
          arguments);
    }
    return permitNumbers;
  }

  public List<DocumentRow> findApplicationDocumentDetailsByApplicationNumber(Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return List.of();
    }
    return queryCursorProcedureFailClosed(
        FIND_APPLICATION_FILE_DETAILS,
        cs -> cs.setLong(1, applicationNumber),
        2,
        this::mapDocumentRow);
  }

  public List<DocumentRow> findPermitDocumentDetailsByPermitNumber(Long permitNumber) {
    if (permitNumber == null || permitNumber < 1) {
      return List.of();
    }
    return queryCursorProcedureFailClosed(
        FIND_PERMIT_FILE_DETAILS,
        cs -> cs.setLong(1, permitNumber),
        2,
        this::mapDocumentRow);
  }

  public List<Long> findPermitNumbersByApplicationNumber(Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return List.of();
    }

    return queryCursorProcedureFailClosed(
            FIND_SCALE_DETAIL_BY_APPLICATION,
            cs -> cs.setLong(1, applicationNumber),
            2,
            rs -> parsePositiveLong(getString(rs, "EXPORT_PERMIT_DETAIL_NUMBER")))
        .stream()
        .filter(value -> value != null && value > 0)
        .distinct()
        .toList();
  }

  public List<ApplicationScaleRow> findScaleDetailsByApplicationNumber(Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return List.of();
    }
    return queryCursorProcedureFailClosed(
        FIND_SCALE_DETAIL_BY_APPLICATION,
        cs -> cs.setLong(1, applicationNumber),
        2,
        rs -> new ApplicationScaleRow(getString(rs, "TIMBER_MARK")));
  }

  public List<ApplicationPermitRow> findPermitsByApplicationNumber(Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return List.of();
    }
    return queryCursorProcedureFailClosed(
        FIND_PERMIT_DETAIL_BY_APPLICATION,
        cs -> cs.setString(1, applicationNumber.toString()),
        2,
        rs ->
            new ApplicationPermitRow(
                getLong(rs, "EXPORT_PERMIT_DETAIL_NUMBER"), getString(rs, "STATUS_DESCRIPTION")));
  }

  public List<ApplicationPermitRow> findPermitsByApplicationNumberRequired(
      Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      throw new IllegalArgumentException("Application number must be positive.");
    }
    return queryCursorProcedureRequired(
        FIND_PERMIT_DETAIL_BY_APPLICATION,
        cs -> cs.setString(1, applicationNumber.toString()),
        2,
        rs ->
            new ApplicationPermitRow(
                getLong(rs, "EXPORT_PERMIT_DETAIL_NUMBER"), getString(rs, "STATUS_DESCRIPTION")));
  }

  public Optional<ApplicationPermitRow> findPermitByOicApplicationNumberRequired(
      Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      throw new IllegalArgumentException("Application number must be positive.");
    }
    return queryCursorSingleRequired(
        FIND_PERMIT_DETAIL_BY_OIC_APPLICATION,
        cs -> cs.setString(1, applicationNumber.toString()),
        2,
        rs ->
            new ApplicationPermitRow(
                getLong(rs, "EXPORT_PERMIT_DETAIL_NUMBER"), getString(rs, "STATUS_DESCRIPTION")));
  }

  public List<ApplicationScaleDetailRow> findScaleDetailsByPackageNumber(String packageNumber) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return List.of();
    }
    return queryCursorProcedureRequired(
        FIND_SCALE_DETAIL_BY_PACKAGE,
        cs -> cs.setString(1, persistedPackageNumber),
        2,
        this::mapApplicationScaleDetailRow);
  }

  public Optional<ApplicationScaleDetailRow> findScaleDetailById(String scaleDetailId) {
    String normalized = trim(scaleDetailId);
    if (normalized == null) {
      return Optional.empty();
    }
    return queryCursorSingleRequired(
        FIND_SCALE_DETAIL_BY_ID,
        cs -> cs.setString(1, normalized),
        2,
        this::mapApplicationScaleDetailRow);
  }

  public Optional<String> findPermitStatusCodeByPermitNumber(Long permitNumber) {
    if (permitNumber == null || permitNumber < 1) {
      return Optional.empty();
    }
    return queryCursorSingleRequired(
            FIND_PERMIT_DETAIL_BY_ID,
            cs -> cs.setString(1, permitNumber.toString()),
            2,
            rs -> trim(getString(rs, "EXPORT_PERMIT_STATUS_CODE")))
        .filter(value -> value != null && !value.isBlank());
  }

  public boolean packageExists(String packageNumber) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return false;
    }
    return queryCursorSingleRequired(
            FIND_PACKAGE_BY_NUMBER,
            cs -> cs.setString(1, persistedPackageNumber),
            2,
            rs -> getRawString(rs, "PACKAGE_NUMBER"))
        .isPresent();
  }

  public Optional<PackageDetailsRow> findPackageDetailsByPackageNumberRequired(
      String packageNumber) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return Optional.empty();
    }
    return queryCursorSingleRequired(
        FIND_PACKAGE_BY_NUMBER,
        cs -> cs.setString(1, persistedPackageNumber),
        2,
        this::mapPackageDetailsRow);
  }

  public List<PackageDetailsRow> findPackagesByApplicationNumber(Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return List.of();
    }
    return queryCursorProcedureRequired(
        FIND_PACKAGES_BY_APPLICATION,
        cs -> cs.setString(1, applicationNumber.toString()),
        2,
        this::mapPackageDetailsRow);
  }

  public List<PackageMutationRow> findPackageMutationsByApplicationNumber(Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return List.of();
    }
    return queryCursorProcedureRequired(
        FIND_PACKAGES_BY_APPLICATION,
        cs -> cs.setString(1, applicationNumber.toString()),
        2,
        this::mapPackageMutationRow);
  }

  public List<ScaleMutationRow> findScaleMutationsByApplicationNumber(Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return List.of();
    }
    return queryCursorProcedureRequired(
        FIND_SCALE_DETAIL_BY_APPLICATION,
        cs -> cs.setString(1, applicationNumber.toString()),
        2,
        this::mapScaleMutationRow);
  }

  public Optional<PackageMutationRow> findPackageMutationByPackageNumber(String packageNumber) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return Optional.empty();
    }
    return queryCursorSingleRequired(
        FIND_PACKAGE_BY_NUMBER,
        cs -> cs.setString(1, persistedPackageNumber),
        2,
        this::mapPackageMutationRow);
  }

  public boolean hasPurchaseOffersForPackageRequired(
      Long applicationNumber, String packageNumber) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (applicationNumber == null
        || applicationNumber < 1
        || persistedPackageNumber == null) {
      return true;
    }
    return queryCursorProcedureRequired(
            FIND_PURCHASE_OFFERS_BY_APPLICATION,
            cs -> cs.setString(1, applicationNumber.toString()),
            2,
            rs -> getRawString(rs, "PACKAGE_NUMBER"))
        .stream()
        .anyMatch(persistedPackageNumber::equals);
  }

  @Transactional
  public Optional<PackageMutationRow> insertPackage(PackageMutationRecord record) {
    if (record == null || trim(record.packageNumber()) == null) {
      return Optional.empty();
    }
    Optional<PackageMutationRow> inserted;
    try {
      inserted =
          queryCursorSingleRequired(
              INSERT_PACKAGE,
              cs -> bindPackageInsert(cs, record),
              18,
              this::mapPackageMutationRow);
    } catch (DuplicateKeyException exception) {
      if (packageExists(record.packageNumber())) {
        throw new DuplicatePackageNumberException(record.packageNumber(), exception);
      }
      throw exception;
    }

    if (inserted
        .filter(
            row ->
                java.util.Objects.equals(row.packageNumber(), trim(record.packageNumber()))
                    && java.util.Objects.equals(
                        row.applicationNumber(), record.applicationNumber()))
        .isEmpty()) {
      markRollbackOnly();
      return Optional.empty();
    }
    if (!insertPackageEndUses(trim(record.packageNumber()), record.endUses())) {
      markRollbackOnly();
      return Optional.empty();
    }
    return inserted;
  }

  @Transactional
  public boolean updatePackage(PackageMutationRecord record) {
    if (record == null || preservePackageNumber(record.packageNumber()) == null) {
      return false;
    }

    executeProcedureRequired(UPDATE_PACKAGE, cs -> bindPackageUpdate(cs, record));

    if (!deletePackageEndUses(record.packageNumber())
        || !insertPackageEndUses(record.packageNumber(), record.endUses())) {
      markRollbackOnly();
      return false;
    }
    return true;
  }

  /**
   * Updates the package row without replacing its end-use children. This is reserved for internal
   * synchronization paths that have no authority to change the package's species/end-use set.
   */
  public boolean updatePackagePreservingEndUses(PackageMutationRecord record) {
    if (record == null || preservePackageNumber(record.packageNumber()) == null) {
      return false;
    }
    executeProcedureRequired(UPDATE_PACKAGE, cs -> bindPackageUpdate(cs, record));
    return true;
  }

  public Optional<ApplicationScaleDetailRow> insertScaleDetail(ScaleMutationRecord record) {
    if (record == null || preservePackageNumber(record.packageNumber()) == null) {
      return Optional.empty();
    }
    Optional<ApplicationScaleDetailRow> inserted =
        queryCursorSingleRequired(
            INSERT_SCALE_DETAIL,
            cs -> bindScaleInsert(cs, record),
            13,
            this::mapApplicationScaleDetailRow);
    if (inserted
        .filter(
            row ->
                    parsePositiveLong(row.exportScaleDetailId()) != null
                    && java.util.Objects.equals(
                        row.packageNumber(), record.packageNumber())
                    && java.util.Objects.equals(
                        row.applicationNumber(), record.applicationNumber()))
        .isEmpty()) {
      markRollbackOnly();
      return Optional.empty();
    }
    return inserted;
  }

  public List<ScaleMutationRow> findScaleMutationDetailsByPackageNumber(String packageNumber) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return List.of();
    }
    return queryCursorProcedureRequired(
        FIND_SCALE_DETAIL_BY_PACKAGE,
        cs -> cs.setString(1, persistedPackageNumber),
        2,
        this::mapScaleMutationRow);
  }

  public boolean updateScaleDetail(ScaleMutationRecord record) {
    if (record == null || trim(record.scaleDetailId()) == null) {
      return false;
    }
    executeProcedureRequired(UPDATE_SCALE, cs -> bindScaleUpdate(cs, record));
    return true;
  }

  /**
   * UPDATE_SCALE without its full-permit fee recalc. The save must end with {@link
   * #updateScaleDetail} on the permit's last row. False when the row is gone.
   */
  public boolean updateScaleDetailWithoutFeeRecalc(ScaleMutationRecord record) {
    Long scaleDetailId = record == null ? null : parsePositiveLong(record.scaleDetailId());
    if (scaleDetailId == null) {
      return false;
    }
    String scaleDetailIdKey = scaleDetailId.toString();
    if (jdbcTemplate.update(ScaleDetailWriteQueries.INSERT_SCALE_AUDIT_ROW, scaleDetailIdKey) != 1) {
      return false;
    }
    return jdbcTemplate.update(
            ScaleDetailWriteQueries.UPDATE_SCALE_ROW,
            ps -> {
              bindScaleUpdateValues(ps, 1, record);
              ps.setString(ScaleDetailWriteQueries.UPDATE_SCALE_ROW_ID_INDEX, scaleDetailIdKey);
            })
        == 1;
  }

  public boolean deleteScaleById(String scaleDetailId, String userId) {
    String normalizedScaleDetailId = trim(scaleDetailId);
    if (normalizedScaleDetailId == null) {
      return false;
    }
    executeProcedureRequired(
        DELETE_SCALE_DETAIL,
        cs -> {
          cs.setString(1, normalizedScaleDetailId);
          cs.setString(2, auditUserOrDefault(userId));
        });
    return true;
  }

  public boolean deletePackageById(String packageNumber, String userId) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return false;
    }
    executeProcedureRequired(
        DELETE_PACKAGE,
        cs -> {
          cs.setString(1, persistedPackageNumber);
          cs.setString(2, auditUserOrDefault(userId));
        });
    return true;
  }

  public Optional<String> findAttachmentTypeDescription(String attachmentTypeCode) {
    String normalized = trim(attachmentTypeCode);
    if (normalized == null) {
      return Optional.empty();
    }

    List<String> descriptions =
        jdbcTemplate.query(
            LexisCodeQueries.ATTACHMENT_TYPE_BY_CODE,
            (rs, rowNum) -> trim(getString(rs, "DESCRIPTION")),
            normalized);
    if (descriptions.isEmpty()) {
      return Optional.empty();
    }
    return Optional.ofNullable(descriptions.get(0)).filter(value -> !value.isBlank());
  }

  public boolean streamFileAttachment(Long fileId, OutputStream outputStream) throws IOException {
    if (fileId == null || fileId < 1 || outputStream == null) {
      return false;
    }
    String call = "{ call " + FIND_FILE_ATTACHMENT + " }";
    try {
      Boolean streamed =
          jdbcTemplate.execute(
              call,
              (CallableStatementCallback<Boolean>)
                  cs -> {
                    cs.setLong(1, fileId);
                    cs.registerOutParameter(2, Types.REF_CURSOR);
                    cs.execute();
                    Object cursor = cs.getObject(2);
                    if (cursor == null) {
                      throw new DataAccessResourceFailureException(
                          "Oracle returned no application attachment cursor.");
                    }
                    if (!(cursor instanceof ResultSet rs)) {
                      throw new DataRetrievalFailureException(
                          "Oracle returned an invalid application attachment cursor.");
                    }
                    try (rs) {
                      if (!rs.next()) {
                        return false;
                      }
                      try (InputStream input = rs.getBinaryStream(1)) {
                        if (input == null) {
                          throw new DataRetrievalFailureException(
                              "Oracle returned an application attachment row without file content.");
                        }
                        input.transferTo(outputStream);
                        return true;
                      } catch (IOException ex) {
                        throw new UncheckedIOException(ex);
                      }
                    }
                  });
      if (streamed == null) {
        throw new DataAccessResourceFailureException(
            "Oracle returned no application attachment stream result.");
      }
      return streamed;
    } catch (UncheckedIOException ex) {
      throw ex.getCause();
    } catch (DataAccessException ex) {
      throw new IOException("Oracle application attachment stream failed", ex);
    }
  }

  public boolean deleteApplicationFile(Long documentId) {
    if (documentId == null || documentId < 1) {
      return false;
    }
    executeProcedureRequired(
        DELETE_APPLICATION_FILE_ATTACHMENT, cs -> cs.setLong(1, documentId));
    return true;
  }

  public Optional<RemarkRow> findRemark(Long remarkId, Long applicationNumber) {
    if (!validRemarkKey(remarkId, applicationNumber)) {
      return Optional.empty();
    }
    return queryDirectFailClosed(
            LexisRemarkQueries.REMARK_BY_APPLICATION_AND_NUMBER,
            this::mapRemarkRow,
            applicationNumber,
            remarkId)
        .stream()
        .findFirst();
  }

  public Optional<RemarkRow> findRemarkRequired(Long remarkId, Long applicationNumber) {
    if (!validRemarkKey(remarkId, applicationNumber)) {
      return Optional.empty();
    }
    return queryDirectRequired(
            LexisRemarkQueries.REMARK_BY_APPLICATION_AND_NUMBER,
            this::mapRemarkRow,
            applicationNumber,
            remarkId)
        .stream()
        .findFirst();
  }

  public Optional<RemarkRow> insertRemark(
      Long applicationNumber, String remarkBody, String entryUserId, Instant remarkDate) {
    if (applicationNumber == null || applicationNumber < 1) {
      return Optional.empty();
    }

    Timestamp timestamp = Timestamp.from(remarkDate == null ? Instant.now() : remarkDate);
    String remark = normalizeRemarkBody(remarkBody);
    String storedRemark = encodeRemarkText(remark);
    if (!fitsRemarkColumn(storedRemark)) {
      return Optional.empty();
    }

    Optional<RemarkRow> inserted =
        queryCursorSingleRequired(
            INSERT_REMARK,
            cs -> {
              cs.setTimestamp(1, timestamp);
              cs.setString(2, storedRemark);
              cs.setString(3, auditUserOrDefault(entryUserId));
              cs.setTimestamp(4, Timestamp.from(Instant.now()));
              cs.setLong(5, applicationNumber);
            },
            6,
            this::mapRemarkRow);
    if (inserted
        .filter(
            row ->
                row.remarkId() > 0
                    && java.util.Objects.equals(
                        row.applicationNumber(), applicationNumber)
                    && java.util.Objects.equals(row.remark(), remark)
                    && java.util.Objects.equals(
                        trim(row.user()), trim(auditUserOrDefault(entryUserId))))
        .isEmpty()) {
      markRollbackOnly();
      return Optional.empty();
    }
    return inserted;
  }

  public List<RemarkRow> findRemarksByApplicationNumber(Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return List.of();
    }
    return queryDirectRequired(
        LexisRemarkQueries.REMARKS_BY_APPLICATION,
        this::mapRemarkRow,
        applicationNumber.toString());
  }

  public boolean updateRemark(
      Long remarkId, Long applicationNumber, String remarkBody, String updateUserId, Instant remarkDate) {
    // INTENTIONAL_LEGACY_DIVERGENCE(REMARK_EDIT_SHARED_NUMBER): UPDATE_EXEMPTION_APP_REMARK
    // matches the remark number alone, so it runs only for a number on exactly one application.
    if (!validRemarkKey(remarkId, applicationNumber)
        || countApplicationsWithRemarkNumber(remarkId) != 1) {
      return false;
    }

    Timestamp timestamp = Timestamp.from(remarkDate == null ? Instant.now() : remarkDate);
    String storedRemark = encodeRemarkText(normalizeRemarkBody(remarkBody));
    if (!fitsRemarkColumn(storedRemark)) {
      return false;
    }

    executeProcedureRequired(
        UPDATE_REMARK,
        cs -> {
          cs.setLong(1, remarkId);
          cs.setTimestamp(2, timestamp);
          cs.setString(3, storedRemark);
          cs.setString(4, auditUserOrDefault(updateUserId));
          cs.setTimestamp(5, Timestamp.from(Instant.now()));
          cs.setLong(6, applicationNumber);
        });
    return true;
  }

  /** Whether remarks on more than one application use this remark number. */
  public boolean isRemarkNumberShared(Long remarkId) {
    return remarkId != null && remarkId > 0 && countApplicationsWithRemarkNumber(remarkId) > 1;
  }

  private long countApplicationsWithRemarkNumber(long remarkId) {
    return queryDirectRequired(
            LexisRemarkQueries.REMARK_NUMBER_APPLICATION_COUNT,
            rs -> getLong(rs, "APPLICATION_COUNT"),
            remarkId)
        .stream()
        .findFirst()
        .orElseThrow(
            () -> new DataRetrievalFailureException("Oracle remark number count returned no row."));
  }

  private static boolean validRemarkKey(Long remarkId, Long applicationNumber) {
    return remarkId != null && remarkId > 0 && applicationNumber != null && applicationNumber > 0;
  }

  public Optional<ApplicationInsertRow> insertApplication(ApplicationInsertRecord record) {
    if (record == null) {
      return Optional.empty();
    }

    Optional<ApplicationInsertRow> inserted =
        queryCursorSingleRequired(
            INSERT_EXEMPTION_APPLICATION,
            cs -> bindApplicationInsert(cs, record),
            28,
            this::mapApplicationInsertRow);
    if (inserted.filter(row -> row.applicationNumber() != null && row.applicationNumber() > 0).isEmpty()) {
      markRollbackOnly();
      return Optional.empty();
    }
    return inserted;
  }

  public Optional<ApplicationUpdateRecord> findApplicationUpdateRecord(Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return Optional.empty();
    }
    return queryCursorSingleRequired(
        FIND_APPLICATION_BY_NUMBER,
        cs -> cs.setString(1, applicationNumber.toString()),
        2,
        this::mapApplicationUpdateRecord);
  }

  public Optional<ApplicationEditContextRow> findApplicationEditContext(Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return Optional.empty();
    }
    return queryCursorSingleRequired(
        FIND_APPLICATION_BY_NUMBER,
        cs -> cs.setString(1, applicationNumber.toString()),
        2,
        rs ->
            new ApplicationEditContextRow(
                getLong(rs, "APPLICATION_NUMBER"),
                getString(rs, "EXPORT_APPLICATION_STATUS_CODE"),
                getString(rs, "EXPORT_JURISDICTION_CODE"),
                getString(rs, "EXPORT_PRODUCT_TYPE_CODE"),
                getLong(rs, "EXPORT_SCHEDULE_ID"),
                getLocalDate(rs, "ADVERTISING_DATE"),
                getInstant(rs, "APPROVAL_DATE"),
                getString(rs, "OIC_INDICATOR"),
                getString(rs, "EXEMPTION_NUMBER"),
                getLong(rs, "ORG_UNIT_NO")));
  }

  public boolean updateApplication(ApplicationUpdateRecord record) {
    if (record == null || record.applicationNumber() == null || record.applicationNumber() < 1) {
      return false;
    }
    executeProcedureRequired(
        UPDATE_EXEMPTION_APPLICATION, cs -> bindApplicationUpdate(cs, record));
    return true;
  }

  @Transactional
  public boolean replaceApplicationEndUses(Long applicationNumber, List<EndUseMutationRecord> endUses) {
    if (applicationNumber == null || applicationNumber < 1) {
      return false;
    }

    if (!deleteApplicationEndUses(applicationNumber)) {
      markRollbackOnly();
      return false;
    }

    if (!insertApplicationEndUses(applicationNumber, endUses)) {
      markRollbackOnly();
      return false;
    }

    return true;
  }

  public Optional<ApplicationClientSnapshotRow> findApplicationClientSnapshot(Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return Optional.empty();
    }
    return queryCursorSingleFailClosed(
        FIND_APPLICATION_BY_NUMBER,
        cs -> cs.setString(1, applicationNumber.toString()),
        2,
        rs ->
            new ApplicationClientSnapshotRow(
                getString(rs, "AGENT_CLIENT_NUMBER"),
                getString(rs, "AGENT_CLIENT_LOCATION_CODE"),
                getString(rs, "AGENT_CONTACT_NAME"),
                getString(rs, "OWNER_CLIENT_NUMBER"),
                getString(rs, "OWNER_CLIENT_LOCATION_CODE"),
                getString(rs, "OWNER_CONTACT_NAME")));
  }

  public List<EndUseRow> findEndUsesByApplicationNumber(Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return List.of();
    }
    return queryCursorProcedure(
        FIND_END_USE_BY_APPLICATION,
        cs -> cs.setString(1, applicationNumber.toString()),
        2,
        this::mapEndUseRow);
  }

  public List<EndUseRow> findEndUsesByApplicationNumberRequired(Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return List.of();
    }
    return queryCursorProcedureRequired(
        FIND_END_USE_BY_APPLICATION,
        cs -> cs.setString(1, applicationNumber.toString()),
        2,
        this::mapEndUseRow);
  }

  public List<EndUseRow> findEndUsesByPackageNumber(String packageNumber) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return List.of();
    }
    return queryCursorProcedure(
        FIND_END_USE_BY_PACKAGE,
        cs -> cs.setString(1, persistedPackageNumber),
        2,
        this::mapEndUseRow);
  }

  public List<EndUseRow> findEndUsesByPackageNumberRequired(String packageNumber) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return List.of();
    }
    return queryCursorProcedureRequired(
        FIND_END_USE_BY_PACKAGE,
        cs -> cs.setString(1, persistedPackageNumber),
        2,
        this::mapEndUseRow);
  }

  public List<CodeRow> findAllSpeciesCodesRequired() {
    return queryDirectRequired(
            LexisCodeQueries.ACTIVE_SPECIES,
            rs ->
                new CodeRow(
                    getString(rs, "CODE"),
                    getString(rs, "DESCRIPTION"),
                    zeroIfNull(getLong(rs, "GROUP_BY")),
                    zeroIfNull(getLong(rs, "ORDER_BY"))))
        .stream()
        .filter(row -> trim(row.code()) != null && trim(row.description()) != null)
        .sorted(Comparator.comparingLong(CodeRow::groupBy).thenComparingLong(CodeRow::orderBy))
        .toList();
  }

  public List<CodeRow> findAllPackageStatusCodesRequired() {
    return queryDirectRequired(
            LexisCodeQueries.ACTIVE_PACKAGE_STATUSES,
            rs ->
                new CodeRow(
                    getString(rs, "CODE"),
                    getString(rs, "DESCRIPTION"),
                    zeroIfNull(getLong(rs, "GROUP_BY")),
                    zeroIfNull(getLong(rs, "ORDER_BY"))))
        .stream()
        .filter(row -> trim(row.code()) != null && trim(row.description()) != null)
        .sorted(Comparator.comparingLong(CodeRow::groupBy).thenComparingLong(CodeRow::orderBy))
        .toList();
  }

  public Optional<CodeRow> findGradeCodeRequired(String gradeCode) {
    return findCodeRow(LexisCodeQueries.GRADE_BY_CODE, gradeCode, true);
  }

  public Optional<CodeRow> findSpeciesCode(String speciesCode) {
    return findCodeRow(LexisCodeQueries.SPECIES_BY_CODE, speciesCode, false);
  }

  public Optional<CodeRow> findSpeciesCodeRequired(String speciesCode) {
    return findCodeRow(LexisCodeQueries.SPECIES_BY_CODE, speciesCode, true);
  }

  public Optional<TimberMarkRow> findTimberMark(String timberMark) {
    String normalized = trim(timberMark);
    if (normalized == null) {
      return Optional.empty();
    }
    return queryCursorSingleFailClosed(
        FIND_TIMBER_MARK,
        cs -> cs.setString(1, normalized),
        2,
        this::mapTimberMarkRow);
  }

  public Optional<TimberMarkRow> findTimberMarkByOrgUnit(String timberMark, Long orgUnitNumber) {
    String normalized = trim(timberMark);
    if (normalized == null || orgUnitNumber == null || orgUnitNumber < 1) {
      return Optional.empty();
    }
    return queryCursorSingleFailClosed(
        FIND_TIMBER_MARK_BY_ORG_UNIT,
        cs -> {
          cs.setString(1, normalized);
          cs.setString(2, orgUnitNumber.toString());
        },
        3,
        this::mapTimberMarkRow);
  }

  public Optional<TimberMarkRow> findTimberMarkByOrgUnitRequired(
      String timberMark, Long orgUnitNumber) {
    String normalized = trim(timberMark);
    if (normalized == null || orgUnitNumber == null || orgUnitNumber < 1) {
      return Optional.empty();
    }
    return queryCursorSingleRequired(
        FIND_TIMBER_MARK_BY_ORG_UNIT,
        cs -> {
          cs.setString(1, normalized);
          cs.setString(2, orgUnitNumber.toString());
        },
        3,
        this::mapTimberMarkRow);
  }

  public Optional<CodeRow> findEndUseCode(String endUseCode) {
    return findCodeRow(LexisCodeQueries.END_USE_BY_CODE, endUseCode, false);
  }

  public Optional<CodeRow> findEndUseCodeRequired(String endUseCode) {
    return findCodeRow(LexisCodeQueries.END_USE_BY_CODE, endUseCode, true);
  }

  public Optional<String> findGrowthTypeDescription(String growthTypeCode) {
    return findCodeDescriptionDirect(
        LexisCodeQueries.GROWTH_TYPE_BY_CODE, FIND_GROWTH_TYPE_CODE, growthTypeCode);
  }

  public Optional<String> findPackageStatusDescription(String packageStatusCode) {
    return findCodeDescriptionDirect(
        LexisCodeQueries.PACKAGE_STATUS_BY_CODE, FIND_PACKAGE_STATUS_CODE, packageStatusCode);
  }

  public Optional<String> findProductTypeDescription(String productTypeCode) {
    return findCodeDescriptionDirect(
        LexisCodeQueries.PRODUCT_TYPE_BY_CODE, FIND_PRODUCT_TYPE_CODE, productTypeCode);
  }

  public List<SpeciesGradeEndUseRow> findSpeciesEndUsesByRegionSpeciesRequired(
      String orgUnitNumber, String speciesCode) {
    String normalizedOrgUnitNumber = trim(orgUnitNumber);
    String normalizedSpeciesCode = trim(speciesCode);
    if (normalizedOrgUnitNumber == null || normalizedSpeciesCode == null) {
      return List.of();
    }
    return queryDirectRequired(
            LexisCodeQueries.SPECIES_GRADE_END_USES_BY_REGION_SPECIES,
            this::mapSpeciesGradeEndUseRow,
            normalizedOrgUnitNumber,
            normalizedSpeciesCode)
        .stream()
        .filter(row -> trim(row.gradeCode()) != null)
        .toList();
  }

  public List<SpeciesGradeEndUseRow> findSpeciesEndUsesByRegionRequired(String orgUnitNumber) {
    String normalizedOrgUnitNumber = trim(orgUnitNumber);
    if (normalizedOrgUnitNumber == null) {
      return List.of();
    }
    return queryDirectRequired(
        LexisCodeQueries.SPECIES_GRADE_END_USES_BY_REGION,
        this::mapSpeciesGradeEndUseRow,
        normalizedOrgUnitNumber);
  }

  public List<ExcolValidationRow> findCandidateEndUseCodesRequired(
      int speciesCount, String speciesCode, Long orgUnitNumber) {
    return findCandidateExcolRowsRequired(
        FIND_CANDIDATE_END_USES, excolPattern(speciesCount, false), speciesCode, orgUnitNumber);
  }

  public List<ExcolValidationRow> findCandidateExcolCodes(
      int speciesCount, String speciesCode, String endUseCode, Long orgUnitNumber) {
    String normalizedSpeciesCode = trim(speciesCode);
    String normalizedEndUseCode = trim(endUseCode);
    String excolPattern = excolPattern(speciesCount, false);
    if (excolPattern == null
        || normalizedSpeciesCode == null
        || normalizedEndUseCode == null
        || orgUnitNumber == null
        || orgUnitNumber < 1) {
      return List.of();
    }
    return queryCursorProcedure(
        FIND_CANDIDATE_EXCOL_VALUES,
        cs -> {
          cs.setString(1, excolPattern);
          cs.setString(2, normalizedSpeciesCode);
          cs.setString(3, normalizedEndUseCode);
          cs.setLong(4, orgUnitNumber);
        },
        5,
        rs -> new ExcolValidationRow(getString(rs, "EXCOL_TRANSLATION_VALUE")));
  }

  public List<ExcolValidationRow> findCandidateExcolCodesRequired(
      int speciesCount, String speciesCode, String endUseCode, Long orgUnitNumber) {
    String normalizedSpeciesCode = trim(speciesCode);
    String normalizedEndUseCode = trim(endUseCode);
    String excolPattern = excolPattern(speciesCount, false);
    if (excolPattern == null
        || normalizedSpeciesCode == null
        || normalizedEndUseCode == null
        || orgUnitNumber == null
        || orgUnitNumber < 1) {
      return List.of();
    }
    return queryCursorProcedureRequired(
        FIND_CANDIDATE_EXCOL_VALUES,
        cs -> {
          cs.setString(1, excolPattern);
          cs.setString(2, normalizedSpeciesCode);
          cs.setString(3, normalizedEndUseCode);
          cs.setLong(4, orgUnitNumber);
        },
        5,
        rs -> new ExcolValidationRow(getString(rs, "EXCOL_TRANSLATION_VALUE")));
  }

  public boolean isProductTypeCodeValidRequired(String code) {
    return directCodeExistsRequired(LexisCodeQueries.PRODUCT_TYPE_BY_CODE, code);
  }

  public boolean isGrowthTypeCodeValidRequired(String code) {
    return directCodeExistsRequired(LexisCodeQueries.GROWTH_TYPE_BY_CODE, code);
  }

  public boolean isPackageStatusCodeValidRequired(String code) {
    return directCodeExistsRequired(LexisCodeQueries.PACKAGE_STATUS_BY_CODE, code);
  }

  public boolean isExemptionReasonCodeValidRequired(String code) {
    return directCodeExistsRequired(LexisCodeQueries.EXEMPTION_REASON_BY_CODE, code);
  }

  public boolean isApplicationStatusCodeValidRequired(String code) {
    return directCodeExistsRequired(LexisCodeQueries.APPLICATION_STATUS_BY_CODE, code);
  }

  public boolean isApplicantTypeCodeValidRequired(String code) {
    return directCodeExistsRequired(LexisCodeQueries.APPLICANT_TYPE_BY_CODE, code);
  }

  public boolean isJurisdictionCodeValidRequired(String code) {
    return directCodeExistsRequired(LexisCodeQueries.JURISDICTION_BY_CODE, code);
  }

  public boolean isOrgUnitValidRequired(Long orgUnitNumber) {
    if (orgUnitNumber == null || orgUnitNumber < 1) {
      return false;
    }
    List<Long> orgUnits =
        queryDirectRequired(
            LexisCodeQueries.ORG_UNIT_BY_NUMBER,
            rs -> getLong(rs, "ORG_UNIT_NO"),
            orgUnitNumber);
    return !orgUnits.isEmpty() && orgUnitNumber.equals(orgUnits.get(0));
  }

  public List<ExcolValidationRow> findCandidateExcolCombinationsRequired(
      int speciesCount, String speciesCode, Long orgUnitNumber) {
    return findCandidateExcolRowsRequired(
        FIND_CANDIDATE_EXCOL_COMBINATIONS,
        excolPattern(speciesCount, true),
        speciesCode,
        orgUnitNumber);
  }

  private EndUseRow mapEndUseRow(ResultSet rs) throws SQLException {
    return new EndUseRow(
        getString(rs, "EXPORT_SPECIES_CODE"),
        getString(rs, "EXPORT_END_USE_CODE"));
  }

  private SpeciesGradeEndUseRow mapSpeciesGradeEndUseRow(ResultSet rs) {
    return new SpeciesGradeEndUseRow(
        getString(rs, "EXPORT_SPECIES_CODE"),
        getString(rs, "EXPORT_GRADE_CODE"),
        getString(rs, "EXPORT_END_USE_CODE"),
        getString(rs, "EXCOL_TRANSLATION_VALUE"),
        getLong(rs, "ORG_UNIT_NO"));
  }

  private List<ExcolValidationRow> findCandidateExcolRowsRequired(
      String procedureSignature, String excolPattern, String speciesCode, Long orgUnitNumber) {
    String normalizedSpeciesCode = trim(speciesCode);
    if (excolPattern == null
        || normalizedSpeciesCode == null
        || orgUnitNumber == null
        || orgUnitNumber < 1) {
      return List.of();
    }
    return queryCursorProcedureRequired(
        procedureSignature,
        cs -> {
          cs.setString(1, excolPattern);
          cs.setString(2, normalizedSpeciesCode);
          cs.setLong(3, orgUnitNumber);
        },
        4,
        rs -> new ExcolValidationRow(getString(rs, "EXCOL_TRANSLATION_VALUE")));
  }

  private String excolPattern(int speciesCount, boolean includeAdditionalSpecies) {
    String pattern = LegacyExcolSort.candidatePattern(speciesCount);
    return pattern != null && includeAdditionalSpecies ? pattern + "/%" : pattern;
  }

  private Optional<CodeRow> findCodeRow(String sql, String code, boolean required) {
    String normalized = trim(code);
    if (normalized == null) {
      return Optional.empty();
    }
    SqlRowMapper<CodeRow> mapper =
        rs ->
            new CodeRow(
                getString(rs, "CODE"),
                getString(rs, "DESCRIPTION"),
                zeroIfNull(getLong(rs, "GROUP_BY")),
                zeroIfNull(getLong(rs, "ORDER_BY")));
    List<CodeRow> rows =
        required
            ? queryDirectRequired(sql, mapper, normalized)
            : queryDirect(sql, mapper, normalized);
    return rows.isEmpty() ? Optional.empty() : Optional.ofNullable(rows.get(0));
  }

  private boolean directCodeExistsRequired(String sql, String code) {
    String normalized = trim(code);
    if (normalized == null) {
      return false;
    }
    List<String> codes = queryDirectRequired(sql, rs -> trim(rs.getString(1)), normalized);
    return !codes.isEmpty() && normalized.equalsIgnoreCase(codes.get(0));
  }

  private void bindApplicationInsert(CallableStatement cs, ApplicationInsertRecord record)
      throws SQLException {
    int index = 1;
    setDateOrNull(cs, index++, record.applicationDate());
    setLongOrNull(cs, index++, positiveOrNull(record.federalApplicationNumber()));
    setLongOrNull(cs, index++, record.termDays());
    setDateOrNull(cs, index++, record.receivedDate());
    setDoubleOrNull(cs, index++, record.applicationVolume());
    setDoubleOrNull(cs, index++, record.averageLogVolume());
    setProductLocation(cs, index++, record.productLocation());
    cs.setString(index++, auditUserOrDefault(record.entryUserId()));
    cs.setTimestamp(index++, Timestamp.from(Instant.now()));
    cs.setNull(index++, Types.VARCHAR);
    cs.setNull(index++, Types.TIMESTAMP);
    setLongOrNull(cs, index++, record.exportScheduleId());
    setStringOrNull(cs, index++, record.agentClientNumber());
    setStringOrNull(cs, index++, record.agentClientLocationCode());
    setStringOrNull(cs, index++, record.ownerClientNumber());
    setStringOrNull(cs, index++, record.ownerClientLocationCode());
    setStringOrNull(cs, index++, record.exemptionNumber());
    setStringOrNull(cs, index++, record.exemptionReasonCode());
    setStringOrNull(cs, index++, record.applicationStatusCode());
    setStringOrNull(cs, index++, record.applicantTypeCode());
    setLongOrNull(cs, index++, record.orgUnitNumber());
    setStringOrNull(cs, index++, record.productTypeCode());
    setStringOrNull(cs, index++, record.jurisdictionCode());
    setStringOrNull(cs, index++, record.growthTypeCode());
    setStringOrNull(cs, index++, record.agentContactName());
    setStringOrNull(cs, index++, record.ownerContactName());
    setStringOrNull(cs, index, record.oicIndicator());
  }

  private void bindApplicationUpdate(CallableStatement cs, ApplicationUpdateRecord record)
      throws SQLException {
    int index = 1;
    setLongOrNull(cs, index++, record.applicationNumber());
    setLongOrNull(cs, index++, positiveOrNull(record.federalApplicationNumber()));
    setDateOrNull(cs, index++, record.applicationDate());
    setLongOrNull(cs, index++, record.termDays());
    setDateOrNull(cs, index++, record.receivedDate());
    setDoubleOrNull(cs, index++, record.applicationVolume());
    setDoubleOrNull(cs, index++, record.averageLogVolume());
    setProductLocation(cs, index++, record.productLocation());
    cs.setString(index++, auditUserOrDefault(record.entryUserId()));
    setTimestampOrNull(cs, index++, record.entryTimestamp());
    cs.setString(index++, auditUserOrDefault(record.updateUserId()));
    setTimestampOrNull(cs, index++, record.updateTimestamp());
    setLongOrNull(cs, index++, record.exportScheduleId());
    setStringOrNull(cs, index++, record.agentClientNumber());
    setStringOrNull(cs, index++, record.agentClientLocationCode());
    setStringOrNull(cs, index++, record.ownerClientNumber());
    setStringOrNull(cs, index++, record.ownerClientLocationCode());
    setStringOrNull(cs, index++, record.exemptionNumber());
    setStringOrNull(cs, index++, record.exemptionReasonCode());
    setStringOrNull(cs, index++, record.applicationStatusCode());
    setStringOrNull(cs, index++, record.applicantTypeCode());
    setLongOrNull(cs, index++, record.orgUnitNumber());
    setStringOrNull(cs, index++, record.productTypeCode());
    setStringOrNull(cs, index++, record.jurisdictionCode());
    setStringOrNull(cs, index++, record.growthTypeCode());
    setStringOrNull(cs, index++, record.agentContactName());
    setStringOrNull(cs, index++, record.ownerContactName());
    setStringOrNull(cs, index, record.oicIndicator());
  }

  private void bindPackageInsert(CallableStatement cs, PackageMutationRecord record)
      throws SQLException {
    int index = 1;
    setStringOrNull(cs, index++, record.packageNumber());
    setLongOrNull(cs, index++, positiveOrNull(record.applicationNumber()));
    setStringOrNull(cs, index++, record.reprocessedIndicator());
    setDoubleOrNull(cs, index++, record.packageVolume());
    setDoubleOrNull(cs, index++, record.averageLength());
    setDoubleOrNull(cs, index++, record.averageDiameter());
    setStringOrNull(cs, index++, record.comments());
    setDoubleOrNull(cs, index++, record.packageFee());
    setLongOrNull(cs, index++, positiveOrNull(record.federalPermitNumber()));
    setLongOrNull(cs, index++, positiveOrNull(record.reservePermitNumber()));
    setStringOrNull(cs, index++, record.packageStatusCode());
    setStringOrNull(cs, index++, record.growthTypeCode());
    setStringOrNull(cs, index++, record.productTypeCode());
    cs.setString(index++, auditUserOrDefault(record.entryUserId()));
    setTimestampOrNull(cs, index++, record.entryTimestamp());
    setStringOrNull(cs, index++, null);
    setTimestampOrNull(cs, index, null);
  }

  private void bindPackageUpdate(CallableStatement cs, PackageMutationRecord record)
      throws SQLException {
    int index = 1;
    setPackageNumberOrNull(cs, index++, record.packageNumber());
    setLongOrNull(cs, index++, record.applicationNumber());
    setStringOrNull(cs, index++, record.reprocessedIndicator());
    setDoubleOrNull(cs, index++, record.packageVolume());
    setDoubleOrNull(cs, index++, record.averageLength());
    setDoubleOrNull(cs, index++, record.averageDiameter());
    setStringOrNull(cs, index++, record.comments());
    setDoubleOrNull(cs, index++, record.packageFee());
    setLongOrNull(cs, index++, positiveOrNull(record.federalPermitNumber()));
    setLongOrNull(cs, index++, positiveOrNull(record.reservePermitNumber()));
    setStringOrNull(cs, index++, record.packageStatusCode());
    setStringOrNull(cs, index++, record.growthTypeCode());
    setStringOrNull(cs, index++, record.productTypeCode());
    cs.setString(index++, auditUserOrDefault(record.entryUserId()));
    setTimestampOrNull(cs, index++, record.entryTimestamp());
    cs.setString(index++, auditUserOrDefault(record.updateUserId()));
    cs.setTimestamp(index, Timestamp.from(Instant.now()));
  }

  private void bindScaleInsert(CallableStatement cs, ScaleMutationRecord record)
      throws SQLException {
    int index = 1;
    setStringOrNull(cs, index++, record.timberMark());
    setLongOrNull(cs, index++, record.piecesCount());
    setDoubleOrNull(cs, index++, record.speciesGradeVolume());
    cs.setString(index++, auditUserOrDefault(record.entryUserId()));
    setTimestampOrNull(cs, index++, record.entryTimestamp());
    setStringOrNull(cs, index++, null);
    setTimestampOrNull(cs, index++, null);
    setPackageNumberOrNull(cs, index++, record.packageNumber());
    setStringOrNull(cs, index++, record.speciesCode());
    setStringOrNull(cs, index++, record.gradeCode());
    setLongOrNull(cs, index++, positiveOrNull(record.exportPermitDetailNumber()));
    setDoubleOrNull(cs, index, record.exemptionOverrideRate());
  }

  private void bindScaleUpdate(CallableStatement cs, ScaleMutationRecord record)
      throws SQLException {
    setLongOrNull(cs, 1, parsePositiveLong(record.scaleDetailId()));
    bindScaleUpdateValues(cs, 2, record);
  }

  /** UPDATE_SCALE's values after the scale ID, from the permit number to the update timestamp. */
  private void bindScaleUpdateValues(PreparedStatement ps, int firstIndex, ScaleMutationRecord record)
      throws SQLException {
    int index = firstIndex;
    setLongOrNull(ps, index++, positiveOrNull(record.exportPermitDetailNumber()));
    setStringOrNull(ps, index++, record.timberMark());
    setLongOrNull(ps, index++, record.piecesCount());
    setDoubleOrNull(ps, index++, record.speciesGradeVolume());
    setPackageNumberOrNull(ps, index++, record.packageNumber());
    setStringOrNull(ps, index++, record.speciesCode());
    setStringOrNull(ps, index++, record.gradeCode());
    ps.setString(index++, auditUserOrDefault(record.entryUserId()));
    setTimestampOrNull(ps, index++, record.entryTimestamp());
    ps.setString(index++, auditUserOrDefault(record.updateUserId()));
    ps.setTimestamp(index, Timestamp.from(Instant.now()));
  }

  private boolean insertApplicationEndUses(Long applicationNumber, List<EndUseMutationRecord> endUses) {
    if (applicationNumber == null || applicationNumber < 1) {
      return false;
    }
    if (endUses == null || endUses.isEmpty()) {
      return true;
    }
    for (EndUseMutationRecord endUse : endUses) {
      String speciesCode = trim(endUse.speciesCode());
      String endUseCode = trim(endUse.endUseCode());
      if (speciesCode == null || endUseCode == null) {
        continue;
      }
      executeProcedureRequired(
          INSERT_END_USE,
          cs -> {
            cs.setLong(1, applicationNumber);
            cs.setString(2, speciesCode);
            cs.setString(3, endUseCode);
          });
    }
    return true;
  }

  private boolean deleteApplicationEndUses(Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return false;
    }
    executeProcedureRequired(DELETE_END_USE, cs -> cs.setLong(1, applicationNumber));
    return true;
  }

  private boolean insertPackageEndUses(String packageNumber, List<EndUseMutationRecord> endUses) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return false;
    }
    if (endUses == null || endUses.isEmpty()) {
      return true;
    }
    for (EndUseMutationRecord endUse : endUses) {
      String speciesCode = trim(endUse.speciesCode());
      String endUseCode = trim(endUse.endUseCode());
      if (speciesCode == null || endUseCode == null) {
        continue;
      }
      executeProcedureRequired(
          INSERT_END_USE_PACKAGE,
          cs -> {
            cs.setString(1, persistedPackageNumber);
            cs.setString(2, speciesCode);
            cs.setString(3, endUseCode);
          });
    }
    return true;
  }

  private boolean deletePackageEndUses(String packageNumber) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return false;
    }
    executeProcedureRequired(
        DELETE_END_USE_PACKAGE, cs -> cs.setString(1, persistedPackageNumber));
    return true;
  }

  private DocumentRow mapDocumentRow(ResultSet rs) {
    Long attachmentId = getLong(rs, "EXPORT_ATTACHMENT_ID");
    String fileName = safeFileName(getString(rs, "FILE_NAME"));
    String description = trim(getString(rs, "DESCRIPTION"));
    String attachmentTypeCode = getString(rs, "EXPORT_ATTACHMENT_TYPE_CODE");
    return new DocumentRow(
        attachmentId == null ? 0L : attachmentId,
        fileName == null ? "" : fileName,
        description == null ? "" : description,
        attachmentTypeCode);
  }

  private RemarkRow mapRemarkRow(ResultSet rs) {
    Long remarkId = getLong(rs, "EXPORT_EXMPTN_APPL_REMARK_NMBR");
    String remark = decodeRemarkText(getString(rs, "REMARK"));
    String user = getString(rs, "ENTRY_USERID");
    Instant date = getInstant(rs, "ENTRY_TIMESTAMP");
    return new RemarkRow(
        remarkId == null ? 0L : remarkId,
        getLong(rs, "APPLICATION_NUMBER"),
        remark == null ? "" : remark,
        user,
        date);
  }

  private ApplicationInsertRow mapApplicationInsertRow(ResultSet rs) {
    return new ApplicationInsertRow(getLong(rs, "APPLICATION_NUMBER"));
  }

  private ApplicationUpdateRecord mapApplicationUpdateRecord(ResultSet rs) {
    return new ApplicationUpdateRecord(
        getLong(rs, "APPLICATION_NUMBER"),
        getLong(rs, "FED_APPLICATION_NUMBER"),
        getLocalDate(rs, "APPLICATION_DATE"),
        getLong(rs, "TERM_DAYS"),
        getLocalDate(rs, "RECEIVED_DATE"),
        getDouble(rs, "EXEMPTION_APPLICATION_VOLUME"),
        getDouble(rs, "AVERAGE_LOG_VOLUME"),
        // Oracle stores a single space here for T/S applications because PRODUCT_LOCATION is NOT NULL.
        getRawString(rs, "PRODUCT_LOCATION"),
        getString(rs, "ENTRY_USERID"),
        getInstant(rs, "ENTRY_TIMESTAMP"),
        getString(rs, "UPDATE_USERID"),
        getInstant(rs, "UPDATE_TIMESTAMP"),
        getLong(rs, "EXPORT_SCHEDULE_ID"),
        getString(rs, "AGENT_CLIENT_NUMBER"),
        getString(rs, "AGENT_CLIENT_LOCATION_CODE"),
        getString(rs, "OWNER_CLIENT_NUMBER"),
        getString(rs, "OWNER_CLIENT_LOCATION_CODE"),
        getString(rs, "EXEMPTION_NUMBER"),
        getString(rs, "EXPORT_EXEMPTION_REASON_CODE"),
        getString(rs, "EXPORT_APPLICATION_STATUS_CODE"),
        getString(rs, "EXPORT_APPLICANT_TYPE_CODE"),
        getLong(rs, "ORG_UNIT_NO"),
        getString(rs, "EXPORT_PRODUCT_TYPE_CODE"),
        getString(rs, "EXPORT_JURISDICTION_CODE"),
        getString(rs, "EXPORT_GROWTH_TYPE_CODE"),
        getString(rs, "AGENT_CONTACT_NAME"),
        getString(rs, "OWNER_CONTACT_NAME"),
        getString(rs, "OIC_INDICATOR"));
  }

  private ApplicationScaleDetailRow mapApplicationScaleDetailRow(ResultSet rs) {
    return new ApplicationScaleDetailRow(
        getString(rs, "EXPORT_SCALE_DETAIL_ID"),
        getString(rs, "TIMBER_MARK"),
        getString(rs, "EXPORT_SPECIES_CODE"),
        getString(rs, "EXPORT_GRADE_CODE"),
        zeroIfNull(getDouble(rs, "SPECIES_GRADE_VOLUME")),
        zeroIfNull(getLong(rs, "PIECES_COUNT")),
        getLong(rs, "APPLICATION_NUMBER"),
        getString(rs, "EXPORT_PERMIT_DETAIL_NUMBER"),
        getRawString(rs, "PACKAGE_NUMBER"),
        getString(rs, "CASCADE_SPLIT_CODE"));
  }

  private PackageMutationRow mapPackageMutationRow(ResultSet rs) {
    return new PackageMutationRow(
        getRawString(rs, "PACKAGE_NUMBER"),
        getLong(rs, "APPLICATION_NUMBER"),
        getString(rs, "PACKAGE_REPROCESSED_INDICATOR"),
        getDouble(rs, "PACKAGE_VOLUME"),
        getDouble(rs, "AVERAGE_LENGTH"),
        getDouble(rs, "AVERAGE_DIAMETER"),
        getString(rs, "COMMENTS"),
        getDouble(rs, "PACKAGE_FEE"),
        getLong(rs, "EXPORT_FED_PERMIT_DETAIL_ID"),
        getLong(rs, "EXPORT_INDIAN_RSRV_PRMT_DTL_ID"),
        getString(rs, "EXPORT_PACKAGE_STATUS_CODE"),
        getString(rs, "EXPORT_GROWTH_TYPE_CODE"),
        getString(rs, "EXPORT_PRODUCT_TYPE_CODE"),
        getString(rs, "ENTRY_USERID"),
        getInstant(rs, "ENTRY_TIMESTAMP"));
  }

  private ScaleMutationRow mapScaleMutationRow(ResultSet rs) {
    return new ScaleMutationRow(
        getString(rs, "EXPORT_SCALE_DETAIL_ID"),
        getString(rs, "TIMBER_MARK"),
        getLong(rs, "PIECES_COUNT"),
        getDouble(rs, "SPECIES_GRADE_VOLUME"),
        getRawString(rs, "PACKAGE_NUMBER"),
        getString(rs, "EXPORT_SPECIES_CODE"),
        getString(rs, "EXPORT_GRADE_CODE"),
        getLong(rs, "APPLICATION_NUMBER"),
        getLong(rs, "EXPORT_PERMIT_DETAIL_NUMBER"),
        getString(rs, "ENTRY_USERID"),
        getInstant(rs, "ENTRY_TIMESTAMP"));
  }

  private TimberMarkRow mapTimberMarkRow(ResultSet rs) {
    return new TimberMarkRow(
        getString(rs, "TIMBER_MARK"),
        getString(rs, "MARK_STATUS_ST"),
        getString(rs, "FOREST_FILE_ID"),
        getString(rs, "FILE_TYPE_CODE"));
  }

  private Instant getInstant(ResultSet rs, String column) {
    try {
      Timestamp value = rs.getTimestamp(column);
      return value == null ? null : value.toInstant();
    } catch (SQLException ex) {
      return null;
    }
  }

  private Long parsePositiveLong(String value) {
    String normalized = trim(value);
    if (normalized == null) {
      return null;
    }
    try {
      long parsed = Long.parseLong(normalized);
      return parsed > 0 ? parsed : null;
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private void markRollbackOnly() {
    try {
      TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
    } catch (NoTransactionException ignored) {
      // No surrounding transaction exists for this call path.
    }
  }

  private String normalizeRemarkBody(String remarkBody) {
    return remarkBody == null ? "" : remarkBody;
  }

  /**
   * Escapes the characters the Remarks tab stores as entities: {@code &} as {@code &amp;}, {@code <}
   * as {@code &lt;} and {@code >} as {@code &gt;}.
   */
  public static String encodeRemarkText(String plainText) {
    return plainText == null
        ? null
        : plainText.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
  }

  /**
   * Decodes one layer of the entities the Remarks tab stores, so a remark entered as a literal
   * {@code &amp;} reads back the way it was typed. The result is plain text, never markup.
   */
  public static String decodeRemarkText(String storedText) {
    if (storedText == null) {
      return null;
    }
    return STORED_REMARK_ENTITY
        .matcher(storedText)
        .replaceAll(
            match ->
                switch (match.group(1)) {
                  case "amp" -> "&";
                  case "lt" -> "<";
                  default -> ">";
                });
  }

  private static boolean fitsRemarkColumn(String storedRemark) {
    return storedRemark.getBytes(StandardCharsets.UTF_8).length <= REMARK_MAX_BYTES;
  }

  private String safeFileName(String value) {
    if (value == null || value.isBlank()) {
      return value;
    }
    int slashIndex = Math.max(value.lastIndexOf('/'), value.lastIndexOf('\\'));
    if (slashIndex < 0 || slashIndex >= value.length() - 1) {
      return value;
    }
    return value.substring(slashIndex + 1);
  }

  public record DocumentRow(
      long id, String fileName, String description, String attachmentTypeCode) {}

  public record RemarkRow(
      long remarkId, Long applicationNumber, String remark, String user, Instant date) {
    public RemarkRow(long remarkId, String remark, String user, Instant date) {
      this(remarkId, null, remark, user, date);
    }
  }

  public record ApplicationInsertRecord(
      LocalDate applicationDate,
      Long federalApplicationNumber,
      Long termDays,
      LocalDate receivedDate,
      Double applicationVolume,
      Double averageLogVolume,
      String productLocation,
      String entryUserId,
      Long exportScheduleId,
      String agentClientNumber,
      String agentClientLocationCode,
      String ownerClientNumber,
      String ownerClientLocationCode,
      String exemptionNumber,
      String exemptionReasonCode,
      String applicationStatusCode,
      String applicantTypeCode,
      Long orgUnitNumber,
      String productTypeCode,
      String jurisdictionCode,
      String growthTypeCode,
      String agentContactName,
      String ownerContactName,
      String oicIndicator) {}

  public record ApplicationInsertRow(Long applicationNumber) {}

  public record ApplicationUpdateRecord(
      Long applicationNumber,
      Long federalApplicationNumber,
      LocalDate applicationDate,
      Long termDays,
      LocalDate receivedDate,
      Double applicationVolume,
      Double averageLogVolume,
      String productLocation,
      String entryUserId,
      Instant entryTimestamp,
      String updateUserId,
      Instant updateTimestamp,
      Long exportScheduleId,
      String agentClientNumber,
      String agentClientLocationCode,
      String ownerClientNumber,
      String ownerClientLocationCode,
      String exemptionNumber,
      String exemptionReasonCode,
      String applicationStatusCode,
      String applicantTypeCode,
      Long orgUnitNumber,
      String productTypeCode,
      String jurisdictionCode,
      String growthTypeCode,
      String agentContactName,
      String ownerContactName,
      String oicIndicator) {}

  public record ApplicationClientSnapshotRow(
      String agentClientNumber,
      String agentClientLocationCode,
      String agentContactName,
      String ownerClientNumber,
      String ownerClientLocationCode,
      String ownerContactName) {}

  public record ApplicationEditContextRow(
      Long applicationNumber,
      String applicationStatusCode,
      String jurisdictionCode,
      String productTypeCode,
      Long exportScheduleId,
      LocalDate advertisingDate,
      Instant approvalDate,
      String oicIndicator,
      String exemptionNumber,
      Long orgUnitNumber) {}

  public record CodeRow(String code, String description, long groupBy, long orderBy) {}

  public record EndUseRow(String speciesCode, String endUseCode) {}

  public record TimberMarkRow(
      String timberMark,
      String markStatus,
      String forestFileId,
      String fileTypeCode) {}

  public record SpeciesGradeEndUseRow(
      String speciesCode,
      String gradeCode,
      String endUseCode,
      String excolTranslationValue,
      Long orgUnitNumber) {}

  public record ExcolValidationRow(String excolCode) {}

  public record ApplicationScaleRow(String timberMark) {}

  public record ApplicationPermitRow(Long permitNumber, String statusDescription) {}

  public record ApplicationScaleDetailRow(
      String exportScaleDetailId,
      String timberMark,
      String exportSpeciesCode,
      String exportGradeCode,
      double speciesGradeVolume,
      long piecesCount,
      Long applicationNumber,
      String exportPermitDetailNumber,
      String packageNumber,
      String cascadeSplitCode) {}

  public record EndUseMutationRecord(String speciesCode, String endUseCode) {}

  public record PackageMutationRecord(
      String packageNumber,
      Long applicationNumber,
      String reprocessedIndicator,
      Double packageVolume,
      Double averageLength,
      Double averageDiameter,
      String comments,
      Double packageFee,
      Long federalPermitNumber,
      Long reservePermitNumber,
      String packageStatusCode,
      String growthTypeCode,
      String productTypeCode,
      String entryUserId,
      Instant entryTimestamp,
      String updateUserId,
      List<EndUseMutationRecord> endUses) {}

  public record PackageMutationRow(
      String packageNumber,
      Long applicationNumber,
      String reprocessedIndicator,
      Double packageVolume,
      Double averageLength,
      Double averageDiameter,
      String comments,
      Double packageFee,
      Long federalPermitNumber,
      Long reservePermitNumber,
      String packageStatusCode,
      String growthTypeCode,
      String productTypeCode,
      String entryUserId,
      Instant entryTimestamp) {}

  public record ScaleMutationRecord(
      String scaleDetailId,
      String timberMark,
      Long piecesCount,
      Double speciesGradeVolume,
      String packageNumber,
      String speciesCode,
      String gradeCode,
      Long applicationNumber,
      Long exportPermitDetailNumber,
      Double exemptionOverrideRate,
      String entryUserId,
      Instant entryTimestamp,
      String updateUserId) {}

  public record ScaleMutationRow(
      String scaleDetailId,
      String timberMark,
      Long piecesCount,
      Double speciesGradeVolume,
      String packageNumber,
      String speciesCode,
      String gradeCode,
      Long applicationNumber,
      Long exportPermitDetailNumber,
      String entryUserId,
      Instant entryTimestamp) {}

  public record PackageDetailsRow(
      String packageNumber,
      double packageVolume,
      double averageLength,
      double averageDiameter,
      String packageStatusCode,
      String comments,
      String reprocessedIndicator,
      String growthTypeCode,
      String productTypeCode) {}

  private PackageDetailsRow mapPackageDetailsRow(ResultSet rs) throws SQLException {
    return new PackageDetailsRow(
        getRawString(rs, "PACKAGE_NUMBER"),
        zeroIfNull(getDouble(rs, "PACKAGE_VOLUME")),
        zeroIfNull(getDouble(rs, "AVERAGE_LENGTH")),
        zeroIfNull(getDouble(rs, "AVERAGE_DIAMETER")),
        getString(rs, "EXPORT_PACKAGE_STATUS_CODE"),
        getString(rs, "COMMENTS"),
        getString(rs, "PACKAGE_REPROCESSED_INDICATOR"),
        getString(rs, "EXPORT_GROWTH_TYPE_CODE"),
        getString(rs, "EXPORT_PRODUCT_TYPE_CODE"));
  }

  private void setStringOrNull(PreparedStatement cs, int index, String value) throws SQLException {
    String normalized = trim(value);
    if (normalized == null) {
      cs.setNull(index, Types.VARCHAR);
    } else {
      cs.setString(index, normalized);
    }
  }

  private void setPackageNumberOrNull(PreparedStatement cs, int index, String value)
      throws SQLException {
    String persistedPackageNumber = preservePackageNumber(value);
    if (persistedPackageNumber == null) {
      cs.setNull(index, Types.VARCHAR);
    } else {
      cs.setString(index, persistedPackageNumber);
    }
  }

  private String preservePackageNumber(String value) {
    return value == null || value.isBlank() ? null : value;
  }

  private void setProductLocation(CallableStatement cs, int index, String value) throws SQLException {
    // Preserve Oracle's single-space PRODUCT_LOCATION sentinel instead of trimming it to SQL NULL.
    if (value == null) {
      cs.setNull(index, Types.VARCHAR);
    } else {
      cs.setString(index, value);
    }
  }

  private long zeroIfNull(Long value) {
    return value == null ? 0L : value;
  }

  private double zeroIfNull(Double value) {
    return value == null ? 0.0d : value;
  }

  private void setLongOrNull(PreparedStatement cs, int index, Long value) throws SQLException {
    if (value == null) {
      cs.setNull(index, Types.NUMERIC);
    } else {
      cs.setLong(index, value);
    }
  }

  private void setDoubleOrNull(PreparedStatement cs, int index, Double value) throws SQLException {
    if (value == null) {
      cs.setNull(index, Types.DOUBLE);
    } else {
      cs.setDouble(index, value);
    }
  }

  private void setDateOrNull(CallableStatement cs, int index, LocalDate value) throws SQLException {
    if (value == null) {
      cs.setNull(index, Types.DATE);
    } else {
      cs.setDate(index, Date.valueOf(value));
    }
  }

  private void setTimestampOrNull(PreparedStatement cs, int index, Instant value) throws SQLException {
    if (value == null) {
      cs.setNull(index, Types.TIMESTAMP);
    } else {
      cs.setTimestamp(index, Timestamp.from(value));
    }
  }

}
