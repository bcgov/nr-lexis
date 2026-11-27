package ca.bc.gov.mof.lexis.service.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ca.bc.gov.mof.lexis.repository.application.ApplicationDetailsRpcRepository;
import ca.bc.gov.mof.lexis.repository.application.DuplicatePackageNumberException;
import ca.bc.gov.mof.lexis.repository.application.SharedRemarkNumberTestDatabase;
import ca.bc.gov.mof.lexis.repository.client.ClientLookupRepository;
import ca.bc.gov.mof.lexis.dto.exemption.ExemptionDetailDto;
import ca.bc.gov.mof.lexis.service.exemption.ExemptionService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Test | OracleApplicationDetailsRpcService")
class OracleApplicationDetailsRpcServiceTest {

  @Mock private ApplicationDetailsRpcRepository repository;
  @Mock private ClientLookupRepository clientRepository;
  @Mock private ExemptionService exemptionService;
  @InjectMocks private OracleApplicationDetailsRpcService service;

  @BeforeEach
  void stubValidApplicationReferences() {
    org.mockito.Mockito.lenient()
        .when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecord()));
    org.mockito.Mockito.lenient()
        .when(repository.isProductTypeCodeValidRequired(org.mockito.ArgumentMatchers.anyString()))
        .thenReturn(true);
    org.mockito.Mockito.lenient()
        .when(repository.isGrowthTypeCodeValidRequired(org.mockito.ArgumentMatchers.anyString()))
        .thenReturn(true);
    org.mockito.Mockito.lenient()
        .when(repository.isPackageStatusCodeValidRequired(org.mockito.ArgumentMatchers.anyString()))
        .thenReturn(true);
    org.mockito.Mockito.lenient()
        .when(repository.findSpeciesCodeRequired(org.mockito.ArgumentMatchers.anyString()))
        .thenAnswer(
            invocation ->
                Optional.of(
                    new ApplicationDetailsRpcRepository.CodeRow(
                        invocation.getArgument(0), invocation.getArgument(0), 1L, 1L)));
    org.mockito.Mockito.lenient()
        .when(repository.findEndUseCodeRequired(org.mockito.ArgumentMatchers.anyString()))
        .thenAnswer(
            invocation ->
                Optional.of(
                    new ApplicationDetailsRpcRepository.CodeRow(
                        invocation.getArgument(0), invocation.getArgument(0), 1L, 1L)));
    org.mockito.Mockito.lenient()
        .when(
            repository.findCandidateExcolCodesRequired(
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyLong()))
        .thenAnswer(
            invocation ->
                List.of(
                    new ApplicationDetailsRpcRepository.ExcolValidationRow(
                        invocation.<String>getArgument(1)
                            + "/"
                            + invocation.<String>getArgument(2))));
    org.mockito.Mockito.lenient()
        .when(
            repository.findCandidateEndUseCodesRequired(
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyLong()))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("OT")));
    org.mockito.Mockito.lenient()
        .when(repository.isExemptionReasonCodeValidRequired(org.mockito.ArgumentMatchers.anyString()))
        .thenReturn(true);
    org.mockito.Mockito.lenient()
        .when(repository.isApplicationStatusCodeValidRequired(org.mockito.ArgumentMatchers.anyString()))
        .thenReturn(true);
    org.mockito.Mockito.lenient()
        .when(repository.isApplicantTypeCodeValidRequired(org.mockito.ArgumentMatchers.anyString()))
        .thenReturn(true);
    org.mockito.Mockito.lenient()
        .when(repository.isJurisdictionCodeValidRequired(org.mockito.ArgumentMatchers.anyString()))
        .thenReturn(true);
    org.mockito.Mockito.lenient()
        .when(repository.isOrgUnitValidRequired(org.mockito.ArgumentMatchers.anyLong()))
        .thenReturn(true);
    org.mockito.Mockito.lenient()
        .when(
            repository.findSpeciesEndUsesByRegionRequired(
                org.mockito.ArgumentMatchers.anyString()))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.SpeciesGradeEndUseRow(
                    "HE", "1", "PL", "HE/PL", 11L)));
    org.mockito.Mockito.lenient()
        .when(
            repository.findSpeciesEndUsesByRegionSpeciesRequired(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString()))
        .thenAnswer(
            invocation ->
                List.of(
                    new ApplicationDetailsRpcRepository.SpeciesGradeEndUseRow(
                        invocation.getArgument(1), "1", "PL", "HE/PL", 11L)));
    org.mockito.Mockito.lenient()
        .when(
            clientRepository.findLocationByClientNumberCodeRequired(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString()))
        .thenReturn(
            Optional.of(
                new ClientLookupRepository.ClientLocationRow(
                    "00000000",
                    "01",
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null)));
  }

  @Test
  void getDocumentDetailsShouldMergeApplicationAndPermitDocuments() {
    when(repository.findApplicationDocumentDetailsByApplicationNumber(1000456L))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.DocumentRow(
                    10L, "application-a.pdf", null, "UPLOAD")));
    when(repository.findPermitNumbersByApplicationNumber(1000456L)).thenReturn(List.of(7000123L));
    when(repository.findPermitDocumentDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.DocumentRow(
                    20L, "permit-a.pdf", "Permit copy", "UPLOAD")));
    when(repository.findAttachmentTypeDescription("UPLOAD")).thenReturn(Optional.of("Uploaded document"));

    List<ApplicationDetailsRpcService.DocumentItem> response = service.getDocumentDetails(1000456L);

    assertThat(response).hasSize(2);
    assertThat(response.get(0).description()).isNull();
    assertThat(response.get(0).type()).isEqualTo("Uploaded document");
    assertThat(response.get(0).source()).isEqualTo("application");
    assertThat(response.get(0).sourceApplicationNumber()).isEqualTo(1000456L);
    assertThat(response.get(0).deletable()).isTrue();
    assertThat(response.get(1).name()).isEqualTo("permit-a.pdf");
    assertThat(response.get(1).source()).isEqualTo("permit");
    assertThat(response.get(1).sourcePermitNumber()).isEqualTo(7000123L);
    assertThat(response.get(1).deletable()).isFalse();
    verify(repository).findApplicationDocumentDetailsByApplicationNumber(1000456L);
    verify(repository).findPermitNumbersByApplicationNumber(1000456L);
    verify(repository).findPermitDocumentDetailsByPermitNumber(7000123L);
    verify(repository).findAttachmentTypeDescription("UPLOAD");
  }

  @Test
  void getRemarkShouldLookUpTheRemarkByApplicationAndNumber() {
    when(repository.findRemark(44L, 1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.RemarkRow(
                    44L, 1000456L, "hello", "idir\\jsmith", Instant.EPOCH)));

    assertThat(service.getRemark(44L, 1000456L)).contains("hello");
    assertThat(service.remarkBelongsToApplication(44L, 1000456L)).isTrue();
  }

  @Test
  void sharedRemarkNumberShouldBeRefusedWithoutCallingTheProcedure() {
    try (SharedRemarkNumberTestDatabase database = new SharedRemarkNumberTestDatabase()) {
      SharedRemarkNumberTestDatabase.RemarkProcedureRepository sharedNumberRepository =
          database.repository();
      OracleApplicationDetailsRpcService sharedNumberService =
          new OracleApplicationDetailsRpcService(
              sharedNumberRepository, clientRepository, exemptionService);
      long remarkNumber = SharedRemarkNumberTestDatabase.REMARK_NUMBER;
      long applicationNumber = SharedRemarkNumberTestDatabase.APPLICATION_NUMBER;
      List<java.util.Map<String, Object>> before = database.rows();

      assertThat(sharedNumberService.remarkBelongsToApplication(remarkNumber, applicationNumber))
          .isTrue();
      assertThat(
              sharedNumberService.remarkBelongsToApplication(
                  remarkNumber, SharedRemarkNumberTestDatabase.APPLICATION_WITHOUT_REMARK))
          .isFalse();
      assertThat(sharedNumberService.getRemark(remarkNumber, applicationNumber))
          .contains(SharedRemarkNumberTestDatabase.REMARK);
      assertThat(
              sharedNumberService.getRemark(
                  remarkNumber, SharedRemarkNumberTestDatabase.OTHER_APPLICATION_NUMBER))
          .contains(SharedRemarkNumberTestDatabase.OTHER_REMARK);
      assertThat(sharedNumberService.isRemarkNumberShared(remarkNumber)).isTrue();
      assertThat(
              sharedNumberService.persistRemark(
                  Long.toString(remarkNumber),
                  applicationNumber,
                  "Corrected remark",
                  "idir\\jsmith"))
          .isEmpty();

      assertThat(sharedNumberRepository.remarkUpdateCalls()).isEmpty();
      assertThat(database.rows()).isEqualTo(before);
    }
  }

  @Test
  void uniqueRemarkNumberShouldStillBeEditedThroughTheProcedure() {
    try (SharedRemarkNumberTestDatabase database = new SharedRemarkNumberTestDatabase()) {
      SharedRemarkNumberTestDatabase.RemarkProcedureRepository uniqueNumberRepository =
          database.repository();
      OracleApplicationDetailsRpcService uniqueNumberService =
          new OracleApplicationDetailsRpcService(
              uniqueNumberRepository, clientRepository, exemptionService);
      long remarkNumber = SharedRemarkNumberTestDatabase.UNIQUE_REMARK_NUMBER;

      assertThat(uniqueNumberService.isRemarkNumberShared(remarkNumber)).isFalse();
      assertThat(
              uniqueNumberService.persistRemark(
                  Long.toString(remarkNumber),
                  SharedRemarkNumberTestDatabase.APPLICATION_NUMBER,
                  "Corrected remark",
                  "idir\\jsmith"))
          .hasValueSatisfying(
              persisted -> {
                assertThat(persisted.remarkId()).isEqualTo(remarkNumber);
                assertThat(persisted.remark()).isEqualTo("Corrected remark");
              });
      assertThat(uniqueNumberRepository.remarkUpdateCalls()).hasSize(1);
    }
  }

  @Test
  void persistRemarkShouldInsertWhenRemarkIdIsNew() {
    Instant now = Instant.parse("2026-05-27T17:30:00Z");
    when(repository.insertRemark(org.mockito.ArgumentMatchers.eq(1000456L), org.mockito.ArgumentMatchers.eq("hello"), org.mockito.ArgumentMatchers.eq("idir\\jsmith"), any(Instant.class)))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.RemarkRow(
                    12L, 1000456L, "hello", "idir\\jsmith", now)));

    Optional<ApplicationDetailsRpcService.PersistedRemark> response =
        service.persistRemark("new", 1000456L, "hello", "idir\\jsmith");

    assertThat(response).isPresent();
    assertThat(response.get().remarkId()).isEqualTo(12L);
    assertThat(response.get().displayRemark()).isEqualTo("hello");
  }

  @Test
  void persistRemarkShouldRollBackWhenInsertReturnsNoRow() {
    when(repository.insertRemark(
            org.mockito.ArgumentMatchers.eq(1000456L),
            org.mockito.ArgumentMatchers.eq("hello"),
            org.mockito.ArgumentMatchers.eq("idir\\jsmith"),
            any(Instant.class)))
        .thenReturn(Optional.empty());
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    Optional<ApplicationDetailsRpcService.PersistedRemark> response =
        transactionalService(transactionManager)
            .persistRemark("new", 1000456L, "hello", "idir\\jsmith");

    assertThat(response).isEmpty();
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void persistRemarkShouldRollBackWhenInsertReturnsMapperZeroId() {
    when(repository.insertRemark(
            org.mockito.ArgumentMatchers.eq(1000456L),
            org.mockito.ArgumentMatchers.eq("hello"),
            org.mockito.ArgumentMatchers.eq("idir\\jsmith"),
            any(Instant.class)))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.RemarkRow(
                    0L, 1000456L, "hello", "idir\\jsmith", Instant.now())));
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    Optional<ApplicationDetailsRpcService.PersistedRemark> response =
        transactionalService(transactionManager)
            .persistRemark("new", 1000456L, "hello", "idir\\jsmith");

    assertThat(response).isEmpty();
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void persistRemarkShouldUpdateWhenRemarkIdExists() {
    Instant now = Instant.parse("2026-05-27T17:45:00Z");
    when(repository.updateRemark(org.mockito.ArgumentMatchers.eq(44L), org.mockito.ArgumentMatchers.eq(1000456L), org.mockito.ArgumentMatchers.eq("updated"), org.mockito.ArgumentMatchers.eq("idir\\jsmith"), any(Instant.class))).thenReturn(true);
    when(repository.findRemarkRequired(44L, 1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.RemarkRow(
                    44L, 1000456L, "updated", "idir\\jsmith", now)));

    Optional<ApplicationDetailsRpcService.PersistedRemark> response =
        service.persistRemark("44", 1000456L, "updated", "idir\\jsmith");

    assertThat(response).isPresent();
    assertThat(response.get().remarkId()).isEqualTo(44L);
    verify(repository)
        .updateRemark(
            org.mockito.ArgumentMatchers.eq(44L),
            org.mockito.ArgumentMatchers.eq(1000456L),
            org.mockito.ArgumentMatchers.eq("updated"),
            org.mockito.ArgumentMatchers.eq("idir\\jsmith"),
            any(Instant.class));
    verify(repository).findRemarkRequired(44L, 1000456L);
  }

  @Test
  void persistRemarkShouldRollBackWhenUpdatedRemarkCannotBeVerified() {
    when(repository.updateRemark(
            org.mockito.ArgumentMatchers.eq(44L),
            org.mockito.ArgumentMatchers.eq(1000456L),
            org.mockito.ArgumentMatchers.eq("updated"),
            org.mockito.ArgumentMatchers.eq("idir\\jsmith"),
            any(Instant.class)))
        .thenReturn(true);
    when(repository.findRemarkRequired(44L, 1000456L)).thenReturn(Optional.empty());
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();
    TransactionInterceptor transactionInterceptor =
        new TransactionInterceptor(
            transactionManager, new AnnotationTransactionAttributeSource());
    ProxyFactory proxyFactory = new ProxyFactory(service);
    proxyFactory.addAdvice(transactionInterceptor);
    ApplicationDetailsRpcService transactionalService =
        (ApplicationDetailsRpcService) proxyFactory.getProxy();

    Optional<ApplicationDetailsRpcService.PersistedRemark> response =
        transactionalService.persistRemark("44", 1000456L, "updated", "idir\\jsmith");

    assertThat(response).isEmpty();
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void persistRemarkShouldReturnEmptyWhenApplicationInvalid() {
    Optional<ApplicationDetailsRpcService.PersistedRemark> response =
        service.persistRemark("new", null, "hello", "idir\\jsmith");

    assertThat(response).isEmpty();
    verifyNoInteractions(repository);
  }

  @Test
  void persistRemarkShouldRejectTextOracleCannotStoreBeforeWriting() {
    assertThat(service.persistRemark("new", 1000456L, "café", "idir\\jsmith")).isEmpty();
    assertThat(service.persistRemark("new", 1000456L, "r".repeat(255), "idir\\jsmith"))
        .isEmpty();
    assertThat(service.persistRemark("new", 1000456L, "&".repeat(255), "idir\\jsmith"))
        .isEmpty();
    assertThat(service.persistRemark("44", 1000456L, "&".repeat(255), "idir\\jsmith"))
        .isEmpty();

    verifyNoInteractions(repository);
  }

  @Test
  void persistRemarkShouldAcceptStorageLimitWithoutConvertingLiteralEntities() {
    String remark = "&amp;".repeat(50) + "1234";
    when(repository.insertRemark(
            org.mockito.ArgumentMatchers.eq(1000456L),
            org.mockito.ArgumentMatchers.eq(remark),
            org.mockito.ArgumentMatchers.eq("idir\\jsmith"),
            any(Instant.class)))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.RemarkRow(
                    12L, 1000456L, remark, "idir\\jsmith", Instant.now())));

    Optional<ApplicationDetailsRpcService.PersistedRemark> response =
        service.persistRemark("new", 1000456L, remark, "idir\\jsmith");

    assertThat(response).isPresent();
    assertThat(response.get().remark()).isEqualTo(remark);
    verify(repository).insertRemark(
        org.mockito.ArgumentMatchers.eq(1000456L),
        org.mockito.ArgumentMatchers.eq(remark),
        org.mockito.ArgumentMatchers.eq("idir\\jsmith"),
        any(Instant.class));
  }

  @Test
  void addApplicationShouldIgnoreARemarkThatExceedsTheStorageLimit() {
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/PL")));
    when(repository.insertApplication(any(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class)))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.ApplicationInsertRow(1000456L)));
    when(repository.replaceApplicationEndUses(
            org.mockito.ArgumentMatchers.eq(1000456L), org.mockito.ArgumentMatchers.anyList()))
        .thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            withRemark(validCreateApplicationRequest(180L), "&".repeat(255)), "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    verify(repository, never()).insertRemark(any(), any(), any(), any());
  }

  @Test
  void addApplicationShouldReturnValidationErrorsBeforeOracleInsert() {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("A valid application date is required.");
    verifyNoInteractions(repository);
  }

  @Test
  void hiddenBlanketOicApplicationShouldStillEnforceOracleTextStorageLimits() {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addHiddenBlanketOicApplication(
            withApplicationText(
                withAgentApplicant(validCreateApplicationRequest(180L)),
                "café",
                "Agent ".repeat(21),
                "Owner ".repeat(21),
                null),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "Location of logs contains characters the current LEXIS database cannot store.",
            "Agent contact name must not exceed 120 bytes.",
            "Owner contact name must not exceed 120 bytes.");
    verifyNoInteractions(repository);
  }

  @Test
  void addApplicationShouldIgnoreCallerControlledValidationBypass() {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, false),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("A valid application date is required.");
    verifyNoInteractions(repository);
  }

  @Test
  void addApplicationShouldRejectUnconfirmedShortAgentNumberWithLegacyErrorContract() {
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/PL")));
    when(clientRepository.findLocationByClientNumberCodeRequired("123", "01"))
        .thenReturn(Optional.empty());

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            withAgentApplicant(validCreateApplicationRequest(180L), "123"),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.message()).isNull();
    assertThat(response.applicationNumber()).isNull();
    assertThat(response.errors())
        .containsExactly("Application agent location does not exist.");
    assertThat(response.warnings()).isEmpty();
    verify(clientRepository).findLocationByClientNumberCodeRequired("123", "01");
    verify(clientRepository, never())
        .findLocationByClientNumberCodeRequired("00000123", "01");
    verify(repository, never()).insertApplication(any());
  }

  @Test
  void addHiddenBlanketOicApplicationShouldUseExplicitTrustedBypass() {
    when(repository.insertApplication(any(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class)))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.ApplicationInsertRow(1000456L)));
    when(repository.replaceApplicationEndUses(
            org.mockito.ArgumentMatchers.eq(1000456L), org.mockito.ArgumentMatchers.anyList()))
        .thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addHiddenBlanketOicApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                180L,
                LocalDate.of(2026, 3, 1),
                9_999_999.0d,
                99.9d,
                "NA",
                null,
                null,
                null,
                "00011111",
                "01",
                "BOIC-1",
                "S",
                "EXE",
                "O",
                11L,
                "S",
                "P",
                "O",
                null,
                "No contacts on file for this location",
                "Y",
                "OT",
                List.of(),
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    assertThat(response.applicationNumber()).isEqualTo(1000456L);
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationInsertRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class);
    verify(repository).insertApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().applicationStatusCode()).isEqualTo("EXE");
    assertThat(recordCaptor.getValue().oicIndicator()).isEqualTo("Y");
  }

  @Test
  void addHiddenBlanketOicApplicationShouldKeepThePermitAgentWhileTheApplicantTypeStaysOwner() {
    when(repository.insertApplication(any(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class)))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.ApplicationInsertRow(1000456L)));
    when(repository.replaceApplicationEndUses(
            org.mockito.ArgumentMatchers.eq(1000456L), org.mockito.ArgumentMatchers.anyList()))
        .thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addHiddenBlanketOicApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                180L,
                LocalDate.of(2026, 3, 1),
                9_999_999.0d,
                99.9d,
                "NA",
                null,
                " 00033333 ",
                " 02 ",
                "00011111",
                "01",
                "BOIC-1",
                "S",
                "EXE",
                "O",
                11L,
                "S",
                "P",
                "O",
                "Agent Contact",
                "No contacts on file for this location",
                "Y",
                "OT",
                List.of(),
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationInsertRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class);
    verify(repository).insertApplication(recordCaptor.capture());
    ApplicationDetailsRpcRepository.ApplicationInsertRecord inserted = recordCaptor.getValue();
    assertThat(inserted.applicantTypeCode()).isEqualTo("O");
    assertThat(inserted.agentClientNumber()).isEqualTo("00033333");
    assertThat(inserted.agentClientLocationCode()).isEqualTo("02");
    assertThat(inserted.agentContactName()).isEqualTo("Agent Contact");
    assertThat(inserted.ownerClientNumber()).isEqualTo("00011111");
  }

  @Test
  void addApplicationShouldDropAgentDetailsForAnOwnerApplicant() {
    when(repository.insertApplication(any(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class)))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.ApplicationInsertRow(1000456L)));
    when(repository.replaceApplicationEndUses(
            org.mockito.ArgumentMatchers.eq(1000456L), org.mockito.ArgumentMatchers.anyList()))
        .thenReturn(true);
    ApplicationDetailsRpcService.CreateApplicationRequest valid = validCreateApplicationRequest(180L);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                valid.federalApplicationNumber(),
                valid.applicationDate(),
                valid.termDays(),
                valid.receivedDate(),
                valid.applicationVolume(),
                valid.averageLogVolume(),
                valid.productLocation(),
                valid.exportScheduleId(),
                "00033333",
                "02",
                valid.ownerClientNumber(),
                valid.ownerClientLocationCode(),
                valid.exemptionNumber(),
                valid.exemptionReasonCode(),
                valid.applicationStatusCode(),
                "O",
                valid.orgUnitNumber(),
                valid.productTypeCode(),
                valid.jurisdictionCode(),
                valid.growthTypeCode(),
                "Agent Contact",
                valid.ownerContactName(),
                valid.oicIndicator(),
                valid.endUseCode(),
                valid.speciesCodes(),
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationInsertRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class);
    verify(repository).insertApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().agentClientNumber()).isNull();
    assertThat(recordCaptor.getValue().agentClientLocationCode()).isNull();
    assertThat(recordCaptor.getValue().agentContactName()).isNull();
  }

  @Test
  void addApplicationShouldRejectMissingProductLocationBeforeOracleInsert() {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                125.5d,
                2.4d,
                null,
                null,
                "00022222",
                "01",
                "00011111",
                "02",
                null,
                "U",
                "A",
                11L,
                "H",
                null,
                "O",
                "Agent Contact",
                "Owner Contact",
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("A valid location of logs is required.");
    verifyNoInteractions(repository);
  }

  @Test
  void addApplicationShouldRejectOversizedClientLocationCodesBeforeOracleInsert() {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                125.5d,
                2.4d,
                "Camp 1",
                null,
                "00022222",
                "12345678",
                "00011111",
                "12345678",
                null,
                "U",
                "A",
                11L,
                "H",
                null,
                "O",
                "Agent Contact",
                "Owner Contact",
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "The application owner location code must be 2 characters or fewer.",
            "The application agent location code must be 2 characters or fewer.");
    verifyNoInteractions(repository);
  }

  @Test
  void addApplicationShouldRejectOversizedExemptionReasonCodeBeforeOracleInsert() {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                125.5d,
                2.4d,
                "Camp 1",
                null,
                "00022222",
                "01",
                "00011111",
                "02",
                null,
                "ALL",
                "A",
                11L,
                "H",
                null,
                "O",
                "Agent Contact",
                "Owner Contact",
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("The application exemption reason code must be 1 character or fewer.");
    verifyNoInteractions(repository);
  }

  @Test
  void addApplicationShouldRejectLegacyVolumeRangeBeforeOracleInsert() {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                10_000_000.0d,
                100.0d,
                "Camp 1",
                null,
                "00022222",
                "01",
                "00011111",
                "02",
                null,
                "U",
                "A",
                11L,
                "H",
                null,
                "O",
                "Agent Contact",
                "Owner Contact",
                null,
                null,
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "The application volume must be less than or equal to 9999999.99.",
            "The average log volume must be less than or equal to 99.9.");
    verifyNoInteractions(repository);
  }

  @Test
  void addApplicationShouldRejectLegacyVolumePrecisionBeforeOracleInsert() {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                125.555d,
                2.44d,
                "Camp 1",
                null,
                "00022222",
                "01",
                "00011111",
                "02",
                null,
                "U",
                "A",
                11L,
                "H",
                null,
                "O",
                "Agent Contact",
                "Owner Contact",
                null,
                null,
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "The application volume must have no more than two decimal places.",
            "The average log volume must have no more than one decimal place.");
    verifyNoInteractions(repository);
  }

  @Test
  void addApplicationShouldInsertWhenRequestIsValid() {
    when(repository.findCandidateExcolCodesRequired(2, "FI", "LU", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/FI/LU")));
    when(repository.insertApplication(any(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class)))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.ApplicationInsertRow(1000456L)));
    when(repository.replaceApplicationEndUses(
            org.mockito.ArgumentMatchers.eq(1000456L), org.mockito.ArgumentMatchers.anyList()))
        .thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                9_999_999.99d,
                2.4d,
                "Camp 1",
                null,
                "00022222",
                "01",
                "00011111",
                "02",
                null,
                "U",
                "A",
                11L,
                "H",
                null,
                "O",
                "Agent Contact",
                "Owner Contact",
                null,
                "LU",
                List.of("FI", "HE"),
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    assertThat(response.applicationNumber()).isEqualTo(1000456L);
    assertThat(response.message()).isEqualTo("The application was saved successfully.");

    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationInsertRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class);
    verify(repository).insertApplication(recordCaptor.capture());
    ApplicationDetailsRpcRepository.ApplicationInsertRecord record = recordCaptor.getValue();
    assertThat(record.applicationStatusCode()).isEqualTo("NEW");
    assertThat(record.receivedDate()).isEqualTo(ca.bc.gov.mof.lexis.util.LexisBusinessTime.today());
    assertThat(record.jurisdictionCode()).isEqualTo("P");
    assertThat(record.oicIndicator()).isEqualTo("N");
    assertThat(record.applicantTypeCode()).isEqualTo("A");
    assertThat(record.agentClientNumber()).isEqualTo("00022222");
    assertThat(record.agentClientLocationCode()).isEqualTo("01");
    assertThat(record.ownerClientNumber()).isEqualTo("00011111");
    assertThat(record.ownerClientLocationCode()).isEqualTo("02");
    assertThat(record.applicationVolume()).isEqualTo(9_999_999.99d);
    assertThat(record.entryUserId()).isEqualTo("idir\\jsmith");
    verify(clientRepository)
        .findLocationByClientNumberCodeRequired("00011111", "02");
    verify(repository).replaceApplicationEndUses(
        org.mockito.ArgumentMatchers.eq(1000456L), org.mockito.ArgumentMatchers.anyList());
  }

  @Test
  void addApplicationShouldPropagateOwnerLocationLookupFailureBeforeInsert() {
    DataAccessResourceFailureException lookupFailure =
        new DataAccessResourceFailureException("Oracle lookup failed");
    when(clientRepository.findLocationByClientNumberCodeRequired("00011111", "02"))
        .thenThrow(lookupFailure);

    assertThatThrownBy(
            () -> service.addApplication(validCreateApplicationRequest(180L), "idir\\jsmith"))
        .isSameAs(lookupFailure);

    verify(repository, never()).insertApplication(any());
  }

  @Test
  void addApplicationShouldRollBackWhenInsertReturnsMalformedRow() {
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/PL")));
    when(repository.insertApplication(any(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class)))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.ApplicationInsertRow(null)));
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    ApplicationDetailsRpcService.CreateApplicationResult response =
        transactionalService(transactionManager)
            .addApplication(validCreateApplicationRequest(180L), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.applicationNumber()).isNull();
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void addApplicationShouldCommitWithoutWritingARemarkSentOnCreate() {
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/PL")));
    when(repository.insertApplication(any(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class)))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.ApplicationInsertRow(1000456L)));
    when(repository.replaceApplicationEndUses(
            org.mockito.ArgumentMatchers.eq(1000456L),
            org.mockito.ArgumentMatchers.anyList()))
        .thenReturn(true);
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    ApplicationDetailsRpcService.CreateApplicationResult response =
        transactionalService(transactionManager)
            .addApplication(
                withRemark(validCreateApplicationRequest(180L), "Application remark"),
                "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    assertThat(transactionManager.commits).isEqualTo(1);
    assertThat(transactionManager.rollbacks).isZero();
    verify(repository, never()).insertRemark(any(), any(), any(), any());
  }

  @Test
  void addApplicationShouldForceProvincialNewIdentityAtPublicBoundary() {
    when(repository.findCandidateExcolCodesRequired(2, "FI", "LU", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/FI/LU")));
    when(repository.insertApplication(any(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class)))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.ApplicationInsertRow(1000457L)));
    when(repository.replaceApplicationEndUses(
            org.mockito.ArgumentMatchers.eq(1000457L), org.mockito.ArgumentMatchers.anyList()))
        .thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                700123L,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                125.5d,
                2.4d,
                "Camp 1",
                null,
                "00022222",
                "01",
                "00011111",
                "02",
                null,
                "U",
                "APP",
                "A",
                11L,
                "H",
                "F",
                "O",
                "Agent Contact",
                "Owner Contact",
                "Y",
                "LU",
                List.of("FI", "HE"),
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationInsertRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class);
    verify(repository).insertApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().applicationStatusCode()).isEqualTo("NEW");
    assertThat(recordCaptor.getValue().jurisdictionCode()).isEqualTo("P");
    assertThat(recordCaptor.getValue().federalApplicationNumber()).isNull();
    assertThat(recordCaptor.getValue().oicIndicator()).isEqualTo("N");
  }

  @Test
  void addFederalImportedApplicationShouldAcceptLegacyZeroReference() {
    when(repository.findCandidateExcolCodesRequired(2, "FI", "LU", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/FI/LU")));
    when(repository.insertApplication(any(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class)))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.ApplicationInsertRow(1000457L)));
    when(repository.replaceApplicationEndUses(
            org.mockito.ArgumentMatchers.eq(1000457L), org.mockito.ArgumentMatchers.anyList()))
        .thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addFederalImportedApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                0L,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                125.5d,
                2.4d,
                "Camp 1",
                77L,
                "00022222",
                "01",
                "00011111",
                "02",
                null,
                "U",
                "APP",
                "A",
                11L,
                "H",
                "F",
                "O",
                "Agent Contact",
                "Owner Contact",
                "N",
                "LU",
                List.of("FI", "HE"),
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationInsertRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class);
    verify(repository).insertApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().applicationStatusCode()).isEqualTo("APP");
    assertThat(recordCaptor.getValue().jurisdictionCode()).isEqualTo("F");
    assertThat(recordCaptor.getValue().federalApplicationNumber()).isZero();
  }

  @Test
  void addFederalImportedApplicationShouldRejectNonFederalWorkflowData() {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addFederalImportedApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                125.5d,
                2.4d,
                "Camp 1",
                null,
                null,
                null,
                "00011111",
                "02",
                null,
                "U",
                "NEW",
                "O",
                11L,
                "H",
                "P",
                "O",
                null,
                "Owner Contact",
                "N",
                "LU",
                List.of("FI", "HE"),
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Federal application imports must use jurisdiction F.",
            "A non-negative federal application number is required for federal imports.",
            "Federal application imports must enter LEXIS in approved status.");
    verifyNoInteractions(repository);
  }

  @Test
  void validateApplicationShouldUseExactSpeciesEndUseLookupWithoutInsert() {
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 1909L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/PL")));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.validateApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 6, 17),
                180L,
                LocalDate.of(2026, 6, 17),
                525.0d,
                0.3d,
                "Port Alberni c/o Pacific Towing",
                null,
                null,
                null,
                "1074",
                "03",
                null,
                "S",
                "O",
                1909L,
                "H",
                "P",
                "S",
                null,
                "CUSTOMER SERVICE",
                "N",
                "PL",
                List.of("HE"),
                true));

    assertThat(response.valid()).isTrue();
    assertThat(response.errors()).isEmpty();
    verify(repository).findCandidateExcolCodesRequired(1, "HE", "PL", 1909L);
    verify(repository, never()).insertApplication(any());
  }

  @Test
  void addApplicationShouldRejectLegacyTermMaximumBeforeOracleLookup() {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(validCreateApplicationRequest(100_000L), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("The exemption term must be no more than 99999.");
    verifyNoInteractions(repository);
    verifyNoInteractions(clientRepository);
  }

  @Test
  void addApplicationShouldRejectUnknownReferenceCodesAndClientLocation() {
    when(repository.isProductTypeCodeValidRequired("H")).thenReturn(false);
    when(clientRepository.findLocationByClientNumberCodeRequired("00011111", "02"))
        .thenReturn(Optional.empty());
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/PL")));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(validCreateApplicationRequest(180L), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "Application product type code does not exist.",
            "Application owner location does not exist.");
    verify(repository, never()).insertApplication(any());
  }

  @Test
  void addApplicationShouldRejectInvalidSpeciesEndUseBeforeOracleInsert() {
    when(repository.findCandidateExcolCodesRequired(2, "FI", "LU", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("FI/BA/LU")));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                125.5d,
                2.4d,
                "Camp 1",
                null,
                "00022222",
                "01",
                "00011111",
                "02",
                null,
                "U",
                "A",
                11L,
                "H",
                null,
                "O",
                "Agent Contact",
                "Owner Contact",
                null,
                "LU",
                List.of("FI", "HE"),
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("The application species/enduse sort is not valid for the selected region.");
    verify(repository).findCandidateExcolCodesRequired(2, "FI", "LU", 11L);
    verify(repository, never()).insertApplication(any());
  }

  @Test
  void addApplicationShouldNotStoreCreateCommentsAsARemark() {
    when(repository.insertApplication(any(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class)))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.ApplicationInsertRow(1000456L)));
    when(
            repository.replaceApplicationEndUses(
                1000456L,
                List.of(new ApplicationDetailsRpcRepository.EndUseMutationRecord("HE", "SA"))))
        .thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                125.5d,
                2.4d,
                "Camp 1",
                null,
                null,
                null,
                "00011111",
                "02",
                null,
                "U",
                "O",
                11L,
                "T",
                null,
                "O",
                null,
                "Owner Contact",
                null,
                "SA",
                List.of("HE"),
                " Ready for review ",
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    assertThat(response.applicationNumber()).isEqualTo(1000456L);
    verify(repository)
        .replaceApplicationEndUses(
            1000456L,
            List.of(new ApplicationDetailsRpcRepository.EndUseMutationRecord("HE", "SA")));
    verify(repository, never()).insertRemark(any(), any(), any(), any());
  }

  @Test
  void addApplicationShouldDefaultMissingApplicantTypeToOwnerBeforeOracleInsert() {
    when(repository.findCandidateExcolCodesRequired(1, "HE", "OT", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/OT")));
    when(repository.insertApplication(any(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class)))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.ApplicationInsertRow(1000456L)));
    when(repository.replaceApplicationEndUses(
            org.mockito.ArgumentMatchers.eq(1000456L), org.mockito.ArgumentMatchers.anyList()))
        .thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                125.5d,
                null,
                null,
                null,
                "00022222",
                "01",
                "00011111",
                "02",
                null,
                "U",
                null,
                11L,
                "T",
                null,
                "O",
                "Agent Contact",
                "Owner Contact",
                null,
                null,
                List.of("HE"),
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();

    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationInsertRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class);
    verify(repository).insertApplication(recordCaptor.capture());
    ApplicationDetailsRpcRepository.ApplicationInsertRecord record = recordCaptor.getValue();
    assertThat(record.applicantTypeCode()).isEqualTo("O");
    assertThat(record.agentClientNumber()).isNull();
    assertThat(record.agentClientLocationCode()).isNull();
    assertThat(record.agentContactName()).isNull();
    assertThat(record.averageLogVolume()).isZero();
    assertThat(record.productLocation()).isEqualTo(" ");
    assertThat(record.jurisdictionCode()).isEqualTo("P");
    assertThat(record.oicIndicator()).isEqualTo("N");
  }

  @ParameterizedTest
  @ValueSource(strings = {"S", "T"})
  void addApplicationShouldStoreEnteredLogDetailsWithoutHarvestedOnlyValidation(
      String productTypeCode) {
    when(repository.insertApplication(any()))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.ApplicationInsertRow(1000456L)));
    when(repository.replaceApplicationEndUses(
            org.mockito.ArgumentMatchers.eq(1000456L), org.mockito.ArgumentMatchers.anyList()))
        .thenReturn(true);
    ApplicationDetailsRpcService.CreateApplicationRequest request =
        withProductFields(
            validCreateApplicationRequest(30L),
            productTypeCode,
            99.9d,
            null,
            "O");

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(request, "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationInsertRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class);
    verify(repository).insertApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().averageLogVolume()).isEqualTo(99.9d);
    assertThat(recordCaptor.getValue().productLocation()).isEqualTo(" ");
  }

  @ParameterizedTest
  @ValueSource(strings = {"S", "T"})
  void addApplicationShouldRejectAnAverageLogVolumeTheColumnCannotHold(String productTypeCode) {
    ApplicationDetailsRpcService.CreateApplicationRequest request =
        withProductFields(
            validCreateApplicationRequest(30L),
            productTypeCode,
            150.0d,
            null,
            "O");

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(request, "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("The average log volume must be less than or equal to 99.9.");
    verify(repository, never()).insertApplication(any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"S", "T"})
  void itemsSaveShouldRejectAnAverageLogVolumeTheColumnCannotHold(String productTypeCode) {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(
            Optional.of(
                applicationUpdateRecordWithProductFields(
                    productTypeCode, "O", 1.5d, "Camp 1")));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            withSaveSource(
                applicationSummaryUpdateRequest(
                    1000456L,
                    null,
                    null,
                    null,
                    100.0d,
                    150.0d,
                    null,
                    "Camp 1",
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    productTypeCode,
                    null,
                    "O",
                    null,
                    null,
                    null,
                    true),
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.ITEMS),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("The average log volume must be less than or equal to 99.9.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void addApplicationShouldAllowZeroAverageLogVolumeForHarvestedTimber() {
    when(repository.insertApplication(any()))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.ApplicationInsertRow(1000456L)));
    when(repository.replaceApplicationEndUses(
            org.mockito.ArgumentMatchers.eq(1000456L), org.mockito.ArgumentMatchers.anyList()))
        .thenReturn(true);
    ApplicationDetailsRpcService.CreateApplicationRequest request =
        withProductFields(validCreateApplicationRequest(30L), "H", 0.0d, "Camp 1", "O");

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(request, "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    verify(repository).insertApplication(any());
  }

  @Test
  void addApplicationShouldRejectHarvestedWithoutGrowthTypeBeforeOracleInsert() {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                125.5d,
                2.4d,
                "Camp 1",
                null,
                null,
                null,
                "00011111",
                "02",
                null,
                "U",
                "O",
                11L,
                "H",
                null,
                null,
                null,
                "Owner Contact",
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("A valid growth type code is required.");
    verifyNoInteractions(repository);
  }

  @ParameterizedTest
  @ValueSource(strings = {"H", "S", "T"})
  void addApplicationShouldRequireGrowthTypeForEveryProductTypeBeforeOracleInsert(
      String productTypeCode) {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            withProductFields(
                validCreateApplicationRequest(30L), productTypeCode, 2.4d, "Camp 1", null),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).containsExactly("A valid growth type code is required.");
    verify(repository, never()).insertApplication(any());
  }

  @ParameterizedTest
  @EnumSource(
      value = ApplicationDetailsRpcService.ApplicationSummarySaveSource.class,
      names = {"FULL", "ITEMS"})
  void updateApplicationSummaryShouldRequireGrowthTypeForUnmanufacturedTimber(
      ApplicationDetailsRpcService.ApplicationSummarySaveSource saveSource) {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(
            Optional.of(applicationUpdateRecordWithProductFields("T", null, 1.5d, "Camp 1")));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            withSaveSource(
                applicationSummaryUpdateRequest(
                    1000456L,
                    null,
                    null,
                    null,
                    100.0d,
                    1.5d,
                    null,
                    "Camp 1",
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    "T",
                    null,
                    null,
                    null,
                    null,
                    null,
                    true),
                saveSource),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("A valid growth type code is required.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void addApplicationShouldRejectInvalidApplicantTypeBeforeOracleInsert() {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                125.5d,
                2.4d,
                "Camp 1",
                null,
                null,
                null,
                "00011111",
                "02",
                null,
                "U",
                "X",
                11L,
                "H",
                null,
                null,
                null,
                "Owner Contact",
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("The applicant type code must be O, M, or A.");
    verifyNoInteractions(repository);
  }

  @Test
  void addApplicationShouldDefaultEntryUserWhenPrincipalIsMissing() {
    when(repository.findCandidateExcolCodesRequired(2, "FI", "LU", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/FI/LU")));
    when(repository.insertApplication(any(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class)))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.ApplicationInsertRow(1000456L)));
    when(repository.replaceApplicationEndUses(
            org.mockito.ArgumentMatchers.eq(1000456L), org.mockito.ArgumentMatchers.anyList()))
        .thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.addApplication(
            new ApplicationDetailsRpcService.CreateApplicationRequest(
                null,
                LocalDate.of(2026, 3, 1),
                30L,
                LocalDate.of(2026, 3, 2),
                125.5d,
                2.4d,
                "Camp 1",
                null,
                "00022222",
                "01",
                "00011111",
                "02",
                null,
                "U",
                "A",
                11L,
                "H",
                null,
                "O",
                "Agent Contact",
                "Owner Contact",
                null,
                "LU",
                List.of("FI", "HE"),
                true),
            null);

    assertThat(response.valid()).isTrue();

    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationInsertRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationInsertRecord.class);
    verify(repository).insertApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().entryUserId()).isEqualTo("system");
  }

  @Test
  void getApplicationClientSnapshotShouldMapStoredApplicationClientFields() {
    when(repository.findApplicationClientSnapshot(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.ApplicationClientSnapshotRow(
                    " 00022222 ",
                    " 01 ",
                    " Agent Contact ",
                    " 00011111 ",
                    " 02 ",
                    " Owner Contact ")));

    Optional<ApplicationDetailsRpcService.ApplicationClientSnapshot> response =
        service.getApplicationClientSnapshot(1000456L);

    assertThat(response).isPresent();
    assertThat(response.get().agentClientNumber()).isEqualTo("00022222");
    assertThat(response.get().agentClientLocationCode()).isEqualTo("01");
    assertThat(response.get().agentContactName()).isEqualTo("Agent Contact");
    assertThat(response.get().ownerClientNumber()).isEqualTo("00011111");
    assertThat(response.get().ownerClientLocationCode()).isEqualTo("02");
    assertThat(response.get().ownerContactName()).isEqualTo("Owner Contact");
    verify(repository).findApplicationClientSnapshot(1000456L);
  }

  @Test
  void getApplicationClientSnapshotShouldReturnEmptyForInvalidApplicationNumber() {
    assertThat(service.getApplicationClientSnapshot(null)).isEmpty();
    verifyNoInteractions(repository);
  }

  @Test
  void getSpeciesCodesShouldMapOracleCodeRows() {
    when(repository.findAllSpeciesCodesRequired())
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.CodeRow(" FIR ", " Douglas-fir ", 1L, 1L),
                new ApplicationDetailsRpcRepository.CodeRow(" HEM ", " Hemlock ", 1L, 2L)));

    List<ApplicationDetailsRpcService.CodeItem> response = service.getSpeciesCodes();

    assertThat(response)
        .extracting(
            ApplicationDetailsRpcService.CodeItem::code,
            ApplicationDetailsRpcService.CodeItem::description)
        .containsExactly(tuple("FIR", "Douglas-fir"), tuple("HEM", "Hemlock"));
    verify(repository).findAllSpeciesCodesRequired();
  }

  @Test
  void getPackageStatusCodesShouldMapOracleCodeRows() {
    when(repository.findAllPackageStatusCodesRequired())
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.CodeRow(" ACT ", " Active ", 1L, 1L),
                new ApplicationDetailsRpcRepository.CodeRow(" SHT ", " Shutout ", 1L, 2L)));

    List<ApplicationDetailsRpcService.CodeItem> response = service.getPackageStatusCodes();

    assertThat(response)
        .extracting(
            ApplicationDetailsRpcService.CodeItem::code,
            ApplicationDetailsRpcService.CodeItem::description)
        .containsExactly(tuple("ACT", "Active"), tuple("SHT", "Shutout"));
    verify(repository).findAllPackageStatusCodesRequired();
  }

  @Test
  void requiredPackageOptionFailureShouldPropagateInsteadOfAppearingEmpty() {
    when(repository.findAllSpeciesCodesRequired())
        .thenThrow(new DataAccessResourceFailureException("Oracle unavailable"));

    assertThatThrownBy(service::getSpeciesCodes)
        .isInstanceOf(DataAccessResourceFailureException.class)
        .hasMessage("Oracle unavailable");
  }

  @Test
  void getGradeCodesShouldDeduplicateSortAndResolveDescriptions() {
    when(repository.findSpeciesEndUsesByRegionSpeciesRequired("11", "FIR"))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.SpeciesGradeEndUseRow("FIR", "U", "LUM", "FIR/U", 11L),
                new ApplicationDetailsRpcRepository.SpeciesGradeEndUseRow("FIR", "J", "PUL", "FIR/J", 11L),
                new ApplicationDetailsRpcRepository.SpeciesGradeEndUseRow("FIR", "J", "LUM", "FIR/J", 11L)));
    when(repository.findGradeCodeRequired("J"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("J", "Grade J", 1L, 1L)));
    when(repository.findGradeCodeRequired("U"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("U", "Grade U", 1L, 2L)));

    List<ApplicationDetailsRpcService.CodeItem> response = service.getGradeCodes("11", "FIR");

    assertThat(response)
        .extracting(
            ApplicationDetailsRpcService.CodeItem::code,
            ApplicationDetailsRpcService.CodeItem::description)
        .containsExactly(tuple("J", "Grade J"), tuple("U", "Grade U"));
    verify(repository).findSpeciesEndUsesByRegionSpeciesRequired("11", "FIR");
    verify(repository).findGradeCodeRequired("J");
    verify(repository).findGradeCodeRequired("U");
  }

  @Test
  void getEndUsesForSpeciesRegionShouldUseCandidateEndUsesAndResolveDescriptions() {
    when(repository.findCandidateEndUseCodesRequired(2, "FI", 11L))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ExcolValidationRow("UT"),
                new ApplicationDetailsRpcRepository.ExcolValidationRow("LU"),
                new ApplicationDetailsRpcRepository.ExcolValidationRow("UT"),
                new ApplicationDetailsRpcRepository.ExcolValidationRow("ZZ")));
    when(repository.findEndUseCodeRequired("LU"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("LU", "Lumber", 1L, 1L)));
    when(repository.findEndUseCodeRequired("UT"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("UT", "Utility", 1L, 2L)));
    when(repository.findEndUseCodeRequired("ZZ")).thenReturn(Optional.empty());

    List<ApplicationDetailsRpcService.CodeItem> response =
        service.getEndUsesForSpeciesRegion("11", List.of(" FI ", "HE"));

    assertThat(response)
        .extracting(
            ApplicationDetailsRpcService.CodeItem::code,
            ApplicationDetailsRpcService.CodeItem::description)
        .containsExactly(tuple("LU", "Lumber"), tuple("UT", "Utility"));
    verify(repository).findCandidateEndUseCodesRequired(2, "FI", 11L);
    verify(repository).findEndUseCodeRequired("LU");
    verify(repository).findEndUseCodeRequired("UT");
    verify(repository).findEndUseCodeRequired("ZZ");
  }

  @Test
  void getEndUsesCompletingSpeciesSortShouldOfferOnlyEndUsesOfAnExactRegionalSort() {
    when(repository.findSpeciesEndUsesByRegionSpeciesRequired("1909", "HE"))
        .thenReturn(
            List.of(
                xrefRow("HE", "PL", "HE/BA/PL"),
                xrefRow("HE", "SL", "HE/BA/SL"),
                xrefRow("HE", "CS", "HE/BA/SP/CS"),
                xrefRow("HE", "PL", "HE/PL"),
                xrefRow("HE", "UT", "HE/BA/UT SH")));
    when(repository.findEndUseCodeRequired("PL"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("PL", "Peeler", 1L, 1L)));
    when(repository.findEndUseCodeRequired("SL"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("SL", "Sawlog", 1L, 2L)));
    when(repository.findEndUseCodeRequired("UT"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("UT", "Utility", 1L, 3L)));

    assertThat(service.getEndUsesCompletingSpeciesSort("1909", List.of(" HE ", "BA")))
        .extracting(ApplicationDetailsRpcService.CodeItem::code)
        .containsExactly("PL", "SL", "UT");
  }

  @Test
  void getEndUsesCompletingSpeciesSortShouldOfferNothingForAPartialCombination() {
    when(repository.findSpeciesEndUsesByRegionSpeciesRequired("1909", "HE"))
        .thenReturn(
            List.of(xrefRow("HE", "PL", "HE/BA/PL"), xrefRow("HE", "CS", "HE/BA/SP/CS")));

    assertThat(service.getEndUsesCompletingSpeciesSort("1909", List.of("HE", "SP"))).isEmpty();
    assertThat(service.getEndUsesCompletingSpeciesSort("1909", List.of())).isEmpty();
    assertThat(service.getEndUsesCompletingSpeciesSort("x", List.of("HE"))).isEmpty();
    verify(repository, never()).findEndUseCodeRequired(any());
  }

  private static ApplicationDetailsRpcRepository.SpeciesGradeEndUseRow xrefRow(
      String speciesCode, String endUseCode, String excolCode) {
    return new ApplicationDetailsRpcRepository.SpeciesGradeEndUseRow(
        speciesCode, "U", endUseCode, excolCode, 1909L);
  }

  @Test
  void getRemainingSpeciesShouldReturnRegionSpeciesWhenNoneSelected() {
    when(repository.findSpeciesEndUsesByRegionRequired("11"))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.SpeciesGradeEndUseRow("CE", "J", "UT", "CE/UT", 11L),
                new ApplicationDetailsRpcRepository.SpeciesGradeEndUseRow("HE", "J", "UT", "HE/UT", 11L),
                new ApplicationDetailsRpcRepository.SpeciesGradeEndUseRow("FI", "J", "UT", "FI/UT", 11L)));

    List<ApplicationDetailsRpcService.SpeciesCodeItem> response =
        service.getRemainingSpecies("11", "S", List.of());

    assertThat(response)
        .extracting(ApplicationDetailsRpcService.SpeciesCodeItem::code)
        .containsExactly("FI", "HE");
    verify(repository).findSpeciesEndUsesByRegionRequired("11");
  }

  @Test
  void getRemainingSpeciesShouldFilterCandidateExcolCombinations() {
    when(repository.findCandidateExcolCombinationsRequired(2, "FI", 11L))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ExcolValidationRow("FI/HE/CE/UT"),
                new ApplicationDetailsRpcRepository.ExcolValidationRow("FI/BA/UT"),
                new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/FI/SP/UT")));

    List<ApplicationDetailsRpcService.SpeciesCodeItem> response =
        service.getRemainingSpecies("11", "S", List.of("FI", "HE"));

    assertThat(response)
        .extracting(ApplicationDetailsRpcService.SpeciesCodeItem::code)
        .containsExactly("SP");
    verify(repository).findCandidateExcolCombinationsRequired(2, "FI", 11L);
  }

  @Test
  void getSelectedEndUseShouldReturnFirstApplicationEndUse() {
    when(repository.findEndUsesByApplicationNumberRequired(1000456L))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.EndUseRow("FIR", " LUM "),
                new ApplicationDetailsRpcRepository.EndUseRow("HEM", "PUL")));

    Optional<String> response = service.getSelectedEndUse(1000456L);

    assertThat(response).contains("LUM");
    verify(repository).findEndUsesByApplicationNumberRequired(1000456L);
  }

  @Test
  void getSpeciesForApplicationShouldResolveEndUseDescriptions() {
    when(repository.findEndUsesByApplicationNumberRequired(1000456L))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.EndUseRow(" FIR ", " LUM "),
                new ApplicationDetailsRpcRepository.EndUseRow(" HEM ", " LUM ")));
    when(repository.findEndUseCode("LUM"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("LUM", " Lumber ", 1L, 1L)));

    List<ApplicationDetailsRpcService.SpeciesEndUseItem> response =
        service.getSpeciesForApplication(1000456L);

    assertThat(response)
        .extracting(
            ApplicationDetailsRpcService.SpeciesEndUseItem::species,
            ApplicationDetailsRpcService.SpeciesEndUseItem::endUse,
            ApplicationDetailsRpcService.SpeciesEndUseItem::endUseDescription)
        .containsExactly(tuple("FIR", "LUM", "Lumber"), tuple("HEM", "LUM", "Lumber"));
    verify(repository).findEndUsesByApplicationNumberRequired(1000456L);
    verify(repository).findEndUseCode("LUM");
  }

  @Test
  void applicationSpeciesEndUseSortShouldUseCanonicalLegacyCandidate() {
    when(repository.findEndUsesByApplicationNumberRequired(1000456L))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.EndUseRow("FI", "LUM"),
                new ApplicationDetailsRpcRepository.EndUseRow("HE", "LUM")));
    when(repository.findCandidateExcolCodesRequired(2, "FI", "LUM", 11L))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ExcolValidationRow("FI/HE/OT"),
                new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/FI/LUM")));

    String result = service.getApplicationSpeciesEndUseSort(1000456L);

    assertThat(result).isEqualTo("HE/FI/LUM");
  }

  @Test
  void applicationSpeciesEndUseSortShouldBeBlankWhenNoCandidateMatches() {
    when(repository.findEndUsesByApplicationNumberRequired(1000456L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.EndUseRow("FI", "LUM")));
    when(repository.findCandidateExcolCodesRequired(1, "FI", "LUM", 11L))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/PL"),
                new ApplicationDetailsRpcRepository.ExcolValidationRow("FI/OT")));

    String result = service.getApplicationSpeciesEndUseSort(1000456L);

    assertThat(result).isEmpty();
  }

  @Test
  void getSpeciesForPackageShouldResolveEndUseDescriptions() {
    when(repository.findEndUsesByPackageNumberRequired("PKG-903"))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.EndUseRow("CED", "PUL")));
    when(repository.findEndUseCode("PUL"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("PUL", "Pulp", 1L, 2L)));

    List<ApplicationDetailsRpcService.SpeciesEndUseItem> response =
        service.getSpeciesForPackage("PKG-903");

    assertThat(response)
        .extracting(
            ApplicationDetailsRpcService.SpeciesEndUseItem::species,
            ApplicationDetailsRpcService.SpeciesEndUseItem::endUse,
            ApplicationDetailsRpcService.SpeciesEndUseItem::endUseDescription)
        .containsExactly(tuple("CED", "PUL", "Pulp"));
    verify(repository).findEndUsesByPackageNumberRequired("PKG-903");
    verify(repository).findEndUseCode("PUL");
  }

  @Test
  void endUseLookupFailuresShouldPropagateInsteadOfAppearingEmpty() {
    when(repository.findEndUsesByApplicationNumberRequired(1000456L))
        .thenThrow(new IllegalStateException("Oracle application end-use lookup failed"));
    when(repository.findEndUsesByPackageNumberRequired("PKG-903"))
        .thenThrow(new IllegalStateException("Oracle package end-use lookup failed"));

    assertThatThrownBy(() -> service.getSpeciesForApplication(1000456L))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("application end-use lookup failed");
    assertThatThrownBy(() -> service.getSpeciesForPackage("PKG-903"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("package end-use lookup failed");
  }

  @Test
  void packageDetailLookupFailureShouldPropagateInsteadOfReturningAnEmptyForm() {
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenThrow(new IllegalStateException("Oracle package detail lookup failed"));

    assertThatThrownBy(() -> service.getPackageDetails("PKG-903"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("package detail lookup failed");
  }

  @Test
  void getSpeciesEndUseLookupsShouldReturnEmptyForInvalidInputs() {
    assertThat(service.getSelectedEndUse(null)).isEmpty();
    assertThat(service.getSpeciesForApplication(null)).isEmpty();
    assertThat(service.getSpeciesForPackage(" ")).isEmpty();
    assertThat(service.getEndUsesForSpeciesRegion("11", List.of())).isEmpty();
    assertThat(service.getRemainingSpecies(null, "S", List.of("FI"))).isEmpty();
  }

  @Test
  void getUniqueScalesForApplicationShouldDeduplicateAndSortTimberMarks() {
    when(repository.findScaleDetailsByApplicationNumber(1000456L))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleRow(" TM002 "),
                new ApplicationDetailsRpcRepository.ApplicationScaleRow("TM001"),
                new ApplicationDetailsRpcRepository.ApplicationScaleRow("TM002"),
                new ApplicationDetailsRpcRepository.ApplicationScaleRow(" ")));

    List<ApplicationDetailsRpcService.ApplicationScaleItem> response =
        service.getUniqueScalesForApplication(1000456L);

    assertThat(response)
        .extracting(ApplicationDetailsRpcService.ApplicationScaleItem::timberMark)
        .containsExactly("TM001", "TM002");
    verify(repository).findScaleDetailsByApplicationNumber(1000456L);
  }

  @Test
  void findPermitsShouldDeduplicateByPermitNumberPreservingFirstStatus() {
    when(repository.findPermitsByApplicationNumber(1000456L))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ApplicationPermitRow(7000123L, " Complete "),
                new ApplicationDetailsRpcRepository.ApplicationPermitRow(7000123L, "Duplicate"),
                new ApplicationDetailsRpcRepository.ApplicationPermitRow(7000456L, "Active"),
                new ApplicationDetailsRpcRepository.ApplicationPermitRow(null, "Ignored")));

    List<ApplicationDetailsRpcService.ApplicationPermitItem> response =
        service.findPermits(1000456L);

    assertThat(response)
        .extracting(
            ApplicationDetailsRpcService.ApplicationPermitItem::permitNumber,
            ApplicationDetailsRpcService.ApplicationPermitItem::permitStatusDescription)
        .containsExactly(tuple(7000123L, "Complete"), tuple(7000456L, "Active"));
    verify(repository).findPermitsByApplicationNumber(1000456L);
  }

  @Test
  void permitMutationKeysShouldComeFromOneLookupOfOrdinaryAndOicRelationships() {
    when(repository.findPermitNumbersForApplications(List.of(1000456L)))
        .thenReturn(new TreeSet<>(List.of(7000125L, 7000123L, 7000124L)));

    List<Long> permitNumbers =
        service.getPermitNumbersForApplicationMutation(1000456L);

    assertThat(permitNumbers).containsExactly(7000123L, 7000124L, 7000125L);
    verify(repository, never()).findPermitsByApplicationNumberRequired(any());
  }

  @Test
  void permitMutationKeysShouldAllowAuthoritativeNoLinkResult() {
    when(repository.findPermitNumbersForApplications(List.of(1000456L)))
        .thenReturn(new TreeSet<>());

    assertThat(service.getPermitNumbersForApplicationMutation(1000456L)).isEmpty();
  }

  @Test
  void permitMutationKeysForSeveralApplicationsShouldUseOneLookup() {
    List<Long> applications = List.of(1000457L, 1000456L);
    when(repository.findPermitNumbersForApplications(applications))
        .thenReturn(new TreeSet<>(List.of(7000124L, 7000123L)));

    assertThat(service.getPermitNumbersForApplicationsMutation(applications))
        .containsExactly(7000123L, 7000124L);
    assertThat(service.getPermitNumbersForApplicationsMutation(List.of())).isEmpty();
    verify(repository).findPermitNumbersForApplications(applications);
  }

  @ParameterizedTest
  @ValueSource(strings = {"COM", "com"})
  void getScalesForPackageShouldMarkLockedPermitRowsAsImmutable(String permitStatus) {
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "56", null, "HEM", "U", 6.0d, 8L, 1000456L, null, "PKG-903", null),
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "55", "TM001", "FIR", "J", 10.55d, 12L, 1000456L, "7000123", "PKG-903", "C")));
    when(repository.findSpeciesCode("FIR"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("FIR", "Douglas-fir", 1L, 1L)));
    when(repository.findSpeciesCode("HEM"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("HEM", "Hemlock", 1L, 2L)));
    when(repository.findPermitStatusCodeByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitStatus));

    List<ApplicationDetailsRpcService.ApplicationPackageScaleItem> response =
        service.getScalesForPackage("PKG-903");

    assertThat(response)
        .extracting(
            ApplicationDetailsRpcService.ApplicationPackageScaleItem::permitted,
            ApplicationDetailsRpcService.ApplicationPackageScaleItem::timberMark,
            ApplicationDetailsRpcService.ApplicationPackageScaleItem::species,
            ApplicationDetailsRpcService.ApplicationPackageScaleItem::pieces,
            ApplicationDetailsRpcService.ApplicationPackageScaleItem::grade,
            ApplicationDetailsRpcService.ApplicationPackageScaleItem::volume,
            ApplicationDetailsRpcService.ApplicationPackageScaleItem::id,
            ApplicationDetailsRpcService.ApplicationPackageScaleItem::cascadeSplitCode)
        .containsExactly(
            tuple(true, "TM001", "Douglas-fir", 12L, "J", "10.55", "55", "C"),
            tuple(false, "Unmanufactured", "Hemlock", 8L, "U", "6.0", "56", ""));
    verify(repository).findScaleDetailsByPackageNumber("PKG-903");
    verify(repository).findPermitStatusCodeByPermitNumber(7000123L);
  }

  @ParameterizedTest
  @ValueSource(strings = {"PPD", "EXP", "CAN"})
  void getScalesForPackageShouldKeepScalesOnPermitsThatAreNotCompleteEditable(String permitStatus) {
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "55", "TM001", "FIR", "J", 10.55d, 12L, 1000456L, "7000123", "PKG-903", "C")));
    when(repository.findSpeciesCode("FIR"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("FIR", "Douglas-fir", 1L, 1L)));
    when(repository.findPermitStatusCodeByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitStatus));

    List<ApplicationDetailsRpcService.ApplicationPackageScaleItem> response =
        service.getScalesForPackage("PKG-903");

    assertThat(response)
        .extracting(ApplicationDetailsRpcService.ApplicationPackageScaleItem::permitted)
        .containsExactly(false);
  }

  @Test
  void packageScaleDisplaysShouldKeepAStoredSecondDecimal() {
    List<ApplicationDetailsRpcRepository.ApplicationScaleDetailRow> scales =
        List.of(
            new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                "60", "R00345", "FI", "D", 0.05d, 1L, 1000456L, null, "PKG-905", null),
            new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                "61", "R00345", "FI", "B", 2.0d, 3L, 1000456L, null, "PKG-905", null));
    when(repository.findScaleDetailsByPackageNumber("PKG-905")).thenReturn(scales);
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-905"))
        .thenReturn(Optional.of(packageDetailsRow("PKG-905", 5.0d)));

    assertThat(service.getScalesForPackage("PKG-905"))
        .extracting(ApplicationDetailsRpcService.ApplicationPackageScaleItem::volume)
        .containsExactly("0.05", "2.0");
    assertThat(service.getPackageDetails("PKG-905").scaledVolume()).isEqualTo(2.05d);
  }

  @Test
  void getScaleByIdShouldReturnLegacyScaleEditPayload() {
    when(repository.findScaleDetailById("55"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "55", null, "FIR", "J", 10.55d, 12L, 1000456L, null, "PKG-903", "C")));

    ApplicationDetailsRpcService.ApplicationScaleDetailItem response = service.getScaleById(" 55 ");

    assertThat(response.success()).isTrue();
    assertThat(response.timberMark()).isEqualTo("Unmanufactured");
    assertThat(response.species()).isEqualTo("FIR");
    assertThat(response.pieces()).isEqualTo("12");
    assertThat(response.grade()).isEqualTo("J");
    assertThat(response.volume()).isEqualTo("10.55");
    assertThat(response.id()).isEqualTo("55");
    verify(repository).findScaleDetailById("55");
  }

  @Test
  void getScaleByIdShouldReturnFalsePayloadWhenMissing() {
    when(repository.findScaleDetailById("999")).thenReturn(Optional.empty());

    ApplicationDetailsRpcService.ApplicationScaleDetailItem response = service.getScaleById("999");

    assertThat(response.success()).isFalse();
    assertThat(response.timberMark()).isNull();
    verify(repository).findScaleDetailById("999");
  }

  @Test
  void isPackageValidShouldReturnLegacyExistsMessageWhenPackageExists() {
    when(repository.packageExists("PKG-903")).thenReturn(true);

    ApplicationDetailsRpcService.PackageValidityItem response = service.isPackageValid(" PKG-903 ");

    assertThat(response.valid()).isFalse();
    assertThat(response.message()).isEqualTo("Package PKG-903 already exists.");
    verify(repository).packageExists("PKG-903");
  }

  @Test
  void isPackageValidShouldReturnTrueWhenPackageMissing() {
    when(repository.packageExists("PKG-903")).thenReturn(false);

    ApplicationDetailsRpcService.PackageValidityItem response = service.isPackageValid("PKG-903");

    assertThat(response.valid()).isTrue();
    assertThat(response.message()).isNull();
    verify(repository).packageExists("PKG-903");
  }

  @Test
  void addPackageShouldInsertPackageWithLegacyEndUseRows() {
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.insertPackage(any()))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-903", 1000456L, "N", 99.5d, 12.0d, 24.0d, "Test", null,
                    null, null, "A", "S", "H", "idir\\jsmith", Instant.now())));

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addPackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                " PKG-903 ",
                null,
                1000456L,
                99.5d,
                12.0d,
                24.0d,
                "A",
                "Test",
                "N",
                "S",
                "H",
                "LU",
                List.of("FI", "HE")),
            " idir\\jsmith ");

    assertThat(response.valid()).isTrue();
    assertThat(response.packageNumber()).isEqualTo("PKG-903");
    assertThat(response.volume()).isEqualTo("99.5");

    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).insertPackage(recordCaptor.capture());
    ApplicationDetailsRpcRepository.PackageMutationRecord record = recordCaptor.getValue();
    assertThat(record.packageNumber()).isEqualTo("PKG-903");
    assertThat(record.applicationNumber()).isEqualTo(1000456L);
    assertThat(record.reprocessedIndicator()).isEqualTo("N");
    assertThat(record.packageStatusCode()).isEqualTo("A");
    assertThat(record.entryUserId()).isEqualTo("idir\\jsmith");
    assertThat(record.endUses())
        .extracting(
            ApplicationDetailsRpcRepository.EndUseMutationRecord::speciesCode,
            ApplicationDetailsRpcRepository.EndUseMutationRecord::endUseCode)
        .containsExactly(tuple("FI", "LU"), tuple("HE", "LU"));
  }

  @Test
  void addPackageShouldRejectPackageTextOracleCannotStore() {
    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addPackage(
            packageMutationRequest("PKG-\u00e9", null, " ".repeat(181)), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Package number contains characters the current LEXIS database cannot store.",
            "Package comments must not exceed 180 bytes.");
    verify(repository, never()).insertPackage(any());
  }

  @Test
  void addPackageShouldReturnDuplicateValidationAndRollBackExactKeyConflict() {
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.insertPackage(any()))
        .thenThrow(
            new DuplicatePackageNumberException(
                "PKG-903", new DuplicateKeyException("package header duplicate")));
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();
    ApplicationDetailsRpcService transactionalService =
        transactionalService(transactionManager);

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        transactionalService.addPackage(
            validPackageMutationRequest("PKG-903", null), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.packageNumber()).isEqualTo("PKG-903");
    assertThat(response.errors()).containsExactly("Package PKG-903 already exists.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void addPackageShouldRollBackWhenInsertReturnsNoRow() {
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.insertPackage(any())).thenReturn(Optional.empty());
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        transactionalService(transactionManager)
            .addPackage(validPackageMutationRequest("PKG-903", null), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("We were unable to save this package. Please try again.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void addPackageShouldRollBackWhenInsertReturnsMismatchedBusinessKey() {
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.insertPackage(any()))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-OTHER",
                    1000456L,
                    "N",
                    100.0d,
                    10.0d,
                    20.0d,
                    "Test",
                    null,
                    null,
                    null,
                    "A",
                    "O",
                    "H",
                    "idir\\jsmith",
                    Instant.now())));
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        transactionalService(transactionManager)
            .addPackage(validPackageMutationRequest("PKG-903", null), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void addPackageShouldPropagateOtherIntegrityFailures() {
    when(repository.packageExists("PKG-903")).thenReturn(false);
    DataIntegrityViolationException failure =
        new DataIntegrityViolationException("foreign key failure");
    when(repository.insertPackage(any())).thenThrow(failure);

    assertThatThrownBy(
            () ->
                service.addPackage(
                    validPackageMutationRequest("PKG-903", null), "idir\\jsmith"))
        .isSameAs(failure);
  }

  @Test
  void addPackageShouldCarryFederalPermitLinkFieldsToOracleRecord() {
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.insertPackage(any()))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-903", 1000456L, "N", 99.5d, 12.0d, 24.0d, "Test", null,
                    7000123L, 8000123L, "A", "S", "H", "idir\\jsmith", Instant.now())));

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addPackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                99.5d,
                12.0d,
                24.0d,
                "A",
                "Test",
                7000123L,
                8000123L,
                "N",
                "S",
                "H",
                null,
                List.of()),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();

    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).insertPackage(recordCaptor.capture());
    ApplicationDetailsRpcRepository.PackageMutationRecord record = recordCaptor.getValue();
    assertThat(record.federalPermitNumber()).isEqualTo(7000123L);
    assertThat(record.reservePermitNumber()).isEqualTo(8000123L);
  }

  @Test
  void addPackageShouldRejectWhenTotalPackageVolumeExceedsApplicationVolume() {
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findPackagesByApplicationNumber(1000456L))
        .thenReturn(List.of(packageDetailsRow("PKG-1", 75.0d)));

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addPackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                25.1d,
                12.0d,
                24.0d,
                "A",
                "Test",
                "N",
                "S",
                "H",
                null,
                List.of()),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("The package volume must be less than or equal to 25.0.");
    verify(repository, never()).insertPackage(any());
  }

  @Test
  void addPackageShouldSayTheApplicationVolumeIsMetWhenNoVolumeIsLeft() {
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findPackagesByApplicationNumber(1000456L))
        .thenReturn(List.of(packageDetailsRow("PKG-1", 60.0d), packageDetailsRow("PKG-2", 40.0d)));

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addPackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                0.1d,
                12.0d,
                24.0d,
                "A",
                "Test",
                "N",
                "S",
                "H",
                null,
                List.of()),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).containsExactly("The application volume has already been met.");
    verify(repository, never()).insertPackage(any());
  }

  @Test
  void addPackageShouldRejectMissingPackageProductAndGrowthTypeBeforeOracleInsert() {
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findPackagesByApplicationNumber(1000456L)).thenReturn(List.of());

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addPackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                25.0d,
                12.0d,
                24.0d,
                "A",
                "Test",
                "N",
                null,
                null,
                "LU",
                List.of("FI")),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).containsExactly("A valid package product type code is required.");
    verify(repository, never()).insertPackage(any());
  }

  @Test
  void addPackageShouldRejectMissingPackageGrowthTypeForHarvestedProductBeforeOracleInsert() {
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findPackagesByApplicationNumber(1000456L)).thenReturn(List.of());

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addPackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                25.0d,
                12.0d,
                24.0d,
                "A",
                "Test",
                "N",
                null,
                "H",
                "LU",
                List.of("FI")),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).containsExactly("A valid package growth type code is required.");
    verify(repository, never()).insertPackage(any());
  }

  @Test
  void addPackageShouldRejectUnknownReferenceCodesBeforeOracleInsert() {
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.findPackagesByApplicationNumber(1000456L)).thenReturn(List.of());
    when(repository.isPackageStatusCodeValidRequired("A")).thenReturn(false);
    when(repository.isProductTypeCodeValidRequired("H")).thenReturn(false);
    when(repository.isGrowthTypeCodeValidRequired("O")).thenReturn(false);

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addPackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                25.0d,
                12.0d,
                24.0d,
                "A",
                "Test",
                "N",
                "O",
                "H",
                "LU",
                List.of("FI")),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Package status code does not exist.",
            "Package product type code does not exist.",
            "Package growth type code does not exist.");
    verify(repository, never()).findSpeciesCodeRequired(any());
    verify(repository, never()).findEndUseCodeRequired(any());
    verify(repository, never())
        .findCandidateExcolCodesRequired(
            org.mockito.ArgumentMatchers.anyInt(),
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyLong());
    verify(repository, never()).insertPackage(any());
  }

  @Test
  void addPackageShouldSaveSpeciesEndUseCombinationOutsideApplicationRegion() {
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.findPackagesByApplicationNumber(1000456L)).thenReturn(List.of());
    org.mockito.Mockito.lenient()
        .when(repository.findCandidateExcolCodesRequired(1, "FI", "LU", 11L))
        .thenReturn(List.of());
    when(repository.insertPackage(any()))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-903", 1000456L, "N", 25.0d, 12.0d, 24.0d, "Test", null,
                    null, null, "A", "O", "H", "idir\\jsmith", Instant.now())));

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addPackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                25.0d,
                12.0d,
                24.0d,
                "A",
                "Test",
                "N",
                "O",
                "H",
                "LU",
                List.of("FI")),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).insertPackage(recordCaptor.capture());
    assertThat(recordCaptor.getValue().endUses())
        .containsExactly(new ApplicationDetailsRpcRepository.EndUseMutationRecord("FI", "LU"));
    verify(repository, never())
        .findCandidateExcolCodesRequired(
            org.mockito.ArgumentMatchers.anyInt(),
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyLong());
  }

  @Test
  void addPackageShouldSaveSpeciesAndEndUseThatAreNoLongerCurrent() {
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.findPackagesByApplicationNumber(1000456L)).thenReturn(List.of());
    org.mockito.Mockito.lenient()
        .when(repository.findSpeciesCodeRequired("FI"))
        .thenReturn(Optional.empty());
    org.mockito.Mockito.lenient()
        .when(repository.findEndUseCodeRequired("LU"))
        .thenReturn(Optional.empty());
    when(repository.insertPackage(any()))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-903", 1000456L, "N", 25.0d, 12.0d, 24.0d, "Test", null,
                    null, null, "A", "O", "H", "idir\\jsmith", Instant.now())));

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addPackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                25.0d,
                12.0d,
                24.0d,
                "A",
                "Test",
                "N",
                "O",
                "H",
                "LU",
                List.of("FI")),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).insertPackage(recordCaptor.capture());
    assertThat(recordCaptor.getValue().endUses())
        .containsExactly(new ApplicationDetailsRpcRepository.EndUseMutationRecord("FI", "LU"));
    verify(repository, never()).findSpeciesCodeRequired(any());
    verify(repository, never()).findEndUseCodeRequired(any());
  }

  @Test
  void addPackageShouldPropagateReferenceLookupFailureBeforeOracleInsert() {
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.isPackageStatusCodeValidRequired("A"))
        .thenThrow(new DataAccessResourceFailureException("Oracle unavailable"));

    assertThatThrownBy(
            () -> service.addPackage(validPackageMutationRequest("PKG-903", null), "idir\\jsmith"))
        .isInstanceOf(DataAccessResourceFailureException.class)
        .hasMessage("Oracle unavailable");
    verify(repository, never()).insertPackage(any());
  }

  @Test
  void addPackageShouldRejectSystemOwnedBlanketOicApplication() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator("Y")));
    when(repository.packageExists("PKG-903")).thenReturn(false);

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addPackage(
            validPackageMutationRequest("PKG-903", null), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Blanket OIC system applications can only be changed through Blanket OIC workflows.");
    verify(repository, never()).insertPackage(any());
  }

  @Test
  void hiddenBlanketOicPackageAddShouldForceStatusDefaultsForSystemOwnedApplication() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator("Y")));
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.findPackagesByApplicationNumber(1000456L)).thenReturn(List.of());
    when(repository.insertPackage(any()))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-903",
                    1000456L,
                    "N",
                    100.0d,
                    10.0d,
                    20.0d,
                    "Test",
                    null,
                    null,
                    null,
                    "ACT",
                    "O",
                    "H",
                    "idir\\jsmith",
                    Instant.now())));

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addHiddenBlanketOicPackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                100.0d,
                10.0d,
                20.0d,
                "SHT",
                "Test",
                "Y",
                "O",
                "H",
                null,
                List.of()),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).insertPackage(recordCaptor.capture());
    assertThat(recordCaptor.getValue().packageStatusCode()).isEqualTo("ACT");
    assertThat(recordCaptor.getValue().reprocessedIndicator()).isEqualTo("N");
  }

  @Test
  void hiddenBlanketOicPackageAddShouldRejectSpeciesEndUseCombinationOutsideApplicationRegion() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator("Y")));
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.findPackagesByApplicationNumber(1000456L)).thenReturn(List.of());
    when(repository.findCandidateExcolCodesRequired(1, "FI", "LU", 11L)).thenReturn(List.of());

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addHiddenBlanketOicPackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                100.0d,
                10.0d,
                20.0d,
                "SHT",
                "Test",
                "Y",
                "O",
                "H",
                "LU",
                List.of("FI")),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("The package species/enduse sort is not valid for the selected region.");
    verify(repository, never()).insertPackage(any());
  }

  @Test
  void hiddenBlanketOicPackageAddShouldRejectUnknownSpeciesAndEndUse() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator("Y")));
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.findPackagesByApplicationNumber(1000456L)).thenReturn(List.of());
    when(repository.findSpeciesCodeRequired("FI")).thenReturn(Optional.empty());
    when(repository.findEndUseCodeRequired("LU")).thenReturn(Optional.empty());

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addHiddenBlanketOicPackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                100.0d,
                10.0d,
                20.0d,
                "SHT",
                "Test",
                "Y",
                "O",
                "H",
                "LU",
                List.of("FI")),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Package species code FI does not exist.", "Package end-use code does not exist.");
    verify(repository, never()).insertPackage(any());
  }

  @Test
  void hiddenBlanketOicPackageAddShouldRejectAnOrdinaryApplication() {
    when(repository.packageExists("PKG-903")).thenReturn(false);

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.addHiddenBlanketOicPackage(
            validPackageMutationRequest("PKG-903", null), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Blanket OIC system applications can only be changed through Blanket OIC workflows.");
    verify(repository, never()).insertPackage(any());
  }

  @Test
  void hiddenBlanketOicPackageUpdateShouldUseTheTrustedSystemPath() {
    Instant entryTimestamp = Instant.parse("2026-05-01T12:00:00Z");
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(packageMutationRow("PKG-903", entryTimestamp)));
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator("Y")));
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findPackagesByApplicationNumber(1000456L)).thenReturn(List.of());
    when(repository.updatePackage(any())).thenReturn(true);

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updateHiddenBlanketOicPackage(
            validPackageMutationRequest("PKG-903", null), "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    verify(repository).updatePackage(any());
  }

  @Test
  void hiddenBlanketOicPackageUpdateShouldPreservePersistedStatusAndReprocessed() {
    Instant entryTimestamp = Instant.parse("2026-05-01T12:00:00Z");
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903",
            1000456L,
            "Y",
            100.0d,
            10.0d,
            20.0d,
            "Original comments",
            null,
            null,
            null,
            "SHT",
            "O",
            "H",
            "idir\\creator",
            entryTimestamp);
    when(repository.findPackageMutationByPackageNumber("PKG-903")).thenReturn(Optional.of(existing));
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator("Y")));
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findPackagesByApplicationNumber(1000456L)).thenReturn(List.of());
    when(repository.updatePackage(any())).thenReturn(true);

    for (ApplicationDetailsRpcService.PackageMutationRequest request :
        List.of(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                100.0d,
                10.0d,
                20.0d,
                "ACT",
                "Updated stale values",
                "N",
                "O",
                "H",
                null,
                List.of()),
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                100.0d,
                10.0d,
                20.0d,
                " ",
                "Updated blank values",
                " ",
                "O",
                "H",
                null,
                List.of()))) {
      assertThat(service.updateHiddenBlanketOicPackage(request, "idir\\jsmith").valid()).isTrue();
    }

    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository, times(2)).updatePackage(recordCaptor.capture());
    assertThat(recordCaptor.getAllValues())
        .extracting(
            ApplicationDetailsRpcRepository.PackageMutationRecord::packageStatusCode,
            ApplicationDetailsRpcRepository.PackageMutationRecord::reprocessedIndicator,
            ApplicationDetailsRpcRepository.PackageMutationRecord::comments)
        .containsExactly(
            tuple("SHT", "Y", "Updated stale values"),
            tuple("SHT", "Y", "Updated blank values"));
  }

  @Test
  void hiddenBlanketOicPackageUpdateShouldRejectMissingPersistedReprocessedIndicator() {
    Instant entryTimestamp = Instant.parse("2026-05-01T12:00:00Z");
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903",
            1000456L,
            null,
            100.0d,
            10.0d,
            20.0d,
            "Original comments",
            null,
            null,
            null,
            "SHT",
            "O",
            "H",
            "idir\\creator",
            entryTimestamp);
    when(repository.findPackageMutationByPackageNumber("PKG-903")).thenReturn(Optional.of(existing));

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updateHiddenBlanketOicPackage(
            validPackageMutationRequest("PKG-903", null), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("The saved package details could not be verified.");
    verify(repository, never()).updatePackage(any());
  }

  @ParameterizedTest
  @CsvSource({
    "false,0.1,0.2,0.3,true,0.3",
    "false,10.1,16.1,26.2,true,26.2",
    "false,10.1,16.1,26.1,false,26.2",
    "false,10.1,16.1,26.3,true,26.2",
    "false,1.04,1.04,2.0,true,2.0",
    "false,1.04,1.04,2.1,true,2.0",
    "false,1.06,1.06,2.1,false,2.2",
    "false,1.06,1.06,2.2,true,2.2",
    "true,0.1,0.2,0.3,true,0.3",
    "true,10.1,16.1,26.2,true,26.2",
    "true,10.1,16.1,26.1,false,26.2",
    "true,10.1,16.1,26.3,true,26.2",
    "true,1.04,1.04,2.0,true,2.0",
    "true,1.04,1.04,2.1,true,2.0",
    "true,1.06,1.06,2.1,false,2.2",
    "true,1.06,1.06,2.2,true,2.2"
  })
  void updatePackageShouldCompareScaleTotalsAtLegacyDecimalPrecision(
      boolean blanketOic,
      double firstScaleVolume,
      double secondScaleVolume,
      double packageVolume,
      boolean expectedValid,
      String expectedScaleVolume) {
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                packageMutationRow(
                    "PKG-903", packageVolume, Instant.parse("2026-05-01T12:00:00Z"))));
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator(blanketOic ? "Y" : "N")));
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "54", "TM001", "FI", "1", firstScaleVolume, 1L, 1000456L, null, "PKG-903", ""),
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "55", "TM002", "FI", "1", secondScaleVolume, 1L, 1000456L, null, "PKG-903", "")));
    if (expectedValid) {
      when(repository.updatePackage(any())).thenReturn(true);
    }
    ApplicationDetailsRpcService.PackageMutationRequest request =
        new ApplicationDetailsRpcService.PackageMutationRequest(
            "PKG-903", null, 1000456L, packageVolume, 5.0d, 3.0d, "ACT",
            "Updated comments", "N", "S", "H", null, List.of());

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        blanketOic
            ? service.updateHiddenBlanketOicPackage(request, "idir\\jsmith")
            : service.updatePackage(request, "idir\\jsmith");

    assertThat(response.valid()).isEqualTo(expectedValid);
    if (expectedValid) {
      assertThat(response.errors()).isEmpty();
      ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> record =
          ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
      verify(repository).updatePackage(record.capture());
      assertThat(record.getValue().packageVolume()).isEqualTo(packageVolume);
      assertThat(record.getValue().comments()).isEqualTo("Updated comments");
    } else {
      assertThat(response.errors())
          .containsExactly(
              "The package volume must be greater than or equal to the total scale volume ("
                  + expectedScaleVolume
                  + ").");
      verify(repository, never()).updatePackage(any());
    }
  }

  @ParameterizedTest
  @CsvSource({"12.25,12.25,true", "12.0,12.25,false"})
  void updatePackageShouldAcceptAStoredTwoDecimalVolumeOnlyWhenUnchanged(
      double storedVolume, double requestedVolume, boolean expectedValid) {
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                packageMutationRow(
                    "PKG-903", storedVolume, Instant.parse("2026-05-01T12:00:00Z"))));
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator("N")));
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    if (expectedValid) {
      when(repository.updatePackage(any())).thenReturn(true);
    }

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updatePackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903", null, 1000456L, requestedVolume, 5.0d, 3.0d, "ACT",
                "test-2026-11-26", "N", "S", "H", null, List.of()),
            "idir\\jsmith");

    assertThat(response.valid()).isEqualTo(expectedValid);
    if (expectedValid) {
      verify(repository).updatePackage(any());
    } else {
      assertThat(response.errors())
          .containsExactly("The package volume must have no more than one decimal place.");
      verify(repository, never()).updatePackage(any());
    }
  }

  @Test
  void hiddenBlanketOicPackageUpdateShouldRejectCommentsOracleCannotStore() {
    Instant entryTimestamp = Instant.parse("2026-05-01T12:00:00Z");
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(packageMutationRow("PKG-903", entryTimestamp)));
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator("Y")));

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updateHiddenBlanketOicPackage(
            packageMutationRequest("PKG-903", null, "R\u00e9view"), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Package comments contains characters the current LEXIS database cannot store.");
    verify(repository, never()).updatePackage(any());
  }

  @Test
  void hiddenBlanketOicPackageDeleteShouldRequireTheExpectedSystemApplication() {
    Instant entryTimestamp = Instant.parse("2026-05-01T12:00:00Z");
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(packageMutationRow("PKG-903", entryTimestamp)));
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator("Y")));
    when(repository.hasPurchaseOffersForPackageRequired(1000456L, "PKG-903"))
        .thenReturn(false);
    when(repository.deletePackageById("PKG-903", "idir\\jsmith")).thenReturn(true);

    assertThat(
            service.deleteHiddenBlanketOicPackageById(
                "PKG-903", 1000456L, "idir\\jsmith"))
        .isTrue();
    verify(repository).deletePackageById("PKG-903", "idir\\jsmith");
  }

  @Test
  void updatePackageShouldRenamePackageAndMoveScalesWithOneFeeRecalcPerPermit() {
    Instant entryTimestamp = Instant.parse("2026-05-01T12:00:00Z");
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-903", 1000456L, "N", 100.0d, 10.0d, 20.0d, "Old", null,
                    null, null, "A", "O", "H", "idir\\old", entryTimestamp)));
    when(repository.packageExists("PKG-904")).thenReturn(false);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.hasPurchaseOffersForPackageRequired(1000456L, "PKG-903"))
        .thenReturn(false);
    when(repository.insertPackage(any()))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-904", 1000456L, "N", 100.0d, 10.0d, 20.0d, "New", null,
                    null, null, "A", "O", "H", "idir\\old", entryTimestamp)));
    when(repository.findScaleMutationDetailsByPackageNumber("PKG-903"))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ScaleMutationRow(
                    "55", "TM001", 10L, 12.5d, "PKG-903", "FI", "1", 1000456L,
                    null, "idir\\old", entryTimestamp),
                new ApplicationDetailsRpcRepository.ScaleMutationRow(
                    "56", "TM001", 10L, 12.5d, "PKG-903", "FI", "1", 1000456L,
                    7000123L, "idir\\old", entryTimestamp),
                new ApplicationDetailsRpcRepository.ScaleMutationRow(
                    "57", "TM001", 10L, 12.5d, "PKG-903", "FI", "1", 1000456L,
                    7000999L, "idir\\old", entryTimestamp),
                new ApplicationDetailsRpcRepository.ScaleMutationRow(
                    "58", "TM001", 10L, 12.5d, "PKG-903", "FI", "1", 1000456L,
                    7000123L, "idir\\old", entryTimestamp)));
    when(repository.updateScaleDetailWithoutFeeRecalc(any())).thenReturn(true);
    when(repository.updateScaleDetail(any())).thenReturn(true);
    when(repository.deletePackageById("PKG-903", "idir\\jsmith")).thenReturn(true);

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updatePackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                "PKG-904",
                1000456L,
                100.0d,
                10.0d,
                20.0d,
                "A",
                "New",
                "N",
                "O",
                "H",
                null,
                List.of()),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    assertThat(response.packageNumber()).isEqualTo("PKG-904");

    // UPDATE_SCALE recalculates the whole permit, so it runs only for each permit's last row.
    ArgumentCaptor<ApplicationDetailsRpcRepository.ScaleMutationRecord> withoutRecalc =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ScaleMutationRecord.class);
    ArgumentCaptor<ApplicationDetailsRpcRepository.ScaleMutationRecord> withRecalc =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ScaleMutationRecord.class);
    var order = inOrder(repository);
    order.verify(repository, times(2)).updateScaleDetailWithoutFeeRecalc(withoutRecalc.capture());
    order.verify(repository, times(2)).updateScaleDetail(withRecalc.capture());
    order.verify(repository).deletePackageById("PKG-903", "idir\\jsmith");
    assertThat(withoutRecalc.getAllValues())
        .extracting(ApplicationDetailsRpcRepository.ScaleMutationRecord::scaleDetailId)
        .containsExactly("55", "56");
    assertThat(withRecalc.getAllValues())
        .extracting(ApplicationDetailsRpcRepository.ScaleMutationRecord::scaleDetailId)
        .containsExactly("57", "58");
    assertThat(
            java.util.stream.Stream.concat(
                withoutRecalc.getAllValues().stream(), withRecalc.getAllValues().stream()))
        .allSatisfy(
            row -> {
              assertThat(row.packageNumber()).isEqualTo("PKG-904");
              assertThat(row.updateUserId()).isEqualTo("idir\\jsmith");
            });
  }

  @Test
  void updatePackageShouldPreserveRawExistingKeyWhenRequestRepeatsSelectedKey() {
    String paddedPackageNumber = "PKG-903  ";
    Instant entryTimestamp = Instant.parse("2026-05-01T12:00:00Z");
    when(repository.findPackageMutationByPackageNumber(paddedPackageNumber))
        .thenReturn(Optional.of(packageMutationRow(paddedPackageNumber, entryTimestamp)));
    when(repository.findScaleDetailsByPackageNumber(paddedPackageNumber)).thenReturn(List.of());
    when(repository.updatePackage(any())).thenReturn(true);

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updatePackage(
            packageMutationRequest(paddedPackageNumber, paddedPackageNumber, "Edited"),
            "idir\\jsmith");

    verify(repository).updatePackage(any());
    assertThat(response.valid()).withFailMessage("errors=%s", response.errors()).isTrue();
    assertThat(response.packageNumber()).isEqualTo(paddedPackageNumber);
    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).updatePackage(recordCaptor.capture());
    assertThat(recordCaptor.getValue().packageNumber()).isEqualTo(paddedPackageNumber);
    verify(repository, never()).insertPackage(any());
  }

  @Test
  void updatePackageShouldRejectNewPackageNumberOverOracleByteLimit() {
    Instant entryTimestamp = Instant.parse("2026-05-01T12:00:00Z");
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(packageMutationRow("PKG-903", entryTimestamp)));

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updatePackage(
            packageMutationRequest("PKG-903", "P".repeat(21), "Test"), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("New package number must not exceed 20 bytes.");
    verify(repository, never()).insertPackage(any());
    verify(repository, never()).updatePackage(any());
  }

  @Test
  void updatePackageShouldRejectRenameWhenPurchaseOffersAreLinked() {
    Instant entryTimestamp = Instant.parse("2026-05-01T12:00:00Z");
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(packageMutationRow("PKG-903", entryTimestamp)));
    when(repository.packageExists("PKG-904")).thenReturn(false);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.hasPurchaseOffersForPackageRequired(1000456L, "PKG-903"))
        .thenReturn(true);

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updatePackage(
            validPackageMutationRequest("PKG-903", "PKG-904"), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("Package cannot be renamed while purchase offers are linked.");
    verify(repository, never()).insertPackage(any());
    verify(repository, never()).deletePackageById(any(), any());
  }

  @Test
  void updatePackageRenameShouldReturnDuplicateValidationAndRollBackExactKeyConflict() {
    Instant entryTimestamp = Instant.parse("2026-05-01T12:00:00Z");
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-903",
                    1000456L,
                    "N",
                    100.0d,
                    10.0d,
                    20.0d,
                    "Old",
                    null,
                    null,
                    null,
                    "A",
                    "O",
                    "H",
                    "idir\\old",
                    entryTimestamp)));
    when(repository.packageExists("PKG-904")).thenReturn(false);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.insertPackage(any()))
        .thenThrow(
            new DuplicatePackageNumberException(
                "PKG-904", new DuplicateKeyException("package header duplicate")));
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();
    ApplicationDetailsRpcService transactionalService =
        transactionalService(transactionManager);

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        transactionalService.updatePackage(
            validPackageMutationRequest("PKG-903", "PKG-904"), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.packageNumber()).isEqualTo("PKG-904");
    assertThat(response.errors()).containsExactly("Package PKG-904 already exists.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
    verify(repository, never()).findScaleMutationDetailsByPackageNumber("PKG-903");
    verify(repository, never()).deletePackageById("PKG-903", "idir\\jsmith");
  }

  @Test
  void updatePackageShouldPreserveExistingFederalPermitLinkFieldsWhenNotSupplied() {
    Instant entryTimestamp = Instant.parse("2026-05-01T12:00:00Z");
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-903", 1000456L, "N", 100.0d, 10.0d, 20.0d, "Old", null,
                    7000123L, 8000123L, "A", "O", "H", "idir\\old", entryTimestamp)));
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.updatePackage(any())).thenReturn(true);

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updatePackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                100.0d,
                10.0d,
                20.0d,
                "SHT",
                "Updated",
                "Y",
                "O",
                "H",
                null,
                List.of()),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();

    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).updatePackage(recordCaptor.capture());
    ApplicationDetailsRpcRepository.PackageMutationRecord record = recordCaptor.getValue();
    assertThat(record.federalPermitNumber()).isEqualTo(7000123L);
    assertThat(record.reservePermitNumber()).isEqualTo(8000123L);
    assertThat(record.packageStatusCode()).isEqualTo("SHT");
    assertThat(record.reprocessedIndicator()).isEqualTo("Y");
  }

  @ParameterizedTest
  @CsvSource({"H,H", "H,T", "T,H"})
  void updatePackageShouldKeepAStoredPackageWithoutAgeClassSpeciesOrEndUse(
      String packageProductTypeCode, String applicationProductTypeCode) {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(
            Optional.of(
                applicationUpdateRecordWithProductFields(
                    applicationProductTypeCode,
                    "H".equals(applicationProductTypeCode) ? "O" : null,
                    1.5d,
                    "Camp 1")));
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-903", 1000456L, "N", 100.0d, 10.0d, 20.0d, "Old", null, null, null,
                    "ACT", null, packageProductTypeCode, "idir\\old",
                    Instant.parse("2026-05-01T12:00:00Z"))));
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.updatePackage(any())).thenReturn(true);

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updatePackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903", null, 1000456L, 90.0d, 10.0d, 20.0d, "ACT", "Updated", "N", "",
                packageProductTypeCode, "", List.of()),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).updatePackage(recordCaptor.capture());
    assertThat(recordCaptor.getValue().productTypeCode()).isEqualTo(packageProductTypeCode);
    assertThat(recordCaptor.getValue().growthTypeCode()).isNull();
    assertThat(recordCaptor.getValue().endUses()).isEmpty();
    assertThat(recordCaptor.getValue().packageVolume()).isEqualTo(90.0d);
    verify(repository, never()).isProductTypeCodeValidRequired(any());
  }

  @Test
  void updatePackageShouldKeepAStoredSpeciesEndUseSortThatIsNoLongerValidForTheRegion() {
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-903", 1000456L, "N", 100.0d, 10.0d, 20.0d, "Old", null, null, null,
                    "ACT", "O", "H", "idir\\old", Instant.parse("2026-05-01T12:00:00Z"))));
    when(repository.findEndUsesByPackageNumberRequired("PKG-903"))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.EndUseRow("FI", "XX"),
                new ApplicationDetailsRpcRepository.EndUseRow("CE", "XX")));
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.updatePackage(any())).thenReturn(true);

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updatePackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903", null, 1000456L, 90.0d, 10.0d, 20.0d, "ACT", "Updated", "N", "O", "H",
                "XX", List.of("FI", "CE")),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).updatePackage(recordCaptor.capture());
    assertThat(recordCaptor.getValue().endUses())
        .containsExactly(
            new ApplicationDetailsRpcRepository.EndUseMutationRecord("FI", "XX"),
            new ApplicationDetailsRpcRepository.EndUseMutationRecord("CE", "XX"));
    verify(repository, never())
        .findCandidateExcolCodesRequired(
            org.mockito.ArgumentMatchers.anyInt(), any(), any(), any());
  }

  @Test
  void updatePackageShouldStillValidateChangedClassificationAndSpecies() {
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-903", 1000456L, "N", 100.0d, 10.0d, 20.0d, "Old", null, null, null,
                    "ACT", null, "H", "idir\\old", Instant.parse("2026-05-01T12:00:00Z"))));
    when(repository.findEndUsesByPackageNumberRequired("PKG-903"))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.EndUseRow("FI", "XX")));
    when(repository.isGrowthTypeCodeValidRequired("ZZ")).thenReturn(false);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updatePackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903", null, 1000456L, 90.0d, 10.0d, 20.0d, "ACT", "Updated", "N", "ZZ", "H",
                "XX", List.of("FI", "CE")),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "Package growth type code does not exist.",
            "The package species/enduse sort is not valid for the selected region.");
    verify(repository, never()).updatePackage(any());
  }

  @Test
  void updatePackageShouldRejectWhenTotalPackageVolumeExceedsApplicationVolume() {
    Instant entryTimestamp = Instant.parse("2026-05-01T12:00:00Z");
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-903", 1000456L, "N", 20.0d, 10.0d, 20.0d, "Old", null,
                    null, null, "A", "O", "H", "idir\\old", entryTimestamp)));
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findPackagesByApplicationNumber(1000456L))
        .thenReturn(List.of(packageDetailsRow("PKG-903", 20.0d), packageDetailsRow("PKG-904", 80.0d)));

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updatePackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                20.1d,
                10.0d,
                20.0d,
                "A",
                "Updated",
                "N",
                "O",
                "H",
                null,
                List.of()),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("The package volume must be less than or equal to 20.0.");
    verify(repository, never()).updatePackage(any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"COM", "com"})
  void updatePackageShouldRejectWhenPackageHasLockedPermitScale(String permitStatus) {
    Instant entryTimestamp = Instant.parse("2026-05-01T12:00:00Z");
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-903", 1000456L, "N", 20.0d, 10.0d, 20.0d, "Old", null,
                    null, null, "A", "O", "H", "idir\\old", entryTimestamp)));
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(List.of(scaleDetailsRow("55", "PKG-903", 0L, 5.0d, "7000123")));
    when(repository.findPermitStatusCodeByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitStatus));
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findPackagesByApplicationNumber(1000456L))
        .thenReturn(List.of(packageDetailsRow("PKG-903", 20.0d)));

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updatePackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                20.0d,
                10.0d,
                20.0d,
                "A",
                "Updated",
                "N",
                "O",
                "H",
                null,
                List.of()),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("Package changes are not allowed after a scale has been permitted.");
    verify(repository, never()).updatePackage(any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"PPD", "EXP", "CAN"})
  void updatePackageShouldNotTreatScalesOnPermitsThatAreNotCompleteAsPermitted(
      String permitStatus) {
    Instant entryTimestamp = Instant.parse("2026-05-01T12:00:00Z");
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageMutationRow(
                    "PKG-903", 1000456L, "N", 20.0d, 10.0d, 20.0d, "Old", null,
                    null, null, "A", "O", "H", "idir\\old", entryTimestamp)));
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(List.of(scaleDetailsRow("55", "PKG-903", 0L, 5.0d, "7000123")));
    when(repository.findPermitStatusCodeByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitStatus));
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findPackagesByApplicationNumber(1000456L))
        .thenReturn(List.of(packageDetailsRow("PKG-903", 20.0d)));

    ApplicationDetailsRpcService.PackagePersistenceResult response =
        service.updatePackage(
            new ApplicationDetailsRpcService.PackageMutationRequest(
                "PKG-903",
                null,
                1000456L,
                20.0d,
                10.0d,
                20.0d,
                "A",
                "Updated",
                "N",
                "O",
                "H",
                null,
                List.of()),
            "idir\\jsmith");

    assertThat(response.errors())
        .doesNotContain("Package changes are not allowed after a scale has been permitted.");
  }

  @Test
  void addScaleToPackageShouldInsertScaleAndReturnLegacyResult() {
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageDetailsRow(
                    "PKG-903", 100.0d, 10.0d, 20.0d, "A", "", "N", "O", "H")));
    when(repository.insertScaleDetail(any()))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "55", "TM001", "FI", "1", 12.5d, 10L, 1000456L, null, "PKG-903", "")));
    when(repository.findSpeciesCode("FI"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("FI", "Douglas-fir", 1L, 1L)));
    when(repository.findSpeciesCodeRequired("FI"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.CodeRow(
                    "FI", "Douglas-fir", 1L, 1L)));
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addScaleToPackage(
            new ApplicationDetailsRpcService.ScaleMutationRequest(
                "TM001", "PKG-903", "1", "FI", 1000456L, 10L, 12.5d),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    assertThat(response.result()).isNotNull();
    assertThat(response.result().timberMark()).isEqualTo("TM001");
    assertThat(response.result().species()).isEqualTo("Douglas-fir");
    assertThat(response.result().grade()).isEqualTo("1");
    assertThat(response.result().id()).isEqualTo("55");

    ArgumentCaptor<ApplicationDetailsRpcRepository.ScaleMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ScaleMutationRecord.class);
    verify(repository).insertScaleDetail(recordCaptor.capture());
    assertThat(recordCaptor.getValue().entryUserId()).isEqualTo("idir\\jsmith");
    assertThat(recordCaptor.getValue().speciesGradeVolume()).isEqualTo(12.5d);
  }

  @ParameterizedTest
  @CsvSource({
    "0.1,0.2,0.3,true",
    "10.1,16.1,26.2,true",
    "10.1,16.0,26.2,true",
    "10.1,16.2,26.2,false",
    "1.0,2.0,3.0,true"
  })
  void addScaleToPackageShouldCompareVolumesAtLegacyDecimalPrecision(
      double existingVolume, double newVolume, double packageVolume, boolean expectedValid) {
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "54", "TM002", "FI", "1", existingVolume, 1L, 1000456L, null, "PKG-903", "")));
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageDetailsRow(
                    "PKG-903", packageVolume, 10.0d, 20.0d, "A", "", "N", "O", "H")));
    if (expectedValid) {
      when(repository.insertScaleDetail(any()))
          .thenReturn(
              Optional.of(
                  new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                      "55", "TM001", "FI", "1", newVolume, 1L, 1000456L, null, "PKG-903", "")));
    }

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addScaleToPackage(
            new ApplicationDetailsRpcService.ScaleMutationRequest(
                "TM001", "PKG-903", "1", "FI", 1000456L, 1L, newVolume),
            "idir\\jsmith");

    assertThat(response.valid()).isEqualTo(expectedValid);
    if (expectedValid) {
      assertThat(response.errors()).isEmpty();
      verify(repository).insertScaleDetail(any());
    } else {
      assertThat(response.errors())
          .containsExactly("The scale volume must be less than or equal to 16.1.");
      verify(repository, never()).insertScaleDetail(any());
    }
  }

  @ParameterizedTest
  @CsvSource({
    "5.04,5.04,10.0,true,",
    "4.95,5.05,10.0,false,The scale volume must be less than or equal to 5.0.",
    "47.75,12.75,60.5,false,The scale volume must be less than or equal to 12.7."
  })
  void addScaleToPackageShouldRoundEachScaleToOneDecimalBeforeCheckingThePackageRoom(
      double existingVolume,
      double newVolume,
      double packageVolume,
      boolean expectedValid,
      String expectedError) {
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "54", "TM002", "FI", "1", existingVolume, 1L, 1000456L, null, "PKG-903", "")));
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageDetailsRow(
                    "PKG-903", packageVolume, 10.0d, 20.0d, "A", "", "N", "O", "H")));
    if (expectedValid) {
      when(repository.insertScaleDetail(any()))
          .thenReturn(
              Optional.of(
                  new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                      "55", "TM001", "FI", "1", newVolume, 1L, 1000456L, null, "PKG-903", "")));
    }

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addScaleToPackage(
            new ApplicationDetailsRpcService.ScaleMutationRequest(
                "TM001", "PKG-903", "1", "FI", 1000456L, 1L, newVolume),
            "idir\\jsmith");

    assertThat(response.valid()).isEqualTo(expectedValid);
    if (expectedValid) {
      assertThat(response.errors()).isEmpty();
      verify(repository).insertScaleDetail(any());
    } else {
      assertThat(response.errors()).containsExactly(expectedError);
      verify(repository, never()).insertScaleDetail(any());
    }
  }

  @Test
  void addImportedScalesToPackageShouldKeepTwoDecimalScalesWhenTheyFillThePackageExactly() {
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageDetailsRow(
                    "PKG-903", 60.5d, 10.0d, 20.0d, "A", "", "N", "O", "H")));
    ApplicationDetailsRpcRepository.ApplicationScaleDetailRow first =
        new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
            "54", "TM002", "FI", "1", 47.75d, 1L, 1000456L, null, "PKG-903", "");
    ApplicationDetailsRpcRepository.ApplicationScaleDetailRow second =
        new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
            "55", "TM003", "FI", "1", 12.25d, 1L, 1000456L, null, "PKG-903", "");
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(List.of(), List.of(first), List.of(first, second));
    when(repository.insertScaleDetail(any()))
        .thenAnswer(
            invocation -> {
              ApplicationDetailsRpcRepository.ScaleMutationRecord record = invocation.getArgument(0);
              return Optional.of(
                  new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                      "56",
                      record.timberMark(),
                      record.speciesCode(),
                      record.gradeCode(),
                      record.speciesGradeVolume(),
                      record.piecesCount(),
                      record.applicationNumber(),
                      null,
                      record.packageNumber(),
                      ""));
            });

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addImportedScalesToPackage(
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "FI", 1000456L, 1L, 47.75d),
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "FI", 1000456L, 1L, 12.25d),
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "FI", 1000456L, 1L, 0.5d)),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    verify(repository, times(3)).insertScaleDetail(any());
  }

  @Test
  void addImportedScalesToPackageShouldReportTheRemainingRoomAtTwoDecimalsWhenTheScalesHaveThem() {
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageDetailsRow(
                    "PKG-903", 60.5d, 10.0d, 20.0d, "A", "", "N", "O", "H")));
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "54", "TM002", "FI", "1", 47.75d, 1L, 1000456L, null, "PKG-903", "")));

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addImportedScalesToPackage(
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "FI", 1000456L, 1L, 12.76d)),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("The scale volume must be less than or equal to 12.75.");
    verify(repository, never()).insertScaleDetail(any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"T", "S"})
  void addScaleToPackageShouldAcceptStandingAndUnmanufacturedProvincialApplications(
      String productTypeCode) {
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(
            Optional.of(
                applicationUpdateRecordWithProductFields(
                    productTypeCode,
                    "O",
                    1.5d,
                    "Camp 1")));
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(Optional.of(packageDetailsRow("PKG-903", 100.0d)));
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));
    when(repository.insertScaleDetail(any()))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "55", "TM001", "FI", "1", 12.5d, 10L, 1000456L, null, "PKG-903", "")));

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addScaleToPackage(
            new ApplicationDetailsRpcService.ScaleMutationRequest(
                "TM001", "PKG-903", "1", "FI", 1000456L, 10L, 12.5d),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    verify(repository).insertScaleDetail(any());
  }

  @Test
  void addScaleToPackageShouldStoreUnmanuScaleWithoutTimberMarkForUnmanufacturedTimber() {
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(
            Optional.of(applicationUpdateRecordWithProductFields("T", null, 1.5d, "Camp 1")));
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(Optional.of(packageDetailsRow("PKG-903", 100.0d)));
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));
    when(repository.insertScaleDetail(any()))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "55", null, "FI", "1", 12.5d, 10L, 1000456L, null, "PKG-903", "")));

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addScaleToPackage(
            new ApplicationDetailsRpcService.ScaleMutationRequest(
                "UNMANU", "PKG-903", "1", "FI", 1000456L, 10L, 12.5d),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ScaleMutationRecord> inserted =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ScaleMutationRecord.class);
    verify(repository).insertScaleDetail(inserted.capture());
    assertThat(inserted.getValue().timberMark()).isNull();
    verify(repository, never()).findTimberMarkByOrgUnit(any(), any());
  }

  @Test
  void addScaleToPackageShouldApplyLegacyFederalScaleRulesForUnmanufacturedTimber() {
    ApplicationDetailsRpcRepository.TimberMarkRow federalTimberMark =
        new ApplicationDetailsRpcRepository.TimberMarkRow("TM001", "ACT", "FF-1", "B08");
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(federalTimberMark));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(federalTimberMark));
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(
            Optional.of(
                applicationUpdateRecordWithProductFields(
                    federalApplicationUpdateRecord(), "T", null, 1.5d, "Camp 1")));
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(Optional.of(packageDetailsRow("PKG-903", 100.0d)));
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));
    when(repository.findSpeciesCode("HE"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.CodeRow("HE", "Hemlock", 1L, 1L)));
    when(repository.insertScaleDetail(any()))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "55",
                    "TM001",
                    "HE",
                    "1",
                    10.0d,
                    999_999_999L,
                    1000456L,
                    null,
                    "PKG-903",
                    "")));

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addScaleToPackage(
            new ApplicationDetailsRpcService.ScaleMutationRequest(
                "TM001", "PKG-903", "1", "HE", 1000456L, 999_999_999L, 10.0d),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    verify(repository).findTimberMarkByOrgUnit("TM001", 11L);
    verify(repository).findSpeciesEndUsesByRegionRequired("11");
    verify(repository).findSpeciesEndUsesByRegionSpeciesRequired("11", "HE");
    verify(repository).insertScaleDetail(any());
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void addFederalScaleShouldPropagateRegionLookupFailureBeforeInsert(boolean speciesScoped) {
    ApplicationDetailsRpcRepository.TimberMarkRow federalTimberMark =
        new ApplicationDetailsRpcRepository.TimberMarkRow("TM001", "ACT", "FF-1", "B08");
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(federalTimberMark));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(federalTimberMark));
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(
            Optional.of(
                applicationUpdateRecordWithProductFields(
                    federalApplicationUpdateRecord(), "T", null, 1.5d, "Camp 1")));
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));
    DataAccessResourceFailureException failure =
        new DataAccessResourceFailureException("Region species and grade lookup unavailable");
    if (speciesScoped) {
      when(repository.findSpeciesEndUsesByRegionSpeciesRequired("11", "HE"))
          .thenThrow(failure);
    } else {
      when(repository.findSpeciesEndUsesByRegionRequired("11")).thenThrow(failure);
    }

    assertThatThrownBy(
            () ->
                service.addScaleToPackage(
                    new ApplicationDetailsRpcService.ScaleMutationRequest(
                        "TM001", "PKG-903", "1", "HE", 1000456L, 999_999_999L, 10.0d),
                    "idir\\jsmith"))
        .isSameAs(failure);
    verify(repository, never()).insertScaleDetail(any());
  }

  @Test
  void addScaleToPackageShouldRollBackWhenInsertReturnsNoRow() {
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(Optional.of(packageDetailsRow("PKG-903", 100.0d)));
    when(repository.findSpeciesCodeRequired("FI"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.CodeRow(
                    "FI", "Douglas-fir", 1L, 1L)));
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));
    when(repository.insertScaleDetail(any())).thenReturn(Optional.empty());
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        transactionalService(transactionManager)
            .addScaleToPackage(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "FI", 1000456L, 10L, 12.5d),
                "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("We were unable to save this scale. Please try again.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void addScaleToPackageShouldRollBackWhenInsertReturnsMismatchedParent() {
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(Optional.of(packageDetailsRow("PKG-903", 100.0d)));
    when(repository.findSpeciesCodeRequired("FI"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.CodeRow(
                    "FI", "Douglas-fir", 1L, 1L)));
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));
    when(repository.insertScaleDetail(any()))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "55",
                    "TM001",
                    "FI",
                    "1",
                    12.5d,
                    10L,
                    1000999L,
                    null,
                    "PKG-OTHER",
                    null)));
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        transactionalService(transactionManager)
            .addScaleToPackage(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "FI", 1000456L, 10L, 12.5d),
                "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void addScaleToPackageShouldRejectUnknownSpeciesAndGradeCodes() {
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findSpeciesCodeRequired("BAD-SP")).thenReturn(Optional.empty());
    when(repository.findGradeCodeRequired("BAD-GR")).thenReturn(Optional.empty());
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(Optional.of(packageDetailsRow("PKG-903", 100.0d)));

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addScaleToPackage(
            new ApplicationDetailsRpcService.ScaleMutationRequest(
                "TM001", "PKG-903", "BAD-GR", "BAD-SP", 1000456L, 10L, 12.5d),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "Species code BAD-SP does not exist.",
            "Grade code BAD-GR does not exist.");
    verify(repository, never()).insertScaleDetail(any());
  }

  @Test
  void addScaleToPackageShouldRejectMissingTimberMarkBeforeInsert() {
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findTimberMark("NOPE")).thenReturn(Optional.empty());
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(Optional.of(packageDetailsRow("PKG-903", 100.0d)));

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addScaleToPackage(
            new ApplicationDetailsRpcService.ScaleMutationRequest(
                "NOPE", "PKG-903", "1", "FI", 1000456L, 10L, 12.5d),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("Timber mark NOPE does not exist.");
    verify(repository, never()).insertScaleDetail(any());
  }

  @Test
  void validateApplicationSubmissionImportShouldRejectInvalidFederalTimberMarkBeforeInsert() {
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/PL")));
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(validTimberMarkRow()));

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"),
            importPackageRequest(),
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "HE", null, 1L, 10.0d)));

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("Timber mark TM001 is not valid for federal applications.");
    verify(repository, never()).insertApplication(any());
    verify(repository, never()).insertPackage(any());
    verify(repository, never()).insertScaleDetail(any());
  }

  @Test
  void validateApplicationSubmissionImportShouldRejectPackageSpeciesEndUseOutsideRegion() {
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 11L)).thenReturn(List.of());

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"), importPackageRequest(), List.of());

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("The package species/enduse sort is not valid for the selected region.");
    verify(repository, never()).insertApplication(any());
    verify(repository, never()).insertPackage(any());
  }

  @Test
  void validateApplicationSubmissionImportShouldRejectUnknownPackageSpeciesAndEndUse() {
    when(repository.findSpeciesCodeRequired("HE")).thenReturn(Optional.empty());
    when(repository.findEndUseCodeRequired("PL")).thenReturn(Optional.empty());

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"), importPackageRequest(), List.of());

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "Package species code HE does not exist.", "Package end-use code does not exist.");
    verify(repository, never()).insertApplication(any());
    verify(repository, never()).insertPackage(any());
  }

  @Test
  void validateApplicationSubmissionImportShouldRejectPackageTextOracleCannotStore() {
    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"),
            packageMutationRequest("P".repeat(21), null, "R\u00e9view"),
            List.of());

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "Package number must not exceed 20 bytes.",
            "Package comments contains characters the current LEXIS database cannot store.");
    verify(repository, never()).insertApplication(any());
    verify(repository, never()).insertPackage(any());
    verify(repository, never()).insertScaleDetail(any());
  }

  @Test
  void validateApplicationSubmissionImportShouldAcceptValidFederalTimberMarkWithoutInsert() {
    ApplicationDetailsRpcRepository.TimberMarkRow federalTimberMark =
        new ApplicationDetailsRpcRepository.TimberMarkRow("TM001", "ACT", "FF-1", "B08");
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/PL")));
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(federalTimberMark));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(federalTimberMark));
    when(repository.findSpeciesCodeRequired("HE"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.CodeRow("HE", "Hemlock", 1L, 1L)));
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"),
            importPackageRequest(),
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "HE", null, 999_999_999L, 10.0d)));

    assertThat(response.valid()).isTrue();
    assertThat(response.errors()).isEmpty();
    verify(repository).findTimberMarkByOrgUnit("TM001", 11L);
    verify(repository, never()).insertApplication(any());
    verify(repository, never()).insertPackage(any());
    verify(repository, never()).insertScaleDetail(any());
  }

  @Test
  void validateApplicationSubmissionImportShouldSumScaleVolumesWithoutRoundingEachScale() {
    stubFederalImportTimberMarks();

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"),
            importPackageRequest(),
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "HE", null, 1L, 4.75d),
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM002", "PKG-903", "1", "HE", null, 1L, 4.75d),
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM003", "PKG-903", "1", "HE", null, 1L, 0.5d)));

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
  }

  @Test
  void validateApplicationSubmissionImportShouldRejectScaleVolumesAbovePackageVolume() {
    stubFederalImportTimberMarks();

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"),
            importPackageRequest(),
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "HE", null, 1L, 4.75d),
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM002", "PKG-903", "1", "HE", null, 1L, 4.75d),
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM003", "PKG-903", "1", "HE", null, 1L, 0.51d)));

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("The scale volume total must not exceed the package volume (10.0).");
  }

  private void stubFederalImportTimberMarks() {
    for (String timberMark : List.of("TM001", "TM002", "TM003")) {
      ApplicationDetailsRpcRepository.TimberMarkRow row =
          new ApplicationDetailsRpcRepository.TimberMarkRow(timberMark, "ACT", "FF-1", "B08");
      when(repository.findTimberMark(timberMark)).thenReturn(Optional.of(row));
      org.mockito.Mockito.lenient()
          .when(repository.findTimberMarkByOrgUnit(timberMark, 11L))
          .thenReturn(Optional.of(row));
    }
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(
            Optional.of(new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));
  }

  @Test
  void validateApplicationSubmissionImportShouldApplyLegacyRegionCheckToFirstScale() {
    ApplicationDetailsRpcRepository.TimberMarkRow firstMark =
        new ApplicationDetailsRpcRepository.TimberMarkRow("TM001", "ACT", "FF-1", "B08");
    ApplicationDetailsRpcRepository.TimberMarkRow secondMark =
        new ApplicationDetailsRpcRepository.TimberMarkRow("TM002", "ACT", "FF-2", "B08");
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(firstMark));
    when(repository.findTimberMark("TM002")).thenReturn(Optional.of(secondMark));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L)).thenReturn(Optional.of(firstMark));
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"),
            importPackageRequest(),
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "HE", null, 1L, 5.0d),
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM002", "PKG-903", "1", "HE", null, 1L, 5.0d)));

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    verify(repository).findTimberMarkByOrgUnit("TM001", 11L);
    verify(repository, never()).findTimberMarkByOrgUnit("TM002", 11L);
  }

  @Test
  void validateApplicationSubmissionImportShouldReadEachScaleReferenceOncePerSubmission() {
    stubFederalImportScaleReferences();

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"), importPackageRequest(), federalImportScales(null));

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    verify(repository).findTimberMark("TM001");
    verify(repository).findTimberMark("TM002");
    verify(repository).findTimberMarkByOrgUnit("TM001", 11L);
    // The package checks read the package's species once more.
    verify(repository, times(2)).findSpeciesCodeRequired("HE");
    verify(repository).findGradeCodeRequired("1");
    verify(repository).findGradeCodeRequired("2");
    verify(repository).findSpeciesEndUsesByRegionRequired("11");
    verify(repository).findSpeciesEndUsesByRegionSpeciesRequired("11", "HE");
  }

  @Test
  void validateApplicationSubmissionImportShouldReportAnUnknownTimberMarkOnEveryScaleThatUsesIt() {
    stubHemlockGradesOneAndTwoInTheRegion();
    when(repository.findTimberMark("TM404")).thenReturn(Optional.empty());

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"),
            importPackageRequest(),
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM404", "PKG-903", "1", "HE", null, 1L, 5.0d),
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM404", "PKG-903", "2", "HE", null, 1L, 5.0d)));

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("Timber mark TM404 does not exist.", "Timber mark TM404 does not exist.");
    verify(repository).findTimberMark("TM404");
    verify(repository, never()).findTimberMarkByOrgUnit(any(), any());
  }

  private List<ApplicationDetailsRpcService.ScaleMutationRequest> federalImportScales(
      Long applicationNumber) {
    return List.of(
        new ApplicationDetailsRpcService.ScaleMutationRequest(
            "TM001", "PKG-903", "1", "HE", applicationNumber, 1L, 2.5d),
        new ApplicationDetailsRpcService.ScaleMutationRequest(
            "TM001", "PKG-903", "2", "HE", applicationNumber, 1L, 2.5d),
        new ApplicationDetailsRpcService.ScaleMutationRequest(
            "TM002", "PKG-903", "1", "HE", applicationNumber, 1L, 2.5d),
        new ApplicationDetailsRpcService.ScaleMutationRequest(
            "TM002", "PKG-903", "2", "HE", applicationNumber, 1L, 2.5d));
  }

  private void stubFederalImportScaleReferences() {
    ApplicationDetailsRpcRepository.TimberMarkRow firstMark =
        new ApplicationDetailsRpcRepository.TimberMarkRow("TM001", "ACT", "FF-1", "B08");
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(firstMark));
    when(repository.findTimberMark("TM002"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.TimberMarkRow("TM002", "ACT", "FF-2", "B08")));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L)).thenReturn(Optional.of(firstMark));
    stubHemlockGradesOneAndTwoInTheRegion();
  }

  private void stubHemlockGradesOneAndTwoInTheRegion() {
    List<ApplicationDetailsRpcRepository.SpeciesGradeEndUseRow> hemlockGrades =
        List.of(
            new ApplicationDetailsRpcRepository.SpeciesGradeEndUseRow(
                "HE", "1", "PL", "HE/PL", 11L),
            new ApplicationDetailsRpcRepository.SpeciesGradeEndUseRow(
                "HE", "2", "PL", "HE/PL", 11L));
    when(repository.findSpeciesEndUsesByRegionRequired("11")).thenReturn(hemlockGrades);
    when(repository.findSpeciesEndUsesByRegionSpeciesRequired("11", "HE"))
        .thenReturn(hemlockGrades);
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(
            Optional.of(new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));
    when(repository.findGradeCodeRequired("2"))
        .thenReturn(
            Optional.of(new ApplicationDetailsRpcRepository.CodeRow("2", "Gang", 1L, 1L)));
  }

  @Test
  void validateApplicationSubmissionImportShouldRejectPiecesAboveLegacyExecutableLimit() {
    ApplicationDetailsRpcRepository.TimberMarkRow federalTimberMark =
        new ApplicationDetailsRpcRepository.TimberMarkRow("TM001", "ACT", "FF-1", "B08");
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(federalTimberMark));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(federalTimberMark));

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"),
            importPackageRequest(),
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "HE", null, 1_000_000_000L, 10.0d)));

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("The scale pieces must be less than or equal to 999999999.");
  }

  @Test
  void validateApplicationSubmissionImportShouldRejectLengthAboveLegacyExecutableLimit() {
    ApplicationDetailsRpcService.PackageMutationRequest packageRequest = importPackageRequest();
    packageRequest =
        new ApplicationDetailsRpcService.PackageMutationRequest(
            packageRequest.packageNumber(),
            packageRequest.newPackageNumber(),
            packageRequest.applicationNumber(),
            packageRequest.volume(),
            99.1d,
            packageRequest.averageDiameter(),
            packageRequest.status(),
            packageRequest.comments(),
            packageRequest.reprocessed(),
            packageRequest.ageClass(),
            packageRequest.productType(),
            packageRequest.endUseCode(),
            packageRequest.speciesCodes());

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"), packageRequest, List.of());

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("The package average length must be less than or equal to 99.0.");
  }

  @Test
  void validateApplicationSubmissionImportShouldAcceptLegacyFederalStandingWithoutPackage() {
    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            standingFederalImportApplicationRequest(), null, List.of());

    assertThat(response.valid()).isTrue();
    assertThat(response.errors()).isEmpty();
    verify(repository, never()).packageExists(anyString());
  }

  @Test
  void validateApplicationSubmissionImportShouldStillRequirePackageForFederalHarvestedTimber() {
    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"), null, List.of());

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("A valid package number is required.");
  }

  @ParameterizedTest
  @ValueSource(longs = {1903L, 1904L, 1905L, 1906L, 1907L, 1908L})
  void validateApplicationSubmissionImportShouldAcceptFederalInteriorHarvestedWithoutPackage(
      long orgUnitNumber) {
    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F", orgUnitNumber), null, List.of());

    assertThat(response.valid()).isTrue();
    assertThat(response.errors()).isEmpty();
    verify(repository, never()).packageExists(anyString());
    verify(repository, never()).insertApplication(any());
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(longs = {1833L, 1834L, 1835L, 1909L, 1910L, 9999L})
  void validateApplicationSubmissionImportShouldRejectPackageOmissionOutsideInterior(
      Long orgUnitNumber) {
    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F", orgUnitNumber), null, List.of());

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("A valid package number is required.");
  }

  @Test
  void validateApplicationSubmissionImportShouldRequirePackageForInteriorScaleRows() {
    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F", 1907L), null,
            List.of(new ApplicationDetailsRpcService.ScaleMutationRequest(
                "TM001", null, "1", "FI", null, 10L, 10.0d)));

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("A valid package number is required.");
  }

  @Test
  void validateApplicationSubmissionImportShouldKeepProvincialPackageRules() {
    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("P", 1907L), null, List.of());

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("A valid package number is required.");
  }

  @Test
  void validateApplicationSubmissionImportShouldRejectUnknownScaleCodes() {
    ApplicationDetailsRpcRepository.TimberMarkRow federalTimberMark =
        new ApplicationDetailsRpcRepository.TimberMarkRow("TM001", "ACT", "FF-1", "B08");
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/PL")));
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(federalTimberMark));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(federalTimberMark));
    when(repository.findSpeciesCodeRequired("XX")).thenReturn(Optional.empty());
    when(repository.findGradeCodeRequired("QQ")).thenReturn(Optional.empty());

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"),
            importPackageRequest(),
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "QQ", "XX", null, 1L, 10.0d)));

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("Species code XX does not exist.", "Grade code QQ does not exist.");
    verify(repository, never()).insertScaleDetail(any());
  }

  @Test
  void validateApplicationSubmissionImportShouldRejectGradeOutsideLegacyRegionSpeciesSet() {
    ApplicationDetailsRpcRepository.TimberMarkRow federalTimberMark =
        new ApplicationDetailsRpcRepository.TimberMarkRow("TM001", "ACT", "FF-1", "B08");
    when(repository.packageExists("PKG-903")).thenReturn(false);
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(federalTimberMark));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(federalTimberMark));
    when(repository.findSpeciesEndUsesByRegionSpeciesRequired("11", "HE"))
        .thenReturn(List.of());

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("F"),
            importPackageRequest(),
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "HE", null, 1L, 10.0d)));

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("Grade code 1 is not valid for species HE in this region.");
    verify(repository, never()).insertScaleDetail(any());
  }

  @Test
  void validateApplicationSubmissionImportShouldRejectSpeciesOutsideTheRegionForProvincialFiles() {
    ApplicationDetailsRpcRepository.TimberMarkRow provincialMark = validTimberMarkRow();
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(provincialMark));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L)).thenReturn(Optional.of(provincialMark));
    when(repository.findSpeciesEndUsesByRegionRequired("11"))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.SpeciesGradeEndUseRow(
                    "FI", "1", "PL", "FI/PL", 11L)));

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("P"),
            importPackageRequest(),
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "HE", null, 1L, 10.0d)));

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("Species code HE is not valid for this region.");
    verify(repository).findSpeciesEndUsesByRegionRequired("11");
  }

  @Test
  void validateApplicationSubmissionImportShouldRejectGradeOutsideTheRegionForProvincialFiles() {
    ApplicationDetailsRpcRepository.TimberMarkRow provincialMark = validTimberMarkRow();
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(provincialMark));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L)).thenReturn(Optional.of(provincialMark));
    when(repository.findSpeciesEndUsesByRegionSpeciesRequired("11", "HE")).thenReturn(List.of());

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("P"),
            importPackageRequest(),
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "HE", null, 1L, 10.0d)));

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("Grade code 1 is not valid for species HE in this region.");
  }

  @Test
  void validateApplicationSubmissionImportShouldAcceptRegionSpeciesAndGradeForProvincialFiles() {
    ApplicationDetailsRpcRepository.TimberMarkRow provincialMark = validTimberMarkRow();
    when(repository.findTimberMark("TM001")).thenReturn(Optional.of(provincialMark));
    when(repository.findTimberMarkByOrgUnit("TM001", 11L)).thenReturn(Optional.of(provincialMark));

    ApplicationDetailsRpcService.SubmissionImportValidationResult response =
        service.validateApplicationSubmissionImport(
            importApplicationRequest("P"),
            importPackageRequest(),
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "HE", null, 1L, 5.0d)));

    assertThat(response.errors()).doesNotContain(
        "Species code HE is not valid for this region.",
        "Grade code 1 is not valid for species HE in this region.");
  }

  @Test
  void addImportedScalesToPackageShouldCheckTheTimberMarkRegionOfTheFirstScaleOnly() {
    stubScaleInsertWithoutRegionMark();
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findTimberMark("TM002")).thenReturn(Optional.of(validTimberMarkRow()));
    stubScaleInsertReturnsTheInsertedRow();

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addImportedScalesToPackage(
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "FI", 1000456L, 10L, 12.5d),
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM002", "PKG-903", "1", "FI", 1000456L, 10L, 12.5d)),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    verify(repository).findTimberMarkByOrgUnit("TM001", 11L);
    verify(repository, never()).findTimberMarkByOrgUnit("TM002", 11L);
    verify(repository, times(2)).insertScaleDetail(any());
  }

  @Test
  void addImportedScalesToPackageShouldStopAtTheFirstScaleWithAnUnknownTimberMark() {
    stubScaleInsertWithoutRegionMark();
    when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findTimberMark("TM404")).thenReturn(Optional.empty());

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addImportedScalesToPackage(
            List.of(
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "1", "FI", 1000456L, 10L, 12.5d),
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM404", "PKG-903", "1", "FI", 1000456L, 10L, 12.5d),
                new ApplicationDetailsRpcService.ScaleMutationRequest(
                    "TM001", "PKG-903", "2", "FI", 1000456L, 10L, 12.5d)),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).containsExactly("Timber mark TM404 does not exist.");
    verify(repository).insertScaleDetail(any());
    verify(repository, never()).findGradeCodeRequired("2");
  }

  @Test
  void addImportedScalesToPackageShouldReadEachScaleReferenceOnceAndTheScaleStatePerScale() {
    stubFederalImportScaleReferences();
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(federalApplicationUpdateRecord()));
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(Optional.of(packageDetailsRow("PKG-903", 10.0d)));
    stubScaleInsertReturnsTheInsertedRow();

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addImportedScalesToPackage(federalImportScales(1000456L), "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    verify(repository).findTimberMark("TM001");
    verify(repository).findTimberMark("TM002");
    verify(repository).findTimberMarkByOrgUnit("TM001", 11L);
    verify(repository).findSpeciesCodeRequired("HE");
    verify(repository).findGradeCodeRequired("1");
    verify(repository).findGradeCodeRequired("2");
    verify(repository).findSpeciesEndUsesByRegionRequired("11");
    verify(repository).findSpeciesEndUsesByRegionSpeciesRequired("11", "HE");
    verify(repository, times(4)).findApplicationUpdateRecord(1000456L);
    verify(repository, times(4)).packageExists("PKG-903");
    verify(repository, times(4)).findScaleDetailsByPackageNumber("PKG-903");
    verify(repository, times(4)).findPackageDetailsByPackageNumberRequired("PKG-903");
    verify(repository, times(4)).insertScaleDetail(any());
  }

  @Test
  void addScaleToPackageShouldCheckTheTimberMarkRegionByDefault() {
    stubScaleInsertWithoutRegionMark();

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addScaleToPackage(
            new ApplicationDetailsRpcService.ScaleMutationRequest(
                "TM001", "PKG-903", "1", "FI", 1000456L, 10L, 12.5d),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("Timber mark TM001 is not valid for this region.");
    verify(repository, never()).insertScaleDetail(any());
  }

  private void stubScaleInsertReturnsTheInsertedRow() {
    when(repository.insertScaleDetail(any()))
        .thenAnswer(
            invocation -> {
              ApplicationDetailsRpcRepository.ScaleMutationRecord record = invocation.getArgument(0);
              return Optional.of(
                  new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                      "56",
                      record.timberMark(),
                      record.speciesCode(),
                      record.gradeCode(),
                      record.speciesGradeVolume(),
                      record.piecesCount(),
                      record.applicationNumber(),
                      null,
                      record.packageNumber(),
                      ""));
            });
  }

  private void stubScaleInsertWithoutRegionMark() {
    org.mockito.Mockito.lenient().when(repository.packageExists("PKG-903")).thenReturn(true);
    org.mockito.Mockito.lenient()
        .when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(List.of());
    org.mockito.Mockito.lenient()
        .when(repository.findTimberMark("TM001"))
        .thenReturn(Optional.of(validTimberMarkRow()));
    org.mockito.Mockito.lenient()
        .when(repository.findTimberMarkByOrgUnit("TM001", 11L))
        .thenReturn(Optional.empty());
    org.mockito.Mockito.lenient()
        .when(repository.findGradeCodeRequired("1"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));
    org.mockito.Mockito.lenient()
        .when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(Optional.of(packageDetailsRow("PKG-903", 100.0d)));
    org.mockito.Mockito.lenient()
        .when(repository.insertScaleDetail(any()))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "55", "TM001", "FI", "1", 12.5d, 10L, 1000456L, null, "PKG-903", "")));
  }

  @ParameterizedTest
  @ValueSource(strings = {"ACT", "PPD", "COM", "com", "CAN", "EXP"})
  void addScaleToPackageShouldAllowAnotherScaleWhenThePackageHasAScaleOnAPermit(
      String permitStatus) {
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(List.of(scaleDetailsRow("55", "PKG-903", 1L, 12.5d, "7000123")));
    org.mockito.Mockito.lenient()
        .when(repository.findPermitStatusCodeByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitStatus));
    when(repository.findTimberMark("TM002")).thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findTimberMarkByOrgUnit("TM002", 11L))
        .thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.findGradeCodeRequired("1"))
        .thenReturn(Optional.of(new ApplicationDetailsRpcRepository.CodeRow("1", "Sawlog", 1L, 1L)));
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageDetailsRow(
                    "PKG-903", 100.0d, 10.0d, 20.0d, "A", "", "N", "O", "H")));
    when(repository.insertScaleDetail(any()))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "56", "TM002", "FI", "1", 12.5d, 10L, 1000456L, null, "PKG-903", "")));

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addScaleToPackage(
            new ApplicationDetailsRpcService.ScaleMutationRequest(
                "TM002", "PKG-903", "1", "FI", 1000456L, 10L, 12.5d),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    verify(repository).insertScaleDetail(any());
  }

  @Test
  void addScaleToPackageShouldRejectSystemOwnedBlanketOicApplication() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator("Y")));
    when(repository.packageExists("PKG-903")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());

    ApplicationDetailsRpcService.ScalePersistenceResult response =
        service.addScaleToPackage(
            new ApplicationDetailsRpcService.ScaleMutationRequest(
                "TM001", "PKG-903", "1", "FI", 1000456L, 10L, 12.5d),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "Blanket OIC system applications can only be changed through Blanket OIC workflows.");
    verify(repository, never()).insertScaleDetail(any());
  }

  @Test
  void getPackageDetailsShouldReturnLegacyPackagePayload() {
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageDetailsRow(
                    "PKG-903", 10.25d, 6.0d, 24.0d, "ACT", "Reviewed", "N", "S", "H")));
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "101", "TM1", "HEM", "J", 2.35d, 4L, 1000456L, null, "PKG-903", null),
                new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
                    "102", "TM2", "FIR", "K", 1.24d, 2L, 1000456L, null, "PKG-903", null)));
    when(repository.findPackageStatusDescription("ACT")).thenReturn(Optional.of("Active"));
    when(repository.findGrowthTypeDescription("S")).thenReturn(Optional.of("Standing"));
    when(repository.findProductTypeDescription("H")).thenReturn(Optional.of("Harvested"));

    ApplicationDetailsRpcService.PackageDetailsItem response = service.getPackageDetails("PKG-903");

    assertThat(response.success()).isTrue();
    assertThat(response.packageNumber()).isEqualTo("PKG-903");
    assertThat(response.volume()).isEqualTo("10.25");
    assertThat(response.scaledVolume()).isEqualTo(3.59d);
    assertThat(response.length()).isEqualTo("6.0");
    assertThat(response.diameter()).isEqualTo("24.0");
    assertThat(response.status()).isEqualTo("ACT");
    assertThat(response.comments()).isEqualTo("Reviewed");
    assertThat(response.statusDescription()).isEqualTo("Active");
    assertThat(response.reprocessed()).isEqualTo("N");
    assertThat(response.ageClass()).isEqualTo("S");
    assertThat(response.ageClassDescription()).isEqualTo("Standing");
    assertThat(response.productType()).isEqualTo("H");
    assertThat(response.productTypeDescription()).isEqualTo("Harvested");
    verify(repository).findPackageDetailsByPackageNumberRequired("PKG-903");
    verify(repository).findScaleDetailsByPackageNumber("PKG-903");
  }

  @Test
  void getPackageDetailsShouldReturnStoredAmountsSoAnUnchangedEditKeepsThem() {
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-904"))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.PackageDetailsRow(
                    "PKG-904", 0.05d, 12.3d, 99.99d, "ACT", null, "N", "O", "H")));
    when(repository.findScaleDetailsByPackageNumber("PKG-904")).thenReturn(List.of());

    ApplicationDetailsRpcService.PackageDetailsItem response = service.getPackageDetails("PKG-904");

    assertThat(response.volume()).isEqualTo("0.05");
    assertThat(response.length()).isEqualTo("12.3");
    assertThat(response.diameter()).isEqualTo("99.99");
  }

  @Test
  void findPermitNumberForScaleShouldReturnTheLinkedPermit() {
    when(repository.findScaleDetailById("55"))
        .thenReturn(Optional.of(scaleDetailsRow("55", "PKG-903", 0L, 12.5d, " 7000123 ")));

    assertThat(service.findPermitNumberForScale("55")).contains(7000123L);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "  ", "not-a-permit", "0", "-4", "70001.5"})
  void findPermitNumberForScaleShouldBeEmptyForAMissingOrNonNumericReference(String reference) {
    when(repository.findScaleDetailById("55"))
        .thenReturn(Optional.of(scaleDetailsRow("55", "PKG-903", 0L, 12.5d, reference)));

    assertThat(service.findPermitNumberForScale("55")).isEmpty();
  }

  @Test
  void findPermitNumberForScaleShouldBeEmptyForAScaleWithoutAPermit() {
    when(repository.findScaleDetailById("55"))
        .thenReturn(Optional.of(scaleDetailsRow("55", "PKG-903", 0L, 12.5d, null)));
    when(repository.findScaleDetailById("56")).thenReturn(Optional.empty());

    assertThat(service.findPermitNumberForScale("55")).isEmpty();
    assertThat(service.findPermitNumberForScale("56")).isEmpty();
  }

  @Test
  void deleteScaleByIdShouldDelegateToOracleRepository() {
    when(repository.findScaleDetailById("55"))
        .thenReturn(Optional.of(scaleDetailsRow("55", "PKG-903", 0L, 12.5d, null)));
    when(repository.deleteScaleById("55", "idir\\jsmith")).thenReturn(true);

    boolean response = service.deleteScaleById(" 55 ", " idir\\jsmith ");

    assertThat(response).isTrue();
    verify(repository).findScaleDetailById("55");
    verify(repository).deleteScaleById("55", "idir\\jsmith");
  }

  @Test
  void deleteScaleByIdShouldRejectSystemOwnedBlanketOicApplication() {
    when(repository.findScaleDetailById("55"))
        .thenReturn(Optional.of(scaleDetailsRow("55", "PKG-903", 0L, 12.5d, null)));
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator("Y")));

    boolean response = service.deleteScaleById("55", "idir\\jsmith");

    assertThat(response).isFalse();
    verify(repository, never()).deleteScaleById(any(), any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"ACT", "PPD", "CAN", "EXP", "act"})
  void deleteScaleByIdShouldDeleteAScaleOnAPermitThatIsNotComplete(String permitStatus) {
    when(repository.findScaleDetailById("55"))
        .thenReturn(Optional.of(scaleDetailsRow("55", "PKG-903", 0L, 12.5d, "7000123")));
    when(repository.findPermitStatusCodeByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitStatus));
    when(repository.deleteScaleById("55", "idir\\jsmith")).thenReturn(true);

    boolean response = service.deleteScaleById("55", "idir\\jsmith");

    assertThat(response).isTrue();
    verify(repository).deleteScaleById("55", "idir\\jsmith");
  }

  @ParameterizedTest
  @ValueSource(strings = {"COM", "com"})
  void deleteScaleByIdShouldRefuseAScaleOnACompletedPermit(String permitStatus) {
    when(repository.findScaleDetailById("55"))
        .thenReturn(Optional.of(scaleDetailsRow("55", "PKG-903", 0L, 12.5d, "7000123")));
    when(repository.findPermitStatusCodeByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitStatus));

    boolean response = service.deleteScaleById("55", "idir\\jsmith");

    assertThat(response).isFalse();
    verify(repository, never()).deleteScaleById(any(), any());
  }

  @Test
  void deleteScaleByIdShouldStillRefuseASystemOwnedApplicationScaleOnAnActivePermit() {
    when(repository.findScaleDetailById("55"))
        .thenReturn(Optional.of(scaleDetailsRow("55", "PKG-903", 0L, 12.5d, "7000123")));
    when(repository.findPermitStatusCodeByPermitNumber(7000123L))
        .thenReturn(Optional.of("ACT"));
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator("Y")));

    boolean response = service.deleteScaleById("55", "idir\\jsmith");

    assertThat(response).isFalse();
    verify(repository, never()).deleteScaleById(any(), any());
  }

  @Test
  void deleteScaleByIdShouldFailClosedForMalformedPermitReference() {
    when(repository.findScaleDetailById("55"))
        .thenReturn(Optional.of(scaleDetailsRow("55", "PKG-903", 0L, 12.5d, "not-a-permit")));

    boolean response = service.deleteScaleById("55", "idir\\jsmith");

    assertThat(response).isFalse();
    verify(repository, never()).findPermitStatusCodeByPermitNumber(any());
    verify(repository, never()).deleteScaleById(any(), any());
  }

  @Test
  void deletePackageByIdShouldDelegateToOracleRepository() {
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(packageMutationRow("PKG-903", Instant.EPOCH)));
    when(repository.hasPurchaseOffersForPackageRequired(1000456L, "PKG-903"))
        .thenReturn(false);
    when(repository.deletePackageById("PKG-903", "idir\\jsmith")).thenReturn(true);

    boolean response = service.deletePackageById("PKG-903", " idir\\jsmith ");

    assertThat(response).isTrue();
    verify(repository).findScaleDetailsByPackageNumber("PKG-903");
    verify(repository).deletePackageById("PKG-903", "idir\\jsmith");
  }

  @Test
  void deletePackageByIdShouldRejectPackageWithPurchaseOffers() {
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(packageMutationRow("PKG-903", Instant.EPOCH)));
    when(repository.hasPurchaseOffersForPackageRequired(1000456L, "PKG-903"))
        .thenReturn(true);

    boolean response = service.deletePackageById("PKG-903", "idir\\jsmith");

    assertThat(response).isFalse();
    verify(repository, never()).deletePackageById(any(), any());
  }

  @Test
  void deletePackageByIdShouldRejectSystemOwnedBlanketOicApplication() {
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(packageMutationRow("PKG-903", Instant.EPOCH)));
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator("Y")));

    boolean response = service.deletePackageById("PKG-903", "idir\\jsmith");

    assertThat(response).isFalse();
    verify(repository, never()).hasPurchaseOffersForPackageRequired(any(), any());
    verify(repository, never()).deletePackageById(any(), any());
  }

  @Test
  void deletePackageByIdShouldRejectPackageWithScales() {
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(List.of(scaleDetailsRow("55", "PKG-903", 3L, 12.5d, null)));

    boolean response = service.deletePackageById("PKG-903", "idir\\jsmith");

    assertThat(response).isFalse();
    verify(repository, never()).deletePackageById(any(), any());
  }

  @Test
  void deletePackageByIdShouldRejectPackageWithZeroPieceScale() {
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(List.of(scaleDetailsRow("55", "PKG-903", 0L, 12.5d, null)));

    boolean response = service.deletePackageById("PKG-903", "idir\\jsmith");

    assertThat(response).isFalse();
    verify(repository, never()).findPermitStatusCodeByPermitNumber(any());
    verify(repository, never()).deletePackageById(any(), any());
  }

  @Test
  void synchronizeApplicationOwnerShouldBypassUiStatusAndPreserveEveryOtherField() {
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord existing =
        applicationUpdateRecordWithStatus("EXP");
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord persisted =
        applicationUpdateRecordWithOwner(existing, "00022222", "02", "idir\\jsmith");
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(existing), Optional.of(persisted));
    when(repository.updateApplication(any(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class)))
        .thenReturn(true);

    boolean response =
        service.synchronizeApplicationOwner(
            1000456L, " 00022222 ", " 02 ", " idir\\jsmith ");

    assertThat(response).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord update = recordCaptor.getValue();
    assertThat(update)
        .usingRecursiveComparison()
        .ignoringFields(
            "ownerClientNumber", "ownerClientLocationCode", "updateUserId", "updateTimestamp")
        .isEqualTo(existing);
    assertThat(update.ownerClientNumber()).isEqualTo("00022222");
    assertThat(update.ownerClientLocationCode()).isEqualTo("02");
    assertThat(update.updateUserId()).isEqualTo("idir\\jsmith");
    assertThat(update.updateTimestamp()).isNotNull();
    assertThat(update.applicationStatusCode()).isEqualTo("EXP");
  }

  @Test
  void synchronizeApplicationOwnerShouldLeaveTheStoredAgentUntouched() {
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord existing =
        applicationUpdateRecordWithAgent();
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord persisted =
        applicationUpdateRecordWithOwner(existing, "00022222", "02", "idir\\jsmith");
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(existing), Optional.of(persisted));
    when(repository.updateApplication(any(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class)))
        .thenReturn(true);

    assertThat(
            service.synchronizeApplicationOwner(1000456L, "00022222", "02", "idir\\jsmith"))
        .isTrue();

    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().agentClientNumber()).isEqualTo("00033333");
    assertThat(recordCaptor.getValue().agentClientLocationCode()).isEqualTo("01");
    assertThat(recordCaptor.getValue().agentContactName()).isEqualTo("Agent Contact");
    assertThat(recordCaptor.getValue().applicantTypeCode()).isEqualTo("A");
  }

  @Test
  void synchronizeApplicationOwnerShouldFailClosedWhenApplicationIsMissing() {
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.empty());

    assertThat(
            service.synchronizeApplicationOwner(
                1000456L, "00022222", "02", "idir\\jsmith"))
        .isFalse();

    verify(repository, never()).updateApplication(any());
  }

  @Test
  void synchronizePackageForPermitTransitionShouldPreserveFieldsAndEndUses() {
    Instant entryTimestamp = Instant.parse("2026-03-01T18:00:00Z");
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903",
            1000456L,
            "Y",
            12.3d,
            8.5d,
            4.2d,
            "Original comments",
            18.75d,
            70001L,
            80002L,
            "ACT",
            null,
            null,
            "idir\\creator",
            entryTimestamp);
    ApplicationDetailsRpcRepository.PackageMutationRow persisted =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903",
            1000456L,
            "Y",
            27.4d,
            8.5d,
            4.2d,
            "Original comments",
            18.75d,
            70001L,
            80002L,
            "ACT",
            "S",
            "H",
            "idir\\creator",
            entryTimestamp);
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(existing), Optional.of(persisted));
    when(repository.updatePackagePreservingEndUses(any())).thenReturn(true);

    boolean response =
        service.synchronizePackageForPermitTransition(
            "PKG-903", 27.4d, " S ", " H ", " idir\\jsmith ");

    assertThat(response).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).updatePackagePreservingEndUses(recordCaptor.capture());
    ApplicationDetailsRpcRepository.PackageMutationRecord update = recordCaptor.getValue();
    assertThat(update.packageNumber()).isEqualTo("PKG-903");
    assertThat(update.applicationNumber()).isEqualTo(1000456L);
    assertThat(update.reprocessedIndicator()).isEqualTo("Y");
    assertThat(update.packageVolume()).isEqualTo(27.4d);
    assertThat(update.averageLength()).isEqualTo(8.5d);
    assertThat(update.averageDiameter()).isEqualTo(4.2d);
    assertThat(update.comments()).isEqualTo("Original comments");
    assertThat(update.packageFee()).isEqualTo(18.75d);
    assertThat(update.federalPermitNumber()).isEqualTo(70001L);
    assertThat(update.reservePermitNumber()).isEqualTo(80002L);
    assertThat(update.packageStatusCode()).isEqualTo("ACT");
    assertThat(update.growthTypeCode()).isEqualTo("S");
    assertThat(update.productTypeCode()).isEqualTo("H");
    assertThat(update.entryUserId()).isEqualTo("idir\\creator");
    assertThat(update.entryTimestamp()).isEqualTo(entryTimestamp);
    assertThat(update.updateUserId()).isEqualTo("idir\\jsmith");
    assertThat(update.endUses()).isEmpty();
    verify(repository, never()).findEndUsesByPackageNumberRequired(any());
    verify(repository, never()).updatePackage(any());
  }

  @ParameterizedTest
  @CsvSource({
    "1.1,2.2,0.0,3.3",
    "0.1,0.2,0.0,0.3",
    "12.34,45.67,8.9,66.91",
    "0.125,0.0,0.0,0.13"
  })
  void synchronizePackageForPermitTransitionShouldRoundTheDerivedVolumeToTwoDecimals(
      double first, double second, double third, double storedVolume) {
    Instant entryTimestamp = Instant.parse("2026-03-01T18:00:00Z");
    double derivedVolume = java.util.stream.DoubleStream.of(first, second, third).sum();
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", 500.0d, 8.5d, 4.2d, null, null, null, null,
            "ACT", "S", "H", "idir\\creator", entryTimestamp);
    ApplicationDetailsRpcRepository.PackageMutationRow persisted =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", storedVolume, 8.5d, 4.2d, null, null, null, null,
            "ACT", "S", "H", "idir\\creator", entryTimestamp);
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(existing), Optional.of(persisted));
    when(repository.updatePackagePreservingEndUses(any())).thenReturn(true);

    assertThat(
            service.synchronizePackageForPermitTransition(
                "PKG-903", derivedVolume, "S", "H", "idir\\jsmith"))
        .isTrue();

    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).updatePackagePreservingEndUses(recordCaptor.capture());
    assertThat(recordCaptor.getValue().packageVolume()).isEqualTo(storedVolume);
  }

  @Test
  void synchronizePackageVolumeForPermitTransitionShouldRoundTheDerivedVolumeToTwoDecimals() {
    Instant entryTimestamp = Instant.parse("2026-03-01T18:00:00Z");
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", 500.0d, 8.5d, 4.2d, null, null, null, null,
            "ACT", "S", "H", "idir\\creator", entryTimestamp);
    ApplicationDetailsRpcRepository.PackageMutationRow persisted =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", 3.3d, 8.5d, 4.2d, null, null, null, null,
            "ACT", "S", "H", "idir\\creator", entryTimestamp);
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(existing), Optional.of(persisted));
    when(repository.updatePackagePreservingEndUses(any())).thenReturn(true);

    assertThat(service.synchronizePackageVolumeForPermitTransition("PKG-903", 1.1d + 2.2d, "idir\\jsmith"))
        .isTrue();

    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).updatePackagePreservingEndUses(recordCaptor.capture());
    assertThat(recordCaptor.getValue().packageVolume()).isEqualTo(3.3d);
  }

  @Test
  void synchronizePackageForPermitTransitionShouldRollBackWhenTheStoredVolumeDiffersFromTheRoundedVolume() {
    Instant entryTimestamp = Instant.parse("2026-03-01T18:00:00Z");
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", 500.0d, 8.5d, 4.2d, null, null, null, null,
            "ACT", "S", "H", "idir\\creator", entryTimestamp);
    ApplicationDetailsRpcRepository.PackageMutationRow persisted =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", 3.4d, 8.5d, 4.2d, null, null, null, null,
            "ACT", "S", "H", "idir\\creator", entryTimestamp);
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(existing), Optional.of(persisted));
    when(repository.updatePackagePreservingEndUses(any())).thenReturn(true);
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    assertThat(
            transactionalService(transactionManager)
                .synchronizePackageForPermitTransition(
                    "PKG-903", 1.1d + 2.2d, "S", "H", "idir\\jsmith"))
        .isFalse();

    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @ParameterizedTest
  @CsvSource({"3.3", "3.30", "3.3000000000000003", "3.304", "3.296"})
  void synchronizePackageForPermitTransitionShouldNotWriteAnUnchangedPackage(double volume) {
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", 3.3d, 8.5d, 4.2d, null, null, null, null,
            "ACT", "S", "H", "idir\\creator", Instant.parse("2026-03-01T18:00:00Z"));
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(existing));

    assertThat(
            service.synchronizePackageForPermitTransition(
                "PKG-903", volume, "O", "T", "idir\\jsmith"))
        .isTrue();

    verify(repository, never()).updatePackagePreservingEndUses(any());
    verify(repository, never()).updatePackage(any());
  }

  @Test
  void synchronizePackageVolumeForPermitTransitionShouldNotWriteAnUnchangedPackage() {
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", 3.3d, 8.5d, 4.2d, null, null, null, null,
            "ACT", null, null, "idir\\creator", Instant.parse("2026-03-01T18:00:00Z"));
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(existing));

    assertThat(service.synchronizePackageVolumeForPermitTransition("PKG-903", 1.1d + 2.2d, "idir\\jsmith"))
        .isTrue();

    verify(repository, never()).updatePackagePreservingEndUses(any());
  }

  @Test
  void synchronizePackageForPermitTransitionShouldNotWriteAPackageWhenTheVolumeIsLeftAlone() {
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", null, 8.5d, 4.2d, null, null, null, null,
            "ACT", "S", "H", "idir\\creator", Instant.parse("2026-03-01T18:00:00Z"));
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(existing));

    assertThat(
            service.synchronizePackageForPermitTransition(
                "PKG-903", null, "S", "H", "idir\\jsmith"))
        .isTrue();

    verify(repository, never()).updatePackagePreservingEndUses(any());
  }

  @Test
  void synchronizePackageForPermitTransitionShouldWriteWhenOnlyAMissingClassificationIsFilled() {
    Instant entryTimestamp = Instant.parse("2026-03-01T18:00:00Z");
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", 3.3d, 8.5d, 4.2d, null, null, null, null,
            "ACT", null, "H", "idir\\creator", entryTimestamp);
    ApplicationDetailsRpcRepository.PackageMutationRow persisted =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", 3.3d, 8.5d, 4.2d, null, null, null, null,
            "ACT", "S", "H", "idir\\creator", entryTimestamp);
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(existing), Optional.of(persisted));
    when(repository.updatePackagePreservingEndUses(any())).thenReturn(true);

    assertThat(
            service.synchronizePackageForPermitTransition(
                "PKG-903", 3.3d, "S", "H", "idir\\jsmith"))
        .isTrue();

    verify(repository).updatePackagePreservingEndUses(any());
  }

  @Test
  void synchronizePackageForPermitTransitionShouldKeepExistingClassificationCodes() {
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        packageMutationRow("PKG-903", Instant.parse("2026-03-01T18:00:00Z"));
    ApplicationDetailsRpcRepository.PackageMutationRow persisted =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            existing.packageNumber(),
            existing.applicationNumber(),
            existing.reprocessedIndicator(),
            20.0d,
            existing.averageLength(),
            existing.averageDiameter(),
            existing.comments(),
            existing.packageFee(),
            existing.federalPermitNumber(),
            existing.reservePermitNumber(),
            existing.packageStatusCode(),
            existing.growthTypeCode(),
            existing.productTypeCode(),
            existing.entryUserId(),
            existing.entryTimestamp());
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(existing), Optional.of(persisted));
    when(repository.updatePackagePreservingEndUses(any())).thenReturn(true);

    assertThat(
            service.synchronizePackageForPermitTransition(
                "PKG-903", 20.0d, "O", "T", "idir\\jsmith"))
        .isTrue();

    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).updatePackagePreservingEndUses(recordCaptor.capture());
    assertThat(recordCaptor.getValue().growthTypeCode()).isEqualTo("S");
    assertThat(recordCaptor.getValue().productTypeCode()).isEqualTo("H");
  }

  @Test
  void synchronizePackageForPermitTransitionShouldFailClosedWhenMissingCodeCannotBeFilled() {
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903",
            1000456L,
            "N",
            10.0d,
            5.0d,
            3.0d,
            null,
            null,
            null,
            null,
            "ACT",
            null,
            null,
            "idir\\creator",
            Instant.parse("2026-03-01T18:00:00Z"));
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(existing));

    assertThat(
            service.synchronizePackageForPermitTransition(
                "PKG-903", 20.0d, null, "H", "idir\\jsmith"))
        .isFalse();

    verify(repository, never()).updatePackagePreservingEndUses(any());
  }

  @Test
  void synchronizePackageForPermitTransitionShouldAllowUnmanufacturedWithoutGrowthType() {
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903",
            1000456L,
            "N",
            10.0d,
            5.0d,
            3.0d,
            null,
            null,
            null,
            null,
            "ACT",
            null,
            null,
            "idir\\creator",
            Instant.parse("2026-03-01T18:00:00Z"));
    ApplicationDetailsRpcRepository.PackageMutationRow persisted =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903",
            1000456L,
            "N",
            20.0d,
            5.0d,
            3.0d,
            null,
            null,
            null,
            null,
            "ACT",
            null,
            "T",
            "idir\\creator",
            Instant.parse("2026-03-01T18:00:00Z"));
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(existing), Optional.of(persisted));
    when(repository.updatePackagePreservingEndUses(any())).thenReturn(true);

    assertThat(
            service.synchronizePackageForPermitTransition(
                "PKG-903", 20.0d, null, "T", "idir\\jsmith"))
        .isTrue();
  }

  @Test
  void synchronizePackageForPermitTransitionShouldPreserveNullVolumeWhenFillingCodesOnly() {
    Instant entryTimestamp = Instant.parse("2026-03-01T18:00:00Z");
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", null, 5.0d, 3.0d, null, null, null, null,
            "ACT", null, null, "idir\\creator", entryTimestamp);
    ApplicationDetailsRpcRepository.PackageMutationRow persisted =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", null, 5.0d, 3.0d, null, null, null, null,
            "ACT", "S", "H", "idir\\creator", entryTimestamp);
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(existing), Optional.of(persisted));
    when(repository.updatePackagePreservingEndUses(any())).thenReturn(true);

    assertThat(
            service.synchronizePackageForPermitTransition(
                "PKG-903", null, "S", "H", "idir\\jsmith"))
        .isTrue();

    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).updatePackagePreservingEndUses(recordCaptor.capture());
    assertThat(recordCaptor.getValue().packageVolume()).isNull();
  }

  @Test
  void synchronizePackageVolumeForPermitTransitionShouldPreserveMissingClassification() {
    Instant entryTimestamp = Instant.parse("2026-03-01T18:00:00Z");
    ApplicationDetailsRpcRepository.PackageMutationRow existing =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", 10.0d, 5.0d, 3.0d, null, null, null, null,
            "ACT", null, null, "idir\\creator", entryTimestamp);
    ApplicationDetailsRpcRepository.PackageMutationRow persisted =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-903", 1000456L, "N", 20.0d, 5.0d, 3.0d, null, null, null, null,
            "ACT", null, null, "idir\\creator", entryTimestamp);
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(existing), Optional.of(persisted));
    when(repository.updatePackagePreservingEndUses(any())).thenReturn(true);

    assertThat(
            service.synchronizePackageVolumeForPermitTransition(
                "PKG-903", 20.0d, "idir\\jsmith"))
        .isTrue();

    ArgumentCaptor<ApplicationDetailsRpcRepository.PackageMutationRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.PackageMutationRecord.class);
    verify(repository).updatePackagePreservingEndUses(recordCaptor.capture());
    assertThat(recordCaptor.getValue().growthTypeCode()).isNull();
    assertThat(recordCaptor.getValue().productTypeCode()).isNull();
  }

  @Test
  void synchronizePackageForPermitTransitionShouldPropagateRequiredLookupFailure() {
    when(repository.findPackageMutationByPackageNumber("PKG-903"))
        .thenThrow(new DataAccessResourceFailureException("Oracle unavailable"));

    assertThatThrownBy(
            () ->
                service.synchronizePackageForPermitTransition(
                    "PKG-903", 20.0d, "S", "H", "idir\\jsmith"))
        .isInstanceOf(DataAccessResourceFailureException.class)
        .hasMessage("Oracle unavailable");

    verify(repository, never()).updatePackagePreservingEndUses(any());
  }

  @Test
  void updateApplicationSummaryShouldOverlayEditableFieldsAndStoreEnteredLogDetailsForStanding() {
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findEndUsesByApplicationNumberRequired(1000456L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.EndUseRow("HE", "PL")));
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 12L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/PL")));
    when(repository.updateApplication(any(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class)))
        .thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                LocalDate.of(2026, 4, 1),
                45L,
                LocalDate.of(2026, 4, 2),
                125.5d,
                2.1d,
                "U",
                "Camp 2",
                12L,
                "00033333",
                "01",
                "00022222",
                "02",
                "NEW",
                "a",
                12L,
                "S",
                "P",
                "S",
                "Agent Contact",
                "Owner Two",
                "N",
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    assertThat(response.applicationNumber()).isEqualTo(1000456L);

    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord record = recordCaptor.getValue();
    assertThat(record.applicationDate()).isEqualTo(LocalDate.of(2026, 4, 1));
    assertThat(record.termDays()).isEqualTo(45L);
    assertThat(record.receivedDate()).isEqualTo(LocalDate.of(2026, 4, 2));
    assertThat(record.applicationVolume()).isEqualTo(125.5d);
    assertThat(record.averageLogVolume()).isEqualTo(2.1d);
    assertThat(record.exemptionReasonCode()).isEqualTo("U");
    assertThat(record.applicationStatusCode()).isEqualTo("NEW");
    assertThat(record.ownerClientNumber()).isEqualTo("00022222");
    assertThat(record.ownerClientLocationCode()).isEqualTo("02");
    assertThat(record.agentClientNumber()).isEqualTo("00033333");
    assertThat(record.agentClientLocationCode()).isEqualTo("01");
    assertThat(record.productLocation()).isEqualTo("Camp 2");
    assertThat(record.exportScheduleId()).isEqualTo(12L);
    assertThat(record.applicantTypeCode()).isEqualTo("A");
    assertThat(record.orgUnitNumber()).isEqualTo(12L);
    assertThat(record.productTypeCode()).isEqualTo("S");
    assertThat(record.jurisdictionCode()).isEqualTo("P");
    assertThat(record.growthTypeCode()).isEqualTo("S");
    assertThat(record.agentContactName()).isEqualTo("Agent Contact");
    assertThat(record.ownerContactName()).isEqualTo("Owner Two");
    assertThat(record.updateUserId()).isEqualTo("idir\\jsmith");
  }

  @ParameterizedTest
  @ValueSource(strings = {"S", "T"})
  void updateApplicationSummaryShouldAllowLegacyBlankHarvestedOnlyFields(
      String productTypeCode) {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(
            Optional.of(
                applicationUpdateRecordWithProductFields(
                    productTypeCode,
                    "O",
                    100.0d,
                    null)));
    stubPersistedApplicationEndUse(11L, true);
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "NEW",
                null,
                null,
                null,
                "P",
                null,
                null,
                null,
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().averageLogVolume()).isZero();
    assertThat(recordCaptor.getValue().productLocation()).isEqualTo(" ");
  }

  @ParameterizedTest
  @CsvSource({"S,2.5,Camp 9,2.5,Camp 9", "T,2.5,Camp 9,2.5,Camp 9", "S,,,0.0,' '", "T,,,0.0,' '"})
  void itemsSaveShouldStoreEnteredLogDetailsForStandingAndUnmanufacturedTimber(
      String productTypeCode,
      Double submittedAverageLogVolume,
      String submittedProductLocation,
      double storedAverageLogVolume,
      String storedProductLocation) {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(
            Optional.of(
                applicationUpdateRecordWithProductFields(
                    productTypeCode, "O", 1.5d, "Camp 1")));
    stubPersistedApplicationEndUse(11L, true);
    org.mockito.Mockito.lenient()
        .when(repository.findCandidateEndUseCodesRequired(1, "HE", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("PL")));
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            withSaveSource(
                applicationSummaryUpdateRequest(
                    1000456L,
                    null,
                    null,
                    null,
                    100.0d,
                    submittedAverageLogVolume,
                    null,
                    submittedProductLocation,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    productTypeCode,
                    null,
                    "O",
                    null,
                    null,
                    null,
                    true),
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.ITEMS),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().averageLogVolume()).isEqualTo(storedAverageLogVolume);
    assertThat(recordCaptor.getValue().productLocation()).isEqualTo(storedProductLocation);
  }

  @Test
  void itemsSaveShouldKeepStoredHarvestedLogDetailsWhenTheyAreNotSubmitted() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithProductFields("H", "O", 1.5d, "Camp 1")));
    stubPersistedApplicationEndUse(11L, true);
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            withSaveSource(
                productTypeUpdateRequest("H", "O"),
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.ITEMS),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().averageLogVolume()).isEqualTo(1.5d);
    assertThat(recordCaptor.getValue().productLocation()).isEqualTo("Camp 1");
  }

  @Test
  void updateApplicationSummaryShouldDiscardSubmittedAgentFieldsForOwnerApplicant() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecord()));
    stubPersistedApplicationEndUse(11L, true);
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "00099999",
                "99",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "Injected Agent",
                null,
                null,
                true),
            "idir\\submitter");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().applicantTypeCode()).isEqualTo("O");
    assertThat(recordCaptor.getValue().agentClientNumber()).isNull();
    assertThat(recordCaptor.getValue().agentClientLocationCode()).isNull();
    assertThat(recordCaptor.getValue().agentContactName()).isNull();
  }

  @Test
  void updateApplicationSummaryShouldClearStaleAgentFieldsWhenChangingToOwner() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithAgent()));
    stubPersistedApplicationEndUse(11L, true);
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "O",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().applicantTypeCode()).isEqualTo("O");
    assertThat(recordCaptor.getValue().agentClientNumber()).isNull();
    assertThat(recordCaptor.getValue().agentClientLocationCode()).isNull();
    assertThat(recordCaptor.getValue().agentContactName()).isNull();
  }

  @Test
  void updateApplicationSummaryShouldPersistMinisterialAndClearStaleAgentFields() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithAgent()));
    stubPersistedApplicationEndUse(11L, true);
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "M",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().applicantTypeCode()).isEqualTo("M");
    assertThat(recordCaptor.getValue().agentClientNumber()).isNull();
    assertThat(recordCaptor.getValue().agentClientLocationCode()).isNull();
    assertThat(recordCaptor.getValue().agentContactName()).isNull();
  }

  @Test
  void updateApplicationSummaryShouldRejectVolumeBelowPersistedPackageTotal() {
    ApplicationDetailsRpcRepository.PackageMutationRow packageRow =
        new ApplicationDetailsRpcRepository.PackageMutationRow(
            "PKG-120",
            1000456L,
            "N",
            120.0d,
            5.0d,
            3.0d,
            null,
            null,
            null,
            null,
            "ACT",
            "S",
            "H",
            "idir\\creator",
            Instant.parse("2026-03-02T18:00:00Z"));
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findPackageMutationsByApplicationNumber(1000456L))
        .thenReturn(List.of(packageRow));
    stubPersistedApplicationEndUse(11L, true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            minimalApplicationSummaryUpdateRequest(1000456L), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("Application volume cannot be less than the total package volume.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void updateApplicationSummaryShouldRejectFirstScaleOutsideMergedRegion() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findScaleMutationsByApplicationNumber(1000456L))
        .thenReturn(
            List.of(
                new ApplicationDetailsRpcRepository.ScaleMutationRow(
                    "55",
                    "TM001",
                    10L,
                    5.0d,
                    "PKG-1",
                    "HE",
                    "1",
                    1000456L,
                    null,
                    "idir\\creator",
                    Instant.parse("2026-03-02T18:00:00Z"))));
    when(repository.findTimberMarkByOrgUnitRequired("TM001", 11L))
        .thenReturn(Optional.empty());
    stubPersistedApplicationEndUse(11L, true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            minimalApplicationSummaryUpdateRequest(1000456L), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("The first scale timber mark is not valid for the application region.");
    verify(repository, never()).updateApplication(any());
  }

  @ParameterizedTest
  @EnumSource(
      value = ApplicationDetailsRpcService.ApplicationSummarySaveSource.class,
      names = {"FULL", "ITEMS", "SUMMARY_ITEMS"})
  void updateApplicationSummaryShouldAllowTransitionToUnmanufacturedWithPersistedScales(
      ApplicationDetailsRpcService.ApplicationSummarySaveSource saveSource) {
    useStoredApplicationInLexisRegion();
    when(repository.findScaleMutationsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutationRow("55", null, Instant.parse("2026-03-02T18:00:00Z"))));
    when(repository.findTimberMarkByOrgUnitRequired("TM001", 1909L))
        .thenReturn(Optional.of(validTimberMarkRow()));
    when(repository.updateApplication(any())).thenReturn(true);
    when(repository.findCandidateExcolCodesRequired(1, "HE", "OT", 1909L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/OT")));
    when(
            repository.replaceApplicationEndUses(
                1000456L,
                List.of(new ApplicationDetailsRpcRepository.EndUseMutationRecord("HE", "OT"))))
        .thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            withSaveSource(
                withEndUseSpecies(productTypeUpdateRequest("T", null), "", List.of("HE")),
                saveSource),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().productTypeCode()).isEqualTo("T");
  }

  @ParameterizedTest
  @EnumSource(
      value = ApplicationDetailsRpcService.ApplicationSummarySaveSource.class,
      names = {"FULL", "ITEMS", "SUMMARY_ITEMS"})
  void updateApplicationSummaryShouldAllowTransitionToStandingWithPersistedPackages(
      ApplicationDetailsRpcService.ApplicationSummarySaveSource saveSource) {
    useStoredApplicationInLexisRegion();
    when(repository.findPackageMutationsByApplicationNumber(1000456L))
        .thenReturn(List.of(packageMutationRow("PKG-120", Instant.parse("2026-03-02T18:00:00Z"))));
    when(repository.updateApplication(any())).thenReturn(true);
    stubPersistedApplicationEndUse(1909L, true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            withSaveSource(productTypeUpdateRequest("S", "O"), saveSource), "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().productTypeCode()).isEqualTo("S");
  }

  @ParameterizedTest
  @EnumSource(
      value = ApplicationDetailsRpcService.ApplicationSummarySaveSource.class,
      names = {"FULL", "ITEMS", "SUMMARY_ITEMS"})
  void updateApplicationSummaryShouldAllowTransitionToUnmanufacturedWithoutPersistedScales(
      ApplicationDetailsRpcService.ApplicationSummarySaveSource saveSource) {
    useStoredApplicationInLexisRegion();
    when(repository.findScaleMutationsByApplicationNumber(1000456L)).thenReturn(List.of());
    when(repository.updateApplication(any())).thenReturn(true);
    when(repository.findCandidateExcolCodesRequired(1, "HE", "OT", 1909L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/OT")));
    when(
            repository.replaceApplicationEndUses(
                1000456L,
                List.of(new ApplicationDetailsRpcRepository.EndUseMutationRecord("HE", "OT"))))
        .thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            withSaveSource(
                withEndUseSpecies(productTypeUpdateRequest("T", null), "", List.of("HE")),
                saveSource),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().productTypeCode()).isEqualTo("T");
    assertThat(recordCaptor.getValue().averageLogVolume()).isZero();
    assertThat(recordCaptor.getValue().productLocation()).isEqualTo(" ");
    verify(repository).findCandidateExcolCodesRequired(1, "HE", "OT", 1909L);
    verify(repository, never()).findCandidateEndUseCodesRequired(anyInt(), anyString(), anyLong());
    verify(repository)
        .replaceApplicationEndUses(
            1000456L,
            List.of(new ApplicationDetailsRpcRepository.EndUseMutationRecord("HE", "OT")));
  }

  @Test
  void itemsSaveShouldKeepUnmanufacturedSpeciesCombinationValidation() {
    when(repository.findCandidateExcolCodesRequired(2, "HE", "OT", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/BA/OT")));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            withSaveSource(
                withEndUseSpecies(productTypeUpdateRequest("T", null), "", List.of("HE", "FI")),
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.ITEMS),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("The application species/enduse sort is not valid for the selected region.");
    verify(repository, never()).findCandidateEndUseCodesRequired(anyInt(), anyString(), anyLong());
    verify(repository, never()).updateApplication(any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"OT", "PL"})
  void itemsSaveShouldStoreSubmittedUnmanufacturedEndUse(String submittedEndUseCode) {
    when(repository.updateApplication(any())).thenReturn(true);
    when(repository.findCandidateExcolCodesRequired(1, "HE", submittedEndUseCode, 11L))
        .thenReturn(
            List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/" + submittedEndUseCode)));
    when(
            repository.replaceApplicationEndUses(
                1000456L,
                List.of(new ApplicationDetailsRpcRepository.EndUseMutationRecord("HE", submittedEndUseCode))))
        .thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            withSaveSource(
                withEndUseSpecies(
                    productTypeUpdateRequest("T", null), submittedEndUseCode, List.of("HE")),
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.ITEMS),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    verify(repository).findCandidateExcolCodesRequired(1, "HE", submittedEndUseCode, 11L);
    verify(repository, never()).findCandidateEndUseCodesRequired(anyInt(), anyString(), anyLong());
    verify(repository)
        .replaceApplicationEndUses(
            1000456L,
            List.of(new ApplicationDetailsRpcRepository.EndUseMutationRecord("HE", submittedEndUseCode)));
  }

  @Test
  void itemsSaveShouldRejectUnmanufacturedSpeciesWithoutASortForTheSubmittedEndUse() {
    when(repository.findCandidateExcolCodesRequired(1, "HE", "OT", 11L)).thenReturn(List.of());

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            withSaveSource(
                withEndUseSpecies(productTypeUpdateRequest("T", null), "", List.of("HE")),
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.ITEMS),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("The application species/enduse sort is not valid for the selected region.");
    verify(repository).findCandidateExcolCodesRequired(1, "HE", "OT", 11L);
    verify(repository, never()).findCandidateEndUseCodesRequired(anyInt(), anyString(), anyLong());
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void itemsSaveShouldNotMatchTheEndUseInsideAnUnmanufacturedSort() {
    when(repository.updateApplication(any())).thenReturn(true);
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/BA")));
    when(repository.replaceApplicationEndUses(any(), any())).thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            withSaveSource(
                withEndUseSpecies(productTypeUpdateRequest("T", null), "PL", List.of("HE")),
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.ITEMS),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
  }

  @Test
  void itemsSaveShouldMatchTheEndUseInsideAHarvestedSort() {
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 11L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/BA")));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            withSaveSource(
                withEndUseSpecies(productTypeUpdateRequest("H", "O"), "PL", List.of("HE")),
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.ITEMS),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("The application species/enduse sort is not valid for the selected region.");
  }

  @ParameterizedTest
  @EnumSource(
      value = ApplicationDetailsRpcService.ApplicationSummarySaveSource.class,
      names = {"FULL", "ITEMS", "SUMMARY_ITEMS"})
  void updateApplicationSummaryShouldAllowTransitionToStandingWithoutPersistedPackages(
      ApplicationDetailsRpcService.ApplicationSummarySaveSource saveSource) {
    useStoredApplicationInLexisRegion();
    when(repository.findPackageMutationsByApplicationNumber(1000456L)).thenReturn(List.of());
    when(repository.updateApplication(any())).thenReturn(true);
    stubPersistedApplicationEndUse(1909L, true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            withSaveSource(productTypeUpdateRequest("S", "O"), saveSource), "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().productTypeCode()).isEqualTo("S");
    assertThat(recordCaptor.getValue().averageLogVolume()).isZero();
    assertThat(recordCaptor.getValue().productLocation()).isEqualTo(" ");
  }

  @Test
  void updateApplicationSummaryShouldAllowUnrelatedEditForStandingApplicationWithPackages() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithProductFields("S", "O", 0.0d, " ")));
    when(repository.findPackageMutationsByApplicationNumber(1000456L))
        .thenReturn(List.of(packageMutationRow("PKG-120", Instant.parse("2026-03-02T18:00:00Z"))));
    when(repository.updateApplication(any())).thenReturn(true);
    stubPersistedApplicationEndUse(11L, true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            minimalApplicationSummaryUpdateRequest(1000456L), "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    verify(repository).updateApplication(any());
  }

  @Test
  void updateApplicationSummaryShouldRevalidatePersistedEndUseForMergedRegion() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findEndUsesByApplicationNumberRequired(1000456L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.EndUseRow("HE", "PL")));
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 12L))
        .thenReturn(List.of());

    ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest regionUpdate =
        new ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest(
            1000456L,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            12L,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(regionUpdate, "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "The application species/enduse sort is not valid for the selected region.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void ownerSaveShouldPreserveInvalidLegacyItemsAndEndUses() {
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord existing =
        applicationUpdateRecordWithProductFields("H", "O", 120.0d, null);
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(existing));
    org.mockito.Mockito.lenient().when(repository.findPackageMutationsByApplicationNumber(1000456L))
        .thenReturn(List.of(packageMutationRow("PKG-120", 150.0d, Instant.EPOCH)));
    org.mockito.Mockito.lenient().when(repository.findScaleMutationsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutationRow("SCALE-1", null, Instant.EPOCH)));
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest request =
        withEndUseSpecies(
            applicationSummaryUpdateRequest(
                1000456L,
                LocalDate.of(2026, 4, 1),
                0L,
                null,
                1.0d,
                1.0d,
                "XX",
                "Injected location",
                3L,
                "00099999",
                "99",
                "00022222",
                "02",
                "EXP",
                null,
                999L,
                "S",
                "F",
                "S",
                "Injected agent",
                "Updated owner",
                "Y",
                true,
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.OWNER),
            "PL",
            List.of("HE"));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(request, "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().ownerClientNumber()).isEqualTo("00022222");
    assertThat(recordCaptor.getValue().ownerContactName()).isEqualTo("Updated owner");
    assertThat(recordCaptor.getValue().productTypeCode()).isEqualTo("H");
    assertThat(recordCaptor.getValue().applicationVolume()).isEqualTo(100.0d);
    assertThat(recordCaptor.getValue().averageLogVolume()).isEqualTo(120.0d);
    assertThat(recordCaptor.getValue().productLocation()).isNull();
    assertThat(recordCaptor.getValue().exportScheduleId()).isEqualTo(99L);
    verify(repository, never()).findPackageMutationsByApplicationNumber(1000456L);
    verify(repository, never()).findScaleMutationsByApplicationNumber(1000456L);
    verify(repository, never()).findEndUsesByApplicationNumberRequired(1000456L);
    verify(repository, never()).replaceApplicationEndUses(any(), any());
  }

  @Test
  void agentSaveShouldPreserveLegacyTimberFieldsAndEndUses() {
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord existing =
        applicationUpdateRecordWithProductFields(
            applicationUpdateRecordWithAgent(), "T", null, 120.0d, "Legacy location");
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(existing));
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest request =
        applicationSummaryUpdateRequest(
            1000456L,
            null,
            null,
            null,
            1.0d,
            1.0d,
            "X",
            "Injected location",
            3L,
            "00044444",
            "02",
            "00099999",
            "99",
            "EXP",
            "O",
            999L,
            "S",
            "F",
            "S",
            "Updated agent",
            "Injected owner",
            "Y",
            true,
            ApplicationDetailsRpcService.ApplicationSummarySaveSource.AGENT);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(request, "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().agentClientNumber()).isEqualTo("00044444");
    assertThat(recordCaptor.getValue().agentContactName()).isEqualTo("Updated agent");
    assertThat(recordCaptor.getValue().ownerClientNumber()).isEqualTo("00011111");
    assertThat(recordCaptor.getValue().productTypeCode()).isEqualTo("T");
    assertThat(recordCaptor.getValue().averageLogVolume()).isEqualTo(120.0d);
    assertThat(recordCaptor.getValue().productLocation()).isEqualTo("Legacy location");
    assertThat(recordCaptor.getValue().exportScheduleId()).isEqualTo(99L);
    verify(repository, never()).findEndUsesByApplicationNumberRequired(1000456L);
    verify(repository, never()).replaceApplicationEndUses(any(), any());
  }

  @Test
  void agentChangeShouldRemoveTheAgentFromAnExemptedApplication() {
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord agentRecord =
        applicationUpdateRecordWithAgent();
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithStatusFrom(agentRecord, "EXE")));
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationAgent(
            agentChangeRequest("00011111", "00", "Owner Contact", "O"), "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().applicantTypeCode()).isEqualTo("O");
    assertThat(recordCaptor.getValue().agentClientNumber()).isNull();
    assertThat(recordCaptor.getValue().applicationStatusCode()).isEqualTo("EXE");
  }

  @Test
  void agentChangeShouldRemoveTheAgentWhenTheStoredOwnerContactNameIsBlank() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(
            Optional.of(
                applicationUpdateRecordWithStatusFrom(
                    applicationUpdateRecordWithOwnerContactName(
                        applicationUpdateRecordWithAgent(), null),
                    "EXE")));
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationAgent(
            agentChangeRequest("00011111", "00", "", "O"), "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().applicantTypeCode()).isEqualTo("O");
    assertThat(recordCaptor.getValue().agentClientNumber()).isNull();
    assertThat(recordCaptor.getValue().ownerContactName()).isNull();
  }

  @Test
  void agentChangeShouldAddAnAgentBesideABlankStoredOwnerContactNameOnlyWithTheAgentDetails() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(
            Optional.of(
                applicationUpdateRecordWithStatusFrom(
                    applicationUpdateRecordWithOwnerContactName(applicationUpdateRecord(), null),
                    "EXE")));
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult withoutAgentName =
        service.updateApplicationAgent(addAgentChangeRequest(null), "idir\\jsmith");

    assertThat(withoutAgentName.valid()).isFalse();
    assertThat(withoutAgentName.errors())
        .containsExactly("A valid application agent name is required.");
    verify(repository, never()).updateApplication(any());

    ApplicationDetailsRpcService.CreateApplicationResult withAgentName =
        service.updateApplicationAgent(addAgentChangeRequest("Agent Contact"), "idir\\jsmith");

    assertThat(withAgentName.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().applicantTypeCode()).isEqualTo("A");
    assertThat(recordCaptor.getValue().agentClientNumber()).isEqualTo("00033333");
    assertThat(recordCaptor.getValue().agentContactName()).isEqualTo("Agent Contact");
    assertThat(recordCaptor.getValue().ownerContactName()).isNull();
  }

  @Test
  void agentChangeShouldRefuseOwnerChanges() {
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord agentRecord =
        applicationUpdateRecordWithAgent();
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithStatusFrom(agentRecord, "EXE")));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationAgent(
            agentChangeRequest("00011111", "00", "Another Contact", "O"), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("Only the agent can be added or removed on this application.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void agentChangeShouldRefuseASaveThatKeepsTheAgent() {
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord agentRecord =
        applicationUpdateRecordWithAgent();
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithStatusFrom(agentRecord, "EXE")));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationAgent(
            agentChangeRequest("00011111", "00", "Owner Contact", "A"), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void summarySaveShouldStillRefuseAnExemptedApplication() {
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord agentRecord =
        applicationUpdateRecordWithAgent();
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithStatusFrom(agentRecord, "EXE")));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            agentChangeRequest("00011111", "00", "Owner Contact", "O"), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Application details can only be edited while the application is new or approved.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void ownerAgentSaveShouldPersistTheStagedApplicantTransitionOnly() {
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest request =
        applicationSummaryUpdateRequest(
            1000456L,
            null,
            null,
            null,
            1.0d,
            1.0d,
            "X",
            "Injected location",
            3L,
            "00033333",
            "01",
            "00022222",
            "02",
            "EXP",
            "A",
            999L,
            "S",
            "F",
            "S",
            "Agent contact",
            "Owner contact",
            "Y",
            true,
            ApplicationDetailsRpcService.ApplicationSummarySaveSource.OWNER_AGENT);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(request, "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().applicantTypeCode()).isEqualTo("A");
    assertThat(recordCaptor.getValue().ownerClientNumber()).isEqualTo("00022222");
    assertThat(recordCaptor.getValue().agentClientNumber()).isEqualTo("00033333");
    assertThat(recordCaptor.getValue().productTypeCode()).isEqualTo("H");
    verify(repository, never()).replaceApplicationEndUses(any(), any());
  }

  @Test
  void savesShouldKeepStoredAccentedTextTheyDoNotChange() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(
            Optional.of(
                applicationUpdateRecordWithStoredText(
                    "Caf\u00e9 camp", "Agent Ren\u00e9", "Ren\u00e9 Owner")));
    stubPersistedApplicationEndUse(11L, true);
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult fullSave =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, true),
            "idir\\jsmith");
    ApplicationDetailsRpcService.CreateApplicationResult itemsSave =
        service.updateApplicationSummary(
            withSaveSource(
                applicationSummaryUpdateRequest(
                    1000456L, null, null, null, 100.0d, 1.5d, null, " Caf\u00e9 camp ", null,
                    null, null, null, null, null, null, null, "H", null, "O", null, null, null,
                    true),
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.ITEMS),
            "idir\\jsmith");

    assertThat(fullSave.valid()).isTrue();
    assertThat(itemsSave.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository, times(2)).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getAllValues())
        .extracting(
            ApplicationDetailsRpcRepository.ApplicationUpdateRecord::agentContactName,
            ApplicationDetailsRpcRepository.ApplicationUpdateRecord::ownerContactName)
        .containsOnly(tuple("Agent Ren\u00e9", "Ren\u00e9 Owner"));
    assertThat(recordCaptor.getAllValues())
        .extracting(ApplicationDetailsRpcRepository.ApplicationUpdateRecord::productLocation)
        .containsOnly("Caf\u00e9 camp");
  }

  @Test
  void ownerAgentSaveShouldRefuseNewlyTypedAccentedTextButKeepStoredText() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(
            Optional.of(
                applicationUpdateRecordWithStoredText(
                    "Camp 1", "Agent Ren\u00e9", "Owner Contact")));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "00033333",
                "01",
                "00011111",
                "00",
                null,
                "A",
                null,
                null,
                null,
                null,
                "Agent Ren\u00e9",
                "Zo\u00eb Owner",
                null,
                true,
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.OWNER_AGENT),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Owner contact name contains characters the current LEXIS database cannot store.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void ownerAgentSaveShouldRejectAgentDetailsWhenMergedApplicantIsNotAnAgent() {
    ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest request =
        applicationSummaryUpdateRequest(
            1000456L,
            null,
            null,
            null,
            1.0d,
            1.0d,
            "X",
            "Injected location",
            3L,
            "00033333",
            "01",
            "00022222",
            "02",
            "EXP",
            null,
            999L,
            "S",
            "F",
            "S",
            "Agent contact",
            "Owner contact",
            "Y",
            true,
            ApplicationDetailsRpcService.ApplicationSummarySaveSource.OWNER_AGENT);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(request, "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains("Combined owner and agent details can only be saved for an agent applicant.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void itemsSaveShouldPersistItemFieldsAndSelectedSpeciesOnly() {
    when(repository.updateApplication(any())).thenReturn(true);
    when(
            repository.replaceApplicationEndUses(
                1000456L,
                List.of(new ApplicationDetailsRpcRepository.EndUseMutationRecord("HE", "PL"))))
        .thenReturn(true);

    ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest request =
        withEndUseSpecies(
            applicationSummaryUpdateRequest(
                1000456L,
                null,
                null,
                null,
                125.0d,
                2.0d,
                "X",
                "Camp 2",
                3L,
                "00099999",
                "99",
                "00099999",
                "99",
                "EXP",
                "A",
                999L,
                "H",
                "F",
                "O",
                "Injected agent",
                "Injected owner",
                "Y",
                true,
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.ITEMS),
            "PL",
            List.of("HE"));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(request, "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().applicationVolume()).isEqualTo(125.0d);
    assertThat(recordCaptor.getValue().averageLogVolume()).isEqualTo(2.0d);
    assertThat(recordCaptor.getValue().productLocation()).isEqualTo("Camp 2");
    assertThat(recordCaptor.getValue().ownerClientNumber()).isEqualTo("00011111");
    assertThat(recordCaptor.getValue().exemptionReasonCode()).isEqualTo("S");
    assertThat(recordCaptor.getValue().exportScheduleId()).isEqualTo(99L);
    verify(repository)
        .replaceApplicationEndUses(
            1000456L,
            List.of(new ApplicationDetailsRpcRepository.EndUseMutationRecord("HE", "PL")));
  }

  @Test
  void summaryItemsSaveShouldPersistSummaryAndProductTypeTogether() {
    useStoredApplicationInLexisRegion();
    when(repository.findPackageMutationsByApplicationNumber(1000456L)).thenReturn(List.of());
    when(repository.updateApplication(any())).thenReturn(true);
    stubPersistedApplicationEndUse(1909L, true);

    ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest request =
        applicationSummaryUpdateRequest(
            1000456L,
            LocalDate.of(2026, 4, 1),
            45L,
            null,
            125.0d,
            null,
            "U",
            null,
            1234L,
            null,
            null,
            "00999999",
            null,
            null,
            null,
            null,
            "S",
            null,
            "O",
            null,
            null,
            null,
            true,
            ApplicationDetailsRpcService.ApplicationSummarySaveSource.SUMMARY_ITEMS);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(request, "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord record = recordCaptor.getValue();
    assertThat(record.applicationDate()).isEqualTo(LocalDate.of(2026, 4, 1));
    assertThat(record.termDays()).isEqualTo(45L);
    assertThat(record.exemptionReasonCode()).isEqualTo("U");
    assertThat(record.exportScheduleId()).isEqualTo(1234L);
    assertThat(record.applicationVolume()).isEqualTo(125.0d);
    assertThat(record.productTypeCode()).isEqualTo("S");
    assertThat(record.ownerClientNumber()).isEqualTo("00011111");
  }

  @Test
  void summaryItemsSaveShouldValidateSummaryBeforeWritingItems() {
    ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest request =
        applicationSummaryUpdateRequest(
            1000456L,
            null,
            0L,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            "S",
            null,
            "O",
            null,
            null,
            null,
            true,
            ApplicationDetailsRpcService.ApplicationSummarySaveSource.SUMMARY_ITEMS);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(request, "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).contains("The exemption term must be greater than 0.");
    verify(repository, never()).updateApplication(any());
  }

  @ParameterizedTest
  @ValueSource(longs = {11L, 1902L, 1911L})
  void summarySaveShouldRequireTheApplicationRegionToBeALexisRegion(long orgUnitNumber) {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                orgUnitNumber,
                null,
                null,
                null,
                null,
                null,
                null,
                true,
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.SUMMARY),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).containsExactly("A valid application region is required.");
    verify(repository, never()).updateApplication(any());
  }

  @ParameterizedTest
  @ValueSource(longs = {1903L, 1910L})
  void summarySaveShouldAcceptTheEdgeLexisRegions(long orgUnitNumber) {
    when(repository.findScaleMutationsByApplicationNumber(1000456L)).thenReturn(List.of());
    when(repository.findEndUsesByApplicationNumberRequired(1000456L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.EndUseRow("HE", "PL")));
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                orgUnitNumber,
                null,
                null,
                null,
                null,
                null,
                null,
                true,
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.SUMMARY),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.valid()).isTrue();
  }

  @Test
  void summarySaveShouldSkipUnchangedRegionItemValidation() {
    useStoredApplicationInLexisRegion();
    org.mockito.Mockito.lenient().when(repository.findScaleMutationsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutationRow("SCALE-1", null, Instant.EPOCH)));
    org.mockito.Mockito.lenient().when(repository.findEndUsesByApplicationNumberRequired(1000456L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.EndUseRow("HE", "PL")));
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            withSaveSource(
                minimalApplicationSummaryUpdateRequest(1000456L),
                ApplicationDetailsRpcService.ApplicationSummarySaveSource.SUMMARY),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().exportScheduleId()).isNull();
    verify(repository, never()).findScaleMutationsByApplicationNumber(1000456L);
    verify(repository, never()).findEndUsesByApplicationNumberRequired(1000456L);
    verify(repository, never()).replaceApplicationEndUses(any(), any());
  }

  @Test
  void summarySaveShouldRevalidateScalesAndSpeciesWhenRegionChanges() {
    useStoredApplicationInLexisRegion();
    when(repository.findScaleMutationsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutationRow("SCALE-1", null, Instant.EPOCH)));
    when(repository.findEndUsesByApplicationNumberRequired(1000456L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.EndUseRow("HE", "PL")));
    when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", 1910L)).thenReturn(List.of());

    ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest request =
        applicationSummaryUpdateRequest(
            1000456L,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            1910L,
            null,
            null,
            null,
            null,
            null,
            null,
            true,
            ApplicationDetailsRpcService.ApplicationSummarySaveSource.SUMMARY);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(request, "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "The first scale timber mark is not valid for the application region.",
            "The application species/enduse sort is not valid for the selected region.");
    verify(repository, never()).updateApplication(any());
    verify(repository, never()).replaceApplicationEndUses(any(), any());
  }

  @Test
  void getApplicationSummarySnapshotShouldExposeEditableLegacyFields() {
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));
    Optional<ApplicationDetailsRpcService.ApplicationSummarySnapshot> response =
        service.getApplicationSummarySnapshot(1000456L);

    assertThat(response).isPresent();
    assertThat(response.get().applicationNumber()).isEqualTo(1000456L);
    assertThat(response.get().productLocation()).isEqualTo("Camp 1");
    assertThat(response.get().ownerClientLocationCode()).isEqualTo("00");
    assertThat(response.get().ownerContactName()).isEqualTo("Owner Contact");
    assertThat(response.get().orgUnitNumber()).isEqualTo(11L);
    verify(repository).findApplicationUpdateRecord(1000456L);
  }

  @Test
  void isApplicationVolumeUsedShouldReturnTrueWhenRoundedPackageVolumeMatchesApplicationVolume() {
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findPackagesByApplicationNumber(1000456L))
        .thenReturn(List.of(packageDetailsRow("PKG-1", 49.95d), packageDetailsRow("PKG-2", 50.04d)));

    assertThat(service.isApplicationVolumeUsed(1000456L)).isTrue();

    verify(repository).findApplicationUpdateRecord(1000456L);
    verify(repository).findPackagesByApplicationNumber(1000456L);
  }

  @Test
  void isApplicationVolumeUsedShouldReturnFalseWhenPackageVolumeDoesNotMeetApplicationVolume() {
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));
    when(repository.findPackagesByApplicationNumber(1000456L))
        .thenReturn(List.of(packageDetailsRow("PKG-1", 40.0d), packageDetailsRow("PKG-2", 59.9d)));

    assertThat(service.isApplicationVolumeUsed(1000456L)).isFalse();
  }

  @Test
  void isApplicationVolumeUsedShouldDefaultTrueWhenApplicationIsMissing() {
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.empty());

    assertThat(service.isApplicationVolumeUsed(1000456L)).isTrue();

    verify(repository).findApplicationUpdateRecord(1000456L);
  }

  @Test
  void isApplicationVolumeUsedShouldDefaultTrueForInvalidApplicationNumber() {
    assertThat(service.isApplicationVolumeUsed(null)).isTrue();

    verifyNoInteractions(repository);
  }

  @Test
  void updateApplicationSummaryShouldValidateBeforeOracleUpdate() {
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                LocalDate.of(2026, 4, 1),
                0L,
                LocalDate.of(2026, 4, 2),
                125.5d,
                2.1d,
                "ALL",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "The exemption term must be greater than 0.",
            "The application exemption reason code must be 1 character or fewer.");
    verify(repository).findApplicationUpdateRecord(1000456L);
  }

  @Test
  void updateApplicationSummaryShouldRejectUnknownRegionBeforeOracleUpdate() {
    stubPersistedApplicationEndUse(9999L, true);
    when(repository.isOrgUnitValidRequired(9999L)).thenReturn(false);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                9999L,
                null,
                null,
                null,
                null,
                null,
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).containsExactly("Application region does not exist.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void updateApplicationSummaryShouldRejectOracleTextStorageViolationsBeforeWriting() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecord()));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                null,
                null,
                null,
                null,
                null,
                null,
                "p".repeat(251),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "Owner ".repeat(21),
                null,
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "Location of logs must not exceed 250 bytes.",
            "Owner contact name must not exceed 120 bytes.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void updateApplicationSummaryShouldIgnoreCallerControlledValidationBypass() {
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                LocalDate.of(2026, 4, 1),
                0L,
                LocalDate.of(2026, 4, 2),
                125.5d,
                2.1d,
                "ALL",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "The exemption term must be greater than 0.",
            "The application exemption reason code must be 1 character or fewer.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void updateApplicationSummaryShouldRejectUnconfirmedShortAgentNumber() {
    stubPersistedApplicationEndUse(12L, true);
    when(clientRepository.findLocationByClientNumberCodeRequired("123", "01"))
        .thenReturn(Optional.empty());

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                LocalDate.of(2026, 4, 1),
                45L,
                LocalDate.of(2026, 4, 2),
                125.5d,
                2.1d,
                "U",
                "Camp 2",
                12L,
                "123",
                "01",
                "00022222",
                "02",
                "NEW",
                "A",
                12L,
                "S",
                "P",
                "S",
                "Agent Contact",
                "Owner Two",
                "N",
                false),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.message()).isNull();
    assertThat(response.applicationNumber()).isEqualTo(1000456L);
    assertThat(response.errors())
        .containsExactly("Application agent location does not exist.");
    assertThat(response.warnings()).isEmpty();
    verify(clientRepository).findLocationByClientNumberCodeRequired("123", "01");
    verify(clientRepository, never())
        .findLocationByClientNumberCodeRequired("00000123", "01");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void updateApplicationSummaryShouldRejectNonEditableStoredStatusBeforeOracleUpdate() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithStatus("EXP")));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                LocalDate.of(2026, 4, 1),
                30L,
                LocalDate.of(2026, 4, 2),
                125.5d,
                2.1d,
                "U",
                "Camp 2",
                null,
                null,
                null,
                "00022222",
                "02",
                "NEW",
                "O",
                12L,
                "H",
                "P",
                "O",
                null,
                "Owner Two",
                "N",
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("Application details can only be edited while the application is new or approved.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void updateApplicationSummaryShouldRejectStatusChangesOutsideApplicationReview() {
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                LocalDate.of(2026, 4, 1),
                30L,
                LocalDate.of(2026, 4, 2),
                125.5d,
                2.1d,
                "U",
                "Camp 2",
                null,
                null,
                null,
                "00022222",
                "02",
                "APP",
                null,
                12L,
                "H",
                "P",
                "O",
                null,
                "Owner Two",
                "N",
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Application status cannot be changed from the application summary. Use application review.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void updateApplicationSummaryShouldRejectJurisdictionChanges() {
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                LocalDate.of(2026, 4, 1),
                30L,
                LocalDate.of(2026, 4, 2),
                125.5d,
                2.1d,
                "U",
                "Camp 2",
                null,
                null,
                null,
                "00022222",
                "02",
                "NEW",
                null,
                12L,
                "H",
                "F",
                "O",
                null,
                "Owner Two",
                "N",
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("Application jurisdiction cannot be changed and must remain P.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void updateApplicationSummaryShouldRejectUnsupportedApplicantType() {
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                LocalDate.of(2026, 4, 1),
                30L,
                LocalDate.of(2026, 4, 2),
                125.5d,
                2.1d,
                "U",
                "Camp 2",
                null,
                null,
                null,
                "00022222",
                "02",
                "NEW",
                "X",
                12L,
                "H",
                "P",
                "O",
                null,
                "Owner Two",
                "N",
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors()).containsExactly("The applicant type code must be O, M, or A.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void updateApplicationSummaryShouldRejectSystemOwnedBlanketOicApplication() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecordWithOicIndicator("Y")));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            minimalApplicationSummaryUpdateRequest(1000456L), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Blanket OIC system applications can only be changed through Blanket OIC workflows.");
    verify(repository, never()).updateApplication(any());
  }

  @ParameterizedTest
  @CsvSource({"FULL, Y", "SUMMARY, Y", "SUMMARY, X"})
  void updateApplicationSummaryShouldRejectOicIndicatorChange(
      ApplicationDetailsRpcService.ApplicationSummarySaveSource saveSource, String oicIndicator) {
    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            oicIndicatorUpdateRequest(oicIndicator, saveSource), "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .containsExactly("Order in Council indicator cannot be changed from application details.");
    verify(repository, never()).updateApplication(any());
  }

  @Test
  void updateApplicationSummaryShouldKeepStoredOicIndicator() {
    useStoredApplicationInLexisRegion();
    when(repository.updateApplication(any())).thenReturn(true);

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            oicIndicatorUpdateRequest(
                "n", ApplicationDetailsRpcService.ApplicationSummarySaveSource.SUMMARY),
            "idir\\jsmith");

    assertThat(response.valid()).isTrue();
    ArgumentCaptor<ApplicationDetailsRpcRepository.ApplicationUpdateRecord> recordCaptor =
        ArgumentCaptor.forClass(ApplicationDetailsRpcRepository.ApplicationUpdateRecord.class);
    verify(repository).updateApplication(recordCaptor.capture());
    assertThat(recordCaptor.getValue().oicIndicator()).isEqualTo("N");
  }

  @Test
  void updateApplicationSummaryShouldRejectLegacyVolumeRangeBeforeOracleUpdate() {
    when(repository.findApplicationUpdateRecord(1000456L)).thenReturn(Optional.of(applicationUpdateRecord()));

    ApplicationDetailsRpcService.CreateApplicationResult response =
        service.updateApplicationSummary(
            applicationSummaryUpdateRequest(
                1000456L,
                LocalDate.of(2026, 4, 1),
                30L,
                LocalDate.of(2026, 4, 2),
                10_000_000.0d,
                100.0d,
                "U",
                "Camp 2",
                null,
                null,
                null,
                "00022222",
                "02",
                "NEW",
                "O",
                12L,
                "H",
                "P",
                "O",
                null,
                "Owner Two",
                "N",
                true),
            "idir\\jsmith");

    assertThat(response.valid()).isFalse();
    assertThat(response.errors())
        .contains(
            "The application volume must be less than or equal to 9999999.99.",
            "The average log volume must be less than or equal to 99.9.");
    verify(repository, never()).updateApplication(any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"COM", "com"})
  void applicationEditContextUsesApprovalChildAndLockedPermitFacts(String permitStatus) {
    Instant approvalDate = Instant.parse("2026-07-01T19:00:00Z");
    when(repository.findApplicationEditContext(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.ApplicationEditContextRow(
                    1000456L,
                    "APP",
                    "P",
                    "H",
                    12L,
                    LocalDate.of(2026, 7, 8),
                    approvalDate,
                    null,
                    null,
                    null)));
    when(repository.findPackageMutationsByApplicationNumber(1000456L))
        .thenReturn(
            List.of(
                packageMutationRow(
                    "PKG-1", Instant.parse("2026-06-30T19:00:00Z"))));
    when(repository.findScaleMutationsByApplicationNumber(1000456L))
        .thenReturn(
            List.of(
                scaleMutationRow(
                    "55", 7000123L, Instant.parse("2026-07-02T19:00:00Z"))));
    when(repository.findPermitStatusCodeByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitStatus));

    Optional<ApplicationDetailsRpcService.ApplicationEditContext> context =
        service.getApplicationEditContext(1000456L);

    assertThat(context).isPresent();
    assertThat(context.get().applicationStatusCode()).isEqualTo("APP");
    assertThat(context.get().productTypeCode()).isEqualTo("H");
    assertThat(context.get().advertisingDate()).isEqualTo(LocalDate.of(2026, 7, 8));
    assertThat(context.get().hasPackageBeforeApproval()).isTrue();
    assertThat(context.get().hasScaleBeforeApproval()).isFalse();
    assertThat(context.get().hasCompletePermit()).isTrue();
  }

  @ParameterizedTest
  @ValueSource(strings = {"PPD", "EXP", "CAN"})
  void applicationEditContextLocksOnlyForACompletePermit(String permitStatus) {
    when(repository.findApplicationEditContext(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.ApplicationEditContextRow(
                    1000456L,
                    "PMT",
                    "P",
                    "H",
                    12L,
                    LocalDate.of(2026, 7, 8),
                    Instant.parse("2026-07-01T19:00:00Z"),
                    null,
                    null,
                    null)));
    when(repository.findPackageMutationsByApplicationNumber(1000456L)).thenReturn(List.of());
    when(repository.findScaleMutationsByApplicationNumber(1000456L))
        .thenReturn(
            List.of(scaleMutationRow("55", 7000123L, Instant.parse("2026-07-02T19:00:00Z"))));
    when(repository.findPermitStatusCodeByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitStatus));

    Optional<ApplicationDetailsRpcService.ApplicationEditContext> context =
        service.getApplicationEditContext(1000456L);

    assertThat(context).isPresent();
    assertThat(context.get().hasCompletePermit()).isFalse();
  }

  @Test
  void applicationEditContextTreatsUnknownReferencedPermitAsNonEditable() {
    when(repository.findApplicationEditContext(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.ApplicationEditContextRow(
                    1000456L,
                    "NEW",
                    "P",
                    "H",
                    12L,
                    LocalDate.of(2026, 7, 8),
                    null,
                    "Y",
                    null,
                    null)));
    when(repository.findPackageMutationsByApplicationNumber(1000456L)).thenReturn(List.of());
    when(repository.findScaleMutationsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutationRow("55", 7000123L, Instant.now())));
    when(repository.findPermitStatusCodeByPermitNumber(7000123L)).thenReturn(Optional.empty());

    Optional<ApplicationDetailsRpcService.ApplicationEditContext> context =
        service.getApplicationEditContext(1000456L);

    assertThat(context).isPresent();
    assertThat(context.get().hasCompletePermit()).isTrue();
    assertThat(context.get().oicIndicator()).isEqualTo("Y");
  }

  @ParameterizedTest
  @CsvSource({
    "M,ACT,true",
    "B,ACT,true",
    "M,PPD,true",
    "B,PPD,true",
    "M,EXP,false",
    "M,COM,false",
    "B,COM,false",
    "M,CAN,false",
    "M,XYZ,false",
    "O,ACT,false",
    "O,PPD,false"
  })
  void applicationEditContextAllowsAgentChangesOnActiveOrPaymentPendingPermits(
      String exemptionType, String permitStatus, boolean agentChangeable) {
    stubApplicationEditContext(
        "EX-205", 1903L, List.of(scaleMutationRow("S-1", 7000123L, Instant.EPOCH)));
    when(repository.findPermitStatusCodeByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitStatus));
    when(exemptionService.findByExemptionNumber("EX-205"))
        .thenReturn(Optional.of(exemption("EX-205", exemptionType, 0.0d)));

    Optional<ApplicationDetailsRpcService.ApplicationEditContext> context =
        service.getApplicationEditContext(1000456L);

    assertThat(context).isPresent();
    assertThat(context.get().agentChangeablePermit()).isEqualTo(agentChangeable);
  }

  @Test
  void applicationEditContextKeepsAgentChangesToTheDetailsRulesWithoutAPermit() {
    stubApplicationEditContext("EX-205", 1903L, List.of(scaleMutationRow("S-1", null, Instant.EPOCH)));
    when(exemptionService.findByExemptionNumber("EX-205"))
        .thenReturn(Optional.of(exemption("EX-205", "M", 0.0d)));

    Optional<ApplicationDetailsRpcService.ApplicationEditContext> context =
        service.getApplicationEditContext(1000456L);

    assertThat(context).isPresent();
    assertThat(context.get().agentChangeablePermit()).isFalse();
  }

  @ParameterizedTest
  @ValueSource(longs = {1903L, 1908L, 1909L})
  void applicationEditContextAllowsMinisterialItemsWithRemainingVolumeInEveryRegion(
      long orgUnitNumber) {
    stubApplicationEditContext(
        "EX-205", orgUnitNumber, List.of(scaleMutationRowWithGrade("S-1", "A")));
    when(exemptionService.findByExemptionNumber("EX-205"))
        .thenReturn(Optional.of(exemption("EX-205", "M", 10.0d)));

    Optional<ApplicationDetailsRpcService.ApplicationEditContext> context =
        service.getApplicationEditContext(1000456L);

    assertThat(context).isPresent();
    assertThat(context.get().ministerialItemOverrideEligible()).isTrue();
  }

  @Test
  void applicationEditContextRequiresAuthoritativePositiveMinisterialExemption() {
    stubApplicationEditContext("EX-205", 1903L, List.of());

    when(exemptionService.findByExemptionNumber("EX-205")).thenReturn(Optional.empty());
    assertThat(ministerialItemOverrideEligible()).isFalse();

    when(exemptionService.findByExemptionNumber("EX-205"))
        .thenReturn(Optional.of(exemption("EX-OTHER", "M", 10.0d)));
    assertThat(ministerialItemOverrideEligible()).isFalse();

    when(exemptionService.findByExemptionNumber("EX-205"))
        .thenReturn(Optional.of(exemption("EX-205", "O", 10.0d)));
    assertThat(ministerialItemOverrideEligible()).isFalse();

    when(exemptionService.findByExemptionNumber("EX-205"))
        .thenReturn(Optional.of(exemption("EX-205", "M", 0.0d)));
    assertThat(ministerialItemOverrideEligible()).isFalse();

    when(exemptionService.findByExemptionNumber("EX-205"))
        .thenReturn(Optional.of(exemption("EX-205", "M", Double.NaN)));
    assertThat(ministerialItemOverrideEligible()).isFalse();

    when(exemptionService.findByExemptionNumber("EX-205"))
        .thenReturn(Optional.of(exemption("EX-205", "M", Double.POSITIVE_INFINITY)));
    assertThat(ministerialItemOverrideEligible()).isFalse();
  }

  @Test
  void applicationEditContextPropagatesExemptionLookupFailure() {
    stubApplicationEditContext("EX-205", 1903L, List.of());
    when(exemptionService.findByExemptionNumber("EX-205"))
        .thenThrow(new DataAccessResourceFailureException("Oracle unavailable"));

    assertThatThrownBy(() -> service.getApplicationEditContext(1000456L))
        .isInstanceOf(DataAccessResourceFailureException.class)
        .hasMessage("Oracle unavailable");
  }

  private ApplicationDetailsRpcRepository.PackageMutationRow packageMutationRow(
      String packageNumber, Instant entryTimestamp) {
    return packageMutationRow(packageNumber, 10.0d, entryTimestamp);
  }

  private ApplicationDetailsRpcRepository.PackageMutationRow packageMutationRow(
      String packageNumber, double packageVolume, Instant entryTimestamp) {
    return new ApplicationDetailsRpcRepository.PackageMutationRow(
        packageNumber,
        1000456L,
        "N",
        packageVolume,
        5.0d,
        3.0d,
        null,
        null,
        null,
        null,
        "ACT",
        "S",
        "H",
        "idir\\creator",
        entryTimestamp);
  }

  private ApplicationDetailsRpcRepository.ScaleMutationRow scaleMutationRow(
      String scaleId, Long permitNumber, Instant entryTimestamp) {
    return new ApplicationDetailsRpcRepository.ScaleMutationRow(
        scaleId,
        "TM001",
        10L,
        5.0d,
        "PKG-1",
        "FI",
        "1",
        1000456L,
        permitNumber,
        "idir\\creator",
        entryTimestamp);
  }

  private void stubApplicationEditContext(
      String exemptionNumber,
      Long orgUnitNumber,
      List<ApplicationDetailsRpcRepository.ScaleMutationRow> scales) {
    when(repository.findApplicationEditContext(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationDetailsRpcRepository.ApplicationEditContextRow(
                    1000456L,
                    "PMT",
                    "P",
                    "H",
                    12L,
                    LocalDate.of(2026, 7, 8),
                    null,
                    null,
                    exemptionNumber,
                    orgUnitNumber)));
    when(repository.findPackageMutationsByApplicationNumber(1000456L)).thenReturn(List.of());
    when(repository.findScaleMutationsByApplicationNumber(1000456L)).thenReturn(scales);
  }

  private ApplicationDetailsRpcRepository.ScaleMutationRow scaleMutationRowWithGrade(
      String scaleId, String gradeCode) {
    return new ApplicationDetailsRpcRepository.ScaleMutationRow(
        scaleId,
        "TM001",
        10L,
        5.0d,
        "PKG-1",
        "FI",
        gradeCode,
        1000456L,
        null,
        "idir\\creator",
        Instant.parse("2026-07-01T19:00:00Z"));
  }

  private boolean ministerialItemOverrideEligible() {
    return service
        .getApplicationEditContext(1000456L)
        .orElseThrow()
        .ministerialItemOverrideEligible();
  }

  private ExemptionDetailDto exemption(
      String exemptionNumber, String exemptionTypeCode, double remainingVolume) {
    return new ExemptionDetailDto(
        exemptionNumber,
        exemptionTypeCode,
        null,
        "ACT",
        null,
        null,
        null,
        1000456L,
        "PMT",
        null,
        null,
        100.0d,
        100.0d - remainingVolume,
        remainingVolume,
        null,
        false,
        List.of(),
        List.of());
  }

  private ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest applicationSummaryUpdateRequest(
      Long applicationNumber,
      LocalDate applicationDate,
      Long termDays,
      LocalDate receivedDate,
      Double applicationVolume,
      Double averageLogVolume,
      String exemptionReasonCode,
      String productLocation,
      Long exportScheduleId,
      String agentClientNumber,
      String agentClientLocationCode,
      String ownerClientNumber,
      String ownerClientLocationCode,
      String applicationStatusCode,
      String applicantTypeCode,
      Long orgUnitNumber,
      String productTypeCode,
      String jurisdictionCode,
      String growthTypeCode,
      String agentContactName,
      String ownerContactName,
      String oicIndicator,
      boolean validationEnabled) {
    return applicationSummaryUpdateRequest(
        applicationNumber,
        applicationDate,
        termDays,
        receivedDate,
        applicationVolume,
        averageLogVolume,
        exemptionReasonCode,
        productLocation,
        exportScheduleId,
        agentClientNumber,
        agentClientLocationCode,
        ownerClientNumber,
        ownerClientLocationCode,
        applicationStatusCode,
        applicantTypeCode,
        orgUnitNumber,
        productTypeCode,
        jurisdictionCode,
        growthTypeCode,
        agentContactName,
        ownerContactName,
        oicIndicator,
        validationEnabled,
        ApplicationDetailsRpcService.ApplicationSummarySaveSource.FULL);
  }

  private ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest applicationSummaryUpdateRequest(
      Long applicationNumber,
      LocalDate applicationDate,
      Long termDays,
      LocalDate receivedDate,
      Double applicationVolume,
      Double averageLogVolume,
      String exemptionReasonCode,
      String productLocation,
      Long exportScheduleId,
      String agentClientNumber,
      String agentClientLocationCode,
      String ownerClientNumber,
      String ownerClientLocationCode,
      String applicationStatusCode,
      String applicantTypeCode,
      Long orgUnitNumber,
      String productTypeCode,
      String jurisdictionCode,
      String growthTypeCode,
      String agentContactName,
      String ownerContactName,
      String oicIndicator,
      boolean validationEnabled,
      ApplicationDetailsRpcService.ApplicationSummarySaveSource saveSource) {
    return new ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest(
        applicationNumber,
        applicationDate,
        termDays,
        receivedDate,
        applicationVolume,
        averageLogVolume,
        exemptionReasonCode,
        productLocation,
        exportScheduleId,
        agentClientNumber,
        agentClientLocationCode,
        ownerClientNumber,
        ownerClientLocationCode,
        applicationStatusCode,
        applicantTypeCode,
        orgUnitNumber,
        productTypeCode,
        jurisdictionCode,
        growthTypeCode,
        agentContactName,
        ownerContactName,
        oicIndicator,
        null,
        null,
        validationEnabled,
        saveSource);
  }

  private ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest withSaveSource(
      ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest request,
      ApplicationDetailsRpcService.ApplicationSummarySaveSource saveSource) {
    return new ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest(
        request.applicationNumber(),
        request.applicationDate(),
        request.termDays(),
        request.receivedDate(),
        request.applicationVolume(),
        request.averageLogVolume(),
        request.exemptionReasonCode(),
        request.productLocation(),
        request.exportScheduleId(),
        request.agentClientNumber(),
        request.agentClientLocationCode(),
        request.ownerClientNumber(),
        request.ownerClientLocationCode(),
        request.applicationStatusCode(),
        request.applicantTypeCode(),
        request.orgUnitNumber(),
        request.productTypeCode(),
        request.jurisdictionCode(),
        request.growthTypeCode(),
        request.agentContactName(),
        request.ownerContactName(),
        request.oicIndicator(),
        request.endUseCode(),
        request.speciesCodes(),
        request.validationEnabled(),
        saveSource);
  }

  private ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest withEndUseSpecies(
      ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest request,
      String endUseCode,
      List<String> speciesCodes) {
    return new ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest(
        request.applicationNumber(),
        request.applicationDate(),
        request.termDays(),
        request.receivedDate(),
        request.applicationVolume(),
        request.averageLogVolume(),
        request.exemptionReasonCode(),
        request.productLocation(),
        request.exportScheduleId(),
        request.agentClientNumber(),
        request.agentClientLocationCode(),
        request.ownerClientNumber(),
        request.ownerClientLocationCode(),
        request.applicationStatusCode(),
        request.applicantTypeCode(),
        request.orgUnitNumber(),
        request.productTypeCode(),
        request.jurisdictionCode(),
        request.growthTypeCode(),
        request.agentContactName(),
        request.ownerContactName(),
        request.oicIndicator(),
        endUseCode,
        speciesCodes,
        request.validationEnabled(),
        request.saveSource());
  }

  private ApplicationDetailsRpcService.CreateApplicationRequest validCreateApplicationRequest(
      Long termDays) {
    return new ApplicationDetailsRpcService.CreateApplicationRequest(
        null,
        LocalDate.of(2026, 3, 1),
        termDays,
        LocalDate.of(2026, 3, 2),
        125.5d,
        2.4d,
        "Camp 1",
        null,
        null,
        null,
        "00011111",
        "02",
        null,
        "U",
        "O",
        11L,
        "H",
        "P",
        "O",
        null,
        "Owner Contact",
        "N",
        "PL",
        List.of("HE"),
        true);
  }

  private ApplicationDetailsRpcService.CreateApplicationRequest withRemark(
      ApplicationDetailsRpcService.CreateApplicationRequest request, String remark) {
    return new ApplicationDetailsRpcService.CreateApplicationRequest(
        request.federalApplicationNumber(),
        request.applicationDate(),
        request.termDays(),
        request.receivedDate(),
        request.applicationVolume(),
        request.averageLogVolume(),
        request.productLocation(),
        request.exportScheduleId(),
        request.agentClientNumber(),
        request.agentClientLocationCode(),
        request.ownerClientNumber(),
        request.ownerClientLocationCode(),
        request.exemptionNumber(),
        request.exemptionReasonCode(),
        request.applicationStatusCode(),
        request.applicantTypeCode(),
        request.orgUnitNumber(),
        request.productTypeCode(),
        request.jurisdictionCode(),
        request.growthTypeCode(),
        request.agentContactName(),
        request.ownerContactName(),
        request.oicIndicator(),
        request.endUseCode(),
        request.speciesCodes(),
        remark,
        request.validationEnabled());
  }

  private ApplicationDetailsRpcService.CreateApplicationRequest withProductFields(
      ApplicationDetailsRpcService.CreateApplicationRequest request,
      String productTypeCode,
      Double averageLogVolume,
      String productLocation,
      String growthTypeCode) {
    return new ApplicationDetailsRpcService.CreateApplicationRequest(
        request.federalApplicationNumber(),
        request.applicationDate(),
        request.termDays(),
        request.receivedDate(),
        request.applicationVolume(),
        averageLogVolume,
        productLocation,
        request.exportScheduleId(),
        request.agentClientNumber(),
        request.agentClientLocationCode(),
        request.ownerClientNumber(),
        request.ownerClientLocationCode(),
        request.exemptionNumber(),
        request.exemptionReasonCode(),
        request.applicationStatusCode(),
        request.applicantTypeCode(),
        request.orgUnitNumber(),
        productTypeCode,
        request.jurisdictionCode(),
        growthTypeCode,
        request.agentContactName(),
        request.ownerContactName(),
        request.oicIndicator(),
        request.endUseCode(),
        request.speciesCodes(),
        request.remarkBody(),
        request.validationEnabled());
  }

  private ApplicationDetailsRpcService.CreateApplicationRequest withApplicationText(
      ApplicationDetailsRpcService.CreateApplicationRequest request,
      String productLocation,
      String agentContactName,
      String ownerContactName,
      String remarkBody) {
    return new ApplicationDetailsRpcService.CreateApplicationRequest(
        request.federalApplicationNumber(),
        request.applicationDate(),
        request.termDays(),
        request.receivedDate(),
        request.applicationVolume(),
        request.averageLogVolume(),
        productLocation,
        request.exportScheduleId(),
        request.agentClientNumber(),
        request.agentClientLocationCode(),
        request.ownerClientNumber(),
        request.ownerClientLocationCode(),
        request.exemptionNumber(),
        request.exemptionReasonCode(),
        request.applicationStatusCode(),
        request.applicantTypeCode(),
        request.orgUnitNumber(),
        request.productTypeCode(),
        request.jurisdictionCode(),
        request.growthTypeCode(),
        agentContactName,
        ownerContactName,
        request.oicIndicator(),
        request.endUseCode(),
        request.speciesCodes(),
        remarkBody,
        request.validationEnabled());
  }

  private ApplicationDetailsRpcService.CreateApplicationRequest withAgentApplicant(
      ApplicationDetailsRpcService.CreateApplicationRequest request) {
    return withAgentApplicant(request, "00022222");
  }

  private ApplicationDetailsRpcService.CreateApplicationRequest withAgentApplicant(
      ApplicationDetailsRpcService.CreateApplicationRequest request, String agentClientNumber) {
    return new ApplicationDetailsRpcService.CreateApplicationRequest(
        request.federalApplicationNumber(),
        request.applicationDate(),
        request.termDays(),
        request.receivedDate(),
        request.applicationVolume(),
        request.averageLogVolume(),
        request.productLocation(),
        request.exportScheduleId(),
        agentClientNumber,
        "01",
        request.ownerClientNumber(),
        request.ownerClientLocationCode(),
        request.exemptionNumber(),
        request.exemptionReasonCode(),
        request.applicationStatusCode(),
        "A",
        request.orgUnitNumber(),
        request.productTypeCode(),
        request.jurisdictionCode(),
        request.growthTypeCode(),
        "Agent Contact",
        request.ownerContactName(),
        request.oicIndicator(),
        request.endUseCode(),
        request.speciesCodes(),
        request.remarkBody(),
        request.validationEnabled());
  }

  private ApplicationDetailsRpcService transactionalService(
      RecordingTransactionManager transactionManager) {
    TransactionInterceptor transactionInterceptor =
        new TransactionInterceptor(
            transactionManager, new AnnotationTransactionAttributeSource());
    ProxyFactory proxyFactory = new ProxyFactory(service);
    proxyFactory.addAdvice(transactionInterceptor);
    return (ApplicationDetailsRpcService) proxyFactory.getProxy();
  }

  private ApplicationDetailsRpcService.PackageMutationRequest validPackageMutationRequest(
      String packageNumber, String newPackageNumber) {
    return packageMutationRequest(packageNumber, newPackageNumber, "Test");
  }

  private ApplicationDetailsRpcService.PackageMutationRequest packageMutationRequest(
      String packageNumber, String newPackageNumber, String comments) {
    return new ApplicationDetailsRpcService.PackageMutationRequest(
        packageNumber,
        newPackageNumber,
        1000456L,
        100.0d,
        10.0d,
        20.0d,
        "A",
        comments,
        "N",
        "O",
        "H",
        null,
        List.of());
  }

  private ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest
      minimalApplicationSummaryUpdateRequest(Long applicationNumber) {
    return new ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest(
        applicationNumber,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        true);
  }

  private ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest productTypeUpdateRequest(
      String productTypeCode, String growthTypeCode) {
    return applicationSummaryUpdateRequest(
        1000456L,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        productTypeCode,
        null,
        growthTypeCode,
        null,
        null,
        null,
        true);
  }

  private ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest oicIndicatorUpdateRequest(
      String oicIndicator, ApplicationDetailsRpcService.ApplicationSummarySaveSource saveSource) {
    return applicationSummaryUpdateRequest(
        1000456L,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        oicIndicator,
        true,
        saveSource);
  }

  private void stubPersistedApplicationEndUse(Long orgUnitNumber, boolean valid) {
    when(repository.findEndUsesByApplicationNumberRequired(1000456L))
        .thenReturn(List.of(new ApplicationDetailsRpcRepository.EndUseRow("HE", "PL")));
    org.mockito.Mockito.lenient()
        .when(repository.findCandidateExcolCodesRequired(1, "HE", "PL", orgUnitNumber))
        .thenReturn(
            valid
                ? List.of(new ApplicationDetailsRpcRepository.ExcolValidationRow("HE/PL"))
                : List.of());
  }

  private static final class RecordingTransactionManager
      extends AbstractPlatformTransactionManager {

    private int commits;
    private int rollbacks;

    @Override
    protected Object doGetTransaction() {
      return new Object();
    }

    @Override
    protected void doBegin(Object transaction, TransactionDefinition definition) {
      // Nothing to enlist for this transaction-boundary test.
    }

    @Override
    protected void doCommit(DefaultTransactionStatus status) {
      commits++;
    }

    @Override
    protected void doRollback(DefaultTransactionStatus status) {
      rollbacks++;
    }
  }

  private void useStoredApplicationInLexisRegion() {
    when(repository.findApplicationUpdateRecord(1000456L))
        .thenReturn(Optional.of(applicationUpdateRecord(1909L)));
  }

  private ApplicationDetailsRpcRepository.ApplicationUpdateRecord applicationUpdateRecord() {
    return applicationUpdateRecord(11L);
  }

  private ApplicationDetailsRpcRepository.ApplicationUpdateRecord applicationUpdateRecord(
      Long orgUnitNumber) {
    return new ApplicationDetailsRpcRepository.ApplicationUpdateRecord(
        1000456L,
        null,
        LocalDate.of(2026, 3, 1),
        30L,
        LocalDate.of(2026, 3, 2),
        100.0d,
        1.5d,
        "Camp 1",
        "idir\\creator",
        Instant.parse("2026-03-01T18:00:00Z"),
        null,
        null,
        99L,
        null,
        null,
        "00011111",
        "00",
        "EX-100",
        "S",
        "NEW",
        "O",
        orgUnitNumber,
        "H",
        "P",
        "O",
        null,
        "Owner Contact",
        "N");
  }

  private ApplicationDetailsRpcRepository.ApplicationUpdateRecord federalApplicationUpdateRecord() {
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord record = applicationUpdateRecord();
    return new ApplicationDetailsRpcRepository.ApplicationUpdateRecord(
        record.applicationNumber(),
        700123L,
        record.applicationDate(),
        record.termDays(),
        record.receivedDate(),
        record.applicationVolume(),
        record.averageLogVolume(),
        record.productLocation(),
        record.entryUserId(),
        record.entryTimestamp(),
        record.updateUserId(),
        record.updateTimestamp(),
        record.exportScheduleId(),
        record.agentClientNumber(),
        record.agentClientLocationCode(),
        record.ownerClientNumber(),
        record.ownerClientLocationCode(),
        record.exemptionNumber(),
        record.exemptionReasonCode(),
        record.applicationStatusCode(),
        record.applicantTypeCode(),
        record.orgUnitNumber(),
        record.productTypeCode(),
        "F",
        record.growthTypeCode(),
        record.agentContactName(),
        record.ownerContactName(),
        record.oicIndicator());
  }

  private ApplicationDetailsRpcRepository.ApplicationUpdateRecord
      applicationUpdateRecordWithProductFields(
          String productTypeCode,
          String growthTypeCode,
          Double averageLogVolume,
          String productLocation) {
    return applicationUpdateRecordWithProductFields(
        applicationUpdateRecord(), productTypeCode, growthTypeCode, averageLogVolume, productLocation);
  }

  private ApplicationDetailsRpcRepository.ApplicationUpdateRecord
      applicationUpdateRecordWithProductFields(
          ApplicationDetailsRpcRepository.ApplicationUpdateRecord record,
          String productTypeCode,
          String growthTypeCode,
          Double averageLogVolume,
          String productLocation) {
    return new ApplicationDetailsRpcRepository.ApplicationUpdateRecord(
        record.applicationNumber(),
        record.federalApplicationNumber(),
        record.applicationDate(),
        record.termDays(),
        record.receivedDate(),
        record.applicationVolume(),
        averageLogVolume,
        productLocation,
        record.entryUserId(),
        record.entryTimestamp(),
        record.updateUserId(),
        record.updateTimestamp(),
        record.exportScheduleId(),
        record.agentClientNumber(),
        record.agentClientLocationCode(),
        record.ownerClientNumber(),
        record.ownerClientLocationCode(),
        record.exemptionNumber(),
        record.exemptionReasonCode(),
        record.applicationStatusCode(),
        record.applicantTypeCode(),
        record.orgUnitNumber(),
        productTypeCode,
        record.jurisdictionCode(),
        growthTypeCode,
        record.agentContactName(),
        record.ownerContactName(),
        record.oicIndicator());
  }

  private ApplicationDetailsRpcRepository.ApplicationUpdateRecord applicationUpdateRecordWithStatus(
      String applicationStatusCode) {
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord record = applicationUpdateRecord();
    return new ApplicationDetailsRpcRepository.ApplicationUpdateRecord(
        record.applicationNumber(),
        record.federalApplicationNumber(),
        record.applicationDate(),
        record.termDays(),
        record.receivedDate(),
        record.applicationVolume(),
        record.averageLogVolume(),
        record.productLocation(),
        record.entryUserId(),
        record.entryTimestamp(),
        record.updateUserId(),
        record.updateTimestamp(),
        record.exportScheduleId(),
        record.agentClientNumber(),
        record.agentClientLocationCode(),
        record.ownerClientNumber(),
        record.ownerClientLocationCode(),
        record.exemptionNumber(),
        record.exemptionReasonCode(),
        applicationStatusCode,
        record.applicantTypeCode(),
        record.orgUnitNumber(),
        record.productTypeCode(),
        record.jurisdictionCode(),
        record.growthTypeCode(),
        record.agentContactName(),
        record.ownerContactName(),
        record.oicIndicator());
  }

  private ApplicationDetailsRpcRepository.ApplicationUpdateRecord
      applicationUpdateRecordWithOicIndicator(String oicIndicator) {
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord record = applicationUpdateRecord();
    return new ApplicationDetailsRpcRepository.ApplicationUpdateRecord(
        record.applicationNumber(),
        record.federalApplicationNumber(),
        record.applicationDate(),
        record.termDays(),
        record.receivedDate(),
        record.applicationVolume(),
        record.averageLogVolume(),
        record.productLocation(),
        record.entryUserId(),
        record.entryTimestamp(),
        record.updateUserId(),
        record.updateTimestamp(),
        record.exportScheduleId(),
        record.agentClientNumber(),
        record.agentClientLocationCode(),
        record.ownerClientNumber(),
        record.ownerClientLocationCode(),
        record.exemptionNumber(),
        record.exemptionReasonCode(),
        record.applicationStatusCode(),
        record.applicantTypeCode(),
        record.orgUnitNumber(),
        record.productTypeCode(),
        record.jurisdictionCode(),
        record.growthTypeCode(),
        record.agentContactName(),
        record.ownerContactName(),
        oicIndicator);
  }

  private ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest agentChangeRequest(
      String ownerClientNumber,
      String ownerClientLocationCode,
      String ownerContactName,
      String applicantTypeCode) {
    return applicationSummaryUpdateRequest(
        1000456L,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        ownerClientNumber,
        ownerClientLocationCode,
        null,
        applicantTypeCode,
        null,
        null,
        null,
        null,
        null,
        ownerContactName,
        null,
        true,
        ApplicationDetailsRpcService.ApplicationSummarySaveSource.OWNER);
  }

  private ApplicationDetailsRpcService.ApplicationSummaryUpdateRequest addAgentChangeRequest(
      String agentContactName) {
    return applicationSummaryUpdateRequest(
        1000456L,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        "00033333",
        "01",
        "00011111",
        "00",
        null,
        "A",
        null,
        null,
        null,
        null,
        agentContactName,
        "",
        null,
        true,
        ApplicationDetailsRpcService.ApplicationSummarySaveSource.OWNER_AGENT);
  }

  private ApplicationDetailsRpcRepository.ApplicationUpdateRecord
      applicationUpdateRecordWithOwnerContactName(
          ApplicationDetailsRpcRepository.ApplicationUpdateRecord record,
          String ownerContactName) {
    return new ApplicationDetailsRpcRepository.ApplicationUpdateRecord(
        record.applicationNumber(),
        record.federalApplicationNumber(),
        record.applicationDate(),
        record.termDays(),
        record.receivedDate(),
        record.applicationVolume(),
        record.averageLogVolume(),
        record.productLocation(),
        record.entryUserId(),
        record.entryTimestamp(),
        record.updateUserId(),
        record.updateTimestamp(),
        record.exportScheduleId(),
        record.agentClientNumber(),
        record.agentClientLocationCode(),
        record.ownerClientNumber(),
        record.ownerClientLocationCode(),
        record.exemptionNumber(),
        record.exemptionReasonCode(),
        record.applicationStatusCode(),
        record.applicantTypeCode(),
        record.orgUnitNumber(),
        record.productTypeCode(),
        record.jurisdictionCode(),
        record.growthTypeCode(),
        record.agentContactName(),
        ownerContactName,
        record.oicIndicator());
  }

  private ApplicationDetailsRpcRepository.ApplicationUpdateRecord
      applicationUpdateRecordWithStatusFrom(
          ApplicationDetailsRpcRepository.ApplicationUpdateRecord record,
          String applicationStatusCode) {
    return new ApplicationDetailsRpcRepository.ApplicationUpdateRecord(
        record.applicationNumber(),
        record.federalApplicationNumber(),
        record.applicationDate(),
        record.termDays(),
        record.receivedDate(),
        record.applicationVolume(),
        record.averageLogVolume(),
        record.productLocation(),
        record.entryUserId(),
        record.entryTimestamp(),
        record.updateUserId(),
        record.updateTimestamp(),
        record.exportScheduleId(),
        record.agentClientNumber(),
        record.agentClientLocationCode(),
        record.ownerClientNumber(),
        record.ownerClientLocationCode(),
        record.exemptionNumber(),
        record.exemptionReasonCode(),
        applicationStatusCode,
        record.applicantTypeCode(),
        record.orgUnitNumber(),
        record.productTypeCode(),
        record.jurisdictionCode(),
        record.growthTypeCode(),
        record.agentContactName(),
        record.ownerContactName(),
        record.oicIndicator());
  }

  private ApplicationDetailsRpcRepository.ApplicationUpdateRecord applicationUpdateRecordWithAgent() {
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord record = applicationUpdateRecord();
    return new ApplicationDetailsRpcRepository.ApplicationUpdateRecord(
        record.applicationNumber(),
        record.federalApplicationNumber(),
        record.applicationDate(),
        record.termDays(),
        record.receivedDate(),
        record.applicationVolume(),
        record.averageLogVolume(),
        record.productLocation(),
        record.entryUserId(),
        record.entryTimestamp(),
        record.updateUserId(),
        record.updateTimestamp(),
        record.exportScheduleId(),
        "00033333",
        "01",
        record.ownerClientNumber(),
        record.ownerClientLocationCode(),
        record.exemptionNumber(),
        record.exemptionReasonCode(),
        record.applicationStatusCode(),
        "A",
        record.orgUnitNumber(),
        record.productTypeCode(),
        record.jurisdictionCode(),
        record.growthTypeCode(),
        "Agent Contact",
        record.ownerContactName(),
        record.oicIndicator());
  }

  private ApplicationDetailsRpcRepository.ApplicationUpdateRecord applicationUpdateRecordWithStoredText(
      String productLocation, String agentContactName, String ownerContactName) {
    ApplicationDetailsRpcRepository.ApplicationUpdateRecord record =
        applicationUpdateRecordWithAgent();
    return new ApplicationDetailsRpcRepository.ApplicationUpdateRecord(
        record.applicationNumber(),
        record.federalApplicationNumber(),
        record.applicationDate(),
        record.termDays(),
        record.receivedDate(),
        record.applicationVolume(),
        record.averageLogVolume(),
        productLocation,
        record.entryUserId(),
        record.entryTimestamp(),
        record.updateUserId(),
        record.updateTimestamp(),
        record.exportScheduleId(),
        record.agentClientNumber(),
        record.agentClientLocationCode(),
        record.ownerClientNumber(),
        record.ownerClientLocationCode(),
        record.exemptionNumber(),
        record.exemptionReasonCode(),
        record.applicationStatusCode(),
        record.applicantTypeCode(),
        record.orgUnitNumber(),
        record.productTypeCode(),
        record.jurisdictionCode(),
        record.growthTypeCode(),
        agentContactName,
        ownerContactName,
        record.oicIndicator());
  }

  private ApplicationDetailsRpcRepository.ApplicationUpdateRecord applicationUpdateRecordWithOwner(
      ApplicationDetailsRpcRepository.ApplicationUpdateRecord record,
      String ownerClientNumber,
      String ownerClientLocationCode,
      String updateUserId) {
    return new ApplicationDetailsRpcRepository.ApplicationUpdateRecord(
        record.applicationNumber(),
        record.federalApplicationNumber(),
        record.applicationDate(),
        record.termDays(),
        record.receivedDate(),
        record.applicationVolume(),
        record.averageLogVolume(),
        record.productLocation(),
        record.entryUserId(),
        record.entryTimestamp(),
        updateUserId,
        Instant.parse("2026-07-10T18:00:00Z"),
        record.exportScheduleId(),
        record.agentClientNumber(),
        record.agentClientLocationCode(),
        ownerClientNumber,
        ownerClientLocationCode,
        record.exemptionNumber(),
        record.exemptionReasonCode(),
        record.applicationStatusCode(),
        record.applicantTypeCode(),
        record.orgUnitNumber(),
        record.productTypeCode(),
        record.jurisdictionCode(),
        record.growthTypeCode(),
        record.agentContactName(),
        record.ownerContactName(),
        record.oicIndicator());
  }

  private ApplicationDetailsRpcRepository.PackageDetailsRow packageDetailsRow(
      String packageNumber, double packageVolume) {
    return new ApplicationDetailsRpcRepository.PackageDetailsRow(
        packageNumber, packageVolume, 0.0d, 0.0d, "ACT", null, "N", "S", "H");
  }

  private ApplicationDetailsRpcService.CreateApplicationRequest importApplicationRequest(
      String jurisdictionCode) {
    return importApplicationRequest(jurisdictionCode, 11L);
  }

  private ApplicationDetailsRpcService.CreateApplicationRequest importApplicationRequest(
      String jurisdictionCode, Long orgUnitNumber) {
    return new ApplicationDetailsRpcService.CreateApplicationRequest(
        "F".equals(jurisdictionCode) ? 700123L : null,
        LocalDate.of(2026, 3, 1),
        30L,
        LocalDate.of(2026, 3, 2),
        10.0d,
        1.0d,
        "Camp 1",
        null,
        null,
        null,
        "00011111",
        "00",
        null,
        "S",
        "O",
        orgUnitNumber,
        "H",
        jurisdictionCode,
        "S",
        null,
        "Owner Contact",
        "N",
        "PL",
        List.of("HE"),
        true);
  }

  private ApplicationDetailsRpcService.CreateApplicationRequest
      standingFederalImportApplicationRequest() {
    return new ApplicationDetailsRpcService.CreateApplicationRequest(
        700123L,
        LocalDate.of(2026, 3, 1),
        30L,
        LocalDate.of(2026, 3, 2),
        10.0d,
        0.0d,
        "Camp 1",
        null,
        null,
        null,
        "00011111",
        "00",
        null,
        "S",
        "O",
        11L,
        "S",
        "F",
        "S",
        null,
        "Owner Contact",
        "N",
        "PL",
        List.of("HE"),
        true);
  }

  private ApplicationDetailsRpcService.PackageMutationRequest importPackageRequest() {
    return new ApplicationDetailsRpcService.PackageMutationRequest(
        "PKG-903",
        null,
        null,
        10.0d,
        99.0d,
        99.9d,
        "ACT",
        "",
        "N",
        "S",
        "H",
        "PL",
        List.of("HE"));
  }

  private ApplicationDetailsRpcRepository.TimberMarkRow validTimberMarkRow() {
    return new ApplicationDetailsRpcRepository.TimberMarkRow("TM001", "ACT", "FF-1", "A01");
  }

  private ApplicationDetailsRpcRepository.ApplicationScaleDetailRow scaleDetailsRow(
      String scaleDetailId,
      String packageNumber,
      long pieces,
      double volume,
      String exportPermitDetailNumber) {
    return new ApplicationDetailsRpcRepository.ApplicationScaleDetailRow(
        scaleDetailId,
        "TM001",
        "FI",
        "1",
        volume,
        pieces,
        1000456L,
        exportPermitDetailNumber,
        packageNumber,
        "");
  }
}
