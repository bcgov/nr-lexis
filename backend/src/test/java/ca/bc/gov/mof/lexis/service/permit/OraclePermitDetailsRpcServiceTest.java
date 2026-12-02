package ca.bc.gov.mof.lexis.service.permit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import ca.bc.gov.mof.lexis.dto.application.LexisPackageLookupDto;
import ca.bc.gov.mof.lexis.dto.application.ApplicationAccessContextDto;
import ca.bc.gov.mof.lexis.dto.exemption.ExemptionDetailDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitAllScaleFeesRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitApplicationListRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitApplicationTotalsRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitApprovedExemptionVolumeRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitAvailableApplicationItemRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitAvailableApplicationListRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitCountryListRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitCoreTabsRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitDocumentItemRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitExemptionVolumeRemainingRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitGbmsInvoiceHistoryItemRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitHasApplicationsRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitMutationRequestDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitMutationRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitPackageDetailsRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitPackageInfoRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitPackageListRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitPackageVolumeSumRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitPersistenceRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitScaleFeesRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitScalesForPackageRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitSummaryRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitTotalFeesRpcResponseDto;
import ca.bc.gov.mof.lexis.repository.exemption.ExemptionDetailsRpcRepository;
import ca.bc.gov.mof.lexis.repository.permit.PermitInvoiceRepository;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.ApplicationInfoRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.BoicScaleMutationRecord;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.BoicTimberMarkRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.CountryCodeRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.DocumentRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.EndUsePairRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.GbmsInvoiceHistoryRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PackageDetailsRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PackageCandidateRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PackageInfoRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitPackageApplicationRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitFeeOverrideRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitFeeScaleRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitMutationRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitDocumentContextRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitCorePackageContextRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitCorePackageRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitCoreScaleRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitPolicyContextRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitScaleDetailRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.ScaleMutationRecord;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.ScaleFeeKeyRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.ScaleMutationRow;
import ca.bc.gov.mof.lexis.repository.review.ApplicationReviewRepository;
import ca.bc.gov.mof.lexis.service.application.ApplicationDetailsRpcService;
import ca.bc.gov.mof.lexis.service.application.ApplicationNotificationRecipientResolver;
import ca.bc.gov.mof.lexis.service.application.LexisApplicationService;
import ca.bc.gov.mof.lexis.service.client.ClientLookupService;
import ca.bc.gov.mof.lexis.service.client.ClientLookupService.ClientData;
import ca.bc.gov.mof.lexis.service.exemption.ExemptionService;
import ca.bc.gov.mof.lexis.service.mail.RegionalMailRoute;
import ca.bc.gov.mof.lexis.service.permit.PermitInvoiceOrchestrationService.GbmsInvoiceLine;
import ca.bc.gov.mof.lexis.service.permit.PermitInvoiceOrchestrationService.GbmsInvoiceSnapshot;
import ca.bc.gov.mof.lexis.service.permit.PermitInvoiceOrchestrationService.InternalInvoiceSnapshot;
import ca.bc.gov.mof.lexis.service.permit.PermitInvoiceOrchestrationService.Transition;
import ca.bc.gov.mof.lexis.util.LexisBusinessTime;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Test | OraclePermitDetailsRpcService")
class OraclePermitDetailsRpcServiceTest {

  private static final LocalDate FEE_MASK_EFFECTIVE_DATE = LocalDate.of(2024, 6, 27);
  private static final String INVOICE_DETAILS_LOCKED_MESSAGE =
      "Invoice-related permit details cannot be changed after permit invoicing. Restore their saved values, or save the permit as Active first.";

  @Mock private PermitRpcRepository repository;
  @Mock private LexisApplicationService applicationService;
  @Mock private ExemptionService exemptionService;
  @Mock private ExemptionDetailsRpcRepository exemptionDetailsRpcRepository;
  @Mock private ApplicationReviewRepository applicationReviewRepository;
  @Mock private ClientLookupService clientLookupService;
  @Mock private ApplicationNotificationRecipientResolver notificationRecipientResolver;
  @Mock private PermitNotificationEmailService permitEmailService;
  @Mock private ApplicationDetailsRpcService applicationDetailsRpcService;
  @Mock
  private ObjectProvider<PermitInvoiceOrchestrationService>
      permitInvoiceOrchestrationServiceProvider;
  @Mock private PermitInvoiceOrchestrationService permitInvoiceOrchestrationService;

  @InjectMocks private OraclePermitDetailsRpcService service;
  private Logger permitLogger;
  private Level originalPermitLogLevel;
  private ListAppender<ILoggingEvent> permitAppender;

  @BeforeEach
  void permitValidationDependenciesAreAvailable() {
    permitLogger = (Logger) LoggerFactory.getLogger(OraclePermitDetailsRpcService.class);
    originalPermitLogLevel = permitLogger.getLevel();
    permitLogger.setLevel(Level.WARN);
    permitAppender = new ListAppender<>();
    permitAppender.start();
    permitLogger.addAppender(permitAppender);
    lenient().when(repository.isPermitStatusCodeValidRequired(any())).thenReturn(true);
    lenient().when(repository.isCountryCodeValidRequired(any())).thenReturn(true);
    lenient().when(repository.isPortCodeValidRequired(any())).thenReturn(true);
    lenient().when(repository.isScaleMethodCodeValidRequired(any())).thenReturn(true);
    lenient().when(repository.isTransportTypeCodeValidRequired(any())).thenReturn(true);
    lenient().when(repository.hasApplicationForPermitCompletionRequired(anyLong())).thenReturn(true);
    lenient()
        .when(repository.hasPackageForPermitCompletionRequired(anyLong(), anyBoolean()))
        .thenReturn(true);
    lenient().when(repository.hasScaleForPermitCompletionRequired(anyLong())).thenReturn(true);
    lenient().when(repository.isPermitMu44Required(anyLong())).thenReturn(false);
    lenient()
        .when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000456L));
    lenient()
        .when(repository.findApplicationStatusCodeByNumber(1000456L))
        .thenReturn(Optional.of("EXE"));
    lenient()
        .when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000456L,
                    "EX-700",
                    1835L,
                    "00070001",
                    "01",
                    "00070002",
                    "02",
                    "T",
                    "S")));
    lenient()
        .when(repository.findGrowthTypeDescription("S"))
        .thenReturn(Optional.of("Standing"));
    lenient()
        .when(repository.findProductTypeDescription("T"))
        .thenReturn(Optional.of("Unmanufactured Timber"));
    lenient()
        .when(clientLookupService.getClientDataRequired(any(), any()))
        .thenReturn(
            Optional.of(
                new ClientData(
                    "00077881", "Client", null, null, null, null, null, null, null, null, null)));
    lenient()
        .when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                scale(
                    "CURRENT-1",
                    "TM-CURRENT",
                    "HE",
                    "A",
                    100.0d,
                    42L,
                    "7000123",
                    "PKG-CURRENT")));
  }

  @AfterEach
  void detachPermitAppender() {
    permitLogger.detachAppender(permitAppender);
    permitAppender.stop();
    permitLogger.setLevel(originalPermitLogLevel);
  }

  @Test
  void requestEmailShouldRequireAnActivePermitWithApplicationPackageAndScale() {
    PermitMutationRow permit = permitMutationRow();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L));
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(scale("101", "TM1", "HEM", "J", 7.6d, 11L, "7000123", "PKG-903")));
    when(permitEmailService.sendRequest(7000123L, 1835L, null)).thenReturn(true);

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendRequestPermitEmail(7000123L, null, "idir\\submitter");

    assertThat(response.success()).isTrue();
    assertThat(response.message())
        .isEqualTo(
            "Your email request for Permit Number 7000123 has been sent to the Regional office for review. You will be notified when the Permit to Transport Unmanufactured Timber from BC has been issued.");
    assertThat(response.permitRequestDate()).isNull();
    verify(permitEmailService).sendRequest(7000123L, 1835L, null);
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void requestEmailShouldNotReturnTheStoredDateForABlanketOicPermitThatAlreadyHasOne() {
    PermitMutationRow permit = blanketOicPermitMutationRow(LocalDate.of(2026, 3, 15));
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    stubOicApplicationBinding("EX-700");
    when(repository.findPackageNumbersByOicPermitNumber(7000123L))
        .thenReturn(List.of("BOIC-1"));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(scale("101", "TM1", "HEM", "J", 7.6d, 11L, "7000123", "BOIC-1")));
    when(permitEmailService.sendRequest(7000123L, 1835L, null)).thenReturn(true);

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendRequestPermitEmail(7000123L, null, "idir\\submitter");

    assertThat(response.success()).isTrue();
    assertThat(response.permitRequestDate()).isNull();
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void requestEmailShouldAskForTheRegionalOfficeToBeNotifiedWhenNoAddressIsFound() {
    PermitMutationRow permit = permitMutationRow();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L));
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(scale("101", "TM1", "HEM", "J", 7.6d, 11L, "7000123", "PKG-903")));
    when(permitEmailService.sendRequest(7000123L, 1835L, null)).thenReturn(false);
    when(permitEmailService.requestRecipients(1835L)).thenReturn(List.of());

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendRequestPermitEmail(7000123L, null, "idir\\submitter");

    assertThat(response.success()).isFalse();
    assertThat(response.message())
        .isEqualTo(
            "Your email request for Permit Number 7000123 has NOT been sent to the Regional office for review. Regional Office Email address not found. Warning: Regional Office must be otherwise notified.");
    assertThat(response.permitRequestDate()).isNull();
  }

  @Test
  void requestEmailShouldAskForTheRegionalOfficeToBeNotifiedWhenTheEmailIsNotSent() {
    PermitMutationRow permit = permitMutationRow();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L));
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(scale("101", "TM1", "HEM", "J", 7.6d, 11L, "7000123", "PKG-903")));
    when(permitEmailService.sendRequest(7000123L, 1835L, null)).thenReturn(false);
    when(permitEmailService.requestRecipients(1835L)).thenReturn(List.of("region@example.test"));

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendRequestPermitEmail(7000123L, null, "idir\\submitter");

    assertThat(response.success()).isFalse();
    assertThat(response.message())
        .isEqualTo("Email was not sent. Warning: Regional Office must be otherwise notified.");
  }

  @Test
  void requestEmailDefaultsShouldListTheRegionalOfficeAndPreferTheAgentEmail() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(permitEmailService.requestRecipients(1835L)).thenReturn(List.of("region@example.test"));
    when(notificationRecipientResolver.resolveClientLocation("00077880", "01"))
        .thenReturn(Optional.of("agent@example.test"));

    PermitDetailsRpcService.PermitRequestEmailDefaults result =
        service.getRequestPermitEmailDefaults(7000123L);

    assertThat(result.regionalEmailAddress()).isEqualTo("region@example.test");
    assertThat(result.copyToEmailAddress()).isEqualTo("agent@example.test");
    verify(permitEmailService, never()).sendRequest(anyLong(), any(), any());
  }

  @Test
  void requestEmailDefaultsShouldUseTheOwnerEmailWhenTheAgentHasNone() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(permitEmailService.requestRecipients(1835L)).thenReturn(List.of());
    when(notificationRecipientResolver.resolveClientLocation("00077880", "01"))
        .thenReturn(Optional.empty());
    when(notificationRecipientResolver.resolveClientLocation("00077881", "01"))
        .thenReturn(Optional.of("owner@example.test"));

    PermitDetailsRpcService.PermitRequestEmailDefaults result =
        service.getRequestPermitEmailDefaults(7000123L);

    assertThat(result.regionalEmailAddress()).isEmpty();
    assertThat(result.copyToEmailAddress()).isEqualTo("owner@example.test");
  }

  @Test
  void requestEmailShouldRecordTheFirstBlanketOicRequestDate() {
    PermitMutationRow permit = blanketOicPermitMutationRow(null);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    stubOicApplicationBinding("EX-700");
    when(repository.findPackageNumbersByOicPermitNumber(7000123L))
        .thenReturn(List.of("BOIC-1"));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(scale("101", "TM1", "HEM", "J", 7.6d, 11L, "7000123", "BOIC-1")));
    when(permitEmailService.sendRequest(7000123L, 1835L, "copy@example.test")).thenReturn(true);
    when(repository.updatePermitDetail(any(PermitMutationRow.class), eq("idir\\submitter"), eq(null)))
        .thenReturn(true);

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendRequestPermitEmail(
            7000123L, "Applicant <copy@example.test>", "idir\\submitter");

    String today = LexisBusinessTime.today().toString();
    assertThat(response.success()).isTrue();
    assertThat(response.permitRequestDate()).isEqualTo(today);
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(permitCaptor.capture(), eq("idir\\submitter"), eq(null));
    assertThat(permitCaptor.getValue().applicationDate()).isEqualTo(LexisBusinessTime.today());
    assertThat(permitCaptor.getValue().receivedDate()).isEqualTo(LexisBusinessTime.today());
    verify(permitEmailService).sendRequest(7000123L, 1835L, "copy@example.test");
  }

  @Test
  void requestEmailShouldFailClosedWhenNoPackageIsAttached() {
    PermitMutationRow permit = permitMutationRow();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L));
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L)).thenReturn(List.of());
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendRequestPermitEmail(7000123L, null, "idir\\submitter");

    assertThat(response.success()).isFalse();
    assertThat(response.message()).contains("not ready for review");
    verify(permitEmailService, never()).sendRequest(anyLong(), any(), any());
  }

  @Test
  void requestEmailShouldRejectAMalformedOptionalRecipientBeforePublishing() {
    PermitMutationRow permit = permitMutationRow();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L));
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(scale("101", "TM1", "HEM", "J", 7.6d, 11L, "7000123", "PKG-903")));

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendRequestPermitEmail(7000123L, "not-an-email", "idir\\submitter");

    assertThat(response.success()).isFalse();
    assertThat(response.message()).contains("one valid email address");
    verify(permitEmailService, never()).sendRequest(anyLong(), any(), any());
  }

  @Test
  void approvalEmailDefaultShouldResolveTheRecordedOwnerWithoutPublishing() {
    PermitMutationRow permit = permitMutationRow("COM");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));
    when(notificationRecipientResolver.resolveClientLocation("00077881", "01"))
        .thenReturn(Optional.of("owner@example.test"));

    Optional<String> result = service.getApprovalPermitEmailDefault(7000123L);

    assertThat(result).contains("owner@example.test");
    verify(notificationRecipientResolver, never()).resolveClientLocation(eq("00077880"), any());
    verifyNoInteractions(permitEmailService);
  }

  @Test
  void approvalEmailDefaultShouldBeEmptyWhenTheOwnerHasNoLocation() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(permitMutationRowWithClients("00077881", null, "00077880", "01", "COM")));

    Optional<String> result = service.getApprovalPermitEmailDefault(7000123L);

    assertThat(result).isEmpty();
    verifyNoInteractions(notificationRecipientResolver, permitEmailService);
  }

  @Test
  void approvalEmailDefaultShouldReturnEmptyWhenPermitDoesNotExist() {
    when(repository.findPermitMutationByPermitNumber(7000123L)).thenReturn(Optional.empty());

    Optional<String> result = service.getApprovalPermitEmailDefault(7000123L);

    assertThat(result).isEmpty();
    verifyNoInteractions(notificationRecipientResolver, permitEmailService);
  }

  @Test
  void approvalEmailDefaultShouldPropagateRecipientLookupFailure() {
    DataAccessResourceFailureException failure =
        new DataAccessResourceFailureException("client lookup unavailable");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    when(notificationRecipientResolver.resolveClientLocation("00077881", "01"))
        .thenThrow(failure);

    assertThatThrownBy(() -> service.getApprovalPermitEmailDefault(7000123L))
        .isSameAs(failure);
    verifyNoInteractions(permitEmailService);
  }

  @Test
  void approvalEmailShouldHonorAValidRequestedRecipient() {
    PermitMutationRow permit = permitMutationRow("COM");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(permitEmailService.sendApproval(
            7000123L,
            "COM",
            List.of("PKG-903"),
            "edited@example.test",
            RegionalMailRoute.RCO))
        .thenReturn(true);

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendApprovalPermitEmail(
            7000123L, " Applicant <edited@example.test> ");

    assertThat(response.success()).isTrue();
    verify(permitEmailService)
        .sendApproval(
            7000123L,
            "COM",
            List.of("PKG-903"),
            "edited@example.test",
            RegionalMailRoute.RCO);
    verifyNoInteractions(notificationRecipientResolver);
  }

  @Test
  void approvalEmailShouldRefusePaymentPendingPermits() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("PPD")));

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendApprovalPermitEmail(7000123L, "agent@example.test");

    assertThat(response.success()).isFalse();
    assertThat(response.message())
        .isEqualTo("Permit approval email is only available for completed permits.");
    verifyNoInteractions(permitEmailService);
  }

  @Test
  void approvalEmailShouldUseTheRecordedOwnerWhenRequestedRecipientIsBlank() {
    PermitMutationRow permit = permitMutationRow("COM");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));
    when(notificationRecipientResolver.resolveClientLocation("00077881", "01"))
        .thenReturn(Optional.of("owner@example.test"));
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L)).thenReturn(List.of());
    when(permitEmailService.sendApproval(
            7000123L, "COM", List.of(), "owner@example.test", RegionalMailRoute.RCO))
        .thenReturn(true);

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendApprovalPermitEmail(7000123L, " ");

    assertThat(response.success()).isTrue();
    verify(permitEmailService)
        .sendApproval(7000123L, "COM", List.of(), "owner@example.test", RegionalMailRoute.RCO);
    verify(notificationRecipientResolver, never())
        .resolveClientLocation(eq("00077880"), eq("01"));
  }

  @Test
  void approvalEmailShouldUseTheRecordedOwnerForBlanketOic() {
    PermitMutationRow permit =
        withAggregateRelationships(permitMutationRow("COM"), "EX-700", 111L);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));
    lenient().when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(notificationRecipientResolver.resolveClientLocation("00077881", "01"))
        .thenReturn(Optional.of("owner@example.test"));
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L)).thenReturn(List.of());
    when(permitEmailService.sendApproval(
            7000123L, "COM", List.of(), "owner@example.test", RegionalMailRoute.RCO))
        .thenReturn(true);

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendApprovalPermitEmail(7000123L, " ");

    assertThat(response.success()).isTrue();
    verify(permitEmailService)
        .sendApproval(7000123L, "COM", List.of(), "owner@example.test", RegionalMailRoute.RCO);
    verify(notificationRecipientResolver, never())
        .resolveClientLocation(eq("00077880"), eq("01"));
  }

  @Test
  void approvalEmailShouldRejectAMalformedRequestedRecipient() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendApprovalPermitEmail(7000123L, "not-an-email");

    assertThat(response.success()).isFalse();
    assertThat(response.message()).contains("one valid email address");
    verifyNoInteractions(notificationRecipientResolver, permitEmailService);
    verify(repository, never()).findPackageNumbersByPermitNumberRequired(anyLong());
  }

  @Test
  void approvalEmailShouldRejectAnActivePermitWithoutResolvingOrPublishing() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendApprovalPermitEmail(7000123L, "attacker@example.test");

    assertThat(response.success()).isFalse();
    assertThat(response.message()).contains("only available for completed permits");
    verifyNoInteractions(notificationRecipientResolver, permitEmailService);
    verify(repository, never()).findPackageNumbersByPermitNumberRequired(anyLong());
  }

  @Test
  void approvalEmailShouldNotFallBackToTheAgentWhenTheOwnerHasNoLocation() {
    PermitMutationRow permit =
        permitMutationRowWithClients("00077881", null, "00077880", "01", "COM");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendApprovalPermitEmail(7000123L, " ");

    assertThat(response.success()).isFalse();
    assertThat(response.message())
        .isEqualTo("No valid email address is available for the permit applicant.");
    verifyNoInteractions(notificationRecipientResolver, permitEmailService);
  }

  @Test
  void approvalEmailShouldPublishNothingWhenTheAuthoritativeEmailIsInvalid() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    when(notificationRecipientResolver.resolveClientLocation("00077881", "01"))
        .thenReturn(Optional.empty());

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendApprovalPermitEmail(7000123L, " ");

    assertThat(response.success()).isFalse();
    verify(permitEmailService, never()).sendApproval(any(), any(), any(), any(), any());
  }

  @Test
  void approvalEmailShouldPropagateLookupOutagesWithoutPublishing() {
    DataAccessResourceFailureException failure =
        new DataAccessResourceFailureException("client lookup unavailable");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    when(notificationRecipientResolver.resolveClientLocation("00077881", "01"))
        .thenThrow(failure);

    assertThatThrownBy(
            () -> service.sendApprovalPermitEmail(7000123L, " "))
        .isSameAs(failure);
    verify(permitEmailService, never()).sendApproval(any(), any(), any(), any(), any());
  }

  @Test
  void approvalEmailShouldPropagatePackageLookupOutagesWithoutPublishing() {
    DataAccessResourceFailureException failure =
        new DataAccessResourceFailureException("package lookup unavailable");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    when(notificationRecipientResolver.resolveClientLocation("00077881", "01"))
        .thenReturn(Optional.of("owner@example.test"));
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L)).thenThrow(failure);

    assertThatThrownBy(
            () -> service.sendApprovalPermitEmail(7000123L, " "))
        .isSameAs(failure);
    verify(permitEmailService, never()).sendApproval(any(), any(), any(), any(), any());
  }

  @ParameterizedTest
  @CsvSource({"A,RCO", "7,RNI"})
  void approvalEmailShouldApplyTheLegacySkeenaGradeRoute(
      String gradeCode, RegionalMailRoute expectedRoute) {
    PermitMutationRow permit = permitMutationRow(7000123L, "COM", 1908L);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(scale("101", "TM1", "HEM", gradeCode, 7.6d, 11L, "7000123", "PKG-903")));
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(permitEmailService.sendApproval(
            7000123L,
            "COM",
            List.of("PKG-903"),
            "edited@example.test",
            expectedRoute))
        .thenReturn(true);

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendApprovalPermitEmail(7000123L, "edited@example.test");

    assertThat(response.success()).isTrue();
    verify(permitEmailService)
        .sendApproval(
            7000123L,
            "COM",
            List.of("PKG-903"),
            "edited@example.test",
            expectedRoute);
  }

  @Test
  void approvalEmailShouldNotQueueWhenSkeenaGradesDoNotDetermineARoute() {
    PermitMutationRow permit = permitMutationRow(7000123L, "COM", 1908L);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(scale("101", "TM1", "HEM", "Z", 7.6d, 11L, "7000123", "PKG-903")));

    PermitDetailsRpcService.PermitEmailResult response =
        service.sendApprovalPermitEmail(7000123L, "edited@example.test");

    assertThat(response.success()).isFalse();
    assertThat(response.message()).contains("could not be sent");
    assertThat(permitAppender.list)
        .filteredOn(
            event ->
                event
                    .getFormattedMessage()
                    .contains("event=lexis_permit_approval_email operation=prepare outcome=not_queued"))
        .extracting(ILoggingEvent::getLevel)
        .containsOnly(Level.WARN);
    verify(permitEmailService, never()).sendApproval(any(), any(), any(), any(), any());
    verify(repository, never()).findPackageNumbersByPermitNumberRequired(7000123L);
  }

  @Test
  void editContextShouldExposePersistedFeeOverride() {
    when(repository.findPermitFeeOverrideByPermitNumber(7000123L))
        .thenReturn(Optional.of(new PermitFeeOverrideRow(45.25d, "Reviewed calculation", 1909L)));

    PermitDetailsRpcService.PermitEditContext response = service.getEditContext(7000123L);

    assertThat(response.overrideEnabled()).isTrue();
    assertThat(response.overrideFee()).isEqualTo("45.25");
    assertThat(response.overrideComment()).isEqualTo("Reviewed calculation");
    assertThat(response.interior()).isFalse();
    verify(repository).findPermitFeeOverrideByPermitNumber(7000123L);
    verify(repository, never()).findPermitMutationByPermitNumber(7000123L);
  }

  @ParameterizedTest
  @CsvSource({
      "1903, false, true",
      "1907, false, true",
      "1908, false, true",
      "1908, true, false",
      "1909, false, false",
      "1910, false, false"
  })
  void editContextShouldMarkInteriorPermits(long orgUnitNo, boolean mu44, boolean interior) {
    when(repository.findPermitFeeOverrideByPermitNumber(7000123L))
        .thenReturn(Optional.of(new PermitFeeOverrideRow(null, null, orgUnitNo)));
    lenient().when(repository.isPermitMu44Required(7000123L)).thenReturn(mu44);

    assertThat(service.getEditContext(7000123L).interior()).isEqualTo(interior);
  }

  @Test
  void permitSummaryShouldAggregateVolumeAndSelectedPackageRows() {
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                scale("101", "TM1", "HEM", "J", 10.25d, 12L, "7000123", "PKG-903"),
                scale("102", "TM2", "FIR", "K", 5.50d, 8L, "7000123", "PKG-999")));
    when(applicationService.findPackageByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(new LexisPackageLookupDto("PKG-903", 1000456L, 10.25d, "S")));
    when(repository.findGrowthTypeDescription("S")).thenReturn(Optional.of("Standing"));
    when(repository.findAverageMarketValueByScaleId("101"))
        .thenReturn(Optional.of(BigDecimal.valueOf(125.0d)));

    PermitSummaryRpcResponseDto response =
        service.getPermitSummary(7000123L, "US", "2026-03-15", "PKG-903", true);

    assertThat(response.volume()).isEqualTo("15.75");
    assertThat(response.pieces()).isEqualTo(20L);
    assertThat(response.totalFees()).isEqualTo("$15.75");
    assertThat(response.totalFeeForPackage()).isEqualTo("$10.25");
    assertThat(response.growthType()).isEqualTo("Standing");
    assertThat(response.scaleList()).hasSize(1);
    assertThat(response.scaleList().get(0).timbermark()).isEqualTo("TM1");
    assertThat(response.scaleList().get(0).species()).isEqualTo("HEM");
    assertThat(response.scaleList().get(0).grade()).isEqualTo("J");
    assertThat(response.scaleList().get(0).fee()).isEqualTo("$10.25");
    assertThat(response.scaleList().get(0).permit()).isEqualTo("7000123");
  }

  @Test
  void permitSummaryShouldApplyFixedExemptionRateWhenPolicyContextRequiresIt() {
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                scale("101", "TM1", "HEM", "J", 10.25d, 12L, "7000123", "PKG-903"),
                scale("102", "TM2", "FIR", "K", 5.50d, 8L, "7000123", "PKG-999")));
    when(repository.findPermitPolicyContextByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                new PermitPolicyContextRow(
                    7000123L, 1835L, LocalDate.of(2026, 1, 15), "EX-700", "US", 0.0d)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findFixedExemptionRate("EX-700")).thenReturn(Optional.of(BigDecimal.valueOf(2.5d)));
    when(repository.findFeePolicyPercentIncrease(LocalDate.of(2026, 1, 15), 1835L))
        .thenReturn(BigDecimal.ZERO);
    when(applicationService.findPackageByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(new LexisPackageLookupDto("PKG-903", 1000456L, 10.25d, "S")));
    when(repository.findGrowthTypeDescription("S")).thenReturn(Optional.of("Standing"));
    when(repository.findAverageMarketValueByScaleId("101"))
        .thenReturn(Optional.of(BigDecimal.valueOf(125.0d)));

    PermitSummaryRpcResponseDto response =
        service.getPermitSummary(7000123L, "US", "2026-01-15", "PKG-903", true);

    assertThat(response.totalFees()).isEqualTo("$39.38");
    assertThat(response.totalFeeForPackage()).isEqualTo("$25.63");
    assertThat(response.scaleList()).hasSize(1);
    assertThat(response.scaleList().get(0).fee()).isEqualTo("$25.63");
  }

  @Test
  void totalFeesShouldHaveNoAmountForCanadaAfterCutoverDate() {
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(scale("101", "TM1", "HEM", "J", 12.40d, 5L, "7000123", "PKG-903")));

    PermitTotalFeesRpcResponseDto response =
        service.getTotalFeesForPermit(7000123L, "CA", "2024-06-27");

    assertThat(response.totalFees()).isNull();
  }

  @Test
  void permitSummaryShouldHaveNoFeeAmountsForCanadaAfterCutoverDate() {
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(scale("101", "TM1", "HEM", "J", 12.40d, 5L, "7000123", "PKG-903")));
    when(applicationService.findPackageByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(new LexisPackageLookupDto("PKG-903", 1000456L, 12.40d, "S")));
    when(repository.findGrowthTypeDescription("S")).thenReturn(Optional.of("Standing"));
    when(repository.findAverageMarketValueByScaleId("101"))
        .thenReturn(Optional.of(BigDecimal.valueOf(125.0d)));

    PermitSummaryRpcResponseDto response =
        service.getPermitSummary(7000123L, "CA", "2024-06-27", "PKG-903", true);

    assertThat(response.totalFees()).isNull();
    assertThat(response.totalFeeForPackage()).isNull();
  }

  @Test
  void scaleFeesShouldUseDescriptionsAndFeeFormatting() {
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(List.of(scale("101", "TM1", "HEM", "J", 7.60d, 11L, "7000123", "PKG-903")));
    when(repository.findSpeciesDescription("HEM")).thenReturn(Optional.of("Hemlock"));
    when(applicationService.findPackageByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(new LexisPackageLookupDto("PKG-903", 1000456L, 7.60d, "S")));
    when(repository.findGrowthTypeDescription("S")).thenReturn(Optional.of("Standing"));
    when(repository.findAverageMarketValueByScaleId("101"))
        .thenReturn(Optional.of(BigDecimal.valueOf(125.0d)));

    PermitScaleFeesRpcResponseDto response =
        service.getScaleFeesForPackage("PKG-903", 7000123L, true);

    assertThat(response.totalFeeForPackage()).isEqualTo("$7.60");
    assertThat(response.growthType()).isEqualTo("Standing");
    assertThat(response.scaleList()).hasSize(1);
    assertThat(response.scaleList().get(0).species()).isEqualTo("Hemlock");
    assertThat(response.scaleList().get(0).grade()).isEqualTo("J");
    assertThat(response.scaleList().get(0).fee()).isEqualTo("$7.60");
  }

  @Test
  void scaleFeesShouldResolveRepeatedSpeciesDescriptionsOncePerRequest() {
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(
            List.of(
                scale("101", "TM1", "HEM", "J", 7.60d, 11L, "7000123", "PKG-903"),
                scale("102", "TM2", "HEM", "J", 3.40d, 5L, "7000123", "PKG-903")));
    when(repository.findSpeciesDescription("HEM")).thenReturn(Optional.of("Hemlock"));
    when(applicationService.findPackageByPackageNumber("PKG-903"))
        .thenReturn(Optional.of(new LexisPackageLookupDto("PKG-903", 1000456L, 11.0d, "S")));
    when(repository.findGrowthTypeDescription("S")).thenReturn(Optional.of("Standing"));
    when(repository.findAverageMarketValueByScaleId("101"))
        .thenReturn(Optional.of(BigDecimal.valueOf(125.0d)));
    when(repository.findAverageMarketValueByScaleId("102"))
        .thenReturn(Optional.of(BigDecimal.valueOf(125.0d)));

    PermitScaleFeesRpcResponseDto response =
        service.getScaleFeesForPackage("PKG-903", 7000123L, true);

    assertThat(response.totalFeeForPackage()).isEqualTo("$11.00");
    assertThat(response.scaleList()).hasSize(2);
    verify(repository, times(1)).findSpeciesDescription("HEM");
  }

  @Test
  void allScaleFeesShouldUseBulkScaleContextWithoutPerRowOracleLookups() {
    PermitScaleDetailRow firstScale =
        scale("101", "TM1", "HEM", "J", 7.60d, 11L, "7000123", "PKG-903");
    PermitScaleDetailRow secondScale =
        scale("102", "TM2", "FIR", "K", 3.40d, 5L, "7000123", "PKG-999", 1000457L);
    when(repository.findPermitFeeScaleRows(7000123L))
        .thenReturn(
            List.of(
                new PermitFeeScaleRow(
                    firstScale,
                    "T",
                    "Hemlock",
                    "S",
                    "Second Growth",
                    BigDecimal.valueOf(125.0d)),
                new PermitFeeScaleRow(
                    secondScale,
                    "T",
                    "Fir",
                    "O",
                    "Old Growth",
                    BigDecimal.valueOf(95.0d))));
    when(repository.findCorePackageContexts(7000123L, false))
        .thenReturn(
            List.of(
                coreContext("PKG-903", 1000456L, true),
                coreContext("PKG-999", 1000457L, true, "O", "S")));

    PermitAllScaleFeesRpcResponseDto response = service.getAllScaleFees(7000123L, true);

    assertThat(response.totalVolume()).isEqualTo("11.0");
    assertThat(response.packageList())
        .extracting("packageNumber", "totalFeeForPackage", "growthType")
        .containsExactly(
            tuple("PKG-903", "$7.60", "Second Growth"),
            tuple("PKG-999", "$3.40", "Old Growth"));
    assertThat(response.packageList().get(0).scaleList().get(0).species()).isEqualTo("Hemlock");
    assertThat(response.packageList().get(0).scaleList().get(0).grade()).isEqualTo("J");
    assertThat(response.packageList().get(0).scaleList().get(0).amv()).isEqualTo("$125.00");
    verify(repository, times(1)).findPermitFeeScaleRows(7000123L);
    verify(repository, never()).findAverageMarketValueByScaleId(any());
    verify(repository, never()).isApplicationUnmanufactured(anyLong());
    verify(repository, never()).findSpeciesDescription(any());
    verify(repository, never()).findApplicationInfoByNumber(anyLong());
    verify(repository, never()).findGrowthTypeDescription(any());
    verifyNoInteractions(applicationService);
  }

  @ParameterizedTest
  @CsvSource(
      value = {
        "O, O, NULL, Old Growth",
        "O, O, S, Old Growth",
        "M, O, NULL, Old Growth",
        "M, O, S, Old Growth",
        "B, O, S, Second Growth",
        "B, O, NULL, ''",
        "O, NULL, S, ''",
        "M, NULL, S, ''",
        "O, MISSING, S, ''",
        "M, MISSING, S, ''"
      },
      nullValues = "NULL")
  void allScaleFeeCaptionsShouldUseTheApplicationForOrdinaryPermitsAndThePackageForBlanketOic(
      String exemptionType, String applicationGrowth, String packageGrowth, String expectedCaption) {
    boolean blanketOic = "B".equals(exemptionType);
    when(repository.findPermitPolicyContextByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                new PermitPolicyContextRow(
                    7000123L, 1903L, FEE_MASK_EFFECTIVE_DATE, "EX-700", "US", 0.0d)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of(exemptionType));
    when(repository.findCorePackageContexts(7000123L, blanketOic))
        .thenReturn(
            List.of(
                coreContext("PKG-903", 1000456L, true, applicationGrowth, packageGrowth),
                coreContext("PKG-900", 1000456L, false, applicationGrowth, packageGrowth)));
    when(repository.findPermitFeeScaleRows(7000123L))
        .thenReturn(
            List.of(
                new PermitFeeScaleRow(
                    scale("101", "TM1", "HEM", "J", 7.60d, 11L, "7000123", "PKG-903"),
                    "T",
                    "Hemlock",
                    "S",
                    "Second Growth",
                    BigDecimal.valueOf(125))));

    PermitAllScaleFeesRpcResponseDto response = service.getAllScaleFees(7000123L, true);

    assertThat(response.packageList())
        .extracting("packageNumber", "totalFeeForPackage", "growthType")
        .containsExactly(
            tuple("PKG-903", "$7.60", expectedCaption),
            tuple("PKG-900", "$0.00", expectedCaption));
    assertThat(response.totalVolume()).isEqualTo("7.6");
    verify(repository, never()).findApplicationInfoByNumber(anyLong());
    verify(repository, never()).findGrowthTypeDescription(any());
    verifyNoInteractions(applicationService);
  }

  @ParameterizedTest
  @CsvSource(
      value = {
        "O, O, NULL, Old Growth",
        "O, O, S, Old Growth",
        "M, O, NULL, Old Growth",
        "M, O, S, Old Growth",
        "B, O, S, Second Growth",
        "B, O, NULL, ''",
        "O, NULL, S, ''",
        "M, NULL, S, ''",
        "O, MISSING, S, ''",
        "M, MISSING, S, ''"
      },
      nullValues = "NULL")
  void packageFeeAndSummaryCaptionsShouldUseTheApplicationForOrdinaryPermitsAndThePackageForBlanketOic(
      String exemptionType, String applicationGrowth, String packageGrowth, String expectedCaption) {
    boolean blanketOic = "B".equals(exemptionType);
    PermitScaleDetailRow scale = scale("101", "TM1", "HEM", "J", 7.60d, 11L, "7000123", "PKG-903");
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of(scale));
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of(scale));
    when(repository.findPermitPolicyContextByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                new PermitPolicyContextRow(
                    7000123L, 1903L, FEE_MASK_EFFECTIVE_DATE, "EX-700", "US", 0.0d)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of(exemptionType));
    when(applicationService.findPackageByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(new LexisPackageLookupDto("PKG-903", 1000456L, 10.0d, packageGrowth)));
    if (!blanketOic) {
      when(repository.findApplicationInfoByNumber(1000456L))
          .thenReturn(
              Optional.ofNullable(
                  coreContext("PKG-903", 1000456L, true, applicationGrowth, packageGrowth)
                      .applicationInfo()));
    }
    if (!expectedCaption.isEmpty()) {
      when(repository.findGrowthTypeDescription(blanketOic ? packageGrowth : applicationGrowth))
          .thenReturn(Optional.of(expectedCaption));
    }
    when(repository.findAverageMarketValueByScaleId("101"))
        .thenReturn(Optional.of(BigDecimal.valueOf(125)));

    PermitScaleFeesRpcResponseDto packageFees =
        service.getScaleFeesForPackage("PKG-903", 7000123L, true);
    PermitSummaryRpcResponseDto summary =
        service.getPermitSummary(7000123L, "US", "2024-06-27", "PKG-903", true);

    assertThat(packageFees.growthType()).isEqualTo(expectedCaption);
    assertThat(summary.growthType()).isEqualTo(expectedCaption);
    assertThat(packageFees.totalFeeForPackage()).isEqualTo("$7.60");
    assertThat(summary.totalFeeForPackage()).isEqualTo("$7.60");
    assertThat(summary.totalFees()).isEqualTo("$7.60");
    if (blanketOic) {
      verify(repository, never()).findApplicationInfoByNumber(anyLong());
    }
  }

  @ParameterizedTest
  @CsvSource({"O, ''", "M, ''", "B, Second Growth"})
  void allScaleFeeCaptionsShouldNotUseThePackageFallbackForOrdinaryPermitsWithoutAContext(
      String exemptionType, String expectedCaption) {
    when(repository.findPermitPolicyContextByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                new PermitPolicyContextRow(
                    7000123L, 1903L, FEE_MASK_EFFECTIVE_DATE, "EX-700", "US", 0.0d)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of(exemptionType));
    when(repository.findPermitFeeScaleRows(7000123L))
        .thenReturn(
            List.of(
                new PermitFeeScaleRow(
                    scale("101", "TM1", "HEM", "J", 7.60d, 11L, "7000123", "PKG-903"),
                    "T",
                    "Hemlock",
                    "S",
                    "Second Growth",
                    BigDecimal.valueOf(125))));

    PermitAllScaleFeesRpcResponseDto response = service.getAllScaleFees(7000123L, true);

    assertThat(response.packageList())
        .extracting("growthType", "totalFeeForPackage")
        .containsExactly(tuple(expectedCaption, "$7.60"));
    verify(repository, never()).findApplicationInfoByNumber(anyLong());
    verifyNoInteractions(applicationService);
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void allScaleFeesShouldKeepStoredVolumeDecimals(boolean separatePackages) {
    PermitScaleDetailRow firstScale =
        scale("101", "TM1", "HEM", "J", 1.04d, 1L, "7000123", "PKG-903");
    PermitScaleDetailRow secondScale =
        scale("102", "TM2", "FIR", "K", 1.04d, 1L, "7000123",
            separatePackages ? "PKG-999" : "PKG-903");
    when(repository.findPermitFeeScaleRows(7000123L))
        .thenReturn(
            List.of(
                new PermitFeeScaleRow(
                    firstScale, "T", "Hemlock", "S", "Second Growth", BigDecimal.ONE),
                new PermitFeeScaleRow(
                    secondScale, "T", "Fir", "S", "Second Growth", BigDecimal.ONE)));

    PermitAllScaleFeesRpcResponseDto response = service.getAllScaleFees(7000123L, true);

    assertThat(response.totalVolume()).isEqualTo("2.08");
    assertThat(response.packageList()).hasSize(separatePackages ? 2 : 1);
    assertThat(response.packageList().stream().flatMap(row -> row.scaleList().stream()))
        .extracting("volume", "fee")
        .containsExactly(tuple("1.04", "$1.04"), tuple("1.04", "$1.04"));
    if (separatePackages) {
      assertThat(response.packageList())
          .extracting("totalFeeForPackage")
          .containsExactly("$1.04", "$1.04");
    } else {
      assertThat(response.packageList().get(0).totalFeeForPackage()).isEqualTo("$2.08");
    }
  }

  @Test
  void allScaleFeesShouldReturnZeroVolumeWhenNoScalesAreAvailable() {
    assertThat(service.getAllScaleFees(null, true).totalVolume()).isEqualTo("0.0");
    assertThat(service.getAllScaleFees(7000123L, true).totalVolume()).isEqualTo("0.0");
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void allScaleFeesShouldReportWhetherTheExemptionHasAnOverrideRate(boolean overrideRate) {
    when(repository.findPermitPolicyContextByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                new PermitPolicyContextRow(
                    7000123L, 1835L, LocalDate.of(2026, 1, 15), "EX-700", "US", 0.0d)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findFixedExemptionRate("EX-700"))
        .thenReturn(overrideRate ? Optional.of(BigDecimal.valueOf(2.5d)) : Optional.empty());

    assertThat(service.getAllScaleFees(7000123L, true).exemptionRateOverride())
        .isEqualTo(overrideRate);
  }

  @Test
  void allScaleFeesShouldShowAtLeastOneDecimalAndKeepAStoredSecondDecimal() {
    when(repository.findPermitFeeScaleRows(7000123L))
        .thenReturn(
            List.of(
                new PermitFeeScaleRow(
                    scale("101", "TM1", "HEM", "J", 0.05d, 1L, "7000123", "PKG-903"),
                    "T", "Hemlock", "S", "Second Growth", BigDecimal.ONE),
                new PermitFeeScaleRow(
                    scale("102", "TM2", "FIR", "K", 2.0d, 1L, "7000123", "PKG-903"),
                    "T", "Fir", "S", "Second Growth", BigDecimal.ONE)));

    PermitAllScaleFeesRpcResponseDto response = service.getAllScaleFees(7000123L, true);

    assertThat(response.packageList().get(0).scaleList())
        .extracting("volume")
        .containsExactly("0.05", "2.0");
    assertThat(response.totalVolume()).isEqualTo("2.05");
  }

  @Test
  void allScaleFeesShouldRetainEmptyBlanketOicPackagesAlongsidePopulatedPackages() {
    when(repository.findPermitPolicyContextByPermitNumber(7000123L))
        .thenReturn(Optional.of(new PermitPolicyContextRow(
            7000123L, 1835L, FEE_MASK_EFFECTIVE_DATE, "EX-700", "US", 0.0d)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findCorePackageContexts(7000123L, true))
        .thenReturn(List.of(
            coreContext("PKG-903", 1000456L, false),
            coreContext("PKG-903  ", 1000456L, true)));
    when(repository.findPermitFeeScaleRows(7000123L))
        .thenReturn(List.of(new PermitFeeScaleRow(
            scale("101", "TM1", "HEM", "J", 1.04d, 1L, "7000123", "PKG-903  "),
            "T", "Hemlock", "S", "Second Growth", BigDecimal.ONE)));

    PermitAllScaleFeesRpcResponseDto response = service.getAllScaleFees(7000123L, true);

    assertThat(response.packageList())
        .extracting("packageNumber", "totalFeeForPackage", "growthType")
        .containsExactly(
            tuple("PKG-903", "$0.00", "Second Growth"),
            tuple("PKG-903  ", "$1.04", "Second Growth"));
    assertThat(response.packageList().get(0).scaleList()).isEmpty();
    assertThat(response.packageList().get(1).scaleList())
        .extracting("volume", "fee")
        .containsExactly(tuple("1.04", "$1.04"));
    assertThat(response.totalVolume()).isEqualTo("1.04");
    verify(repository).findCorePackageContexts(7000123L, true);
    verify(repository, never()).findScaleDetailsByPackageNumber(any());
    verify(repository, never()).findGrowthTypeDescription(any());
    verifyNoInteractions(applicationService);
  }

  @ParameterizedTest
  @CsvSource({
      "2024-06-27, US, 0.0, $0.00",
      "2024-06-26, US, 0.0,",
      "2024-06-27, CA, 0.0,",
      "2024-06-27, US, 25.0,"
  })
  void allScaleFeesShouldRetainAllEmptyPackagesWithExistingTotalMasking(
      LocalDate applicationDate, String countryCode, double overrideFee, String expectedTotal) {
    when(repository.findPermitPolicyContextByPermitNumber(7000123L))
        .thenReturn(Optional.of(new PermitPolicyContextRow(
            7000123L, 1835L, applicationDate, "EX-700", countryCode, overrideFee)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findCorePackageContexts(7000123L, true))
        .thenReturn(List.of(
            coreContext("PKG-900", 1000456L, false),
            coreContext("PKG-901", 1000456L, false)));

    PermitAllScaleFeesRpcResponseDto response = service.getAllScaleFees(7000123L, false);

    assertThat(response.packageList())
        .extracting("packageNumber", "totalFeeForPackage", "growthType")
        .containsExactly(
            tuple("PKG-900", expectedTotal, "Second Growth"),
            tuple("PKG-901", expectedTotal, "Second Growth"));
    assertThat(response.packageList()).allSatisfy(row -> assertThat(row.scaleList()).isEmpty());
    assertThat(response.totalVolume()).isEqualTo("0.0");
    verify(repository).findCorePackageContexts(7000123L, true);
    verify(repository, never()).findScaleDetailsByPackageNumber(any());
    verify(repository, never()).findGrowthTypeDescription(any());
    verifyNoInteractions(applicationService);
  }

  @Test
  void allScaleFeesShouldHaveNoFeeAmountsForCanadaAfterCutoverDate() {
    when(repository.findPermitPolicyContextByPermitNumber(7000123L))
        .thenReturn(Optional.of(new PermitPolicyContextRow(
            7000123L, 1835L, FEE_MASK_EFFECTIVE_DATE, "EX-700", "CA", 0.0d)));
    when(repository.findPermitFeeScaleRows(7000123L))
        .thenReturn(List.of(new PermitFeeScaleRow(
            scale("101", "TM1", "HEM", "J", 1.04d, 1L, "7000123", "PKG-903"),
            "T", "Hemlock", "S", "Second Growth", BigDecimal.ONE)));

    PermitAllScaleFeesRpcResponseDto response = service.getAllScaleFees(7000123L, true);

    assertThat(response.packageList()).hasSize(1);
    assertThat(response.packageList().get(0).totalFeeForPackage()).isNull();
    assertThat(response.packageList().get(0).scaleList())
        .extracting("fee")
        .containsExactly((Object) null);
  }

  @Test
  void scalesForPackageShouldMapScaleDetailsDescriptionsAndRegion() {
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(List.of(scale("101", "TM1", "HEM", "J", 7.60d, 11L, "7000123", "PKG-903")));
    when(repository.findSpeciesDescription("HEM")).thenReturn(Optional.of("Hemlock"));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationInfoRow(
                    1000456L, "EX-700", 1835L, "RCO", "T", "S", "HE/UT")));

    PermitScalesForPackageRpcResponseDto response = service.getScalesForPackage("PKG-903");

    assertThat(response.scaleList()).hasSize(1);
    assertThat(response.scaleList().get(0).timbermark()).isEqualTo("TM1");
    assertThat(response.scaleList().get(0).pieces()).isEqualTo(11L);
    assertThat(response.scaleList().get(0).species()).isEqualTo("Hemlock");
    assertThat(response.scaleList().get(0).grade()).isEqualTo("J");
    assertThat(response.scaleList().get(0).volume()).isEqualTo("7.6");
    assertThat(response.scaleList().get(0).permit()).isEqualTo("7000123");
    assertThat(response.scaleList().get(0).cascadeSplitCode()).isEqualTo("C");
    assertThat(response.scaleList().get(0).region()).isEqualTo("RCO");
  }

  @Test
  void scalesForPackageShouldResolveRepeatedSpeciesDescriptionsOncePerRequest() {
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(
            List.of(
                scale("101", "TM1", "HEM", "J", 7.60d, 11L, "7000123", "PKG-903"),
                scale("102", "TM2", "HEM", "J", 3.40d, 5L, "7000123", "PKG-903")));
    when(repository.findSpeciesDescription("HEM")).thenReturn(Optional.of("Hemlock"));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationInfoRow(
                    1000456L, "EX-700", 1835L, "RCO", "T", "S", "HE/UT")));

    PermitScalesForPackageRpcResponseDto response = service.getScalesForPackage("PKG-903");

    assertThat(response.scaleList()).hasSize(2);
    verify(repository, times(1)).findSpeciesDescription("HEM");
  }

  @Test
  void invalidInputsShouldReturnEmptyDefaults() {
    PermitSummaryRpcResponseDto summary = service.getPermitSummary(null, null, null, null, true);
    PermitTotalFeesRpcResponseDto total = service.getTotalFeesForPermit(null, null, null);
    PermitScaleFeesRpcResponseDto packageFees = service.getScaleFeesForPackage(null, null, true);

    assertThat(summary.totalFees()).isEqualTo("$0.00");
    assertThat(total.totalFees()).isEqualTo("$0.00");
    assertThat(packageFees.totalFeeForPackage()).isEqualTo("$0.00");
    assertThat(packageFees.scaleList()).isEmpty();
  }

  @Test
  void packageVolumeSumShouldOnlyIncludeSelectedPackageOnPermit() {
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                scale("101", "TM1", "HEM", "J", 10.25d, 12L, "7000123", "PKG-903"),
                scale("102", "TM2", "FIR", "K", 5.50d, 8L, "7000123", "PKG-999")));

    PermitPackageVolumeSumRpcResponseDto response =
        service.getPackageVolumeSum(7000123L, "PKG-903");

    assertThat(response.volume()).isEqualTo("10.25");
  }

  @Test
  void packageVolumeSumShouldReturnZeroForInvalidInput() {
    PermitPackageVolumeSumRpcResponseDto response = service.getPackageVolumeSum(null, null);
    assertThat(response.volume()).isEqualTo("0.0");
  }

  @Test
  void packageListShouldReturnNoPackagesWhenPermitHasNone() {
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L)).thenReturn(List.of());

    PermitPackageListRpcResponseDto response = service.getPackageList(7000123L);

    assertThat(response.packageList()).containsExactly("No Packages");
  }

  @Test
  void packageListShouldReturnRepositoryPackageNumbers() {
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of("PKG-200", "PKG-100"));

    PermitPackageListRpcResponseDto response = service.getPackageList(7000123L);

    assertThat(response.packageList()).containsExactly("PKG-200", "PKG-100");
  }

  @Test
  void packageMembershipShouldUseDirectRepositoryPredicateInsteadOfLoadingPackageLists() {
    when(repository.isPackageAssignedToPermitRequired(" PKG-903 ", 7000123L)).thenReturn(true);

    assertThat(service.packageBelongsToPermit(" PKG-903 ", 7000123L)).isTrue();

    verify(repository).isPackageAssignedToPermitRequired(" PKG-903 ", 7000123L);
    verify(repository, never()).findPackageNumbersByPermitNumberRequired(anyLong());
    verify(repository, never()).findPackageNumbersByOicPermitNumber(anyLong());
  }

  @Test
  void packageMembershipShouldRejectInvalidInputWithoutARepositoryCall() {
    assertThat(service.packageBelongsToPermit(" ", 7000123L)).isFalse();
    assertThat(service.packageBelongsToPermit("PKG-903", 0L)).isFalse();

    verifyNoInteractions(repository);
  }

  @Test
  void packageListShouldPropagateRelationshipLookupFailure() {
    DataAccessResourceFailureException failure =
        new DataAccessResourceFailureException("package relationship lookup unavailable");
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L)).thenThrow(failure);

    assertThatThrownBy(() -> service.getPackageList(7000123L)).isSameAs(failure);
  }

  @Test
  void oicPackageListShouldReturnNoPackagesWhenOicPermitHasNone() {
    when(repository.findPackageNumbersByOicPermitNumber(7000123L)).thenReturn(List.of());

    PermitPackageListRpcResponseDto response = service.getOicPackageList(7000123L);

    assertThat(response.packageList()).containsExactly("No Packages");
  }

  @Test
  void oicPackageListShouldReturnRepositoryPackageNumbers() {
    when(repository.findPackageNumbersByOicPermitNumber(7000123L))
        .thenReturn(List.of("PKG-OIC-2", "PKG-OIC-1"));

    PermitPackageListRpcResponseDto response = service.getOicPackageList(7000123L);

    assertThat(response.packageList()).containsExactly("PKG-OIC-2", "PKG-OIC-1");
  }

  @Test
  void permitHasApplicationsShouldReflectPackageAssignments() {
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of("PKG-100"));

    PermitHasApplicationsRpcResponseDto response = service.getPermitHasApplications(7000123L);

    assertThat(response.hasApplications()).isTrue();
  }

  @Test
  void permitHasApplicationsShouldBeFalseWhenNoPackagesFound() {
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L)).thenReturn(List.of());

    PermitHasApplicationsRpcResponseDto response = service.getPermitHasApplications(7000123L);

    assertThat(response.hasApplications()).isFalse();
  }

  @Test
  void applicationListShouldReturnDistinctSortedApplicationsForPermit() {
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L, 1000457L));

    PermitApplicationListRpcResponseDto response =
        service.getApplicationList(7000123L, ignored -> true);

    assertThat(response.applicationList()).containsExactly("1000456", "1000457");
  }

  @Test
  void applicationListShouldFilterUnauthorizedApplications() {
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L, 1000457L));

    PermitApplicationListRpcResponseDto response =
        service.getApplicationList(
            7000123L, applicationNumber -> applicationNumber == 1000456L);

    assertThat(response.applicationList()).containsExactly("1000456");
  }

  @Test
  void coreTabsShouldUseThreeBulkReadsForNormalPermit() {
    when(repository.findCorePackageContexts(7000123L, false))
        .thenReturn(
            List.of(
                coreContext("MIN-1", 1000456L, true),
                coreContext("MIN-2", 1000456L, false)));
    when(repository.findCoreScaleRows(List.of("MIN-1", "MIN-2"), 7000123L, false))
        .thenReturn(
            List.of(
                coreScale(scale("m2-unassigned", "TM2", null, null, 2.0d, 2L, null, "MIN-2", 1000456L)),
                coreScale(scale("m2-other-permit", "TM3", null, null, 3.0d, 3L, "7000999", "MIN-2", 1000456L)),
                coreScale(scale("m1-current", "TM1", null, null, 1.0d, 1L, "7000123", "MIN-1", 1000456L))));

    AtomicReference<ApplicationAccessContextDto> accessContext = new AtomicReference<>();
    PermitCoreTabsRpcResponseDto response =
        service.getCoreTabs(
            7000123L,
            false,
            application -> {
              accessContext.set(application);
              return application.applicationNumber() == 1000456L;
            });

    assertThat(response.applicationList()).containsExactly("1000456");
    assertThat(response.packageList())
        .extracting(corePackage -> corePackage.packageNumber())
        .containsExactly("MIN-1", "MIN-2");
    assertThat(response.packageList().get(0).packageDetails()).isNull();
    assertThat(response.packageList().get(0).comments()).isEqualTo("Notes for MIN-1");
    assertThat(response.packageList().get(1).scaleList())
        .extracting(scale -> scale.id())
        .containsExactly("m2-unassigned");
    assertThat(response.packageList().get(0).scaleList())
        .extracting(scale -> scale.id())
        .containsExactly("m1-current");
    assertThat(accessContext.get())
        .extracting(
            ApplicationAccessContextDto::applicationNumber,
            ApplicationAccessContextDto::jurisdictionCode,
            ApplicationAccessContextDto::orgUnitNumber,
            ApplicationAccessContextDto::ownerClientNumber,
            ApplicationAccessContextDto::agentClientNumber)
        .containsExactly(1000456L, "P", 1835L, "00000001", "00000002");
    assertThat(response.applicationTotals())
        .containsExactly(new PermitApplicationTotalsRpcResponseDto("1000456", 1L, 1.0d));
    verify(repository).findCorePackageContexts(7000123L, false);
    verify(repository).findCoreScaleRows(List.of("MIN-1", "MIN-2"), 7000123L, false);
    verify(repository).findCoreEndUseRows(List.of(1000456L), List.of("MIN-1", "MIN-2"));
    verify(repository, never()).findPackageNumbersByPermitNumberRequired(7000123L);
    verify(repository, never()).findApplicationNumbersByPermitNumberRequired(7000123L);
    verify(repository, never()).findPackageNumbersByOicPermitNumber(7000123L);
    verify(repository, never()).findPackageInfoByPackageNumber(any());
    verify(repository, never()).findScaleDetailsByPackageNumber(any());
    verify(repository, never()).findPackageDetailsByPackageNumberRequired(any());
  }

  @Test
  void blanketCoreTabsShouldKeepScalesEndUsesAndVolumesUnderTheirExactPackageKeys() {
    var plain = coreContext("PKG-100", 1000456L, true);
    var padded = coreContext("PKG-100  ", 1000456L, true);
    // These contexts use a Blanket OIC exemption so End Use is package-specific.
    when(repository.findCorePackageContexts(7000123L, true))
        .thenReturn(List.of(
            new PermitCorePackageContextRow(plain.packageRow(), plain.applicationInfo(), "P", "B",
                "Timber", "Timber", "Second Growth", "Second Growth", "Active", true,
                null),
            new PermitCorePackageContextRow(padded.packageRow(), padded.applicationInfo(), "P", "B",
                "Timber", "Timber", "Second Growth", "Second Growth", "Active", true,
                null)));
    when(repository.findCoreScaleRows(List.of("PKG-100", "PKG-100  "), 7000123L, true))
        .thenReturn(List.of(
            coreScale(scale("101", "TM1", "HE", "A", 1d, 1L, "7000123", "PKG-100", 1000456L)),
            coreScale(scale("102", "TM2", "FI", "B", 2d, 2L, "7000123", "PKG-100  ", 1000456L))));
    when(repository.findCoreEndUseRows(List.of(1000456L), List.of("PKG-100", "PKG-100  ")))
        .thenReturn(List.of(
            new PermitRpcRepository.PermitCoreEndUseRow("PACKAGE", 1000456L, "PKG-100", "HE", "L", null),
            new PermitRpcRepository.PermitCoreEndUseRow("PACKAGE", 1000456L, "PKG-100", "FI", "P", null),
            new PermitRpcRepository.PermitCoreEndUseRow("PACKAGE", 1000456L, "PKG-100", "HE", "L", null),
            new PermitRpcRepository.PermitCoreEndUseRow("PACKAGE", 1000456L, "PKG-100  ", "FI", "P", null)));
    when(repository.findEndUseDescription("L")).thenReturn(Optional.of("Logs"));

    var response = service.getCoreTabs(7000123L, true, ignored -> true);

    assertThat(response.packageList()).extracting("packageNumber")
        .containsExactly("PKG-100", "PKG-100  ");
    assertThat(response.packageList().get(0).scaleList()).extracting("id").containsExactly("101");
    assertThat(response.packageList().get(1).scaleList()).extracting("id").containsExactly("102");
    assertThat(response.packageList().get(0).packageDetails().scaledVolume()).isEqualTo(1d);
    assertThat(response.packageList().get(1).packageDetails().scaledVolume()).isEqualTo(2d);
    assertThat(response.packageList().get(0).packageInfo().enduse()).isEqualTo("HE/L\n");
    assertThat(response.packageList().get(0).packageInfo().speciesCodes()).containsExactly("HE", "FI");
    assertThat(response.packageList().get(0).packageInfo().endUseCodes()).containsExactly("L", "P");
    assertThat(response.packageList().get(0).packageInfo().endUseDescriptions())
        .containsExactly("Logs", "P");
    assertThat(response.packageList().get(0).packageInfo().productTypeCode()).isEqualTo("T");
    assertThat(response.packageList().get(1).packageInfo().enduse()).isEqualTo("FI/P\n");
    assertThat(response.packageList().get(1).packageInfo().speciesCodes()).containsExactly("FI");
    assertThat(response.packageList().get(1).packageInfo().endUseCodes()).containsExactly("P");
    verify(repository, never()).findEndUsesByPackageNumber(any());
  }

  @Test
  void blanketCoreTabsShouldKeepAStoredSecondDecimalInScaleAndCurrentPackageVolumes() {
    var context = coreContext("PKG-100", 1000456L, true);
    when(repository.findCorePackageContexts(7000123L, true))
        .thenReturn(List.of(
            new PermitCorePackageContextRow(context.packageRow(), context.applicationInfo(), "P",
                "B", "Timber", "Timber", "Second Growth", "Second Growth", "Active", true,
                null)));
    when(repository.findCoreScaleRows(List.of("PKG-100"), 7000123L, true))
        .thenReturn(List.of(
            coreScale(scale("101", "TM1", "HE", "A", 0.05d, 1L, "7000123", "PKG-100", 1000456L)),
            coreScale(scale("102", "TM2", "FI", "B", 2d, 2L, "7000123", "PKG-100", 1000456L))));

    var response = service.getCoreTabs(7000123L, true, ignored -> true);

    assertThat(response.packageList().get(0).scaleList())
        .extracting("volume")
        .containsExactly("0.05", "2.0");
    assertThat(response.packageList().get(0).packageDetails().scaledVolume()).isEqualTo(2.05d);
  }

  @Test
  void coreTabsShouldTotalEachAccessibleApplicationFromThisPermitsScaleRowsOnly() {
    when(repository.findCorePackageContexts(7000123L, false))
        .thenReturn(
            List.of(
                coreContext("MIN-1", 1000457L, true),
                coreContext("MIN-2", 1000456L, true),
                coreContext("MIN-3", 1000458L, true)));
    when(repository.findCoreScaleRows(List.of("MIN-1", "MIN-2", "MIN-3"), 7000123L, false))
        .thenReturn(
            List.of(
                coreScale(scale("a1", "TM1", null, null, 10.25d, 4L, "7000123", "MIN-1", 1000457L)),
                coreScale(scale("a2", "TM2", null, null, 0.1d, 1L, "7000123", "MIN-1", 1000457L)),
                coreScale(scale("a3", "TM3", null, null, 5.0d, 9L, null, "MIN-1", 1000457L)),
                coreScale(scale("a4", "TM4", null, null, 7.0d, 3L, "7000999", "MIN-1", 1000457L)),
                coreScale(scale("b1", "TM5", null, null, 0.2d, 2L, "7000123", "MIN-2", 1000456L)),
                coreScale(scale("c1", "TM6", null, null, 3.0d, 3L, "7000123", "MIN-3", 1000458L))));

    PermitCoreTabsRpcResponseDto response =
        service.getCoreTabs(
            7000123L, false, application -> application.applicationNumber() != 1000458L);

    assertThat(response.applicationList()).containsExactly("1000456", "1000457");
    assertThat(response.applicationTotals())
        .containsExactly(
            new PermitApplicationTotalsRpcResponseDto("1000456", 2L, 0.2d),
            new PermitApplicationTotalsRpcResponseDto("1000457", 5L, 10.35d));
  }

  @Test
  void coreTabsShouldReturnTheStatusOfEachListedApplication() {
    when(repository.findCorePackageContexts(7000123L, false))
        .thenReturn(
            List.of(
                withApplicationStatus(coreContext("MIN-1", 1000457L, true), "Permitted"),
                withApplicationStatus(coreContext("MIN-2", 1000456L, true), " Exempted "),
                withApplicationStatus(coreContext("MIN-3", 1000458L, true), "Permitted")));

    PermitCoreTabsRpcResponseDto response =
        service.getCoreTabs(
            7000123L, false, application -> application.applicationNumber() != 1000458L);

    assertThat(response.applicationStatuses())
        .containsExactly(entry("1000456", "Exempted"), entry("1000457", "Permitted"));
  }

  private static PermitCorePackageContextRow withApplicationStatus(
      PermitCorePackageContextRow context, String applicationStatusDescription) {
    return new PermitCorePackageContextRow(
        context.packageRow(),
        context.applicationInfo(),
        context.jurisdictionCode(),
        context.exemptionTypeCode(),
        context.applicationProductTypeDescription(),
        context.packageProductTypeDescription(),
        context.applicationGrowthTypeDescription(),
        context.packageGrowthTypeDescription(),
        context.packageStatusDescription(),
        context.assignedToPermit(),
        applicationStatusDescription);
  }

  @Test
  void blanketCoreTabsShouldReturnNoApplicationTotals() {
    var context = coreContext("PKG-100", 1000456L, true);
    when(repository.findCorePackageContexts(7000123L, true))
        .thenReturn(List.of(
            new PermitCorePackageContextRow(context.packageRow(), context.applicationInfo(), "P",
                "B", "Timber", "Timber", "Second Growth", "Second Growth", "Active", true,
                null)));
    when(repository.findCoreScaleRows(List.of("PKG-100"), 7000123L, true))
        .thenReturn(List.of(
            coreScale(scale("101", "TM1", "HE", "A", 2d, 2L, "7000123", "PKG-100", 1000456L))));

    var response = service.getCoreTabs(7000123L, true, ignored -> true);

    assertThat(response.applicationList()).containsExactly("1000456");
    assertThat(response.applicationTotals()).isEmpty();
  }

  @Test
  void packageVolumeShouldNotIncludeAPaddedSibling() {
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(
            scale("101", "TM1", "HE", "A", 1d, 1L, "7000123", "PKG-100", 1000456L),
            scale("102", "TM2", "FI", "B", 2d, 2L, "7000123", "PKG-100  ", 1000456L)));

    assertThat(service.getPackageVolumeSum(7000123L, "PKG-100").volume()).isEqualTo("1.0");
    assertThat(service.getPackageVolumeSum(7000123L, "PKG-100  ").volume()).isEqualTo("2.0");
  }

  @Test
  void coreTabsShouldKeepThreeReadsForHundredsOfPackages() {
    List<PermitCorePackageContextRow> packageRows =
        java.util.stream.IntStream.range(0, 250)
            .mapToObj(index -> coreContext("PKG-" + index, 1000456L, true))
            .toList();
    List<PermitCoreScaleRow> scaleRows =
        java.util.stream.IntStream.range(0, 250)
            .mapToObj(
                index ->
                    coreScale(scale(
                        "scale-" + index,
                        "TM-" + index,
                        null,
                        null,
                        1.0d,
                        1L,
                        "7000123",
                        "PKG-" + index,
                        1000456L)))
            .toList();
    List<String> packageNumbers =
        java.util.stream.IntStream.range(0, 250).mapToObj(index -> "PKG-" + index).sorted().toList();
    when(repository.findCorePackageContexts(7000123L, false))
        .thenReturn(packageRows);
    when(repository.findCoreScaleRows(packageNumbers, 7000123L, false))
        .thenReturn(scaleRows);

    PermitCoreTabsRpcResponseDto response =
        service.getCoreTabs(7000123L, false, ignored -> true);

    assertThat(response.packageList()).hasSize(250);
    assertThat(response.packageList())
        .allSatisfy(packageRow -> assertThat(packageRow.scaleList()).hasSize(1));
    verify(repository, times(1)).findCorePackageContexts(7000123L, false);
    verify(repository, times(1)).findCoreScaleRows(packageNumbers, 7000123L, false);
    verify(repository, times(1)).findCoreEndUseRows(List.of(1000456L), packageNumbers);
    verify(repository, never()).findScaleDetailsByPackageNumber(any());
  }

  @Test
  void coreTabsShouldUseThreeBulkReadsForBlanketOicPermit() {
    when(repository.findCorePackageContexts(7000123L, true))
        .thenReturn(
            List.of(
                coreContext("PKG-OIC-1", 1000456L, true),
                coreContext("PKG-OIC-2", 1000456L, true)));
    when(repository.findCoreScaleRows(List.of("PKG-OIC-1", "PKG-OIC-2"), 7000123L, true))
        .thenReturn(
            List.of(
                coreScale(scale("oic-other", "TM1", null, null, 1.0d, 1L, "7000999", "PKG-OIC-2", 1000456L)),
                coreScale(scale("oic-current", "TM2", null, null, 2.0d, 2L, "7000123", "PKG-OIC-1", 1000456L))));

    PermitCoreTabsRpcResponseDto response =
        service.getCoreTabs(7000123L, true, ignored -> true);

    assertThat(response.applicationList()).containsExactly("1000456");
    assertThat(response.packageList())
        .extracting(corePackage -> corePackage.packageNumber())
        .containsExactly("PKG-OIC-1", "PKG-OIC-2");
    assertThat(response.packageList())
        .allSatisfy(corePackage -> assertThat(corePackage.packageDetails().success()).isTrue());
    assertThat(response.packageList().get(1).scaleList())
        .extracting(scale -> scale.id())
        .containsExactly("oic-other");
    verify(repository).findCorePackageContexts(7000123L, true);
    verify(repository).findCoreScaleRows(List.of("PKG-OIC-1", "PKG-OIC-2"), 7000123L, true);
    verify(repository).findCoreEndUseRows(List.of(1000456L), List.of("PKG-OIC-1", "PKG-OIC-2"));
    verify(repository, never()).findPackageNumbersByPermitNumberRequired(7000123L);
    verify(repository, never()).findPackageInfoByPackageNumber(any());
    verify(repository, never()).findPackageDetailsByPackageNumberRequired(any());
    verify(repository, never()).findScaleDetailsByPackageNumber(any());
  }

  @Test
  void availableApplicationListShouldLeaveOutTheApplicationsAlreadyOnThePermit() {
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(
            List.of(
                new PackageCandidateRow(1000456L, "PKG-901"),
                new PackageCandidateRow(1000457L, "PKG-902"),
                new PackageCandidateRow(1000458L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, "PKG-901", null)));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000457L))
        .thenReturn(List.of(scaleMutation("102", 1000457L, "PKG-902", 7000123L)));

    PermitAvailableApplicationListRpcResponseDto response =
        service.getAvailableApplicationList("EX-700", "1000458", ignored -> true);

    assertThat(response.applicationList()).containsExactly("1000456", "1000457");
    assertThat(response.errorMessage()).isNull();
    assertThat(response.applicationItems())
        .extracting(
            PermitAvailableApplicationItemRpcResponseDto::applicationNumber,
            PermitAvailableApplicationItemRpcResponseDto::disabled,
            PermitAvailableApplicationItemRpcResponseDto::disabledReason)
        .containsExactly(tuple("1000456", false, null), tuple("1000457", false, null));
    verify(repository, never()).findScaleMutationDetailsByApplicationNumber(1000458L);
  }

  @Test
  void availableApplicationListShouldListApplicationsWithAndWithoutUnassignedScaleRows() {
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(
            List.of(
                new PackageCandidateRow(1001456L, "PKG-UNASSIGNED-901"),
                new PackageCandidateRow(1001457L, "PKG-ASSIGNED-902")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1001456L))
        .thenReturn(
            List.of(
                scaleMutation("101", 1001456L, "PKG-UNASSIGNED-901", null)));
    when(repository.findScaleMutationDetailsByApplicationNumber(1001457L))
        .thenReturn(
            List.of(scaleMutation("102", 1001457L, "PKG-ASSIGNED-902", 7001123L)));

    PermitAvailableApplicationListRpcResponseDto response =
        service.getAvailableApplicationList("EX-700", "", ignored -> true);

    assertThat(response.applicationList()).containsExactly("1001456", "1001457");
    assertThat(response.errorMessage()).isNull();
    assertThat(response.applicationItems())
        .extracting(
            PermitAvailableApplicationItemRpcResponseDto::applicationNumber,
            PermitAvailableApplicationItemRpcResponseDto::unassignedPieces)
        .containsExactly(tuple("1001456", 12L), tuple("1001457", null));
  }

  @Test
  void availableApplicationListShouldIncludeApplicationsWithMixedAssignedAndUnassignedScaleRows() {
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(
            List.of(
                new PackageCandidateRow(1001456L, "PKG-UNASSIGNED-901"),
                new PackageCandidateRow(1001457L, "PKG-ASSIGNED-902")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1001456L))
        .thenReturn(
            List.of(
                scaleMutation("101", 1001456L, "PKG-UNASSIGNED-901", 7001123L),
                scaleMutation("102", 1001456L, "PKG-UNASSIGNED-901", null)));
    when(repository.findScaleMutationDetailsByApplicationNumber(1001457L))
        .thenReturn(
            List.of(scaleMutation("103", 1001457L, "PKG-ASSIGNED-902", 7001123L)));

    PermitAvailableApplicationListRpcResponseDto response =
        service.getAvailableApplicationList("EX-700", "", ignored -> true);

    assertThat(response.applicationList()).containsExactly("1001456", "1001457");
    assertThat(response.errorMessage()).isNull();
    assertThat(response.applicationItems())
        .extracting(
            PermitAvailableApplicationItemRpcResponseDto::applicationNumber,
            PermitAvailableApplicationItemRpcResponseDto::unassignedPieces)
        .containsExactly(tuple("1001456", 12L), tuple("1001457", null));
  }

  @ParameterizedTest
  @ValueSource(strings = {"pkg-901", "PKG-901  "})
  void availableApplicationListShouldNotMatchADifferentStoredPackageKey(String candidate) {
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1001456L, candidate)));
    when(repository.findScaleMutationDetailsByApplicationNumber(1001456L))
        .thenReturn(List.of(scaleMutation("101", 1001456L, "PKG-901", null)));

    PermitAvailableApplicationListRpcResponseDto response =
        service.getAvailableApplicationList("EX-700", "", ignored -> true);

    assertThat(response.applicationItems())
        .extracting(
            PermitAvailableApplicationItemRpcResponseDto::applicationNumber,
            PermitAvailableApplicationItemRpcResponseDto::unassignedPieces,
            PermitAvailableApplicationItemRpcResponseDto::unassignedVolume)
        .containsExactly(tuple("1001456", null, null));
  }

  @Test
  void availableApplicationListShouldFailClosedOnMismatchedScaleApplication() {
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1001456L, "PKG-901")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1001456L))
        .thenReturn(List.of(scaleMutation("101", 1001457L, "PKG-901", null)));

    assertThatThrownBy(
            () -> service.getAvailableApplicationList("EX-700", "", ignored -> true))
        .isInstanceOf(DataRetrievalFailureException.class)
        .hasMessageContaining("invalid scale relationship")
        .hasMessageContaining("1001456");
  }

  @Test
  void availableApplicationListShouldFailClosedOnInvalidAssignedPermitNumber() {
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1001456L, "PKG-901")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1001456L))
        .thenReturn(List.of(scaleMutation("101", 1001456L, "PKG-901", 0L)));

    assertThatThrownBy(
            () -> service.getAvailableApplicationList("EX-700", "", ignored -> true))
        .isInstanceOf(DataRetrievalFailureException.class)
        .hasMessageContaining("invalid scale relationship")
        .hasMessageContaining("1001456");
  }

  @Test
  void availableApplicationListShouldFilterAndCacheApplicationAccessDecisions() {
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(
            List.of(
                new PackageCandidateRow(1000456L, "PKG-901"),
                new PackageCandidateRow(1000456L, "PKG-902"),
                new PackageCandidateRow(1000457L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(
            List.of(
                scaleMutation("101", 1000456L, "PKG-901", null),
                scaleMutation("102", 1000456L, "PKG-902", null)));
    AtomicInteger decisions = new AtomicInteger();

    PermitAvailableApplicationListRpcResponseDto response =
        service.getAvailableApplicationList(
            "EX-700",
            "",
            applicationNumber -> {
              decisions.incrementAndGet();
              return applicationNumber == 1000456L;
            });

    assertThat(response.applicationList()).containsExactly("1000456");
    assertThat(response.errorMessage()).isNull();
    assertThat(decisions).hasValue(2);
  }

  @Test
  void availableApplicationListShouldUseSameGenericErrorForHiddenAndEmptyRows() {
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(
            List.of(new PackageCandidateRow(1000456L, "PKG-901")),
            List.of());

    PermitAvailableApplicationListRpcResponseDto hidden =
        service.getAvailableApplicationList("EX-700", "", ignored -> false);
    PermitAvailableApplicationListRpcResponseDto empty =
        service.getAvailableApplicationList("EX-700", "", ignored -> true);

    assertThat(hidden.applicationList()).isEmpty();
    assertThat(empty.applicationList()).isEmpty();
    assertThat(hidden.errorMessage())
        .isEqualTo("No applications are currently available.")
        .isEqualTo(empty.errorMessage());
  }

  @Test
  void availableApplicationListShouldListEveryAccessibleApplicationWhateverItsStatus() {
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(
            List.of(
                new PackageCandidateRow(1000456L, "PKG-901"),
                new PackageCandidateRow(1000457L, "PKG-902"),
                new PackageCandidateRow(1000458L, "PKG-903"),
                new PackageCandidateRow(1000459L, "PKG-904"),
                new PackageCandidateRow(1000460L, "PKG-HIDDEN")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(
            List.of(
                scaleMutation("101", 1000456L, "PKG-901", null),
                scaleMutation("102", 1000456L, "PKG-901", null)));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000458L)).thenReturn(List.of());
    when(repository.findScaleMutationDetailsByApplicationNumber(1000459L))
        .thenReturn(List.of(scaleMutation("104", 1000459L, "PKG-904", null)));

    PermitAvailableApplicationListRpcResponseDto response =
        service.getAvailableApplicationList(
            "EX-700", "1000457", applicationNumber -> applicationNumber != 1000460L);

    assertThat(response.applicationList()).containsExactly("1000456", "1000458", "1000459");
    assertThat(response.errorMessage()).isNull();
    assertThat(response.applicationItems())
        .extracting(
            PermitAvailableApplicationItemRpcResponseDto::applicationNumber,
            PermitAvailableApplicationItemRpcResponseDto::disabled,
            PermitAvailableApplicationItemRpcResponseDto::disabledReason,
            PermitAvailableApplicationItemRpcResponseDto::unassignedPieces,
            PermitAvailableApplicationItemRpcResponseDto::unassignedVolume)
        .containsExactly(
            tuple("1000456", false, null, 24L, 69.0d),
            tuple("1000458", false, null, null, null),
            tuple("1000459", false, null, 12L, 34.5d));
    verify(repository, never()).findScaleMutationDetailsByApplicationNumber(1000457L);
    verify(repository, never()).findScaleMutationDetailsByApplicationNumber(1000460L);
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verify(repository, never()).findApplicationNumbersByExemptionNumberRequired(any());
  }

  @Test
  void availableApplicationListShouldNotListApplicationsWithoutPackages() {
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-901")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, "PKG-901", null)));

    PermitAvailableApplicationListRpcResponseDto response =
        service.getAvailableApplicationList("EX-700", "", ignored -> true);

    assertThat(response.applicationList()).containsExactly("1000456");
    assertThat(response.applicationItems())
        .extracting(PermitAvailableApplicationItemRpcResponseDto::applicationNumber)
        .containsExactly("1000456");
  }

  @Test
  void availableApplicationListShouldPropagateRequiredPackageLookupFailure() {
    DataAccessResourceFailureException failure =
        new DataAccessResourceFailureException("Oracle packages unavailable");
    when(repository.findPackagesByExemptionNumberRequired("EX-700")).thenThrow(failure);

    assertThatThrownBy(
            () ->
                service.getAvailableApplicationList(
                    "EX-700", "", ignored -> true))
        .isSameAs(failure);
  }

  @Test
  void approvedExemptionVolumeShouldReturnValueFromExemptionService() {
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(Optional.of(exemptionDetail("EX-700", 55.5d)));

    PermitApprovedExemptionVolumeRpcResponseDto response =
        service.getApprovedExemptionVolume("EX-700");

    assertThat(response.approvedExemptionVolume()).isEqualTo(100.0d);
  }

  @Test
  void exemptionVolumeRemainingShouldReturnValueFromExemptionService() {
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(Optional.of(exemptionDetail("EX-700", 55.5d)));

    PermitExemptionVolumeRemainingRpcResponseDto response =
        service.getExemptionVolumeRemaining("EX-700");

    assertThat(response.exemptionVolumeRemaining()).isEqualTo(55.5d);
  }

  @Test
  void countryListShouldReturnSortedCountryItems() {
    when(repository.findAllCountryCodesRequired())
        .thenReturn(
            List.of(
                new CountryCodeRow("US", "United States", 2L, 2L),
                new CountryCodeRow("NZ", "New Zealand", 2L, 1L),
                new CountryCodeRow("CA", "Canada", 1L, 1L),
                new CountryCodeRow("DE", "Germany", 2L, 1L),
                new CountryCodeRow("GB", "United Kingdom", 0L, 1L)));

    PermitCountryListRpcResponseDto response = service.getCountryList();

    assertThat(response.countryList())
        .extracting(item -> item.code())
        .containsExactly("CA", "DE", "NZ", "US", "GB");
  }

  @Test
  void countryListShouldPreserveLegitimateEmptyOracleResult() {
    when(repository.findAllCountryCodesRequired()).thenReturn(List.of());

    PermitCountryListRpcResponseDto response = service.getCountryList();

    assertThat(response.countryList()).isEmpty();
  }

  @Test
  void countryListShouldPropagateOracleLookupFailure() {
    DataAccessResourceFailureException failure =
        new DataAccessResourceFailureException("country lookup unavailable");
    when(repository.findAllCountryCodesRequired()).thenThrow(failure);

    assertThatThrownBy(service::getCountryList).isSameAs(failure);
  }

  @Test
  void gbmsInvoiceHistoryShouldReturnLegacyFormattedRows() {
    when(repository.findGbmsInvoiceHistoryForDisplay("RCPT-1", 7000123L, true))
        .thenReturn(
            List.of(
                new GbmsInvoiceHistoryRow(
                    "GBMS-1",
                    null,
                    "GBMS-2",
                    7000123L,
                    125.0d,
                    LocalDate.of(2026, 3, 1),
                    LocalDate.of(2026, 3, 1),
                    LocalDate.of(2026, 3, 2))));

    List<PermitGbmsInvoiceHistoryItemRpcResponseDto> response =
        service.getGbmsInvoiceHistory("RCPT-1", 7000123L, true, permitNumber -> false);

    assertThat(response).hasSize(1);
    assertThat(response.get(0).gbmsInvoiceNumber()).isEqualTo("GBMS-1");
    assertThat(response.get(0).cancelledByInvoice()).isEmpty();
    assertThat(response.get(0).replacedByInvoice()).isEqualTo("GBMS-2");
    assertThat(response.get(0).invoiceAmount()).isEqualTo("125.00");
    assertThat(response.get(0).printedDate()).isEqualTo("2026-03-01");
    assertThat(response.get(0).entryDate()).isEqualTo("2026-03-01");
    assertThat(response.get(0).updateDate()).isEqualTo("2026-03-02");
  }

  @Test
  void gbmsInvoiceHistoryShouldRetainUnprintedZeroAndNegativeRows() {
    when(repository.findGbmsInvoiceHistoryForDisplay("RCPT-1", 7000123L, true))
        .thenReturn(
            List.of(
                new GbmsInvoiceHistoryRow(
                    "A007488",
                    null,
                    null,
                    7000123L,
                    0.0d,
                    null,
                    LocalDate.of(2022, 9, 29),
                    LocalDate.of(2022, 9, 29)),
                new GbmsInvoiceHistoryRow(
                    "A007321",
                    null,
                    null,
                    7000123L,
                    -1939.50d,
                    null,
                    LocalDate.of(2022, 2, 15),
                    LocalDate.of(2022, 2, 15))));

    List<PermitGbmsInvoiceHistoryItemRpcResponseDto> response =
        service.getGbmsInvoiceHistory("RCPT-1", 7000123L, true, permitNumber -> false);

    assertThat(response)
        .extracting(
            PermitGbmsInvoiceHistoryItemRpcResponseDto::gbmsInvoiceNumber,
            PermitGbmsInvoiceHistoryItemRpcResponseDto::invoiceAmount,
            PermitGbmsInvoiceHistoryItemRpcResponseDto::printedDate,
            PermitGbmsInvoiceHistoryItemRpcResponseDto::entryDate,
            PermitGbmsInvoiceHistoryItemRpcResponseDto::updateDate)
        .containsExactly(
            tuple("A007488", "0.00", "", "2022-09-29", "2022-09-29"),
            tuple("A007321", "-1939.50", "", "2022-02-15", "2022-02-15"));
  }

  @Test
  void gbmsInvoiceHistoryShouldPropagateOracleFailure() {
    DataAccessResourceFailureException failure =
        new DataAccessResourceFailureException("invoice history unavailable");
    when(repository.findGbmsInvoiceHistoryForDisplay("RCPT-1", 7000123L, true))
        .thenThrow(failure);

    assertThatThrownBy(
            () -> service.getGbmsInvoiceHistory("RCPT-1", 7000123L, true, permitNumber -> true))
        .isSameAs(failure);
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void gbmsInvoiceHistoryShouldKeepReceiptFallbackRowsOnlyForAnAccessiblePermit(
      boolean accessible) {
    when(repository.findGbmsInvoiceHistoryForDisplay("RCPT-OTHER", 7000123L, false))
        .thenReturn(
            List.of(
                new GbmsInvoiceHistoryRow(
                    "GBMS-9",
                    null,
                    null,
                    7000999L,
                    125.0d,
                    LocalDate.of(2026, 3, 1),
                    LocalDate.of(2026, 3, 1),
                    LocalDate.of(2026, 3, 2))));
    List<Long> checkedPermits = new java.util.ArrayList<>();

    List<PermitGbmsInvoiceHistoryItemRpcResponseDto> response =
        service.getGbmsInvoiceHistory(
            "RCPT-OTHER",
            7000123L,
            false,
            permitNumber -> {
              checkedPermits.add(permitNumber);
              return accessible;
            });

    assertThat(response)
        .extracting(PermitGbmsInvoiceHistoryItemRpcResponseDto::gbmsInvoiceNumber)
        .containsExactlyElementsOf(accessible ? List.of("GBMS-9") : List.of());
    assertThat(checkedPermits).containsExactly(7000999L);
  }

  @Test
  void createPermitFromExemptionShouldPersistAnAuthoritativeMinisterialLegacyShell() {
    stubValidMinisterialPermitCreationContext();
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation ->
                Optional.of(
                    withPermitNumber(invocation.getArgument(0), 7000123L)));

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption(" EX-700 ", " idir\\jsmith ");

    assertThat(response.success()).isTrue();
    assertThat(response.permitNumber()).isEqualTo(7000123L);
    assertThat(response.permitStatus()).isEqualTo("ACT");
    assertThat(response.message()).isEqualTo("The permit was created successfully.");

    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).insertPermitDetail(permitCaptor.capture(), eq("idir\\jsmith"));
    PermitMutationRow inserted = permitCaptor.getValue();
    assertThat(inserted.permitNumber()).isNull();
    assertThat(inserted.applicationDate()).isEqualTo(LexisBusinessTime.today());
    assertThat(inserted.expiryDate()).isEqualTo(LocalDate.of(2026, 12, 31));
    assertThat(inserted.permitStatusCode()).isEqualTo("ACT");
    assertThat(inserted.scaleMethodCode()).isEqualTo("W");
    assertThat(inserted.clientNumber()).isEqualTo("00077881");
    assertThat(inserted.clientLocationCode()).isEqualTo("01");
    assertThat(inserted.agentNumber()).isEqualTo("00077880");
    assertThat(inserted.agentLocationCode()).isEqualTo("02");
    assertThat(inserted.exemptionNumber()).isEqualTo("EX-700");
    assertThat(inserted.orgUnitNo()).isEqualTo(1835L);
    assertThat(inserted.growthTypeCode()).isEqualTo("S");
    assertThat(inserted.productTypeCode()).isEqualTo("T");
    assertThat(inserted.permitVolume()).isZero();
    assertThat(inserted.numberOfPieces()).isZero();
    assertThat(inserted.feeInLieuVolume()).isZero();
    assertThat(inserted.destinationCompanyName()).isNull();
    assertThat(inserted.transportName()).isNull();
    assertThat(inserted.estimatedShippingDate()).isNull();
    assertThat(inserted.receivedDate()).isNull();
    assertThat(inserted.permitIssueDate()).isNull();
    assertThat(inserted.countryCode()).isNull();
    assertThat(inserted.portOfExportCode()).isNull();
    assertThat(inserted.transportTypeCode()).isNull();
    verify(repository, never()).findPackagesByExemptionNumberRequired("EX-700");
    verifyNoScaleWrites();
    verify(repository, never()).updatePermitDetail(any(PermitMutationRow.class), any(), any());
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void createPermitFromExemptionShouldAttachOrderInCouncilScalesWithoutChangingApplicationStatus(
      boolean sharedFeeKey) {
    stubValidOrderInCouncilPermitCreationContext();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000456L, 1000457L));
    when(repository.findApplicationInfoByNumber(1000457L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000457L,
                    "EX-700",
                    1835L,
                    "00077881",
                    "01",
                    "00077880",
                    "02",
                    "T",
                    "S")));
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation ->
                Optional.of(
                    withPermitNumber(invocation.getArgument(0), 7000123L)));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(
            List.of(
                new PackageCandidateRow(1000456L, "PKG-903"),
                new PackageCandidateRow(1000457L, "PKG-904")));
    ScaleMutationRow first = scaleMutation("101", 1000456L, "PKG-903", null, entryTimestamp);
    ScaleMutationRow onAnotherPermit =
        scaleMutation("102", 1000456L, "PKG-903", 7000999L, entryTimestamp);
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(
            sharedFeeKey
                ? List.of(first, onAnotherPermit, sameFeeKeyAs(first, "104"))
                : List.of(first, onAnotherPermit));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000457L))
        .thenReturn(List.of(scaleMutation("103", 1000457L, "PKG-904", null, entryTimestamp)));
    if (sharedFeeKey) {
      stubExemptionBalanceRemaining("EX-700", 200.0d);
      stubFeeRecalcAfterEveryRowWrites();
    } else {
      stubScaleAttachWrites();
    }
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(scale("101", "TM1", "HEM", "J", 34.5d, 12L, "7000123", "PKG-903")));
    permitTotalsUpdateSucceeds();

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).withFailMessage("errors=%s", response.errors()).isTrue();
    if (sharedFeeKey) {
      verifyFeeRecalcAfterEveryRow(7000123L, "101", "104", "103");
    } else {
      verifyOneFeeRecalcOnLastAttachedRow(7000123L, "101", "103");
    }
    verify(repository).findScaleMutationDetailsByApplicationNumber(1000457L);
    verify(applicationReviewRepository, never())
        .updateStatusWithRemarkFromAllowedSources(anyLong(), any(), any(), any(), any());
  }

  @Test
  void createPermitFromExemptionShouldTakeTheOwnerAndAgentFromTheFirstPackageApplication() {
    stubValidOrderInCouncilPermitCreationContext();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000456L, 1000457L));
    ApplicationInfoRow packageApplication =
        permitCreationApplication(
            1000457L, "EX-700", 1908L, "00077999", "05", null, null, "T", "S");
    when(repository.findApplicationInfoByNumber(1000457L))
        .thenReturn(Optional.of(packageApplication));
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation ->
                Optional.of(withPermitNumber(invocation.getArgument(0), 7000123L)));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(
            List.of(
                new PackageCandidateRow(1000456L, "PKG-903"),
                new PackageCandidateRow(1000457L, "PKG-904")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L)).thenReturn(List.of());
    when(repository.findScaleMutationDetailsByApplicationNumber(1000457L))
        .thenReturn(List.of(scaleMutation("201", 1000457L, "PKG-904", null, entryTimestamp)));
    when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-904", 1000457L)));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(scale("201", "TM1", "HEM", "J", 34.5d, 12L, "7000123", "PKG-904")));
    permitTotalsUpdateSucceeds();

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> insertCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).insertPermitDetail(insertCaptor.capture(), eq("idir\\jsmith"));
    assertThat(insertCaptor.getValue().clientNumber()).isEqualTo("00077881");
    ArgumentCaptor<PermitMutationRow> updateCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository, atLeastOnce())
        .updatePermitDetail(updateCaptor.capture(), eq("idir\\jsmith"), isNull());
    PermitMutationRow clientUpdate = updateCaptor.getAllValues().get(0);
    assertThat(clientUpdate.clientNumber()).isEqualTo("00077999");
    assertThat(clientUpdate.clientLocationCode()).isEqualTo("05");
    assertThat(clientUpdate.agentNumber()).isNull();
    assertThat(clientUpdate.agentLocationCode()).isNull();
  }

  @Test
  void createPermitFromExemptionShouldRollBackWhenScaleAttachmentFails() {
    stubValidOrderInCouncilPermitCreationContext();
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation ->
                Optional.of(
                    withPermitNumber(invocation.getArgument(0), 7000123L)));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, "PKG-903", null)));
    when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(false);
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitMutationRpcResponseDto response =
        transactionalService(transactionManager)
            .createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("Unable to attach exemption scales to the new permit.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void createPermitFromExemptionShouldRollBackWhenInitialPermitTotalsCannotBeUpdated() {
    stubValidOrderInCouncilPermitCreationContext();
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation ->
                Optional.of(
                    withPermitNumber(invocation.getArgument(0), 7000123L)));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, "PKG-903", null)));
    when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(scale("101", "TM1", "HEM", "J", 34.5d, 12L, "7000123", "PKG-903")));
    when(repository.updatePermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith"), any()))
        .thenReturn(false);
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitMutationRpcResponseDto response =
        transactionalService(transactionManager)
            .createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("Unable to recalculate the new permit totals.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void createPermitFromExemptionShouldRejectAnInactiveMinisterialExemption() {
    stubPermitCreationExemption(
        "EX-700", "M", "EXP", "00077881", "00077880");

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("A new permit can only be created from an active exemption.");
    verify(repository, never()).findApplicationInfoByNumber(anyLong());
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void createPermitFromExemptionShouldRequireAtLeastOneMinisterialApplication() {
    stubPermitCreationExemption(
        "EX-700", "M", "ACT", "00077881", "00077880");
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of());

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "A Ministerial exemption must have at least one linked application before a permit can be created.");
    verify(repository, never()).findApplicationInfoByNumber(anyLong());
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void createPermitFromExemptionShouldNotRequireAnApplicationStatus() {
    stubValidMinisterialPermitCreationContext();
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation ->
                Optional.of(withPermitNumber(invocation.getArgument(0), 7000123L)));

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verify(applicationReviewRepository, never())
        .updateStatusWithRemarkFromAllowedSources(any(), any(), any(), any(), any());
  }

  @Test
  void createPermitFromExemptionShouldTakeTheContextFromTheLowestApplicationNumber() {
    stubValidMinisterialPermitCreationContext();
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000457L, 1000456L));
    when(repository.findApplicationInfoByNumber(1000457L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000457L,
                    "EX-700",
                    1908L,
                    "00077881",
                    "03",
                    "00077880",
                    "04",
                    "L",
                    "O")));
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation ->
                Optional.of(withPermitNumber(invocation.getArgument(0), 7000123L)));

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.permitNumber()).isEqualTo(7000123L);
    ArgumentCaptor<PermitMutationRow> insertCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).insertPermitDetail(insertCaptor.capture(), eq("idir\\jsmith"));
    PermitMutationRow inserted = insertCaptor.getValue();
    assertThat(inserted.orgUnitNo()).isEqualTo(1835L);
    assertThat(inserted.clientLocationCode()).isEqualTo("01");
    assertThat(inserted.agentLocationCode()).isEqualTo("02");
    assertThat(inserted.growthTypeCode()).isEqualTo("S");
    assertThat(inserted.productTypeCode()).isEqualTo("T");
  }

  @Test
  void createPermitFromExemptionShouldTakeTheAgentFromTheLowestApplicationWhenTheExemptionShowsAnother() {
    stubMinisterialPermitCreationContext(
        "00077881",
        "00162572",
        permitCreationApplication(
            1000456L, "EX-700", 1835L, "00077881", "01", null, null, "T", "S"));
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000457L, 1000456L));
    when(repository.findApplicationInfoByNumber(1000457L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000457L, "EX-700", 1835L, "00077881", "01", "00162572", "00", "T", "S")));
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation ->
                Optional.of(withPermitNumber(invocation.getArgument(0), 7000123L)));

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.errors()).isEmpty();
    ArgumentCaptor<PermitMutationRow> insertCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).insertPermitDetail(insertCaptor.capture(), eq("idir\\jsmith"));
    PermitMutationRow inserted = insertCaptor.getValue();
    assertThat(inserted.clientNumber()).isEqualTo("00077881");
    assertThat(inserted.agentNumber()).isNull();
    assertThat(inserted.agentLocationCode()).isNull();
  }

  @Test
  void createPermitFromExemptionShouldAllowApplicationsThatDifferInOwnerRegionAndClassification() {
    stubValidOrderInCouncilPermitCreationContext();
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000456L, 1000457L));
    when(repository.findApplicationInfoByNumber(1000457L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000457L,
                    "EX-700",
                    1908L,
                    "00077999",
                    "05",
                    null,
                    null,
                    "L",
                    "O")));
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation ->
                Optional.of(withPermitNumber(invocation.getArgument(0), 7000123L)));

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> insertCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).insertPermitDetail(insertCaptor.capture(), eq("idir\\jsmith"));
    assertThat(insertCaptor.getValue().clientNumber()).isEqualTo("00077881");
    assertThat(insertCaptor.getValue().orgUnitNo()).isEqualTo(1835L);
  }

  @Test
  void createPermitFromExemptionShouldRejectBlanketOicCreation() {
    stubPermitCreationExemption("BOIC-1", "B", "ACT", null, null);

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("BOIC-1", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Only a Ministerial or Order in Council exemption can use the one-step permit creation action.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void createPermitFromExemptionShouldPersistAnOrderInCouncilPermitFromApplicationContext() {
    stubPermitCreationExemption("OIC-1", "O", "ACT", null, null);
    when(repository.findApplicationNumbersByExemptionNumberRequired("OIC-1"))
        .thenReturn(List.of(1000456L));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000456L,
                    "OIC-1",
                    1835L,
                    "00077881",
                    "01",
                    "00077880",
                    "02",
                    "T",
                    "S")));
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation ->
                Optional.of(withPermitNumber(invocation.getArgument(0), 7000123L)));

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("OIC-1", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).insertPermitDetail(permitCaptor.capture(), eq("idir\\jsmith"));
    assertThat(permitCaptor.getValue().exemptionNumber()).isEqualTo("OIC-1");
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00077881");
    assertThat(permitCaptor.getValue().clientLocationCode()).isEqualTo("01");
    assertThat(permitCaptor.getValue().orgUnitNo()).isEqualTo(1835L);
  }

  @Test
  void createPermitFromExemptionShouldFailClosedWhenApplicationContextIsMissing() {
    stubValidMinisterialPermitCreationContext();
    when(repository.findApplicationInfoByNumber(1000456L)).thenReturn(Optional.empty());

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("The permit application context could not be verified.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void addPermitShouldAllowBlankDatesOnAnActiveBlanketOicDraft() {
    stubPermitCreationExemption("BOIC-1", "B", "ACT", null, null);
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation -> Optional.of(withPermitNumber(invocation.getArgument(0), 7000123L)));

    PermitMutationRpcResponseDto response =
        service.addPermit(
            permitMutationRequest(
                "BOIC-1",
                "00070001",
                "00070002",
                null,
                "ACT",
                "2026-05-27",
                "",
                "",
                "S",
                "S",
                "0",
                "0",
                "1909"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).insertPermitDetail(permitCaptor.capture(), eq("idir\\jsmith"));
    assertThat(permitCaptor.getValue().applicationDate()).isEqualTo(LocalDate.of(2026, 5, 27));
    assertThat(permitCaptor.getValue().permitIssueDate()).isNull();
    assertThat(permitCaptor.getValue().expiryDate()).isNull();
  }

  @Test
  void addPermitShouldLeaveBlanketOicAgeClassAndProductTypeBlankBeforeItHasAPackage() {
    stubPermitCreationExemption("BOIC-1", "B", "ACT", null, null);
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation -> Optional.of(withPermitNumber(invocation.getArgument(0), 7000123L)));

    PermitMutationRpcResponseDto response =
        service.addPermit(
            permitMutationRequest(
                "BOIC-1",
                "00070001",
                "00070002",
                null,
                "ACT",
                "2026-05-27",
                "",
                "",
                null,
                null,
                "0",
                "0",
                "1909"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).insertPermitDetail(permitCaptor.capture(), eq("idir\\jsmith"));
    assertThat(permitCaptor.getValue().growthTypeCode()).isNull();
    assertThat(permitCaptor.getValue().productTypeCode()).isNull();
  }

  @Test
  void addPermitShouldAllowZeroBlanketOicRequestLimitsOnAnActiveDraft() {
    stubPermitCreationExemption("BOIC-1", "B", "ACT", null, null);
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation -> Optional.of(withPermitNumber(invocation.getArgument(0), 7000123L)));

    PermitMutationRpcResponseDto response =
        service.addPermit(
            permitMutationRequest(
                "BOIC-1",
                "00070001",
                "00070002",
                null,
                "ACT",
                "2026-05-27",
                "",
                "",
                null,
                null,
                "0",
                "0",
                "1909"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).insertPermitDetail(permitCaptor.capture(), eq("idir\\jsmith"));
    assertThat(permitCaptor.getValue().oicRequestPieces()).isZero();
    assertThat(permitCaptor.getValue().oicRequestVolume()).isZero();
  }

  @Test
  void addPermitShouldAllowBlanketOicRegionWithinTheExemptionArea() {
    stubPermitCreationExemption("BOIC-1", "B", "ACT", null, null);
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation -> Optional.of(withPermitNumber(invocation.getArgument(0), 7000123L)));

    PermitMutationRpcResponseDto response =
        service.addPermit(blanketOicCreateRequest("0", "0", "1910"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).insertPermitDetail(permitCaptor.capture(), eq("idir\\jsmith"));
    assertThat(permitCaptor.getValue().orgUnitNo()).isEqualTo(1910L);
  }

  @Test
  void addPermitShouldRejectMissingBlanketOicRequestLimits() {
    stubPermitCreationExemption("BOIC-1", "B", "ACT", null, null);

    PermitMutationRpcResponseDto response =
        service.addPermit(blanketOicCreateRequest(null, null, "1909"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactlyInAnyOrder(
            "Permit request pieces is required.", "Permit request volume is required.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void addPermitShouldRejectBlankBlanketOicRequestLimits() {
    stubPermitCreationExemption("BOIC-1", "B", "ACT", null, null);

    PermitMutationRpcResponseDto response =
        service.addPermit(blanketOicCreateRequest(" ", "", "1909"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactlyInAnyOrder(
            "Permit request pieces is required.", "Permit request volume is required.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void addPermitShouldRejectBlanketOicRegionOutsideTheExemptionArea() {
    stubPermitCreationExemption("BOIC-1", "B", "ACT", null, null);

    PermitMutationRpcResponseDto response =
        service.addPermit(blanketOicCreateRequest("0", "0", "1903"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("The selected region is not available for this exemption.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void addPermitShouldAllowBlanketOicRegionFromAnyAreaGroupOfTheExemption() {
    stubPermitCreationExemption("BOIC-1", "B", "ACT", null, null);
    when(exemptionDetailsRpcRepository.findExemptionOrgUnitNumbers("BOIC-1"))
        .thenReturn(List.of(1903L, 1909L));
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation -> Optional.of(withPermitNumber(invocation.getArgument(0), 7000123L)));

    PermitMutationRpcResponseDto response =
        service.addPermit(blanketOicCreateRequest("0", "0", "1909"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).insertPermitDetail(permitCaptor.capture(), eq("idir\\jsmith"));
    assertThat(permitCaptor.getValue().orgUnitNo()).isEqualTo(1909L);
  }

  @Test
  void addPermitShouldRejectBlanketOicRegionInNoAreaGroupOfTheExemption() {
    stubPermitCreationExemption("BOIC-1", "B", "ACT", null, null);
    when(exemptionDetailsRpcRepository.findExemptionOrgUnitNumbers("BOIC-1"))
        .thenReturn(List.of(1903L, 1909L));

    PermitMutationRpcResponseDto response =
        service.addPermit(blanketOicCreateRequest("0", "0", "1905"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("The selected region is not available for this exemption.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void addPermitShouldFailClosedWhenBlanketOicRegionContextIsUnrecognized() {
    stubPermitCreationExemption("BOIC-1", "B", "ACT", null, null);
    when(exemptionDetailsRpcRepository.findExemptionOrgUnitNumbers("BOIC-1"))
        .thenReturn(List.of(1999L));

    PermitMutationRpcResponseDto response =
        service.addPermit(blanketOicCreateRequest("0", "0", "1909"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("No recognized region is available for this exemption.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void addPermitShouldFailClosedWhenBlanketOicRegionContextIsEmpty() {
    stubPermitCreationExemption("BOIC-1", "B", "ACT", null, null);
    when(exemptionDetailsRpcRepository.findExemptionOrgUnitNumbers("BOIC-1"))
        .thenReturn(List.of());

    PermitMutationRpcResponseDto response =
        service.addPermit(blanketOicCreateRequest("0", "0", "1909"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("No recognized region is available for this exemption.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void addPermitShouldPersistProvidedBlanketOicDates() {
    stubPermitCreationExemption("BOIC-1", "B", "ACT", null, null);
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation -> Optional.of(withPermitNumber(invocation.getArgument(0), 7000123L)));

    PermitMutationRpcResponseDto response =
        service.addPermit(
            permitMutationRequest(
                "BOIC-1",
                "00070001",
                "00070002",
                null,
                "ACT",
                "2026-05-27",
                "2026-05-28",
                "2026-06-27",
                "S",
                "S",
                "0",
                "0",
                "1909"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).insertPermitDetail(permitCaptor.capture(), eq("idir\\jsmith"));
    assertThat(permitCaptor.getValue().permitIssueDate()).isEqualTo(LocalDate.of(2026, 5, 28));
    assertThat(permitCaptor.getValue().expiryDate()).isEqualTo(LocalDate.of(2026, 6, 27));
  }

  @ParameterizedTest
  @CsvSource({
    "permitIssueDate,Permit issue date",
    "permitExpiryDate,Permit expiry date"
  })
  void addPermitShouldRejectMalformedBlanketOicDates(String fieldName, String fieldLabel) {
    stubPermitCreationExemption("BOIC-1", "B", "ACT", null, null);
    String issueDate = "permitIssueDate".equals(fieldName) ? "02/30/2024" : "";
    String expiryDate = "permitExpiryDate".equals(fieldName) ? "02/30/2024" : "";

    PermitMutationRpcResponseDto response =
        service.addPermit(
            permitMutationRequest(
                "BOIC-1",
                "00070001",
                "00070002",
                null,
                "ACT",
                "2026-05-27",
                issueDate,
                expiryDate,
                "S",
                "S",
                "0",
                "0",
                "1909"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly(fieldLabel + " must be a valid date.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void createPermitFromExemptionShouldFailClosedWhenApplicationContextIsMismatched() {
    stubValidMinisterialPermitCreationContext();
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000457L,
                    "EX-OTHER",
                    1835L,
                    "00077881",
                    "01",
                    "00077880",
                    "02",
                    "T",
                    "S")));

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("The permit application context could not be verified.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void createPermitFromExemptionShouldFailClosedForAMissingOwnerBinding() {
    stubMinisterialPermitCreationContext(
        "00077881",
        "00077880",
        permitCreationApplication(
            1000456L,
            "EX-700",
            1835L,
            null,
            null,
            null,
            null,
            "T",
            "S"));

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "The permit owner does not match the selected exemption.",
            "The application owner and location could not be verified.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void createPermitFromExemptionShouldFailClosedForAnUnexpectedOwnerBinding() {
    stubMinisterialPermitCreationContext(
        null, null, permitCreationApplication());

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("The permit owner does not match the selected exemption.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void createPermitFromExemptionShouldFailClosedForMissingClientAgentAndRegionContext() {
    stubValidMinisterialPermitCreationContext();
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000456L,
                    "EX-700",
                    null,
                    null,
                    null,
                    "00077880",
                    null,
                    "T",
                    "S")));

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains(
            "The application region could not be verified.",
            "The application owner and location could not be verified.",
            "The application agent and location could not be verified.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void createPermitFromExemptionShouldFailClosedForAMismatchedOwnerBinding() {
    stubValidMinisterialPermitCreationContext();
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000456L,
                    "EX-700",
                    1835L,
                    "00099991",
                    "01",
                    "00099992",
                    "02",
                    "T",
                    "S")));

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("The permit owner does not match the selected exemption.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void createPermitFromExemptionShouldFailClosedForInvalidClientLocations() {
    stubValidMinisterialPermitCreationContext();
    when(clientLookupService.getClientDataRequired("00077881", "01"))
        .thenReturn(Optional.empty());
    when(clientLookupService.getClientDataRequired("00077880", "02"))
        .thenReturn(Optional.empty());

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "The application owner and location could not be verified.",
            "The application agent and location could not be verified.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void createPermitFromExemptionShouldFailClosedForInvalidLegacyCodes() {
    stubValidMinisterialPermitCreationContext();
    when(repository.isPermitStatusCodeValidRequired("ACT")).thenReturn(false);
    when(repository.isScaleMethodCodeValidRequired("W")).thenReturn(false);
    when(repository.findGrowthTypeDescription("S")).thenReturn(Optional.empty());
    when(repository.findProductTypeDescription("T")).thenReturn(Optional.empty());

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "The active permit status code could not be verified.",
            "The weight scale method code could not be verified.",
            "The application growth type could not be verified.",
            "The application product type could not be verified.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void createPermitFromExemptionShouldRollBackWhenInsertReturnsNoRow() {
    stubValidMinisterialPermitCreationContext();
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenReturn(Optional.empty());
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitMutationRpcResponseDto response =
        transactionalService(transactionManager)
            .createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("Unable to create permit.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void createPermitFromExemptionShouldRollBackWhenInsertedRowDoesNotMatch() {
    stubValidMinisterialPermitCreationContext();
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenReturn(Optional.of(permitMutationRow()));
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitMutationRpcResponseDto response =
        transactionalService(transactionManager)
            .createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("Unable to create permit.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void addPermitShouldNormalizeAcceptedOracleDecimalsBeforePersistence() {
    PermitMutationRequestDto request =
        new PermitMutationRequestDto(
            "7000123",
            "ACT",
            "2026-05-27",
            "2026-05-27",
            "2026-06-27",
            null,
            "EX-700",
            "Acme Lumber",
            "US",
            "S",
            "Hauler 1",
            "2026-06-01",
            "VA",
            null,
            null,
            null,
            "S",
            "9999999.994",
            "25",
            "1835",
            "00070001",
            "01",
            "00070002",
            "02",
            null,
            null,
            null,
            null,
            "S",
            "T",
            "true",
            "1.001",
            "Legacy rounded fee");
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00070001", "00070002")));
    when(repository.findExemptionExpiryDate("EX-700"))
        .thenReturn(Optional.of(LocalDate.of(2026, 6, 27)));
    when(repository.insertPermitDetail(
            org.mockito.ArgumentMatchers.any(PermitMutationRow.class),
            org.mockito.ArgumentMatchers.eq("idir\\jsmith")))
        .thenReturn(
            Optional.of(
                new PermitMutationRow(
                    7000123L,
                    "Acme Lumber",
                    "Hauler 1",
                    LocalDate.of(2026, 6, 1),
                    null,
                    LocalDate.of(2026, 5, 27),
                    LocalDate.of(2026, 5, 27),
                    LocalDate.of(2026, 5, 27),
                    null,
                    LocalDate.of(2026, 6, 27),
                    9_999_999.99d,
                    25L,
                    0L,
                    null,
                    null,
                    "idir\\jsmith",
                    null,
                    "S",
                    "W",
                    "00070001",
                    "01",
                    "00070002",
                    "02",
                    "EX-700",
                    1835L,
                    "VA",
                    "ACT",
                    "S",
                    "US",
                    1.0d,
                    "Legacy rounded fee",
                    null,
                    null,
                    null,
                    "T")));

    PermitMutationRpcResponseDto response = service.addPermit(request, "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.permitNumber()).isEqualTo(7000123L);
    assertThat(response.permitStatus()).isEqualTo("ACT");
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).insertPermitDetail(permitCaptor.capture(), eq("idir\\jsmith"));
    assertThat(permitCaptor.getValue().permitVolume()).isEqualTo(9_999_999.99d);
    assertThat(permitCaptor.getValue().overrideFee()).isEqualTo(1.0d);
  }

  @Test
  void addPermitShouldTakeTheContextFromTheLowestApplicationNumber() {
    PermitMutationRequestDto request =
        permitMutationRequest("EX-700", "00070001", "00070002", null);
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00070001", "00070002")));
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000457L, 1000456L));
    when(repository.findApplicationInfoByNumber(1000457L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000457L,
                    "EX-700",
                    1908L,
                    "00070001",
                    "01",
                    "00070002",
                    "02",
                    "L",
                    "O")));
    when(repository.findExemptionExpiryDate("EX-700"))
        .thenReturn(Optional.of(LocalDate.of(2026, 6, 27)));
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenReturn(Optional.empty());

    service.addPermit(request, "idir\\jsmith");

    ArgumentCaptor<PermitMutationRow> insertCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).insertPermitDetail(insertCaptor.capture(), eq("idir\\jsmith"));
    assertThat(insertCaptor.getValue().orgUnitNo()).isEqualTo(1835L);
    assertThat(insertCaptor.getValue().growthTypeCode()).isEqualTo("S");
    assertThat(insertCaptor.getValue().productTypeCode()).isEqualTo("T");
  }

  @Test
  void addPermitShouldRollBackWhenInsertReturnsNoRow() {
    PermitMutationRequestDto request =
        permitMutationRequest("EX-700", "00070001", "00070002", null);
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00070001", "00070002")));
    when(repository.findExemptionExpiryDate("EX-700"))
        .thenReturn(Optional.of(LocalDate.of(2026, 6, 27)));
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenReturn(Optional.empty());
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitMutationRpcResponseDto response =
        transactionalService(transactionManager).addPermit(request, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("Unable to save permit.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void addPermitShouldRollBackWhenInsertReturnsMapperZeroId() {
    PermitMutationRequestDto request =
        permitMutationRequest("EX-700", "00070001", "00070002", null);
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00070001", "00070002")));
    when(repository.findExemptionExpiryDate("EX-700"))
        .thenReturn(Optional.of(LocalDate.of(2026, 6, 27)));
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenReturn(Optional.of(permitMutationRow(0L, "ACT")));
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitMutationRpcResponseDto response =
        transactionalService(transactionManager).addPermit(request, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("Unable to save permit.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void addPermitShouldRejectAnInvalidCountryBeforeInsert() {
    PermitMutationRequestDto request =
        permitMutationRequest("EX-700", "00070001", "00070002", null);
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00070001", "00070002")));
    when(repository.findExemptionExpiryDate("EX-700"))
        .thenReturn(Optional.of(LocalDate.of(2026, 6, 27)));
    when(repository.isCountryCodeValidRequired("US")).thenReturn(false);

    PermitMutationRpcResponseDto response = service.addPermit(request, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("A valid country code is required.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void addPermitShouldRejectAnInvoiceBoundaryStatus() {
    PermitMutationRequestDto request =
        permitMutationRequest(
            "EX-700", "00070001", "00070002", null, "COM");
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00070001", "00070002")));
    when(repository.findExemptionExpiryDate("EX-700"))
        .thenReturn(Optional.of(LocalDate.of(2026, 6, 27)));

    PermitMutationRpcResponseDto response = service.addPermit(request, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).contains("A new permit must have active status.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void addPermitShouldFailClosedWhenTheAuthoritativeExemptionIsMissing() {
    PermitMutationRequestDto request =
        permitMutationRequest("EX-700", "00070001", "00070002", null);
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700")).thenReturn(Optional.empty());

    PermitMutationRpcResponseDto response = service.addPermit(request, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).contains("A valid exemption number is required.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void addPermitShouldRequireAnActiveExemption() {
    PermitMutationRequestDto request =
        permitMutationRequest("EX-700", "00070001", "00070002", null);
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClientsAndStatus(
                    "EX-700", "M", "EXP", "00070001", "00070002")));

    PermitMutationRpcResponseDto response = service.addPermit(request, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains("A new permit can only be created from an active exemption.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void addPermitShouldRequireMinisterialApplications() {
    PermitMutationRequestDto request =
        permitMutationRequest("EX-700", "00070001", "00070002", null);
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00070001", "00070002")));
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of());

    PermitMutationRpcResponseDto response = service.addPermit(request, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains(
            "A Ministerial exemption must have at least one linked application before a permit can be created.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void addPermitShouldNotRequireAnApplicationStatus() {
    PermitMutationRequestDto request =
        permitMutationRequest("EX-700", "00070001", "00070002", null);
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00070001", "00070002")));
    when(repository.findExemptionExpiryDate("EX-700"))
        .thenReturn(Optional.of(LocalDate.of(2026, 6, 27)));
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenReturn(Optional.empty());

    PermitMutationRpcResponseDto response = service.addPermit(request, "idir\\jsmith");

    assertThat(response.errors()).containsExactly("Unable to save permit.");
    verify(repository).insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith"));
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
  }

  @Test
  void addPermitShouldRejectAnUnsupportedExemptionType() {
    PermitMutationRequestDto request =
        permitMutationRequest("EX-FED", "00070001", "00070002", null);
    when(repository.findExemptionTypeCode("EX-FED")).thenReturn(Optional.of("F"));
    when(exemptionService.findByExemptionNumber("EX-FED"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-FED", "F", "00070001", "00070002")));

    PermitMutationRpcResponseDto response = service.addPermit(request, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains("The exemption type or identity could not be verified.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void addPermitShouldRejectClientDetailsBoundToAnotherExemption() {
    PermitMutationRequestDto request =
        permitMutationRequest("EX-700", "00070001", "00070002", null);
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00099999", "00070002")));

    PermitMutationRpcResponseDto response = service.addPermit(request, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains("The permit owner does not match the selected exemption.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void addPermitShouldRejectAPreassignedOicApplication() {
    PermitMutationRequestDto request =
        permitMutationRequest("BOIC-1", "00070001", null, "1000999");
    when(repository.findExemptionTypeCode("BOIC-1")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("BOIC-1"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients("BOIC-1", "B", null, null)));

    PermitMutationRpcResponseDto response = service.addPermit(request, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains(
            "The OIC application relationship is assigned when the first Blanket OIC package is created.");
    verify(repository, never()).insertPermitDetail(any(), any());
  }

  @Test
  void updatePermitShouldKeepTheCurrentExemptionWhenTheRequestOmitsIt() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest(null, null, null, null), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().exemptionNumber()).isEqualTo("EX-700");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " "})
  void updatePermitShouldRejectExplicitBlankStatusBeforeWriting(String permitStatus) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(invoiceMaterialChangeRequest(permitStatus, "US"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("A valid permit status code is required.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @ParameterizedTest
  @CsvSource({
    "permitSubmitDate,Permit submit date",
    "permitIssueDate,Permit issue date",
    "permitExpiryDate,Permit expiry date",
    "permitRequestDate,Permit request date",
    "estimatedShippingDate,Estimated shipping date"
  })
  void updatePermitShouldRejectMalformedSubmittedDates(
      String fieldName, String fieldLabel) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));

    PermitMutationRpcResponseDto response =
        service.updatePermit(malformedPermitDateUpdateRequest(fieldName), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(fieldLabel + " must be a valid date.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldAllowAnOrderInCouncilExemption() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    stubPermitCreationExemption("EX-700", "O", "ACT", null, null);
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest(null, null, null, null), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository)
        .updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
  }

  @Test
  void updatePermitShouldTreatStoredZeroOverrideAsDisabledWhenTheRequestOmitsIt() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRowWithOverride(0.0d, null)));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest(null, null, null, null), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().overrideFee()).isNull();
  }

  @Test
  void updatePermitShouldRejectExpiredCanonicalPermitWithoutWriting() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("EXP")));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("ACT", "42", "forged resurrection"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("Expired permits are read-only.");
    verify(repository, never()).findExemptionTypeCode(any());
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldPersistInteriorCompletionWithoutReceiptAsPaymentPending() {
    stubInvoiceOrchestration();
    stubNonCanadianInvoiceSnapshot(1903L);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(interiorPermitMutationRowWithReceipt()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("COM", "42", "Legacy notes", "", "1903"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.permitStatus()).isEqualTo("PPD");
    assertThat(response.warnings())
        .containsExactly(ProvincialPermitMutationValidator.PAYMENT_PENDING_WARNING);
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitStatusCode()).isEqualTo("PPD");
    assertThat(permitCaptor.getValue().receiptNumber()).isNull();
  }

  @Test
  void updatePermitShouldDeriveNormalPermitClientsFromFirstLinkedPackageApplication() {
    PermitMutationRow current = permitMutationRowWithClearableFields();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00070001", "00070002")));
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-902", 1000457L)));
    when(repository.findApplicationInfoByNumber(1000457L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000457L,
                    "EX-700",
                    1835L,
                    "00070001",
                    "03",
                    "00070002",
                    "04",
                    "T",
                    "S")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(clearOptionalPermitStringsRequest(), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().otherPortOfExport()).isNull();
    assertThat(permitCaptor.getValue().remarks()).isNull();
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00070001");
    assertThat(permitCaptor.getValue().clientLocationCode()).isEqualTo("03");
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo("00070002");
    assertThat(permitCaptor.getValue().agentLocationCode()).isEqualTo("04");
    assertThat(permitCaptor.getValue().overrideComment()).isNull();
  }

  @Test
  void updatePermitShouldSaveTheFirstPackageApplicationAgentWhenTheMinisterialExemptionShowsAnother() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00162572")));
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-902", 1000457L)));
    when(repository.findApplicationInfoByNumber(1000457L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000457L,
                    "EX-700",
                    1835L,
                    "00077881",
                    "01",
                    "00077880",
                    "01",
                    "T",
                    "S")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(updatePermitRequest(null, null, null, null), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.errors()).isEmpty();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00077881");
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo("00077880");
    assertThat(permitCaptor.getValue().agentLocationCode()).isEqualTo("01");
  }

  @Test
  void updatePermitShouldPreserveNormalPermitClientsWhenNoLinkedPackageExists() {
    PermitMutationRow current = permitMutationRow();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.empty());
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(updatePermitRequest(null, null, null, null), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo(current.clientNumber());
    assertThat(permitCaptor.getValue().clientLocationCode()).isEqualTo(current.clientLocationCode());
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo(current.agentNumber());
    assertThat(permitCaptor.getValue().agentLocationCode())
        .isEqualTo(current.agentLocationCode());
  }

  @Test
  void updatePermitShouldFailWithoutWritingWhenFirstLinkedPackageApplicationIsMissing() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-902", 1000457L)));
    when(repository.findApplicationInfoByNumber(1000457L)).thenReturn(Optional.empty());

    PermitMutationRpcResponseDto response =
        service.updatePermit(updatePermitRequest(null, null, null, null), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("The first linked package application could not be loaded.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldPreserveBlanketOicClientIdentitiesAndPersistLocations() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(applicationDetailsRpcService.synchronizeApplicationOwner(
            1000999L, "00077881", "03", "idir\\jsmith"))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest(null, "00099999", "03", "00099998", "04", null),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00077881");
    assertThat(permitCaptor.getValue().clientLocationCode()).isEqualTo("03");
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo("00077880");
    assertThat(permitCaptor.getValue().agentLocationCode()).isEqualTo("04");
    verify(applicationDetailsRpcService)
        .synchronizeApplicationOwner(1000999L, "00077881", "03", "idir\\jsmith");
  }

  @Test
  void updatePermitShouldRemoveTheSavedBlanketOicAgentOnlyWithAgentChangeAuthority() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(exemptionDetailWithClients("EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    service.updatePermit(
        updatePermitRequest(null, "00077881", "01", "", "", null), "idir\\jsmith");
    service.updatePermitWithAgentChange(
        updatePermitRequest(null, "00077881", "01", "00099998", "04", null), "idir\\jsmith");
    PermitMutationRpcResponseDto response =
        service.updatePermitWithAgentChange(
            updatePermitRequest(null, "00077881", "01", "", "", null), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository, times(3))
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getAllValues())
        .extracting(PermitMutationRow::agentNumber, PermitMutationRow::agentLocationCode)
        .containsExactly(tuple("00077880", "01"), tuple("00077880", "04"), tuple(null, null));
    verify(applicationDetailsRpcService, never())
        .synchronizeApplicationOwner(any(), any(), any(), any());
  }

  @Test
  void updatePermitShouldAddABlanketOicAgentOnlyWithAgentChangeAuthority() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(withoutAgent(blanketOicPermitMutationRow())));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(Optional.of(exemptionDetailWithClients("EX-700", "B", "00077881", null)));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    PermitMutationRequestDto request =
        updatePermitRequest(null, "00077881", "01", "00099998", "04", null);

    PermitMutationRpcResponseDto refused = service.updatePermit(request, "idir\\jsmith");
    PermitMutationRpcResponseDto response =
        service.updatePermitWithAgentChange(request, "idir\\jsmith");

    assertThat(refused.success()).isFalse();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo("00099998");
    assertThat(permitCaptor.getValue().agentLocationCode()).isEqualTo("04");
    verify(clientLookupService).getClientDataRequired("00099998", "04");
    verify(applicationDetailsRpcService, never())
        .synchronizeApplicationOwner(any(), any(), any(), any());
  }

  @ParameterizedTest
  @CsvSource({"true,,", "false,00099998,04"})
  void updatePermitWithAgentChangeShouldKeepTheSavedBlanketOicOwnerWhenTheAgentChanges(
      boolean savedAgent, String agentNumber, String agentLocationCode) {
    PermitMutationRow current = blanketOicPermitMutationRow();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(savedAgent ? current : withoutAgent(current)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(exemptionDetailWithClients("EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermitWithAgentChange(
            updatePermitRequest(
                null,
                "00055555",
                "01",
                agentNumber == null ? "" : agentNumber,
                agentLocationCode == null ? "" : agentLocationCode,
                null),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00077881");
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo(agentNumber);
    assertThat(permitCaptor.getValue().agentLocationCode()).isEqualTo(agentLocationCode);
    verify(applicationDetailsRpcService, never())
        .synchronizeApplicationOwner(any(), any(), any(), any());
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void updatePermitWithAgentChangeShouldRefuseAddingOrRemovingACompletedBlanketOicPermitAgent(
      boolean savedAgent) {
    PermitMutationRow current = blanketOicPermitMutationRowWithStatus("COM");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(savedAgent ? current : withoutAgent(current)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(exemptionDetailWithClients("EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermitWithAgentChange(
            savedAgent
                ? updatePermitRequest(null, "00077881", "01", "", "", null)
                : updatePermitRequest(null, "00077881", "01", "00099998", "04", null),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly(INVOICE_DETAILS_LOCKED_MESSAGE);
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @ParameterizedTest
  @CsvSource({"true,,", "false,00099998,04"})
  void updatePermitWithAgentChangeShouldAddOrRemoveThePaymentPendingBlanketOicPermitAgent(
      boolean savedAgent, String agentNumber, String agentLocationCode) {
    PermitMutationRow current = blanketOicPermitMutationRowWithStatus("PPD");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(savedAgent ? current : withoutAgent(current)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(exemptionDetailWithClients("EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermitWithAgentChange(
            updatePermitRequest(
                null,
                "00077881",
                "01",
                agentNumber == null ? "" : agentNumber,
                agentLocationCode == null ? "" : agentLocationCode,
                null),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitStatusCode()).isEqualTo("PPD");
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00077881");
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo(agentNumber);
    assertThat(permitCaptor.getValue().agentLocationCode()).isEqualTo(agentLocationCode);
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @ParameterizedTest
  @ValueSource(strings = {"ACT", "PPD"})
  void updatePermitShouldDropTheMinisterialAgentWithItsSubmittedLocationOnceTheApplicationHasNone(
      String status) {
    stubMinisterialApplicationClients("00077881", "01", null, null);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow(status)));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            withClientLocations(formCheckRequest(status, "42", "New notes"), "01", "01"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().remarks()).isEqualTo("New notes");
    assertThat(permitCaptor.getValue().agentNumber()).isNull();
    assertThat(permitCaptor.getValue().agentLocationCode()).isNull();
  }

  @Test
  void updatePermitShouldCompleteAPaymentPendingMinisterialPermitWhoseApplicationAgentWasRemoved() {
    stubMinisterialApplicationClients("00077881", "01", null, null);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                permitMutationRowWithIssueAndReceipt("PPD", LocalDate.of(2026, 3, 16), null)));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            withClientLocations(
                formCheckRequest("COM", "42", "Legacy notes", "RCPT-200"), "01", "01"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitStatusCode()).isEqualTo("COM");
    assertThat(permitCaptor.getValue().receiptNumber()).isEqualTo("RCPT-200");
    assertThat(permitCaptor.getValue().agentNumber()).isNull();
    assertThat(permitCaptor.getValue().agentLocationCode()).isNull();
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @Test
  void updatePermitShouldGiveAPaymentPendingMinisterialPermitTheAgentAddedToItsApplication() {
    stubMinisterialApplicationClients("00077881", "01", "00099998", "04");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(withoutAgent(permitMutationRow("PPD"))));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            withClientLocations(formCheckRequest("PPD", "42", "Legacy notes"), "01", ""),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitStatusCode()).isEqualTo("PPD");
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo("00099998");
    assertThat(permitCaptor.getValue().agentLocationCode()).isEqualTo("04");
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @Test
  void updatePermitShouldRefuseAKeptAgentLocationChangeOnAPaymentPendingPermit() {
    stubMinisterialApplicationClients("00077881", "01", "00077880", "01");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("PPD")));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            withClientLocations(formCheckRequest("PPD", "42", "Legacy notes"), "01", "02"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly(INVOICE_DETAILS_LOCKED_MESSAGE);
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldStillRefuseOtherInvoiceChangesWhenAPaymentPendingPermitTakesANewAgent() {
    stubMinisterialApplicationClients("00077881", "01", null, null);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("PPD")));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            withClientLocations(formCheckRequest("PPD", "42", "Legacy notes"), "02", "01"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly(INVOICE_DETAILS_LOCKED_MESSAGE);
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldRejectBlanketOicRegionChangeOutsideTheExemptionAreaBeforeHiddenApplication() {
    PermitMutationRow current =
        withAggregateRelationships(
            withOrgUnit(blanketOicPermitMutationRow(), 1909L), "EX-700", null);
    when(repository.findPermitMutationByPermitNumber(7000123L)).thenReturn(Optional.of(current));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients("EX-700", "B", "00077881", "00077880")));
    when(exemptionDetailsRpcRepository.findExemptionOrgUnitNumbers("EX-700"))
        .thenReturn(List.of(1909L));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("ACT", "42", "Legacy notes", "RCPT-100", "1903"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("The selected region is not available for this exemption.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldAllowBlanketOicRegionChangeWithinTheExemptionAreaBeforeHiddenApplication() {
    PermitMutationRow current =
        withAggregateRelationships(
            withOrgUnit(blanketOicPermitMutationRow(), 1909L), "EX-700", null);
    when(repository.findPermitMutationByPermitNumber(7000123L)).thenReturn(Optional.of(current));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients("EX-700", "B", "00077881", "00077880")));
    when(exemptionDetailsRpcRepository.findExemptionOrgUnitNumbers("EX-700"))
        .thenReturn(List.of(1909L));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("ACT", "42", "Legacy notes", "RCPT-100", "1910"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().orgUnitNo()).isEqualTo(1910L);
  }

  @Test
  void updatePermitShouldAllowUnchangedLegacyBlanketOicRegionBeforeHiddenApplication() {
    PermitMutationRow current =
        withAggregateRelationships(
            withOrgUnit(blanketOicPermitMutationRow(), 1835L), "EX-700", null);
    when(repository.findPermitMutationByPermitNumber(7000123L)).thenReturn(Optional.of(current));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients("EX-700", "B", "00077881", "00077880")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(updateShippingRequest("2026-04-02"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verifyNoInteractions(exemptionDetailsRpcRepository);
  }

  @Test
  void updatePermitShouldClearBlankDatesOnAnActiveBlanketOicDraft() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest(null, null, null, null, null, "", ""), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitIssueDate()).isNull();
    assertThat(permitCaptor.getValue().expiryDate()).isNull();
  }

  @ParameterizedTest
  @CsvSource({
    "M,true,true", "M,true,false", "M,false,true", "M,false,false",
    "O,true,true", "O,true,false", "O,false,true", "O,false,false"
  })
  void updatePermitShouldClearOnlySubmittedOrdinaryActiveDates(
      String exemptionType, boolean clearIssueDate, boolean clearExpiryDate) {
    PermitMutationRow current = permitMutationRow();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubPermitCreationExemption("EX-700", exemptionType, "ACT", "00077881", "00077880");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest(
                null, null, null, null, "", clearIssueDate ? "" : null,
                clearExpiryDate ? " " : null),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    PermitMutationRow updated = permitCaptor.getValue();
    assertThat(updated.permitIssueDate())
        .isEqualTo(clearIssueDate ? null : current.permitIssueDate());
    assertThat(updated.expiryDate())
        .isEqualTo(clearExpiryDate ? null : current.expiryDate());
    assertThat(updated.applicationDate()).isEqualTo(current.applicationDate());
    assertThat(updated.receivedDate()).isEqualTo(current.applicationDate());
  }

  @ParameterizedTest
  @ValueSource(strings = {"COM", "PPD"})
  void updatePermitShouldPreserveBlankSubmittedDatesOutsideActiveDrafts(String status) {
    PermitMutationRow current = permitMutationRow(status);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest(null, null, null, null, null, "", " "), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitIssueDate()).isEqualTo(current.permitIssueDate());
    assertThat(permitCaptor.getValue().expiryDate()).isEqualTo(current.expiryDate());
  }

  @Test
  void updatePermitShouldRequireClearedOrdinaryDatesBeforeCompletion() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto cleared =
        service.updatePermit(
            updatePermitRequest(null, null, null, null, null, "", ""), "idir\\jsmith");
    assertThat(cleared.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitCaptor.getValue()));

    PermitMutationRpcResponseDto completion =
        service.updatePermit(
            permitMutationRequest(
                "EX-700", "00077881", "00077880", null, "COM", null, null, null),
            "idir\\jsmith");

    assertThat(completion.success()).isFalse();
    assertThat(completion.errors())
        .contains(
            "A valid permit issue date is required to complete a permit.",
            "A valid expiry date is required to complete a permit.");
    verify(repository, times(1)).updatePermitDetail(any(), any(), any());
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @Test
  void updatePermitShouldIgnoreTheSubmittedTotalButRejectANonFiniteBlanketOicRequestVolume() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));

    PermitMutationRpcResponseDto response =
        service.updatePermit(invalidPermitVolumesRequest(), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("A valid permit request volume is required.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldPersistAuthoritativeScaleTotalsInsteadOfSubmittedTotals() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    stubTargetMinisterialExemption("EX-700");
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                scale("101", "TM-1", "HE", "A", 7.5d, 3L, "7000123", "PKG-1"),
                scale("102", "TM-2", "FI", "B", 2.5d, 4L, "7000123", "PKG-2")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            ordinaryTotalsEditRequest("999.9", "999"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.permitVolume()).isEqualTo(10.0d);
    assertThat(response.permitNumberOfPieces()).isEqualTo(7L);
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitVolume()).isEqualTo(10.0d);
    assertThat(permitCaptor.getValue().numberOfPieces()).isEqualTo(7L);
  }

  @Test
  void updatePermitShouldTakeBlanketOicAgeClassAndProductTypeFromItsFirstPackage() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(withPermitCodes(blanketOicPermitMutationRow(), "W", "O", null)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.findPackageNumbersByOicPermitNumber(7000123L))
        .thenReturn(List.of("PKG-A", "PKG-B"));
    when(repository.findPackageInfoByPackageNumber("PKG-A"))
        .thenReturn(
            Optional.of(new PackageInfoRow("PKG-A", 1000999L, 12.0d, 10.0d, 2.0d, "S", "H")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(blanketOicEditRequest(), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().growthTypeCode()).isEqualTo("S");
    assertThat(permitCaptor.getValue().productTypeCode()).isEqualTo("H");
  }

  @Test
  void updatePermitShouldClearBlanketOicAgeClassAndProductTypeWithoutAPackage() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.findPackageNumbersByOicPermitNumber(7000123L)).thenReturn(List.of());
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(blanketOicEditRequest(), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().growthTypeCode()).isNull();
    assertThat(permitCaptor.getValue().productTypeCode()).isNull();
  }

  @ParameterizedTest
  @ValueSource(strings = {"COM", "PPD"})
  void updatePermitShouldKeepTheInvoicedBlanketOicAgeClassAndProductType(String status) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                withPermitCodes(blanketOicPermitMutationRowWithStatus(status), "W", "O", null)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(oicRequestLimitsRequest(status, "101", "101.0"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().growthTypeCode()).isEqualTo("O");
    assertThat(permitCaptor.getValue().productTypeCode()).isNull();
    verify(repository, never()).findPackageNumbersByOicPermitNumber(anyLong());
  }

  @Test
  void updatePermitShouldSaveTheWeightScaleMethod() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(withPermitCodes(permitMutationRow("ACT"), "P", "S", "T")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("ACT", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().scaleMethodCode()).isEqualTo("W");
  }

  @Test
  void updatePermitShouldClearTheStoredRemarkWhenTheRemarkIsSubmittedBlank() {
    PermitMutationRow current = permitMutationRow();
    assertThat(current.remarks()).isEqualTo("Legacy notes");
    when(repository.findPermitMutationByPermitNumber(7000123L)).thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("ACT", "42", ""), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().remarks()).isNull();
  }

  @Test
  void updatePermitShouldClearTheStoredReceiptWhenTheReceiptIsSubmittedBlank() {
    PermitMutationRow current = permitMutationRow();
    assertThat(current.receiptNumber()).isEqualTo("RCPT-100");
    when(repository.findPermitMutationByPermitNumber(7000123L)).thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("ACT", "42", "Legacy notes", ""), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.permitStatus()).isEqualTo("ACT");
    assertThat(response.permitReceiptNo()).isNull();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().receiptNumber()).isNull();
  }

  @Test
  void updatePermitShouldKeepTheStoredReceiptWhenTheReceiptIsNotSubmitted() {
    PermitMutationRow current = permitMutationRow();
    when(repository.findPermitMutationByPermitNumber(7000123L)).thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("ACT", "42", "Legacy notes", null), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().receiptNumber()).isEqualTo("RCPT-100");
  }

  @Test
  void updatePermitShouldRejectForgedBlanketOicLimitsForANonBlanketPermit() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            oicRequestLimitsRequest("ACT", "101", "101.0"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Blanket OIC request limits can only be changed on Blanket OIC permits.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldRejectBlanketOicLimitsThatExceedOracleStorage() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            oicRequestLimitsRequest("ACT", "10000000000", "1234567.89"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactlyInAnyOrder(
            "Permit request pieces must be a nonnegative whole number no greater than 9999999999.",
            "Permit request volume must be a nonnegative number of 9 characters or fewer.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @ParameterizedTest
  @CsvSource({"0,1.0", "2,0.5", "1,0.2"})
  void updatePermitShouldSaveRequestLimitsBelowIncludedScales(String pieces, String volume) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients("EX-700", "B", "00077881", "00077880")));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                scale("101", "TM-1", "HE", "A", 0.5d, 1L, "7000123", "PKG-1"),
                scale("102", "TM-2", "FI", "B", 0.5d, 1L, "7000123", "PKG-2")));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(oicRequestLimitsRequest("ACT", pieces, volume), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.errors()).isEmpty();
    ArgumentCaptor<PermitMutationRow> permit = ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).updatePermitDetail(permit.capture(), any(), any());
    assertThat(permit.getValue().oicRequestPieces()).isEqualTo(Long.parseLong(pieces));
    assertThat(permit.getValue().oicRequestVolume()).isEqualTo(Double.parseDouble(volume));
    assertThat(permit.getValue().numberOfPieces()).isEqualTo(2L);
    assertThat(permit.getValue().permitVolume()).isEqualTo(1.0d);
  }

  @Test
  void updatePermitShouldAllowZeroBlanketOicRequestLimitsWhileActiveWithoutScales() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            oicRequestLimitsRequest("ACT", "0", "0"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().oicRequestPieces()).isZero();
    assertThat(permitCaptor.getValue().oicRequestVolume()).isZero();
  }

  @Test
  void updatePermitShouldRejectExplicitBlanketOicRequestLimitClears() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));

    PermitMutationRpcResponseDto response =
        service.updatePermit(oicRequestLimitsRequest("ACT", " ", ""), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactlyInAnyOrder(
            "Permit request pieces is required.", "Permit request volume is required.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldPreserveLegacyNullBlanketOicRequestLimitsWhenPaymentPendingPermitIsCancelled() {
    stubInvoiceOrchestration();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRowWithStatus("PPD", null, null)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(oicRequestLimitsRequest("CAN", "", " "), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitStatusCode()).isEqualTo("CAN");
    assertThat(permitCaptor.getValue().oicRequestPieces()).isNull();
    assertThat(permitCaptor.getValue().oicRequestVolume()).isNull();
  }

  @Test
  void updatePermitShouldPreserveOmittedBlanketOicRequestLimits() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(updatePermitRequest(null, null, null, null), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().oicRequestPieces()).isEqualTo(100L);
    assertThat(permitCaptor.getValue().oicRequestVolume()).isEqualTo(100.0d);
  }

  @Test
  void updatePermitShouldRejectZeroBlanketOicRequestLimitsWhenCompleting() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            oicRequestLimitsRequest("COM", "0", "0"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactlyInAnyOrder(
            "Permit request pieces must be greater than 0 to complete a permit.",
            "Permit request volume must be greater than 0 to complete a permit.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldAcceptBlanketOicLimitsAtOracleStorageBoundaries() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            oicRequestLimitsRequest("ACT", "9999999999", "999999999"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().oicRequestPieces()).isEqualTo(9_999_999_999L);
    assertThat(permitCaptor.getValue().oicRequestVolume()).isEqualTo(999_999_999.0d);
  }

  @Test
  void updatePermitShouldKeepBlanketOicRequestFieldsSeparateFromDerivedPermitTotals() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                scale("101", "TM-1", "HE", "A", 8.0d, 3L, "7000123", "PKG-1"),
                scale("102", "TM-2", "FI", "B", 2.0d, 4L, "7000123", "PKG-2")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(blanketOicEditRequest(), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    PermitMutationRow updated = permitCaptor.getValue();
    assertThat(updated.applicationDate()).isEqualTo(LocalDate.of(2026, 3, 14));
    assertThat(updated.receivedDate()).isEqualTo(LocalDate.of(2026, 3, 15));
    assertThat(updated.permitVolume()).isEqualTo(10.0d);
    assertThat(updated.numberOfPieces()).isEqualTo(7L);
    assertThat(updated.oicRequestVolume()).isEqualTo(101.0d);
    assertThat(updated.oicRequestPieces()).isEqualTo(101L);
  }

  @Test
  void updatePermitShouldRejectANonFiniteOverrideFee() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));

    PermitMutationRpcResponseDto response =
        service.updatePermit(invalidOverrideFeeRequest(), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("Override fee must be greater than zero.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldNormalizeAcceptedOverrideFeeBeforePersistence() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                permitMutationRowWithOverride("ACT", 25.0d, "Reviewed calculation")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            feeOverrideRequest("ACT", "true", "1.001", "Legacy rounded fee"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().overrideFee()).isEqualTo(1.0d);
  }

  @Test
  void updatePermitShouldRejectOverrideRateChangesWhenCompletedPermitRemainsInvoiced() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                permitMutationRowWithOverride("COM", 25.0d, "Reviewed calculation")));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            feeOverrideRequest("COM", "true", "30.00", "Reviewed calculation"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Fee overrides cannot be changed after permit invoicing.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verifyNoInteractions(permitInvoiceOrchestrationService);
  }

  @Test
  void updatePermitShouldRejectOverrideCommentChangesWhenPaymentPendingPermitRemainsInvoiced() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                permitMutationRowWithOverride("PPD", 25.0d, "Reviewed calculation")));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            feeOverrideRequest("PPD", "true", "25.00", "Changed after invoicing"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Fee overrides cannot be changed after permit invoicing.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verifyNoInteractions(permitInvoiceOrchestrationService);
  }

  @Test
  void updatePermitShouldRejectDisablingOverrideAcrossInvoicedStatuses() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                permitMutationRowWithOverride("COM", 25.0d, "Reviewed calculation")));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            feeOverrideRequest("PPD", "false", "", ""), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Fee overrides cannot be changed after permit invoicing.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verifyNoInteractions(permitInvoiceOrchestrationService);
  }

  @Test
  void updatePermitShouldAllowAnUnchangedOverrideWhilePermitRemainsInvoiced() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                permitMutationRowWithOverride("PPD", 25.0d, "Reviewed calculation")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class),
            eq("idir\\jsmith"),
            eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            feeOverrideRequest("PPD", "true", "25.00", "Reviewed calculation"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository)
        .updatePermitDetail(
            any(PermitMutationRow.class),
            eq("idir\\jsmith"),
            eq(FEE_MASK_EFFECTIVE_DATE));
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @ParameterizedTest
  @ValueSource(strings = {"COM", "PPD"})
  void updatePermitShouldAcceptDestinationCountryChangeWhilePermitRemainsInvoiced(
      String status) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow(status)));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(invoiceMaterialChangeRequest(status, "CA"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().countryCode()).isEqualTo("CA");
    assertThat(permitCaptor.getValue().permitStatusCode()).isEqualTo(status);
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @ParameterizedTest
  @ValueSource(strings = {"COM", "PPD"})
  void updatePermitShouldRejectExpiryDateChangesWhilePermitRemainsInvoiced(String status) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow(status)));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            withExpiryAndPort(formCheckRequest(status, "42", "Legacy notes"), "01/31/2027", "VA"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly(INVOICE_DETAILS_LOCKED_MESSAGE);
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"COM", "PPD"})
  void updatePermitShouldAcceptBlanketOicRequestLimitChangesAfterInvoicing(String status) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRowWithStatus(status)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            oicRequestLimitsRequest(status, "101", "101.0"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().oicRequestPieces()).isEqualTo(101L);
    assertThat(permitCaptor.getValue().oicRequestVolume()).isEqualTo(101.0d);
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @Test
  void updatePermitShouldRejectClearingStoredBlanketOicRequestLimitsAfterInvoicing() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRowWithStatus("PPD")));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));

    PermitMutationRpcResponseDto response =
        service.updatePermit(oicRequestLimitsRequest("PPD", " ", ""), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactlyInAnyOrder(
            "Permit request pieces is required.", "Permit request volume is required.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"ACT", "CAN"})
  void updatePermitShouldRejectInvoiceMaterialChangesWhileLeavingInvoicedStatus(
      String targetStatus) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("PPD")));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest(targetStatus, "42", "Legacy notes", "RCPT-CHANGED"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly(INVOICE_DETAILS_LOCKED_MESSAGE);
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @Test
  void updatePermitShouldAllowInteractiveExpiryTransitionLikeLegacy() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class),
            eq("idir\\jsmith"),
            eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("EXP", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitStatusCode()).isEqualTo("EXP");
  }

  @ParameterizedTest
  @ValueSource(strings = {"ACT", "COM", "PPD", "CAN"})
  void updatePermitShouldRejectEveryChangeToACancelledPermit(String targetStatus) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("CAN")));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest(targetStatus, "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("Cancelled permits are read-only.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verify(applicationReviewRepository, never())
        .updateStatusWithRemarkFromAllowedSources(anyLong(), any(), any(), any(), any());
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @Test
  void updateScaleSelectionShouldRollBackScalesBeyondTheExemptionBalance() {
    stubScaleSelection();
    stubExemptionBalanceRemaining("EX-700", 1.5d);
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitPersistenceRpcResponseDto result =
        transactionalService(transactionManager)
            .updateScaleSelection(7000123L, List.of("101", "102"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isFalse();
    assertThat(result.errors())
        .containsExactly(
            "The added scales total 2.0 m³, but the exemption has 1.5 m³ remaining.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
    verifyNoScaleWrites();
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void addApplicationsToPermitShouldRejectScalesBeyondTheExemptionBalance() {
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, null, entryTimestamp)));
    stubExemptionBalanceRemaining("EX-700", 30.0d);

    PermitPersistenceRpcResponseDto response =
        service.addApplicationsToPermit(7000123L, "1000456", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "The added scales total 34.5 m³, but the exemption has 30.0 m³ remaining.");
    verifyNoScaleWrites();
  }

  @Test
  void createPermitFromExemptionShouldRejectOrderInCouncilScalesBeyondTheExemptionBalance() {
    stubValidOrderInCouncilPermitCreationContext();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.insertPermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith")))
        .thenAnswer(
            invocation ->
                Optional.of(
                    withPermitNumber(invocation.getArgument(0), 7000123L)));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, "PKG-903", null, entryTimestamp)));
    stubExemptionBalanceRemaining("EX-700", 30.0d);

    PermitMutationRpcResponseDto response =
        service.createPermitFromExemption("EX-700", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "The added scales total 34.5 m³, but the exemption has 30.0 m³ remaining.");
    verifyNoScaleWrites();
  }

  @Test
  void addBlanketOicScaleShouldNotCheckTheExemptionBalance() {
    permitTotalsUpdateSucceeds();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findPackageNumbersByOicPermitNumber(7000123L)).thenReturn(List.of("PKG-903  "));
    when(repository.findValidBoicTimberMarkRequired("TM3", "EX-700"))
        .thenReturn(Optional.of(boicTimberMark("ACT", "B01")));
    when(repository.isSpeciesCodeValidRequired("HE")).thenReturn(true);
    when(repository.isGradeCodeValidRequired("A")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903  ")).thenReturn(List.of());
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903  "))
        .thenReturn(
            Optional.of(
                new PackageDetailsRow(
                    "PKG-903  ", 100.0d, 10.0d, 20.0d, "ACT", null, "N", "S")));
    stubOicApplicationBinding("EX-700");
    when(repository.insertBoicScaleDetail(any(BoicScaleMutationRecord.class)))
        .thenReturn(
            Optional.of(
                scale(
                    "103", "TM3", "HE", "A", 12.5d, 7L, "7000123", "PKG-903  ", 1000999L)));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(),
            List.of(
                scale(
                    "103", "TM3", "HE", "A", 12.5d, 7L, "7000123", "PKG-903  ", 1000999L)));
    lenient()
        .when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                withRemainingVolume(
                    exemptionDetailWithClients("EX-700", "B", "00077881", "00077880"), 10.0d)));

    PermitPersistenceRpcResponseDto response =
        service.addBlanketOicScale(
            7000123L, "PKG-903  ", "TM3", "12.5", 7L, "HE", "A", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.errors()).isEmpty();
    verify(repository).insertBoicScaleDetail(any(BoicScaleMutationRecord.class));
    verify(exemptionService, never()).findByExemptionNumber(any());
  }

  @Test
  void updateScaleSelectionShouldNotCheckTheExemptionBalanceForBlanketOicPermits() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    stubOicApplicationBinding("EX-700");
    when(repository.findPackageNumbersByOicPermitNumber(7000123L))
        .thenReturn(List.of("PKG-903  "));
    for (String id : List.of("101", "102")) {
      when(repository.findScaleMutationById(id))
          .thenReturn(
              Optional.of(
                  scaleMutation(
                      id, 1000999L, "PKG-903  ", null, Timestamp.valueOf("2026-01-01 10:00:00"))));
    }
    stubScaleAttachWrites();
    lenient()
        .when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                withRemainingVolume(
                    exemptionDetailWithClients("EX-700", "B", "00077881", "00077880"), 1.5d)));

    PermitPersistenceRpcResponseDto result =
        service.updateScaleSelection(7000123L, List.of("101", "102"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isTrue();
    assertThat(result.errors()).isEmpty();
    verifyOneFeeRecalcOnLastAttachedRow(7000123L, "101", "102");
    verify(exemptionService, never()).findByExemptionNumber(any());
  }

  @Test
  void updatePermitShouldRejectInvoiceNotationChangesWhilePermitRemainsInvoiced() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("PPD")));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("COM", "42", "Legacy notes", "RCPT-CHANGED"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly(INVOICE_DETAILS_LOCKED_MESSAGE);
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @Test
  void updatePermitShouldIgnoreSubmittedPermitTotalsAfterInvoicing() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("COM", "43", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().numberOfPieces()).isEqualTo(42L);
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @Test
  void updatePermitShouldAllowFirstReceiptWhenCompletingPaymentPendingPermit() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                permitMutationRowWithIssueAndReceipt(
                    "PPD", LocalDate.of(2026, 3, 16), null)));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class),
            eq("idir\\jsmith"),
            eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("COM", "42", "Legacy notes", "RCPT-200"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitStatusCode()).isEqualTo("COM");
    assertThat(permitCaptor.getValue().receiptNumber()).isEqualTo("RCPT-200");
    assertThat(permitCaptor.getValue().permitIssueDate())
        .isEqualTo(LocalDate.of(2026, 3, 16));
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @Test
  void updatePermitShouldCompletePaymentPendingOrderInCouncilPermitWhoseApplicationLocationsDiffer() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                permitMutationRowWithIssueAndReceipt(
                    "PPD", LocalDate.of(2026, 3, 16), null)));
    stubOrderInCouncilFirstApplication("00077881", "09", "00077880", "08");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("COM", "42", "Legacy notes", "RCPT-200"), "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitStatusCode()).isEqualTo("COM");
    assertThat(permitCaptor.getValue().receiptNumber()).isEqualTo("RCPT-200");
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00077881");
    assertThat(permitCaptor.getValue().clientLocationCode()).isEqualTo("01");
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo("00077880");
    assertThat(permitCaptor.getValue().agentLocationCode()).isEqualTo("01");
  }

  @Test
  void updatePermitShouldGiveAPaymentPendingOrderInCouncilPermitTheReplacementApplicationAgent() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("PPD")));
    stubOrderInCouncilFirstApplication("00077881", "09", "00099998", "04");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("PPD", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00077881");
    assertThat(permitCaptor.getValue().clientLocationCode()).isEqualTo("01");
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo("00099998");
    assertThat(permitCaptor.getValue().agentLocationCode()).isEqualTo("04");
  }

  @Test
  void updatePermitShouldRejectIssueDateChangeDuringPaymentPendingCompletion() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                permitMutationRowWithIssueAndReceipt(
                    "PPD", LocalDate.of(2026, 3, 15), null)));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("COM", "42", "Legacy notes", "RCPT-200"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly(INVOICE_DETAILS_LOCKED_MESSAGE);
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldAllowSettingOverrideBeforeEnteringInvoicedStatus() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(withOrgUnit(permitMutationRow("ACT"), 1903L)));
    stubTargetMinisterialExemption("EX-700");
    stubInvoiceOrchestration();
    stubNonCanadianInvoiceSnapshot(1903L);
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            feeOverrideRequest("COM", "true", "25.00", "Reviewed calculation"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().overrideFee()).isEqualTo(25.0d);
    assertThat(permitCaptor.getValue().overrideComment()).isEqualTo("Reviewed calculation");
    verify(permitInvoiceOrchestrationService).orchestrate(any(), eq("idir\\jsmith"));
  }

  @Test
  void updatePermitShouldRejectChangingOverrideWhileLeavingInvoicedStatus() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                permitMutationRowWithOverride("COM", 25.0d, "Reviewed calculation")));
    stubTargetMinisterialExemption("EX-700");
    PermitMutationRpcResponseDto response =
        service.updatePermit(
            feeOverrideRequest("ACT", "true", "30.00", "Changed after cancellation"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Fee overrides cannot be changed after permit invoicing.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verifyNoInteractions(permitInvoiceOrchestrationService);
  }

  @Test
  void updatePermitShouldLeaveALinkedApplicationInAnUnexpectedStatusAlone() {
    stubInvoiceOrchestration();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(withOrgUnit(permitMutationRow("ACT"), 1903L)));
    stubTargetMinisterialExemption("EX-700");
    stubNonCanadianInvoiceSnapshot(1903L);
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000457L, 1000456L));
    when(repository.findApplicationStatusCodeByNumber(1000457L))
        .thenReturn(Optional.of("APP"));
    when(applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            1000456L, "PMT", null, "idir\\jsmith", List.of("EXE")))
        .thenReturn(
            new ApplicationReviewRepository.ApplicationStatusTransitionRow(
                true, true, true, "EXE", null));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "US"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(applicationReviewRepository, times(1))
        .updateStatusWithRemarkFromAllowedSources(anyLong(), any(), any(), any(), any());
    verify(applicationReviewRepository)
        .updateStatusWithRemarkFromAllowedSources(
            1000456L, "PMT", null, "idir\\jsmith", List.of("EXE"));
  }

  @Test
  void updatePermitShouldRevertPermittedApplicationsWhenCompletedPermitIsCancelled() {
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    stubInvoiceOrchestration();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L));
    when(repository.findApplicationStatusCodeByNumber(1000456L))
        .thenReturn(Optional.of("PMT"));
    when(applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            1000456L, "EXE", null, "idir\\jsmith", List.of("PMT")))
        .thenReturn(
            new ApplicationReviewRepository.ApplicationStatusTransitionRow(
                true, true, true, "PMT", null));

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("CAN", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(applicationReviewRepository)
        .updateStatusWithRemarkFromAllowedSources(
            1000456L, "EXE", null, "idir\\jsmith", List.of("PMT"));
  }

  @Test
  void updatePermitShouldCancelACompletedPermitThatHasNoActiveInvoice() {
    PermitInvoiceRepository invoiceRepository = mock(PermitInvoiceRepository.class);
    OracleGbmsPermitInvoiceService gbmsInvoices = mock(OracleGbmsPermitInvoiceService.class);
    when(permitInvoiceOrchestrationServiceProvider.getIfAvailable())
        .thenReturn(
            new OracleLegacyPermitInvoiceOrchestrationService(
                invoiceRepository, repository, gbmsInvoices));
    when(invoiceRepository.findByPermitDetailNumberRequired(7000123L)).thenReturn(List.of());
    when(repository.findGbmsInvoiceHistoryRequired("", 7000123L)).thenReturn(List.of());
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L));
    when(repository.findApplicationStatusCodeByNumber(1000456L))
        .thenReturn(Optional.of("PMT"));
    when(applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            1000456L, "EXE", null, "idir\\jsmith", List.of("PMT")))
        .thenReturn(
            new ApplicationReviewRepository.ApplicationStatusTransitionRow(
                true, true, true, "PMT", null));

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("CAN", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(applicationReviewRepository)
        .updateStatusWithRemarkFromAllowedSources(
            1000456L, "EXE", null, "idir\\jsmith", List.of("PMT"));
    verify(invoiceRepository, never()).updatePermitInvoiceRequired(any());
    verifyNoInteractions(gbmsInvoices);
  }

  @Test
  void updatePermitShouldPreserveLegacyPermittedStatusWhenPaymentPendingPermitIsCancelled() {
    stubInvoiceOrchestration();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("PPD")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("CAN", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository, never()).findApplicationNumbersByPermitNumberRequired(anyLong());
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verify(applicationReviewRepository, never())
        .updateStatusWithRemarkFromAllowedSources(anyLong(), any(), any(), any(), any());
  }

  @Test
  void updatePermitShouldRevertEveryPermittedApplicationEvenWhenAnotherPermitHoldsItsScales() {
    stubInvoiceOrchestration();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L));
    when(repository.findApplicationStatusCodeByNumber(1000456L))
        .thenReturn(Optional.of("PMT"));
    when(applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            1000456L, "EXE", null, "idir\\jsmith", List.of("PMT")))
        .thenReturn(
            new ApplicationReviewRepository.ApplicationStatusTransitionRow(
                true, true, true, "PMT", null));

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("CAN", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(applicationReviewRepository)
        .updateStatusWithRemarkFromAllowedSources(
            1000456L, "EXE", null, "idir\\jsmith", List.of("PMT"));
    verify(repository, never()).findScaleMutationDetailsByApplicationNumber(anyLong());
    verify(repository, never()).findPermitMutationByPermitNumber(7000999L);
  }

  @Test
  void updatePermitShouldRevertPermittedApplicationsWhenAnActivePermitIsCancelled() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L, 1000457L));
    when(repository.findApplicationStatusCodeByNumber(1000456L))
        .thenReturn(Optional.of("PMT"));
    when(repository.findApplicationStatusCodeByNumber(1000457L))
        .thenReturn(Optional.of("EXE"));
    when(applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            1000456L, "EXE", null, "idir\\jsmith", List.of("PMT")))
        .thenReturn(
            new ApplicationReviewRepository.ApplicationStatusTransitionRow(
                true, true, true, "PMT", null));

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("CAN", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(applicationReviewRepository, times(1))
        .updateStatusWithRemarkFromAllowedSources(anyLong(), any(), any(), any(), any());
  }

  @Test
  void updatePermitShouldNotChangeApplicationStatusesWhenAnInvoicedPermitIsReactivated() {
    stubInvoiceOrchestration();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("ACT", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verifyNoInteractions(applicationReviewRepository);
  }

  @Test
  void updatePermitShouldFailTheAggregateWhenLinkedApplicationStatusCannotBeSaved() {
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    stubInvoiceOrchestrationAvailability();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L));
    when(repository.findApplicationStatusCodeByNumber(1000456L))
        .thenReturn(Optional.of("PMT"));
    when(applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            1000456L, "EXE", null, "idir\\jsmith", List.of("PMT")))
        .thenReturn(
            new ApplicationReviewRepository.ApplicationStatusTransitionRow(
                false, true, true, "PMT", null));

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("CAN", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).contains("Unable to update linked application statuses.");
  }

  @Test
  void updatePermitShouldFailWhenLinkedApplicationStatusChangesConcurrently() {
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    stubInvoiceOrchestrationAvailability();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L));
    when(repository.findApplicationStatusCodeByNumber(1000456L))
        .thenReturn(Optional.of("PMT"));
    when(applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            1000456L, "EXE", null, "idir\\jsmith", List.of("PMT")))
        .thenReturn(
            ApplicationReviewRepository.ApplicationStatusTransitionRow.notAllowed("APP"));

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("CAN", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).contains("Unable to update linked application statuses.");
  }

  @Test
  void updatePermitShouldFailClosedWhenInvoiceOrchestrationIsUnavailable() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "US"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains(
            "Invoice processing is unavailable for this destination; the permit was not changed.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldFailClosedWhenInvoiceCancellationIsUnavailable() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("CAN", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains(
            "Invoice processing is unavailable for this destination; the permit was not changed.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldFailBeforeMutationWhenModeDoesNotSupportTheDestination() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));
    stubTargetMinisterialExemption("EX-700");
    when(permitInvoiceOrchestrationServiceProvider.getIfAvailable())
        .thenReturn(permitInvoiceOrchestrationService);
    when(permitInvoiceOrchestrationService.supportsCountry("US")).thenReturn(false);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("COM", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains(
            "Invoice processing is unavailable for this destination; the permit was not changed.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verify(permitInvoiceOrchestrationService, never()).orchestrate(any(), any());
  }

  @Test
  void updatePermitShouldCancelAnInvoicedPermitWithoutADestinationCheck() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("PPD")));
    stubTargetMinisterialExemption("EX-700");
    when(permitInvoiceOrchestrationServiceProvider.getIfAvailable())
        .thenReturn(permitInvoiceOrchestrationService);
    when(permitInvoiceOrchestrationService.orchestrate(any(), eq("idir\\jsmith")))
        .thenReturn(PermitInvoiceOrchestrationService.TransitionResult.succeeded());
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("CAN", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(permitInvoiceOrchestrationService, never()).supportsCountry(any());
    verify(permitInvoiceOrchestrationService).orchestrate(any(), eq("idir\\jsmith"));
  }

  @Test
  void updatePermitShouldRequireCountryToBeSavedBeforeCompletion() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "CA"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Invoice policy and billing fields must be saved while the permit is active before it can be completed.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @Test
  void updatePermitShouldRequireOrganizationToBeSavedBeforeCompletion() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("COM", "42", "Legacy notes", "RCPT-100", "1909"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Invoice policy and billing fields must be saved while the permit is active before it can be completed.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @Test
  void updatePermitShouldAllowActiveSubmitDateCorrectionAndAlignOrdinaryReceivedDate() {
    PermitMutationRow current =
        withInvoiceContext(
            permitMutationRow("ACT"),
            LocalDate.of(2025, 3, 15),
            "US",
            "00077880",
            "01");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("ACT", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().applicationDate())
        .isEqualTo(LocalDate.of(2026, 3, 15));
    assertThat(permitCaptor.getValue().receivedDate())
        .isEqualTo(LocalDate.of(2026, 3, 15));
  }

  @Test
  void updatePermitShouldRejectSubmitDateCorrectionUnlessTheCurrentPermitIsActive() {
    PermitMutationRow current =
        withInvoiceContext(
            permitMutationRow("COM"),
            LocalDate.of(2025, 3, 15),
            "US",
            "00077880",
            "01");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("COM", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "The permit submit date can only be changed while the permit is active and uninvoiced.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldBindOrganizationChangesToLinkedApplications() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L));
    stubCanadianInvoiceApplication(1835L, "EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("ACT", "42", "Legacy notes", "RCPT-100", "1909"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("The permit organization must match every linked application.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldBuildLegacyCompatibleCanadianInternalInvoiceSnapshot() {
    PermitMutationRow current =
        withInvoiceContext(
            permitMutationRow("ACT"),
            LocalDate.of(2026, 3, 15),
            "CA",
            "00077880",
            "01");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    stubCanadianInvoiceApplication(1835L, "EX-700");
    stubInvoiceOrchestration();
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(scale("101", "TM-1", "FI", "A", 10.0d, 20L, "7000123", "PKG-1")));
    when(repository.findFixedExemptionRate("EX-700"))
        .thenReturn(Optional.of(BigDecimal.valueOf(3.25)));
    when(repository.findFeePolicyPercentIncrease(LocalDate.of(2026, 3, 15), 1835L))
        .thenReturn(BigDecimal.valueOf(5));
    when(repository.findAverageMarketValueByScaleId("101"))
        .thenReturn(Optional.of(BigDecimal.valueOf(100.25)));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "CA"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<Transition> transitionCaptor = ArgumentCaptor.forClass(Transition.class);
    verify(permitInvoiceOrchestrationService)
        .orchestrate(transitionCaptor.capture(), eq("idir\\jsmith"));
    Transition transition = transitionCaptor.getValue();
    assertThat(transition.countryCode()).isEqualTo("CA");
    InternalInvoiceSnapshot invoice = transition.internalInvoice();
    assertThat(invoice.invoiceTotal()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(invoice.billingClientNumber()).isEqualTo("00077880");
    assertThat(invoice.billingClientLocationCode()).isEqualTo("01");
    assertThat(invoice.exemptionOverrideRate()).isEqualByComparingTo("3.25");
    assertThat(invoice.permitOverrideAmount()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(invoice.originOrgNumber()).isEqualTo(1835L);
    assertThat(invoice.adminOrgNumber()).isEqualTo(1835L);
    assertThat(invoice.details()).hasSize(1);
    assertThat(invoice.details().get(0).amount()).isEqualByComparingTo("32.50");
    assertThat(invoice.details().get(0).amvRate()).isEqualByComparingTo("100.25");
    assertThat(invoice.details().get(0).feePolicyAdmin()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(invoice.details().get(0).feePercentage()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(transition.gbmsInvoice()).isNull();
  }

  @Test
  void updatePermitShouldInvoiceScalesWhoseApplicationIsOnAnotherExemption() {
    PermitMutationRow current =
        withInvoiceContext(
            permitMutationRow("ACT"),
            LocalDate.of(2026, 3, 15),
            "CA",
            "00077880",
            "01");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    stubCanadianInvoiceApplication(1835L, "EX-OTHER");
    stubInvoiceOrchestration();
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(scale("101", "TM-1", "FI", "A", 10.0d, 20L, "7000123", "PKG-1")));
    when(repository.findFixedExemptionRate("EX-700"))
        .thenReturn(Optional.of(BigDecimal.valueOf(3.25)));
    when(repository.findFeePolicyPercentIncrease(LocalDate.of(2026, 3, 15), 1835L))
        .thenReturn(BigDecimal.valueOf(5));
    when(repository.findAverageMarketValueByScaleId("101"))
        .thenReturn(Optional.of(BigDecimal.valueOf(100.25)));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "CA"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<Transition> transitionCaptor = ArgumentCaptor.forClass(Transition.class);
    verify(permitInvoiceOrchestrationService)
        .orchestrate(transitionCaptor.capture(), eq("idir\\jsmith"));
    InternalInvoiceSnapshot invoice = transitionCaptor.getValue().internalInvoice();
    assertThat(invoice.exemptionOverrideRate()).isEqualByComparingTo("3.25");
    assertThat(invoice.details()).hasSize(1);
  }

  @ParameterizedTest
  @CsvSource({
    "1833,EXF", "1834,EXF", "1835,FLM",
    "1903,EXF", "1904,EXF", "1905,EXF", "1906,EXF", "1907,EXF", "1908,EXF",
    "1909,FLM", "1910,FLM"
  })
  void updatePermitShouldBuildLegacyGbmsPackageInvoiceSnapshot(
      long orgUnitNumber, String expectedAckMask) {
    PermitMutationRow current = withOrgUnit(permitMutationRow("ACT"), orgUnitNumber);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    stubCanadianInvoiceApplication(orgUnitNumber, "EX-700");
    stubInvoiceOrchestration();
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                scale("101", "TM-1", "FI", "A", 10.0d, 20L, "7000123", "PKG-1"),
                scale("102", "TM-2", "FI", "A", 5.0d, 10L, "7000123", "PKG-1"),
                scale("103", "TM-3", "FI", "A", 2.0d, 4L, "7000123", "PKG-2")));
    when(repository.findFeePolicyPercentIncrease(LocalDate.of(2026, 3, 15), orgUnitNumber))
        .thenReturn(BigDecimal.ZERO);
    when(repository.isApplicationUnmanufactured(1000456L)).thenReturn(true);
    when(repository.findAverageMarketValueByScaleId(any()))
        .thenReturn(Optional.of(BigDecimal.ONE));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "US"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<Transition> transitionCaptor = ArgumentCaptor.forClass(Transition.class);
    verify(permitInvoiceOrchestrationService)
        .orchestrate(transitionCaptor.capture(), eq("idir\\jsmith"));
    Transition transition = transitionCaptor.getValue();
    InternalInvoiceSnapshot internal = transition.internalInvoice();
    GbmsInvoiceSnapshot gbms = transition.gbmsInvoice();
    assertThat(internal.invoiceTotal()).isEqualByComparingTo("17.00");
    assertThat(internal.billingClientNumber()).isEqualTo("00077881");
    assertThat(internal.ackMaskAcode()).isEqualTo(expectedAckMask);
    assertThat(gbms.invoiceTotal()).isEqualByComparingTo("17.00");
    assertThat(gbms.ownerClientNumber()).isEqualTo("00077881");
    assertThat(gbms.ownerClientLocationCode()).isEqualTo("01");
    assertThat(gbms.ackMaskAcode()).isEqualTo(expectedAckMask);
    assertThat(gbms.lines())
        .extracting(line -> line.description() + ":" + line.amount().toPlainString())
        .containsExactly("PACKAGE PKG-1:15.00", "PACKAGE PKG-2:2.00");
    assertThat(gbms.notationText())
        .isEqualTo("EXPORT FEES FOR PERMIT 7000123 ISSUED 2026-03-16 RN:RCPT-100");
  }

  @Test
  void updatePermitShouldInvoiceUnmanufacturedAndZeroVolumeScales() {
    PermitMutationRow current = withOrgUnit(permitMutationRow("ACT"), 1909L);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    stubCanadianInvoiceApplication(1909L, "EX-700");
    stubInvoiceOrchestration();
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                scale("101", null, "FI", "A", 10.0d, 20L, "7000123", "PKG-1"),
                scale("102", "TM-2", "FI", "A", 0.0d, 0L, "7000123", "PKG-1")));
    when(repository.findFeePolicyPercentIncrease(LocalDate.of(2026, 3, 15), 1909L))
        .thenReturn(BigDecimal.ZERO);
    when(repository.isApplicationUnmanufactured(1000456L)).thenReturn(true);
    when(repository.findAverageMarketValueByScaleId(any()))
        .thenReturn(Optional.of(BigDecimal.ONE));

    PermitMutationRpcResponseDto response =
        service.updatePermit(invoiceMaterialChangeRequest("COM", "US"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<Transition> transitionCaptor = ArgumentCaptor.forClass(Transition.class);
    verify(permitInvoiceOrchestrationService)
        .orchestrate(transitionCaptor.capture(), eq("idir\\jsmith"));
    InternalInvoiceSnapshot internal = transitionCaptor.getValue().internalInvoice();
    assertThat(internal.invoiceTotal()).isEqualByComparingTo("10.00");
    assertThat(internal.details()).hasSize(2);
    assertThat(internal.details().get(0).timberMark()).isNull();
    assertThat(internal.details().get(0).amount()).isEqualByComparingTo("10.00");
    assertThat(internal.details().get(1).timberMark()).isEqualTo("TM-2");
    assertThat(internal.details().get(1).volume()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(internal.details().get(1).amount()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(transitionCaptor.getValue().gbmsInvoice().lines())
        .extracting(line -> line.description() + ":" + line.amount().toPlainString())
        .containsExactly("PACKAGE PKG-1:10.00");
  }

  @Test
  void updatePermitShouldBuildLegacyGbmsOverrideDescription() {
    PermitMutationRow current =
        withOrgUnit(
            permitMutationRowWithOverride(25.0d, "Reviewed calculation"), 1909L);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    stubCanadianInvoiceApplication(1909L, "EX-700");
    stubInvoiceOrchestration();
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                scale("101", "TM-1", "FI", "A", 10.0d, 20L, "7000123", "PKG-1"),
                scale("102", "TM-2", "FI", "A", 5.0d, 10L, "7000123", "PKG-2")));
    when(repository.findFeePolicyPercentIncrease(LocalDate.of(2026, 3, 15), 1909L))
        .thenReturn(BigDecimal.ZERO);
    when(repository.isApplicationUnmanufactured(1000456L)).thenReturn(true);
    when(repository.findAverageMarketValueByScaleId(any()))
        .thenReturn(Optional.of(BigDecimal.ONE));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "US"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<Transition> transition = ArgumentCaptor.forClass(Transition.class);
    verify(permitInvoiceOrchestrationService)
        .orchestrate(transition.capture(), eq("idir\\jsmith"));
    assertThat(transition.getValue().internalInvoice().invoiceTotal())
        .isEqualByComparingTo("25.0");
    assertThat(transition.getValue().gbmsInvoice().lines())
        .containsExactly(new GbmsInvoiceLine(BigDecimal.valueOf(25.0), "PKGS: PKG-1, PKG-2"));
  }

  @Test
  void updatePermitShouldRejectAnUnsupportedGbmsOrganization() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));
    stubTargetMinisterialExemption("EX-700");
    stubInvoiceOrchestrationAvailability();
    stubNonCanadianInvoiceSnapshot(9999L);
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "US"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Unable to coordinate the permit invoice status change.");
    verify(permitInvoiceOrchestrationService, never()).orchestrate(any(), any());
  }

  @Test
  void updatePermitShouldPersistPreCutoverCanadianInvoiceTotalAndPolicyFactors() {
    PermitMutationRow current =
        withInvoiceContext(
            permitMutationRowWithOverride(25.0d, "Reviewed calculation"),
            LocalDate.of(2024, 1, 15),
            "CA",
            null,
            null);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    stubCanadianInvoiceApplication(1835L, "EX-700");
    stubInvoiceOrchestration();
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(scale("101", "TM-1", "FI", "A", 10.0d, 20L, "7000123", "PKG-1")));
    when(repository.findFeePolicyPercentIncrease(LocalDate.of(2024, 1, 15), 1835L))
        .thenReturn(BigDecimal.valueOf(5));
    when(repository.findAverageMarketValueByScaleId("101"))
        .thenReturn(Optional.of(BigDecimal.valueOf(100)));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "CA"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<Transition> transitionCaptor = ArgumentCaptor.forClass(Transition.class);
    verify(permitInvoiceOrchestrationService)
        .orchestrate(transitionCaptor.capture(), eq("idir\\jsmith"));
    InternalInvoiceSnapshot invoice = transitionCaptor.getValue().internalInvoice();
    assertThat(invoice.invoiceTotal()).isEqualByComparingTo("157.50");
    assertThat(invoice.billingClientNumber()).isEqualTo("00077881");
    assertThat(invoice.billingClientLocationCode()).isEqualTo("01");
    assertThat(invoice.exemptionOverrideRate()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(invoice.permitOverrideAmount()).isEqualByComparingTo("25.0");
    assertThat(invoice.details().get(0).amount()).isEqualByComparingTo("157.50");
    assertThat(invoice.details().get(0).feePolicyAdmin()).isEqualByComparingTo("5");
    assertThat(invoice.details().get(0).feePercentage()).isEqualByComparingTo("0.15");
  }

  @Test
  void updatePermitShouldFailTheAggregateWhenCanadianInvoiceSnapshotCannotBeBuilt() {
    PermitMutationRow current =
        withInvoiceContext(
            permitMutationRow("ACT"),
            LocalDate.of(2026, 3, 15),
            "CA",
            "00077880",
            "01");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    when(permitInvoiceOrchestrationServiceProvider.getIfAvailable())
        .thenReturn(permitInvoiceOrchestrationService);
    when(permitInvoiceOrchestrationService.supportsCountry("CA")).thenReturn(true);
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "CA"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains("Unable to coordinate the permit invoice status change.");
    verify(permitInvoiceOrchestrationService, never()).orchestrate(any(), any());
    verify(applicationReviewRepository, never()).updateStatus(anyLong(), any(), any(), any());
  }

  @Test
  void updatePermitShouldFailClosedForNonNumericCanadianFeeFactors() {
    PermitMutationRow current =
        withInvoiceContext(
            permitMutationRow("ACT"), LocalDate.of(2026, 3, 15), "CA", null, null);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    stubCanadianInvoiceApplication(1835L, "EX-700");
    when(permitInvoiceOrchestrationServiceProvider.getIfAvailable())
        .thenReturn(permitInvoiceOrchestrationService);
    when(permitInvoiceOrchestrationService.supportsCountry("CA")).thenReturn(true);
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                new PermitScaleDetailRow(
                    "101",
                    "TM-1",
                    "FI",
                    "A",
                    10.0d,
                    20L,
                    1000456L,
                    "7000123",
                    "PKG-1",
                    "C",
                    "100.00",
                    "ERR",
                    "1.5")));
    when(repository.findAverageMarketValueByScaleId("101"))
        .thenReturn(Optional.of(BigDecimal.valueOf(100)));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "CA"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains("Unable to coordinate the permit invoice status change.");
    verify(permitInvoiceOrchestrationService, never()).orchestrate(any(), any());
    verify(applicationReviewRepository, never()).updateStatus(anyLong(), any(), any(), any());
  }

  @Test
  void updatePermitShouldRejectInvoiceOrganizationThatDoesNotMatchScaleApplications() {
    PermitMutationRow current =
        withInvoiceContext(
            permitMutationRow("ACT"),
            LocalDate.of(2026, 3, 15),
            "CA",
            "00077880",
            "01");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    stubCanadianInvoiceApplication(1909L, "EX-700");
    when(permitInvoiceOrchestrationServiceProvider.getIfAvailable())
        .thenReturn(permitInvoiceOrchestrationService);
    when(permitInvoiceOrchestrationService.supportsCountry("CA")).thenReturn(true);
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(scale("101", "TM-1", "FI", "A", 10.0d, 20L, "7000123", "PKG-1")));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "CA"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains("Unable to coordinate the permit invoice status change.");
    verify(permitInvoiceOrchestrationService, never()).orchestrate(any(), any());
    verify(applicationReviewRepository, never()).updateStatus(anyLong(), any(), any(), any());
  }

  @Test
  void updatePermitShouldNameTheSubmitDateWhenCompletionHasNoneToInvoice() {
    PermitMutationRow current =
        withInvoiceContext(permitMutationRow("ACT"), null, "CA", null, null);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");
    stubInvoiceOrchestrationAvailability();
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "CA"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Enter a submit date on the Permit tab before completing the permit.");
    verify(permitInvoiceOrchestrationService, never()).orchestrate(any(), any());
  }

  @Test
  void updatePermitShouldCompleteAMinisterialPermitWhoseExpiryIsAfterTheExemptionExpiry() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(withOrgUnit(permitMutationRow("ACT"), 1903L)));
    stubTargetMinisterialExemption("EX-700");
    stubInvoiceOrchestration();
    stubNonCanadianInvoiceSnapshot(1903L);
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    // The exemption expires on 2026-12-31. Only an active permit must expire within it.
    PermitMutationRpcResponseDto response =
        service.updatePermit(
            withExpiryAndPort(
                formCheckRequest("COM", "42", "Legacy notes", "RCPT-100", "1903"),
                "02/01/2027",
                "VA"),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().expiryDate()).isEqualTo(LocalDate.of(2027, 2, 1));
    verify(permitInvoiceOrchestrationService).orchestrate(any(), eq("idir\\jsmith"));
  }

  @Test
  void updatePermitShouldSaveAMinisterialPermitWhoseSavedOwnerIsNotTheExemptionOwner() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubMinisterialExemptionOwnedBy("00099999");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("COM", "42", "test-2026-10-22"), "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00077881");
    assertThat(permitCaptor.getValue().remarks()).isEqualTo("test-2026-10-22");
  }

  @Test
  void updatePermitShouldSaveAnUnchangedStoredAccentedCompanyName() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(withDestinationCompanyName(permitMutationRow("COM"), "Société Générale")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            withShipping(
                formCheckRequest("COM", "42", "test-2026-10-22"),
                "Société Générale",
                "US",
                "MV North"),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().destinationCompanyName()).isEqualTo("Société Générale");
    assertThat(permitCaptor.getValue().remarks()).isEqualTo("test-2026-10-22");
  }

  @Test
  void updatePermitShouldRefuseNewlyTypedAccentedRemarks() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("COM", "42", "Expédition"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Permit remarks contains characters the current LEXIS database cannot store.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"CAN", "ACT"})
  void updatePermitShouldCancelOrReactivateAMinisterialPermitWhoseSavedOwnerIsNotTheExemptionOwner(
      String targetStatus) {
    stubInvoiceOrchestration();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubMinisterialExemptionOwnedBy("00099999");
    if ("ACT".equals(targetStatus)) {
      // Only a reactivated permit reads the owner and agent of its first application.
      stubFirstPackageApplicationClients(1835L, "00077881", "01", "00077880", "01");
    }
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest(targetStatus, "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitStatusCode()).isEqualTo(targetStatus);
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00077881");
  }

  @Test
  void updatePermitShouldCompleteAMinisterialPermitWhosePackageOwnerIsNotTheExemptionOwner() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(withOrgUnit(permitMutationRow("ACT"), 1903L)));
    stubMinisterialExemptionOwnedBy("00099999");
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-902", 1000457L)));
    when(repository.findApplicationInfoByNumber(1000457L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000457L,
                    "EX-700",
                    1903L,
                    "00077881",
                    "01",
                    "00077880",
                    "01",
                    "T",
                    "S")));
    stubInvoiceOrchestration();
    stubNonCanadianInvoiceSnapshot(1903L);
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("COM", "42", "Legacy notes", "RCPT-100", "1903"), "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    assertThat(response.permitStatus()).isEqualTo("COM");
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00077881");
    verify(permitInvoiceOrchestrationService).orchestrate(any(), eq("idir\\jsmith"));
  }

  @Test
  void updatePermitShouldTakeAFirstPackageOwnerThatIsNotTheExemptionOwner() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));
    stubMinisterialExemptionOwnedBy("00077881");
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-902", 1000457L)));
    when(repository.findApplicationInfoByNumber(1000457L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000457L,
                    "EX-700",
                    1835L,
                    "00099991",
                    "01",
                    "00077880",
                    "01",
                    "T",
                    "S")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("ACT", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00099991");
  }

  @ParameterizedTest
  @ValueSource(strings = {"COM", "PPD"})
  void updatePermitShouldTakeTheFirstApplicationOwnerAndAgentWhenAnInvoicedPermitIsSavedAsActive(
      String currentStatus) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow(currentStatus)));
    stubTargetMinisterialExemption("EX-700");
    stubFirstPackageApplicationClients(1835L, "00099991", "05", "00099992", "03");
    stubInvoiceOrchestration();
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    // The form submits the saved owner and agent locations.
    PermitMutationRpcResponseDto response =
        service.updatePermit(
            withClientLocations(formCheckRequest("ACT", "42", "Legacy notes"), "01", "01"),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    PermitMutationRow saved = permitCaptor.getValue();
    assertThat(saved.permitStatusCode()).isEqualTo("ACT");
    assertThat(saved.clientNumber()).isEqualTo("00099991");
    assertThat(saved.clientLocationCode()).isEqualTo("05");
    assertThat(saved.agentNumber()).isEqualTo("00099992");
    assertThat(saved.agentLocationCode()).isEqualTo("03");
    verify(permitInvoiceOrchestrationService).orchestrate(any(), eq("idir\\jsmith"));
  }

  @ParameterizedTest
  @CsvSource({"05,01", "01,05"})
  void updatePermitShouldKeepALocationChangeLockedWhenAReactivatedPermitKeepsItsClients(
      String ownerLocation, String agentLocation) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubTargetMinisterialExemption("EX-700");
    stubFirstPackageApplicationClients(1835L, "00077881", "01", "00077880", "01");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            withClientLocations(
                formCheckRequest("ACT", "42", "Legacy notes"), ownerLocation, agentLocation),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly(INVOICE_DETAILS_LOCKED_MESSAGE);
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verifyNoInteractions(permitInvoiceOrchestrationService);
  }

  @Test
  void updatePermitShouldTakeTheFirstApplicationOwnerAndAgentLocationsWhenAnActivePermitSwitchesClients() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));
    stubTargetMinisterialExemption("EX-700");
    stubFirstPackageApplicationClients(1835L, "00099991", "05", "00099992", "03");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    // The form submits the saved owner and agent locations.
    PermitMutationRpcResponseDto response =
        service.updatePermit(
            withClientLocations(formCheckRequest("ACT", "42", "Legacy notes"), "01", "01"),
            "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    PermitMutationRow saved = permitCaptor.getValue();
    assertThat(saved.permitStatusCode()).isEqualTo("ACT");
    assertThat(saved.clientNumber()).isEqualTo("00099991");
    assertThat(saved.clientLocationCode()).isEqualTo("05");
    assertThat(saved.agentNumber()).isEqualTo("00099992");
    assertThat(saved.agentLocationCode()).isEqualTo("03");
    verify(permitInvoiceOrchestrationService, never()).orchestrate(any(), any());
  }

  @Test
  void updatePermitShouldTakeTheFirstApplicationOwnerAndAgentWhenAnOrderInCouncilPermitIsReactivated() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubOrderInCouncilFirstApplication("00099991", "09", "00099998", "04");
    stubInvoiceOrchestration();
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("ACT", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitStatusCode()).isEqualTo("ACT");
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00099991");
    assertThat(permitCaptor.getValue().clientLocationCode()).isEqualTo("09");
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo("00099998");
    assertThat(permitCaptor.getValue().agentLocationCode()).isEqualTo("04");
  }

  @Test
  void updatePermitShouldCompleteAReactivatedPermitWithTheOwnerTakenFromItsFirstApplication() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(withOrgUnit(permitMutationRow("COM"), 1903L)));
    stubTargetMinisterialExemption("EX-700");
    stubFirstPackageApplicationClients(1903L, "00099991", "05", "00099992", "03");
    stubInvoiceOrchestration();
    stubNonCanadianInvoiceSnapshot(1903L);
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    // Each save submits the saved owner and agent locations, as the form does.
    PermitMutationRpcResponseDto reactivated =
        service.updatePermit(
            withClientLocations(
                formCheckRequest("ACT", "42", "Legacy notes", "RCPT-100", "1903"), "01", "01"),
            "idir\\jsmith");

    assertThat(reactivated.errors()).isEmpty();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    PermitMutationRow active = permitCaptor.getValue();
    assertThat(active.permitStatusCode()).isEqualTo("ACT");
    assertThat(active.clientNumber()).isEqualTo("00099991");
    assertThat(active.clientLocationCode()).isEqualTo("05");

    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(active));
    PermitMutationRpcResponseDto completed =
        service.updatePermit(
            withClientLocations(
                formCheckRequest("COM", "42", "Legacy notes", "RCPT-100", "1903"), "05", "03"),
            "idir\\jsmith");

    assertThat(completed.errors()).isEmpty();
    assertThat(completed.success()).isTrue();
    assertThat(completed.permitStatus()).isEqualTo("COM");
    verify(repository, times(2))
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitStatusCode()).isEqualTo("COM");
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00099991");
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo("00099992");
  }

  @Test
  void updatePermitShouldKeepTheCompletedOwnerAndAgentWhileThePermitStaysCompleted() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("COM", "42", "test-2026-10-23"), "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00077881");
    assertThat(permitCaptor.getValue().clientLocationCode()).isEqualTo("01");
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo("00077880");
    assertThat(permitCaptor.getValue().agentLocationCode()).isEqualTo("01");
    verify(repository, never()).findFirstPackageApplicationByPermitNumberRequired(anyLong());
  }

  @Test
  void updatePermitShouldStillCheckTheDateRelationshipsWhileThePermitStaysActive() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            withExpiryAndPort(
                formCheckRequest("ACT", "42", "Legacy notes"), "02/01/2027", "VA"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Expiry date cannot be after the exemption expiry date.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldRejectClientSelectedPaymentPendingStatus() {
    PermitMutationRow current =
        withInvoiceContext(
            permitMutationRow("ACT"),
            LocalDate.of(2026, 3, 15),
            "CA",
            "00077880",
            "01");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("PPD", "CA"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Payment pending is assigned automatically when an interior permit is completed without a receipt.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @Test
  void updatePermitShouldRollBackWhenInvoiceOrchestrationThrows() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(withOrgUnit(permitMutationRow("ACT"), 1903L)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));
    when(permitInvoiceOrchestrationServiceProvider.getIfAvailable())
        .thenReturn(permitInvoiceOrchestrationService);
    when(permitInvoiceOrchestrationService.supportsCountry("US")).thenReturn(true);
    stubNonCanadianInvoiceSnapshot(1903L);
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(permitInvoiceOrchestrationService.orchestrate(any(), eq("idir\\jsmith")))
        .thenThrow(new IllegalStateException("simulated GBMS outage"));
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitMutationRpcResponseDto response =
        transactionalService(transactionManager)
            .updatePermit(invoiceMaterialChangeRequest("COM", "US"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains("Unable to coordinate the permit invoice status change.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
    verify(applicationReviewRepository, never()).updateStatus(anyLong(), any(), any(), any());
  }

  @Test
  void updatePermitShouldSurfaceReconciliationBeforeRetry() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(withOrgUnit(permitMutationRow("ACT"), 1903L)));
    stubTargetMinisterialExemption("EX-700");
    stubNonCanadianInvoiceSnapshot(1903L);
    when(permitInvoiceOrchestrationServiceProvider.getIfAvailable())
        .thenReturn(permitInvoiceOrchestrationService);
    when(permitInvoiceOrchestrationService.supportsCountry("US")).thenReturn(true);
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(permitInvoiceOrchestrationService.orchestrate(any(), eq("idir\\jsmith")))
        .thenReturn(
            PermitInvoiceOrchestrationService.TransitionResult.failed(
                "Permit invoicing failed after GBMS processing began; reconcile before retry."));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "US"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Permit invoicing failed after GBMS processing began; reconcile before retry.");
  }

  @Test
  void updatePermitShouldSynchronizeMinisterialPackageCodesAndVolume() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findPackageInfoByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                new PackageInfoRow("PKG-903", 1000456L, 12.0d, 10.0d, 2.0d, null, null)));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationInfoRow(
                    1000456L,
                    "EX-700",
                    1835L,
                    "South Coast",
                    "T",
                    "S",
                    "HE/OT")));
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(
            List.of(
                scale("101", "TM1", "HE", "J", 10.3d, 11L, "7000123", "PKG-903"),
                scale("102", "TM2", "CE", "U", 5.5d, 4L, "7000123", "PKG-903"),
                scale("103", "TM3", "FI", "X", 99.0d, 1L, "8000999", "PKG-903")));
    when(applicationDetailsRpcService.synchronizePackageForPermitTransition(
            "PKG-903", 15.8d, "S", "T", "idir\\jsmith"))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("ACT", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(applicationDetailsRpcService)
        .synchronizePackageForPermitTransition(
            "PKG-903", 15.8d, "S", "T", "idir\\jsmith");
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @Test
  void updatePermitShouldLeaveOrderInCouncilPackageVolumeAndClassificationUnchanged() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("O"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(Optional.of(exemptionDetailWithClients("EX-700", "O", null, null)));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findPackageInfoByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                new PackageInfoRow("PKG-903", 1000456L, 12.0d, 10.0d, 2.0d, null, null)));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationInfoRow(
                    1000456L,
                    "EX-700",
                    1835L,
                    "South Coast",
                    "T",
                    "S",
                    "HE/OT")));

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("ACT", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository, never()).findScaleDetailsByPackageNumber(any());
    verify(applicationDetailsRpcService, never())
        .synchronizePackageForPermitTransition(any(), any(), any(), any(), any());
    verify(applicationDetailsRpcService, never())
        .synchronizePackageVolumeForPermitTransition(any(), any(), any());
  }

  @Test
  void updatePermitShouldFailClosedWhenLinkedPackageExemptionTypeIsUnavailable() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("ACT")));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findPackageInfoByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                new PackageInfoRow("PKG-903", 1000456L, 12.0d, 10.0d, 2.0d, null, null)));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationInfoRow(
                    1000456L,
                    "EX-MISSING",
                    1835L,
                    "South Coast",
                    "T",
                    "S",
                    "HE/OT")));
    when(repository.findExemptionTypeCode("EX-MISSING")).thenReturn(Optional.empty());

    PermitMutationRpcResponseDto response =
        service.updatePermit(formCheckRequest("ACT", "42", "Legacy notes"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains("Unable to synchronize linked application or package data.");
    verify(applicationDetailsRpcService, never())
        .synchronizePackageForPermitTransition(any(), any(), any(), any(), any());
  }

  @Test
  void updatePermitShouldSkipAPackageWhoseApplicationIsOnNoExemption() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findPackageInfoByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                new PackageInfoRow("PKG-903", 1000456L, 12.0d, 10.0d, 2.0d, null, null)));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationInfoRow(
                    1000456L, null, 1835L, "South Coast", "T", "S", "HE/OT")));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            formCheckRequest("COM", "42", "test-2026-10-22"), "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().remarks()).isEqualTo("test-2026-10-22");
    verify(applicationDetailsRpcService, never())
        .synchronizePackageForPermitTransition(any(), any(), any(), any(), any());
  }

  @Test
  void updatePermitShouldPersistBlanketOicLocationsBeforeFirstPackageCreatesHiddenApplication() {
    PermitMutationRow current =
        withAggregateRelationships(
            blanketOicPermitMutationRowWithStatus("ACT", 0L, 0.0d), "EX-700", null);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients("EX-700", "B", "00077881", "00077880")));
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitMutationRpcResponseDto response =
        transactionalService(transactionManager)
            .updatePermit(
                updatePermitRequest(null, null, "03", null, "04", null), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(transactionManager.commits).isEqualTo(1);
    assertThat(transactionManager.rollbacks).isZero();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    PermitMutationRow saved = permitCaptor.getValue();
    assertThat(saved.clientNumber()).isEqualTo(current.clientNumber());
    assertThat(saved.clientLocationCode()).isEqualTo("03");
    assertThat(saved.agentNumber()).isEqualTo(current.agentNumber());
    assertThat(saved.agentLocationCode()).isEqualTo("04");
    assertThat(saved.oicApplicationNumber()).isNull();
    assertThat(saved.permitVolume()).isZero();
    assertThat(saved.numberOfPieces()).isZero();
    assertThat(saved.oicRequestVolume()).isZero();
    assertThat(saved.oicRequestPieces()).isZero();
    verifyNoInteractions(applicationDetailsRpcService);
  }

  @Test
  void updatePermitShouldRollBackWhenBlanketOicHiddenApplicationOwnerSynchronizationFails() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients("EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(applicationDetailsRpcService.synchronizeApplicationOwner(
            1000999L, "00077881", "03", "idir\\jsmith"))
        .thenReturn(false);
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitMutationRpcResponseDto response =
        transactionalService(transactionManager)
            .updatePermit(
                updatePermitRequest(null, null, "03", null, null, null), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Unable to synchronize linked application or package data.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
    verify(applicationDetailsRpcService)
        .synchronizeApplicationOwner(1000999L, "00077881", "03", "idir\\jsmith");
  }

  @Test
  void updatePermitShouldSynchronizeBlanketOicHiddenApplicationOwnerForLocationChange() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(applicationDetailsRpcService.synchronizeApplicationOwner(
            1000999L, "00077881", "03", "idir\\jsmith"))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest(null, "00099999", "03", null, null, "1000999"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(applicationDetailsRpcService)
        .synchronizeApplicationOwner(1000999L, "00077881", "03", "idir\\jsmith");
  }

  @Test
  void updatePermitShouldOnlySynchronizeBlanketOicPackageVolume() {
    stubInvoiceOrchestration();
    stubNonCanadianInvoiceSnapshot(1903L);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(withOrgUnit(blanketOicPermitMutationRow(), 1903L)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);
    when(repository.findPackageNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findPackageInfoByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(
                new PackageInfoRow("PKG-903", 1000999L, 12.0d, 10.0d, 2.0d, null, null)));
    stubOicApplicationBinding("EX-700", "Y", 1903L);
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(
            List.of(
                scale("101", "TM1", "HE", "J", 10.3d, 11L, "7000123", "PKG-903"),
                scale("102", "TM2", "CE", "U", 5.5d, 4L, "7000123", "PKG-903")));
    when(applicationDetailsRpcService.synchronizePackageVolumeForPermitTransition(
            "PKG-903", 15.8d, "idir\\jsmith"))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            invoiceMaterialChangeRequest("COM", "US"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(applicationDetailsRpcService)
        .synchronizePackageVolumeForPermitTransition(
            "PKG-903", 15.8d, "idir\\jsmith");
    verify(applicationDetailsRpcService, never())
        .synchronizePackageForPermitTransition(any(), any(), any(), any(), any());
  }

  @Test
  void permitMutationApplicationsShouldIncludeTheHiddenOicApplication() {
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000457L, 1000456L));
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    stubOicApplicationBinding("EX-700");

    assertThat(service.getApplicationNumbersForPermitMutation(7000123L))
        .containsExactly(1000456L, 1000457L, 1000999L);
  }

  @Test
  void permitMutationExemptionShouldComeFromTheAuthoritativePermitRow() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));

    assertThat(service.getExemptionNumberForPermitMutation(7000123L))
        .isEqualTo("EX-700");
  }

  @Test
  void permitMutationClientScopeShouldComeFromTheAuthoritativePermitRow() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRowWithClients("00077881", "01", null, null)));

    assertThat(service.getClientScopeForPermitMutation(7000123L))
        .isEqualTo(
            new PermitDetailsRpcService.PermitMutationClientScope("00077881", null));
  }

  @Test
  void permitMutationExemptionShouldFailClosedWhenPermitCannotBeLoaded() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.getExemptionNumberForPermitMutation(7000123L))
        .isInstanceOf(DataRetrievalFailureException.class)
        .hasMessageContaining("could not be loaded");
  }

  @Test
  void permitMutationExemptionShouldFailClosedWhenStoredParentIsBlank() {
    PermitMutationRow permit =
        withAggregateRelationships(permitMutationRow(), "  ", null);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));

    assertThatThrownBy(() -> service.getExemptionNumberForPermitMutation(7000123L))
        .isInstanceOf(DataRetrievalFailureException.class)
        .hasMessageContaining("no authoritative exemption relationship");
  }

  @Test
  void permitMutationApplicationsShouldFailClosedForInvalidStoredOicRelationship() {
    PermitMutationRow permit =
        withAggregateRelationships(permitMutationRow(), "EX-700", 0L);
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of());
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permit));

    assertThatThrownBy(() -> service.getApplicationNumbersForPermitMutation(7000123L))
        .isInstanceOf(DataRetrievalFailureException.class)
        .hasMessageContaining("invalid OIC application relationship");
  }

  @Test
  void exemptionMutationApplicationsShouldUseStrictRelationshipDiscovery() {
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000457L, 1000456L));

    assertThat(service.getApplicationNumbersForExemptionMutation(" EX-700 "))
        .containsExactly(1000456L, 1000457L);
    verify(repository).findApplicationNumbersByExemptionNumberRequired("EX-700");
  }

  @Test
  void updatePermitShouldIgnoreSubmittedClientChangesForNormalPermits() {
    PermitMutationRow current = permitMutationRow();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00070001", "00070002")));
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-902", 1000457L)));
    when(repository.findApplicationInfoByNumber(1000457L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000457L,
                    "EX-700",
                    1835L,
                    "00070001",
                    "03",
                    "00070002",
                    "04",
                    "T",
                    "S")));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest("EX-700", "00099999", "00077880", null),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00070001");
    assertThat(permitCaptor.getValue().clientLocationCode()).isEqualTo("03");
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo("00070002");
    assertThat(permitCaptor.getValue().agentLocationCode()).isEqualTo("04");
  }

  @Test
  void updatePermitShouldPersistSubmittedMinisterialLocationsForAuthoritativeClients() {
    PermitMutationRow current = permitMutationRow();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-903", 1000456L)));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(Optional.of(permitCreationApplication()));
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest(
                "EX-700", "00099999", "03", "00099998", "04", null), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00077881");
    assertThat(permitCaptor.getValue().clientLocationCode()).isEqualTo("03");
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo("00077880");
    assertThat(permitCaptor.getValue().agentLocationCode()).isEqualTo("04");
    verify(clientLookupService).getClientDataRequired("00077881", "03");
    verify(clientLookupService).getClientDataRequired("00077880", "04");
  }

  @Test
  void updatePermitShouldPersistMinisterialLocationsBeforeAnyApplicationIsLinked() {
    PermitMutationRow current = permitMutationRow();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.empty());
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest(
                "EX-700", "00099999", "03", "00099998", "04", null), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00077881");
    assertThat(permitCaptor.getValue().clientLocationCode()).isEqualTo("03");
    assertThat(permitCaptor.getValue().agentNumber()).isEqualTo("00077880");
    assertThat(permitCaptor.getValue().agentLocationCode()).isEqualTo("04");
    verify(clientLookupService).getClientDataRequired("00077881", "03");
    verify(clientLookupService).getClientDataRequired("00077880", "04");
    verify(repository, never()).findApplicationInfoByNumber(anyLong());
  }

  @Test
  void updatePermitShouldRejectMinisterialLocationsOutsideAuthoritativeClients() {
    PermitMutationRow current = permitMutationRow();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(current));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-903", 1000456L)));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(Optional.of(permitCreationApplication()));
    when(clientLookupService.getClientDataRequired("00077881", "99")).thenReturn(Optional.empty());

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest("EX-700", null, "99", null, null, null), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).contains("The client number and location code could not be verified.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldRejectChangingItsExemptionBeforeResolvingAnotherBinding() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest("EX-800", "00077881", "00077880", null),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("The permit exemption cannot be changed through ordinary permit edit.");
    verify(repository, never()).findExemptionTypeCode("EX-800");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldRejectAssigningAnOicApplicationThroughGenericPermitUpdate() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest("EX-700", "00077881", "00077880", "1000999"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains("The OIC application relationship cannot be changed through permit update.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldRejectAStoredOicApplicationOutsideTheAuthoritativeExemption() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("BOIC-OTHER");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest(null, "00077881", "00077880", "1000999"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("The OIC application does not belong to the selected exemption.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldRejectAnOrdinaryApplicationStoredAsTheOicRelationship() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700", "N");

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest(null, "00077881", "00077880", "1000999"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("The OIC application does not belong to the selected exemption.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldRejectAnOicRelationshipWithoutAnAuthoritativeIndicator() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700", null);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest(null, "00077881", "00077880", "1000999"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("The OIC application does not belong to the selected exemption.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitShouldAcceptAnAuthoritativeOicApplicationRelationship() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "B", "00077881", "00077880")));
    stubOicApplicationBinding("EX-700", "Y");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            updatePermitRequest(null, "00077881", "00077880", "1000999"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository)
        .updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
  }

  @Test
  void updateShippingShouldRejectInvalidDate() {
    PermitMutationRequestDto request = updateShippingRequest("bad-date");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                new PermitMutationRow(
                    7000123L,
                    null,
                    null,
                    null,
                    null,
                    LocalDate.of(2026, 5, 1),
                    LocalDate.of(2026, 5, 1),
                    LocalDate.of(2026, 5, 2),
                    null,
                    LocalDate.of(2026, 6, 1),
                    10.0d,
                    10L,
                    0L,
                    null,
                    null,
                    "idir\\jsmith",
                    null,
                    "S",
                    "W",
                    "00070001",
                    "01",
                    null,
                    null,
                    "EX-700",
                    1835L,
                    null,
                    "ACT",
                    "S",
                    "US",
                    null,
                    null,
                    null,
                    null,
                    null,
                    "T")));

    PermitMutationRpcResponseDto response = service.updateShipping(request, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("Invalid date format.");
  }

  @Test
  void updateShippingShouldValidateTheMergedPermitBeforeUpdate() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", "00077881", "00077880")));

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", ""), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("A valid company name on the Shipping tab is required.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updateShippingShouldAllowAnOrderInCouncilExemption() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    stubPermitCreationExemption("EX-700", "O", "ACT", null, null);
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), isNull()))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Updated destination"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository)
        .updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), isNull());
  }

  @Test
  void updateShippingShouldRejectExpiredCanonicalPermitWithoutWriting() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("EXP")));

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Forged destination"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("Expired permits are read-only.");
    verify(repository, never()).findExemptionTypeCode(any());
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updateShippingShouldRejectAPortChangeOnACancelledPermit() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("CAN")));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            withExpiryAndPort(
                updateShippingRequest("2026-06-10", "Updated destination"), null, "PR"),
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Customs port of export cannot be changed on a cancelled permit.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updateShippingShouldSaveShippingDetailsOnACancelledPermit() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("CAN")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class),
            eq("idir\\jsmith"),
            isNull()))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Updated destination"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), isNull());
    assertThat(permitCaptor.getValue().permitStatusCode()).isEqualTo("CAN");
    assertThat(permitCaptor.getValue().destinationCompanyName())
        .isEqualTo("Updated destination");
  }

  @Test
  void updateShippingShouldSaveAMinisterialPermitWhoseSavedOwnerIsNotTheExemptionOwner() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubMinisterialExemptionOwnedBy("00099999");
    when(repository.updatePermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith"), isNull()))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "test-2026-10-22"), "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).updatePermitDetail(permitCaptor.capture(), eq("idir\\jsmith"), isNull());
    assertThat(permitCaptor.getValue().clientNumber()).isEqualTo("00077881");
    assertThat(permitCaptor.getValue().destinationCompanyName()).isEqualTo("test-2026-10-22");
  }

  @Test
  void updateShippingShouldSaveAnUnchangedStoredAccentedCompanyName() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(withDestinationCompanyName(permitMutationRow("COM"), "Société Générale")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith"), isNull()))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Société Générale"), "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).updatePermitDetail(permitCaptor.capture(), eq("idir\\jsmith"), isNull());
    assertThat(permitCaptor.getValue().destinationCompanyName()).isEqualTo("Société Générale");
    assertThat(permitCaptor.getValue().estimatedShippingDate())
        .isEqualTo(LocalDate.of(2026, 6, 10));
  }

  @Test
  void updateShippingShouldRefuseANewlyTypedAccentedCompanyName() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(withDestinationCompanyName(permitMutationRow("COM"), "Société Générale")));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Société Générale Ltée"), "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Company name on the Shipping tab contains characters the current LEXIS database cannot store.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"ACT", "PPD"})
  void updateShippingShouldRefreshFeesWhenTheCountryChangesOnAnActiveOrPaymentPendingPermit(
      String permitStatus) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow(permitStatus)));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Destination Co", "CA"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().countryCode()).isEqualTo("CA");
  }

  @ParameterizedTest
  @CsvSource({"true,true", "false,false"})
  void updateShippingShouldRefreshFeesForACompletedPermitOnlyWhenMinistryStaffChangeTheCountry(
      boolean ministryUser, boolean refreshed) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class),
            eq("idir\\jsmith"),
            refreshed ? eq(FEE_MASK_EFFECTIVE_DATE) : isNull()))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Destination Co", "CA"),
            "idir\\jsmith",
            ministryUser);

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(),
            eq("idir\\jsmith"),
            refreshed ? eq(FEE_MASK_EFFECTIVE_DATE) : isNull());
    assertThat(permitCaptor.getValue().countryCode()).isEqualTo("CA");
  }

  @Test
  void updateShippingShouldNeverRefreshFeesForACancelledPermit() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("CAN")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith"), isNull()))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Destination Co", "CA"), "idir\\jsmith", true);

    assertThat(response.success()).isTrue();
    verify(repository, never())
        .updatePermitDetail(any(), any(), eq(FEE_MASK_EFFECTIVE_DATE));
  }

  @ParameterizedTest
  @ValueSource(strings = {"ACT", "PPD", "COM"})
  void updateShippingShouldNotRefreshFeesWhenTheCountryIsUnchanged(String permitStatus) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow(permitStatus)));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith"), isNull()))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Destination Co", "us"), "idir\\jsmith", true);

    assertThat(response.success()).isTrue();
    verify(repository, never())
        .updatePermitDetail(any(), any(), eq(FEE_MASK_EFFECTIVE_DATE));
  }

  @Test
  void updateShippingTwoArgumentFormShouldNotTreatTheCallerAsMinistryStaff() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith"), isNull()))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Destination Co", "CA"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository, never())
        .updatePermitDetail(any(), any(), eq(FEE_MASK_EFFECTIVE_DATE));
  }

  @Test
  void updateShippingShouldRefuseMinistryStaffWhenAnInteriorCompletePermitWouldBecomePaymentPending() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                withOrgUnit(
                    permitMutationRowWithIssueAndReceipt("COM", LocalDate.of(2026, 3, 16), null),
                    1903L)));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Updated destination"), "idir\\jsmith", true);

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Receipt number should not be empty for a complete permit so it will be saved as Payment pending.");
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updateShippingShouldRefuseASubmitterWhenAnInteriorCompletePermitWouldBecomePaymentPending() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                withOrgUnit(
                    permitMutationRowWithIssueAndReceipt("COM", LocalDate.of(2026, 3, 16), null),
                    1903L)));
    stubTargetMinisterialExemption("EX-700");

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Updated destination"), "bceid\\submitter", false);

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Receipt number should not be empty for a complete permit so it will be saved as Payment pending.");
    assertThat(response.warnings()).isEmpty();
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updateShippingShouldSaveASubmitterChangeToAnInteriorCompletePermitWithAReceipt() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                withOrgUnit(
                    permitMutationRowWithIssueAndReceipt(
                        "COM", LocalDate.of(2026, 3, 16), "RCPT-1"),
                    1903L)));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("bceid\\submitter"), isNull()))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Updated destination"), "bceid\\submitter", false);

    assertThat(response.success()).isTrue();
    assertThat(response.permitStatus()).isEqualTo("COM");
    assertThat(response.warnings()).isEmpty();
    ArgumentCaptor<PermitMutationRow> captor = ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).updatePermitDetail(captor.capture(), eq("bceid\\submitter"), isNull());
    assertThat(captor.getValue().permitStatusCode()).isEqualTo("COM");
    assertThat(captor.getValue().destinationCompanyName()).isEqualTo("Updated destination");
  }

  @Test
  void updatePermitShouldSaveShippingChangesAndPaymentPendingForACompleteInteriorPermitWithoutAReceipt() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                withOrgUnit(
                    permitMutationRowWithIssueAndReceipt("COM", LocalDate.of(2026, 3, 16), null),
                    1903L)));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updatePermit(
            withShipping(
                formCheckRequest("COM", "42", "Legacy notes", "", "1903"),
                "test-2026-10-19",
                "CA",
                "MV South"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.permitStatus()).isEqualTo("PPD");
    assertThat(response.warnings())
        .containsExactly(ProvincialPermitMutationValidator.PAYMENT_PENDING_WARNING);
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(permitCaptor.getValue().permitStatusCode()).isEqualTo("PPD");
    assertThat(permitCaptor.getValue().receiptNumber()).isNull();
    assertThat(permitCaptor.getValue().destinationCompanyName()).isEqualTo("test-2026-10-19");
    assertThat(permitCaptor.getValue().countryCode()).isEqualTo("CA");
    assertThat(permitCaptor.getValue().transportName()).isEqualTo("MV South");
    // Both statuses are invoiced, so the move between them leaves the invoice alone.
    verify(permitInvoiceOrchestrationServiceProvider, never()).getIfAvailable();
  }

  @Test
  void updateShippingShouldSaveACompletePermitWithoutAReceiptOutsideTheInterior() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                permitMutationRowWithIssueAndReceipt("COM", LocalDate.of(2026, 3, 16), null)));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith"), isNull()))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Updated destination"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.permitStatus()).isEqualTo("COM");
  }

  @ParameterizedTest
  @ValueSource(strings = {"ACT", "COM"})
  void updateShippingShouldSaveAPermitWhoseStoredOverrideFeeIsZero(String permitStatus) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRowWithOverride(permitStatus, 0.0d, null)));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith"), isNull()))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Updated destination"), "idir\\jsmith");

    assertThat(response.errors()).isEmpty();
    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(permitCaptor.capture(), eq("idir\\jsmith"), isNull());
    assertThat(permitCaptor.getValue().overrideFee()).isNull();
  }

  @Test
  void updateShippingShouldAllowNonInvoiceShippingChangesAfterInvoicing() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class),
            eq("idir\\jsmith"),
            isNull()))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Updated destination"),
            "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), eq("idir\\jsmith"), isNull());
    assertThat(permitCaptor.getValue().destinationCompanyName())
        .isEqualTo("Updated destination");
    assertThat(permitCaptor.getValue().countryCode()).isEqualTo("US");
  }

  @Test
  void updateShippingShouldNotPassTheTwoElevenDateSoFeeInLieuValuesAreNotRecalculated() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));
    stubTargetMinisterialExemption("EX-700");
    when(repository.updatePermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith"), isNull()))
        .thenReturn(true);

    PermitMutationRpcResponseDto response =
        service.updateShipping(
            updateShippingRequest("2026-06-10", "Updated destination"), "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository)
        .updatePermitDetail(any(PermitMutationRow.class), eq("idir\\jsmith"), isNull());
    verify(repository, never())
        .updatePermitDetail(any(), any(), eq(FEE_MASK_EFFECTIVE_DATE));
  }

  @Test
  void feeCalculationShouldPropagateFeePolicyLookupOutages() {
    when(repository.findPermitPolicyContextByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                new PermitPolicyContextRow(
                    7000123L, 1835L, LocalDate.of(2026, 1, 15), null, "US", 0.0d)));
    when(repository.findFeePolicyPercentIncrease(LocalDate.of(2026, 1, 15), 1835L))
        .thenThrow(new DataAccessResourceFailureException("Oracle unavailable"));

    assertThatThrownBy(
            () -> service.getTotalFeesForPermit(7000123L, "US", "2026-01-15"))
        .isInstanceOf(DataAccessResourceFailureException.class);
  }

  @Test
  void feeCalculationShouldPropagateUnmanufacturedLookupOutages() {
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(scale("101", "TM1", "HEM", "J", 10.0d, 2L, "7000123", "PKG-1")));
    when(repository.isApplicationUnmanufactured(1000456L))
        .thenThrow(new DataAccessResourceFailureException("Oracle unavailable"));

    assertThatThrownBy(
            () -> service.getTotalFeesForPermit(7000123L, "US", "2026-01-15"))
        .isInstanceOf(DataAccessResourceFailureException.class);
  }

  @Test
  void feeCalculationShouldFailClosedWhenAverageMarketValueIsMissing() {
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(scale("101", "TM1", "HEM", "J", 10.0d, 2L, "7000123", "PKG-1")));
    when(repository.findPermitPolicyContextByPermitNumber(7000123L))
        .thenReturn(
            Optional.of(
                new PermitPolicyContextRow(
                    7000123L, 1835L, LocalDate.of(2026, 1, 15), null, "US", 0.0d)));
    when(repository.findFeePolicyPercentIncrease(LocalDate.of(2026, 1, 15), 1835L))
        .thenReturn(BigDecimal.ZERO);
    when(repository.isApplicationUnmanufactured(1000456L)).thenReturn(false);
    when(repository.findAverageMarketValueByScaleId("101")).thenReturn(Optional.empty());

    assertThatThrownBy(
            () -> service.getTotalFeesForPermit(7000123L, "US", "2026-01-15"))
        .isInstanceOf(DataRetrievalFailureException.class)
        .hasMessageContaining("Average market value was unavailable");
  }

  @Test
  void documentDetailsShouldIncludePermitAndApplicationDocuments() {
    when(repository.findPermitDocumentContextRows(7000123L))
        .thenReturn(
            List.of(
                new PermitDocumentContextRow(
                    new DocumentRow(50L, "permit.pdf", "", "INV"),
                    "Invoice",
                    "invoice",
                    null,
                    7000123L,
                    true),
                new PermitDocumentContextRow(
                    new DocumentRow(75L, "application.pdf", "", "INS"),
                    "Insurance",
                    "application",
                    1000456L,
                    null,
                    false)));

    List<PermitDocumentItemRpcResponseDto> response = service.getDocumentDetails(7000123L);

    assertThat(response).hasSize(2);
    assertThat(response.get(0).name()).isEqualTo("permit.pdf");
    assertThat(response.get(0).type()).isEqualTo("Invoice");
    assertThat(response.get(0).source()).isEqualTo("invoice");
    assertThat(response.get(0).sourcePermitNumber()).isEqualTo(7000123L);
    assertThat(response.get(0).deletable()).isTrue();
    assertThat(response.get(1).name()).isEqualTo("application.pdf");
    assertThat(response.get(1).type()).isEqualTo("Insurance");
    assertThat(response.get(1).source()).isEqualTo("application");
    assertThat(response.get(1).sourceApplicationNumber()).isEqualTo(1000456L);
    assertThat(response.get(1).deletable()).isFalse();
    verify(repository, times(1)).findPermitDocumentContextRows(7000123L);
    verify(repository, never()).findPermitDocumentDetailsByPermitNumber(7000123L);
    verify(repository, never()).findApplicationDocumentDetailsByApplicationNumber(anyLong());
    verify(repository, never()).isPermitFileAttachmentRequired(anyLong());
    verify(repository, never()).findAttachmentTypeDescription(any());
  }

  @Test
  void documentDetailsShouldFailClosedOnRelationshipTypeMismatch() {
    when(repository.findPermitDocumentContextRows(7000123L))
        .thenReturn(
            List.of(
                new PermitDocumentContextRow(
                    new DocumentRow(50L, "valid-permit.pdf", "", "PMT"),
                    "Permit",
                    "permit",
                    null,
                    7000123L,
                    true),
                new PermitDocumentContextRow(
                    new DocumentRow(51L, "invoice-code-on-permit-row.pdf", "", "INV"),
                    "Invoice",
                    "unknown",
                    null,
                    7000123L,
                    false),
                new PermitDocumentContextRow(
                    new DocumentRow(52L, "permit-code-on-invoice-row.pdf", "", "PMT"),
                    "Permit",
                    "unknown",
                    null,
                    7000123L,
                    false)));

    List<PermitDocumentItemRpcResponseDto> response =
        service.getDocumentDetails(7000123L);

    assertThat(response)
        .extracting(
            PermitDocumentItemRpcResponseDto::source,
            PermitDocumentItemRpcResponseDto::deletable)
        .containsExactly(
            tuple("permit", true),
            tuple("unknown", false),
            tuple("unknown", false));
  }

  @Test
  void documentDetailsShouldPropagatePermitRelationshipLookupFailure() {
    DataAccessResourceFailureException failure =
        new DataAccessResourceFailureException("permit attachment lookup unavailable");
    when(repository.findPermitDocumentContextRows(7000123L)).thenThrow(failure);

    assertThatThrownBy(() -> service.getDocumentDetails(7000123L)).isSameAs(failure);
  }

  @Test
  void documentDetailsShouldPropagateApplicationRelationshipLookupFailure() {
    DataAccessResourceFailureException failure =
        new DataAccessResourceFailureException("application relationship lookup unavailable");
    when(repository.findPermitDocumentContextRows(7000123L)).thenThrow(failure);

    assertThatThrownBy(() -> service.getDocumentDetails(7000123L)).isSameAs(failure);
  }

  @Test
  void applicationDocumentMutationShouldResolveOneAuthoritativeParent() {
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L, 1000457L));
    when(repository.findApplicationDocumentDetailsByApplicationNumberRequired(1000456L))
        .thenReturn(List.of(new DocumentRow(44L, "application.pdf", "", "INS")));
    when(repository.findApplicationDocumentDetailsByApplicationNumberRequired(1000457L))
        .thenReturn(List.of());

    assertThat(service.getApplicationNumberForDocumentMutation(44L, 7000123L))
        .contains(1000456L);
  }

  @Test
  void applicationDocumentMutationShouldFailClosedForAmbiguousOwnership() {
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L, 1000457L));
    when(repository.findApplicationDocumentDetailsByApplicationNumberRequired(anyLong()))
        .thenReturn(List.of(new DocumentRow(44L, "application.pdf", "", "INS")));

    assertThatThrownBy(
            () -> service.getApplicationNumberForDocumentMutation(44L, 7000123L))
        .isInstanceOf(DataRetrievalFailureException.class)
        .hasMessageContaining("ambiguous");
  }

  @Test
  void packageInfoShouldReturnBlankFieldsWhenPackageNotFound() {
    when(repository.findPackageInfoByPackageNumber("PKG-903")).thenReturn(Optional.empty());

    PermitPackageInfoRpcResponseDto response = service.getPackageInfo("PKG-903");

    assertThat(response.region()).isEmpty();
    assertThat(response.enduse()).isEmpty();
    assertThat(response.ageclass()).isEmpty();
    assertThat(response.volume()).isEmpty();
  }

  @Test
  void packageInfoShouldMapApplicationAndCodeDescriptions() {
    when(repository.findPackageInfoByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(new PackageInfoRow("PKG-903", 1000456L, 10.25d, 6.0d, 24.0d, "S", "T")));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationInfoRow(
                    1000456L, "EX-700", 1835L, "Coast Region", "T", "S", "HE/UT")));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findGrowthTypeDescription("S")).thenReturn(Optional.of("Standing"));
    when(repository.findProductTypeDescription("T")).thenReturn(Optional.of("Unmanufactured Timber"));

    PermitPackageInfoRpcResponseDto response = service.getPackageInfo("PKG-903");

    assertThat(response.region()).isEqualTo("Coast Region");
    assertThat(response.enduse()).isEqualTo("HE/UT");
    assertThat(response.ageclass()).isEqualTo("Standing");
    assertThat(response.volume()).isEqualTo("10.25");
    assertThat(response.length()).isEqualTo("6.0");
    assertThat(response.diameter()).isEqualTo("24.0");
    assertThat(response.productType()).isEqualTo("Unmanufactured Timber");
  }

  @Test
  void packageInfoShouldLeaveApplicationEndUseBlankWhenNoLegacyCandidateMatches() {
    when(repository.findPackageInfoByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(new PackageInfoRow("PKG-903", 1000456L, 10.25d, 6.0d, 24.0d, "S", "H")));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationInfoRow(1000456L, "EX-700", 1835L, "Coast Region", "H", "S", null)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findEndUsesByApplicationNumber(1000456L))
        .thenReturn(List.of(new EndUsePairRow("FI", "LUM")));
    when(repository.findCandidateExcolCodes(1, "FI", "LUM", 1835L))
        .thenReturn(List.of("HE/PL", "FI/OT"));
    when(repository.findGrowthTypeDescription("S")).thenReturn(Optional.of("Standing"));
    when(repository.findProductTypeDescription("H")).thenReturn(Optional.of("Harvested Timber"));

    PermitPackageInfoRpcResponseDto response = service.getPackageInfo("PKG-903");

    assertThat(response.enduse()).isEmpty();
  }

  @Test
  void packageInfoShouldUsePackageClassificationsForBlanketOic() {
    when(repository.findPackageInfoByPackageNumber("PKG-903"))
        .thenReturn(
            Optional.of(new PackageInfoRow("PKG-903", 1000456L, 10.25d, 6.0d, 24.0d, "S", "H")));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationInfoRow(
                    1000456L, "EX-701", 1835L, "Coast Region", "S", "O", "APP-ENDUSE")));
    when(repository.findExemptionTypeCode("EX-701")).thenReturn(Optional.of("B"));
    when(repository.findEndUsesByPackageNumber("PKG-903"))
        .thenReturn(List.of(new EndUsePairRow("HE", "UT")));
    when(repository.findGrowthTypeDescription("S")).thenReturn(Optional.of("Standing"));
    when(repository.findProductTypeDescription("H")).thenReturn(Optional.of("Harvested Timber"));

    PermitPackageInfoRpcResponseDto response = service.getPackageInfo("PKG-903");

    assertThat(response.enduse()).isEqualTo("HE/UT\n");
    assertThat(response.ageclass()).isEqualTo("Standing");
    assertThat(response.productType()).isEqualTo("Harvested Timber");
  }

  @Test
  void packageDetailsShouldReturnEmptyDefaultsWhenPackageNotFound() {
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(Optional.empty());

    PermitPackageDetailsRpcResponseDto response = service.getPackageDetails("PKG-903");

    assertThat(response.success()).isFalse();
    assertThat(response.packageNumber()).isEmpty();
    assertThat(response.scaledVolume()).isEqualTo(0.0d);
    assertThat(response.remainingVolume()).isEmpty();
  }

  @Test
  void packageDetailsShouldKeepAStoredSecondDecimalInPackageAndScaledVolumes() {
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new PackageDetailsRow("PKG-903", 2.0d, 6.0d, 24.0d, "ACT", "", "N", "S")));
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(List.of(scale("101", "TM1", "HEM", "J", 0.05d, 1L, "7000123", "PKG-903")));

    PermitPackageDetailsRpcResponseDto response = service.getPackageDetails("PKG-903");

    assertThat(response.volume()).isEqualTo("2.0");
    assertThat(response.scaledVolume()).isEqualTo(0.05d);
  }

  @Test
  void packageDetailsShouldMapPackageFieldsAndScaledVolume() {
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new PackageDetailsRow(
                    "PKG-903", 10.25d, 6.0d, 24.0d, "ACT", "Reviewed", "N", "S")));
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(
            List.of(
                scale("101", "TM1", "HEM", "J", 2.35d, 4L, "7000123", "PKG-903"),
                scale("102", "TM2", "FIR", "K", 1.24d, 2L, "7000123", "PKG-903")));
    when(repository.findPackageStatusDescription("ACT")).thenReturn(Optional.of("Active"));
    when(repository.findGrowthTypeDescription("S")).thenReturn(Optional.of("Standing"));

    PermitPackageDetailsRpcResponseDto response = service.getPackageDetails("PKG-903");

    assertThat(response.success()).isTrue();
    assertThat(response.packageNumber()).isEqualTo("PKG-903");
    assertThat(response.volume()).isEqualTo("10.25");
    assertThat(response.scaledVolume()).isEqualTo(3.59d);
    assertThat(response.remainingVolume()).isEqualTo("6.66");
    assertThat(response.length()).isEqualTo("6.0");
    assertThat(response.diameter()).isEqualTo("24.0");
    assertThat(response.status()).isEqualTo("ACT");
    assertThat(response.comments()).isEqualTo("Reviewed");
    assertThat(response.statusDesc()).isEqualTo("Active");
    assertThat(response.reprocessed()).isEqualTo("N");
    assertThat(response.ageClass()).isEqualTo("Standing");
  }
  @Test
  void packageDetailsShouldGiveTheExactRemainingVolumeForTwoDecimalScales() {
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-904"))
        .thenReturn(
            Optional.of(
                new PackageDetailsRow("PKG-904", 2.0d, 6.0d, 24.0d, "ACT", "", "N", "O")));
    when(repository.findScaleDetailsByPackageNumber("PKG-904"))
        .thenReturn(
            List.of(
                scale("201", "TM1", "HEM", "J", 0.25d, 1L, "7000123", "PKG-904"),
                scale("202", "TM2", "HEM", "K", 0.25d, 1L, "7000123", "PKG-904")));

    PermitPackageDetailsRpcResponseDto response = service.getPackageDetails("PKG-904");

    // The total and remaining limit use the exact scale sum.
    assertThat(response.scaledVolume()).isEqualTo(0.5d);
    assertThat(response.remainingVolume()).isEqualTo("1.5");
  }

  @Test
  void packageDetailsShouldNotGiveANegativeRemainingVolume() {
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-905"))
        .thenReturn(
            Optional.of(
                new PackageDetailsRow("PKG-905", 1.0d, 6.0d, 24.0d, "ACT", "", "N", "O")));
    when(repository.findScaleDetailsByPackageNumber("PKG-905"))
        .thenReturn(List.of(scale("301", "TM1", "HEM", "J", 1.25d, 1L, "7000123", "PKG-905")));

    PermitPackageDetailsRpcResponseDto response = service.getPackageDetails("PKG-905");

    assertThat(response.remainingVolume()).isEqualTo("0");
  }

  @Test
  void hasFormChangesShouldReturnFalseWhenTrackedFieldsMatch() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));

    PermitMutationRequestDto request = formCheckRequest(" ACT ", "42", " Legacy notes ");

    boolean changed = service.hasFormChanges(request);

    assertThat(changed).isFalse();
  }

  @Test
  void hasFormChangesShouldReturnTrueWhenTrackedFieldDiffers() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));

    PermitMutationRequestDto request = formCheckRequest("ACT", "42", "Changed notes");

    boolean changed = service.hasFormChanges(request);

    assertThat(changed).isTrue();
  }

  @Test
  void updateScaleSelectionShouldRecalculateOnceAfterAllChangesWithoutChangingApplicationStatuses() {
    stubScaleSelection();
    stubScaleAttachWrites();
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                scale("101", "TEST", "HEM", "J", 1d, 1L, "7000123", "PKG-903"),
                scale("102", "TEST", "HEM", "J", 2d, 3L, "7000123", "PKG-903")));
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitPersistenceRpcResponseDto result =
        transactionalService(transactionManager)
            .updateScaleSelection(7000123L, List.of("101", "102"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isTrue();
    assertThat(transactionManager.commits).isEqualTo(1);
    assertThat(transactionManager.rollbacks).isZero();
    var order = inOrder(repository);
    order.verify(repository).updateScaleDetailWithoutFeeRecalc(scaleRow("101"), eq("idir\\jsmith"));
    order.verify(repository).updateScaleDetailWithoutFeeRecalc(scaleRow("102"), eq("idir\\jsmith"));
    order.verify(repository).recalculatePermitFees(7000123L);
    order.verify(repository).findScaleDetailsByPermitNumber(7000123L);
    ArgumentCaptor<PermitMutationRow> totals = ArgumentCaptor.forClass(PermitMutationRow.class);
    order.verify(repository).updatePermitDetail(totals.capture(), eq("idir\\jsmith"), eq(null));
    assertThat(totals.getValue().permitVolume()).isEqualTo(3d);
    assertThat(totals.getValue().numberOfPieces()).isEqualTo(4L);
    verify(repository).findPackagesByExemptionNumberRequired("EX-700");
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verifyNoInteractions(applicationReviewRepository);
  }

  @Test
  void updateScaleSelectionShouldLeaveApplicationStatusesAloneForAReplacementRow() {
    stubScaleSelection();
    when(repository.updateScaleDetail(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(repository.findScaleMutationById("101"))
        .thenReturn(
            Optional.of(
                scaleMutation("101", 1000456L, 7000123L, Timestamp.valueOf("2026-01-01 10:00:00"))));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(scale("102", "TEST", "HEM", "J", 1d, 1L, "7000123", "PKG-903")));

    PermitPersistenceRpcResponseDto result =
        service.updateScaleSelection(7000123L, List.of("102"), List.of("101"), "idir\\jsmith");

    assertThat(result.success()).isTrue();
    ArgumentCaptor<ScaleMutationRecord> detached = ArgumentCaptor.forClass(ScaleMutationRecord.class);
    verify(repository).updateScaleDetail(detached.capture(), eq("idir\\jsmith"));
    assertThat(detached.getValue())
        .extracting(ScaleMutationRecord::scaleDetailId, ScaleMutationRecord::exportPermitDetailNumber)
        .containsExactly("101", null);
    verifyOneFeeRecalcOnAttach(7000123L, "102");
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verify(repository, never()).findScaleMutationDetailsByApplicationNumber(anyLong());
    verifyNoInteractions(applicationReviewRepository);
    verify(repository).findScaleDetailsByPermitNumber(7000123L);
  }

  @Test
  void updateScaleSelectionShouldShareEligibilityAcrossDifferentApplications() {
    stubScaleSelection();
    when(repository.findScaleMutationById("102"))
        .thenReturn(
            Optional.of(
                scaleMutation(
                    "102", 1000457L, "PKG-904", null, Timestamp.valueOf("2026-01-01 10:00:00"))));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(
            List.of(
                new PackageCandidateRow(1000456L, "PKG-903"),
                new PackageCandidateRow(1000457L, "PKG-904")));
    stubScaleAttachWrites();

    var result =
        service.updateScaleSelection(7000123L, List.of("101", "102"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isTrue();
    verify(repository).findPackagesByExemptionNumberRequired("EX-700");
    verify(repository).findExemptionTypeCode("EX-700");
    verifyOneFeeRecalcOnLastAttachedRow(7000123L, "101", "102");
  }

  @Test
  void updateScaleSelectionShouldRecalcAfterEveryRowWhenIncomingRowsShareAFeeKey() {
    stubScaleSelection();
    ScaleMutationRow first =
        scaleMutation("101", 1000456L, "PKG-903", null, Timestamp.valueOf("2026-01-01 10:00:00"));
    when(repository.findScaleMutationById("101")).thenReturn(Optional.of(first));
    when(repository.findScaleMutationById("102")).thenReturn(Optional.of(sameFeeKeyAs(first, "102")));
    stubFeeRecalcAfterEveryRowWrites();

    var result =
        service.updateScaleSelection(7000123L, List.of("102", "101"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isTrue();
    verifyFeeRecalcAfterEveryRow(7000123L, "102", "101");
  }

  @Test
  void updateScaleSelectionShouldRecalcAfterEveryRowWhenARowOnThePermitSharesAFeeKey() {
    stubScaleSelection();
    ScaleMutationRow first =
        scaleMutation("101", 1000456L, "PKG-903", null, Timestamp.valueOf("2026-01-01 10:00:00"));
    when(repository.findScaleMutationById("101")).thenReturn(Optional.of(first));
    when(repository.findScaleFeeKeysByPermitNumber(7000123L))
        .thenReturn(List.of(feeKeyOf(sameFeeKeyAs(first, "900"))));
    stubFeeRecalcAfterEveryRowWrites();

    var result =
        service.updateScaleSelection(7000123L, List.of("101", "102"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isTrue();
    verifyFeeRecalcAfterEveryRow(7000123L, "101", "102");
  }

  @Test
  void updateScaleSelectionShouldRecalcAfterEveryRowWhenTwoRowsWriteTheSameId() {
    stubScaleSelection();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findScaleMutationById("42"))
        .thenReturn(Optional.of(scaleMutation("42", 1000456L, "PKG-903", null, entryTimestamp)));
    when(repository.findScaleMutationById("00042"))
        .thenReturn(Optional.of(scaleMutation("00042", 1000456L, "PKG-903", null, entryTimestamp)));
    stubFeeRecalcAfterEveryRowWrites();

    // Both rows' writes bind 42, as main's UPDATE_SCALE call does, so legacy's per-row order stays.
    var result =
        service.updateScaleSelection(
            7000123L, List.of("101", "102", "42", "00042"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isTrue();
    verifyFeeRecalcAfterEveryRow(7000123L, "101", "102", "42", "00042");
  }

  @Test
  void updateScaleSelectionShouldRecalcAfterEveryRowWhenALaterRowIsAlreadyOnThePermit() {
    stubScaleSelection();
    ScaleMutationRow reincluded =
        scaleMutation("102", 1000456L, "PKG-903", 7000123L, Timestamp.valueOf("2026-01-01 10:00:00"));
    when(repository.findScaleMutationById("102")).thenReturn(Optional.of(reincluded));
    stubFeeRecalcAfterEveryRowWrites();

    // Legacy's recalc for row 101 refreshes row 102 before its UPDATE_SCALE copies it to the audit.
    var result =
        service.updateScaleSelection(7000123L, List.of("101", "102"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isTrue();
    verifyFeeRecalcAfterEveryRow(7000123L, "101", "102");
  }

  @Test
  void updateScaleSelectionShouldKeepAPaddedStoredIdApartFromTheIncomingRow() {
    stubScaleSelection();
    ScaleMutationRow incoming =
        scaleMutation("42", 1000456L, "PKG-903", null, Timestamp.valueOf("2026-01-01 10:00:00"));
    when(repository.findScaleMutationById("42")).thenReturn(Optional.of(incoming));
    // Oracle's VARCHAR2 key tells '42 ' and '42' apart, so they are two rows sharing a fee key.
    when(repository.findScaleFeeKeysByPermitNumber(7000123L))
        .thenReturn(List.of(feeKeyOf(sameFeeKeyAs(incoming, "42 "))));
    stubFeeRecalcAfterEveryRowWrites();

    var result =
        service.updateScaleSelection(
            7000123L, List.of("101", "102", "42"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isTrue();
    verifyFeeRecalcAfterEveryRow(7000123L, "101", "102", "42");
  }

  @Test
  void updateScaleSelectionShouldKeepUpdateScaleForOneRowThatSharesAFeeKeyOnThePermit() {
    permitTotalsUpdateSucceeds();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    ScaleMutationRow attaching =
        scaleMutation("101", 1000456L, "PKG-903", null, Timestamp.valueOf("2026-01-01 10:00:00"));
    when(repository.findScaleMutationById("101")).thenReturn(Optional.of(attaching));
    when(repository.findScaleFeeKeysByPermitNumber(7000123L))
        .thenReturn(List.of(feeKeyOf(sameFeeKeyAs(attaching, "900"))));
    stubFeeRecalcAfterEveryRowWrites();

    var result =
        service.updateScaleSelection(7000123L, List.of("101"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isTrue();
    verifyFeeRecalcAfterEveryRow(7000123L, "101");
  }

  @Test
  void updateScaleSelectionShouldNotCountAReincludedOrRemovedRowAsAFeeKeyCollision() {
    stubScaleSelection();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    ScaleMutationRow reincluded = scaleMutation("101", 1000456L, "PKG-903", 7000123L, entryTimestamp);
    ScaleMutationRow removed = sameFeeKeyAs(reincluded, "900");
    when(repository.findScaleMutationById("101")).thenReturn(Optional.of(reincluded));
    when(repository.findScaleMutationById("900")).thenReturn(Optional.of(removed));
    // Read after the removal, so row 900 is gone and row 101 is already on the permit.
    when(repository.findScaleFeeKeysByPermitNumber(7000123L))
        .thenReturn(List.of(feeKeyOf(reincluded)));
    stubScaleAttachWrites();
    // The removal still goes through UPDATE_SCALE.
    when(repository.updateScaleDetail(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);

    var result =
        service.updateScaleSelection(
            7000123L, List.of("101", "102"), List.of("900"), "idir\\jsmith");

    assertThat(result.success()).isTrue();
    var order = inOrder(repository);
    order.verify(repository)
        .updateScaleDetail(
            argThat(row -> row != null && "900".equals(row.scaleDetailId())
                && row.exportPermitDetailNumber() == null),
            eq("idir\\jsmith"));
    order.verify(repository).findScaleFeeKeysByPermitNumber(7000123L);
    order.verify(repository)
        .updateScaleDetailWithoutFeeRecalc(attachedScaleRow("101", 7000123L), eq("idir\\jsmith"));
    order.verify(repository)
        .updateScaleDetailWithoutFeeRecalc(attachedScaleRow("102", 7000123L), eq("idir\\jsmith"));
    order.verify(repository).recalculatePermitFees(7000123L);
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void updateScaleSelectionShouldPreserveExactPackageAndApplicationEligibility(
      boolean wrongApplication) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findScaleMutationById("101"))
        .thenReturn(
            Optional.of(
                scaleMutation(
                    "101", 1000456L, "PKG-903  ", null, Timestamp.valueOf("2026-01-01 10:00:00"))));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(
            List.of(
                new PackageCandidateRow(
                    wrongApplication ? 1000457L : 1000456L,
                    wrongApplication ? "PKG-903  " : "PKG-903")));

    var result =
        service.updateScaleSelection(7000123L, List.of("101"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isFalse();
    assertThat(result.errors()).containsExactly("Scale detail is not eligible for this permit.");
    verify(repository).findPackagesByExemptionNumberRequired("EX-700");
    verifyNoScaleWrites();
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
  }

  @Test
  void updateScaleSelectionShouldLoadBlanketOicEligibilityOnceForPaddedPackage() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    stubOicApplicationBinding("EX-700");
    when(repository.findPackageNumbersByOicPermitNumber(7000123L))
        .thenReturn(List.of("PKG-903  "));
    for (String id : List.of("101", "102")) {
      when(repository.findScaleMutationById(id))
          .thenReturn(
              Optional.of(
                  scaleMutation(
                      id, 1000999L, "PKG-903  ", null, Timestamp.valueOf("2026-01-01 10:00:00"))));
    }
    stubScaleAttachWrites();

    var result =
        service.updateScaleSelection(7000123L, List.of("101", "102"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isTrue();
    verify(repository).findPackageNumbersByOicPermitNumber(7000123L);
    verify(repository).findExemptionTypeCode("EX-700");
    verify(repository).findApplicationInfoByNumber(1000999L);
    verify(repository, never()).findPackagesByExemptionNumberRequired(any());
    verifyOneFeeRecalcOnLastAttachedRow(7000123L, "101", "102");
  }

  @Test
  void updateScaleSelectionShouldLeaveTheApplicationPermittedWhenItsScalesAreExcluded() {
    permitTotalsUpdateSucceeds();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());
    for (String id : List.of("101", "102")) {
      when(repository.findScaleMutationById(id))
          .thenReturn(
              Optional.of(
                  scaleMutation(id, 1000456L, 7000123L, Timestamp.valueOf("2026-01-01 10:00:00"))));
    }
    when(repository.updateScaleDetail(any(), eq("idir\\jsmith"))).thenReturn(true);

    PermitPersistenceRpcResponseDto result =
        service.updateScaleSelection(7000123L, List.of(), List.of("101", "102"), "idir\\jsmith");

    assertThat(result.success()).isTrue();
    var order = inOrder(repository);
    order.verify(repository, times(2)).updateScaleDetail(any(), eq("idir\\jsmith"));
    order.verify(repository).findScaleDetailsByPermitNumber(7000123L);
    ArgumentCaptor<PermitMutationRow> totals = ArgumentCaptor.forClass(PermitMutationRow.class);
    order.verify(repository).updatePermitDetail(totals.capture(), eq("idir\\jsmith"), eq(null));
    assertThat(totals.getValue().permitVolume()).isEqualTo(0d);
    assertThat(totals.getValue().numberOfPieces()).isEqualTo(0L);
    verify(repository, never()).findPackagesByExemptionNumberRequired(any());
    verify(repository, never()).findPackageNumbersByOicPermitNumber(anyLong());
    verify(repository, never()).findScaleMutationDetailsByApplicationNumber(anyLong());
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verifyNoInteractions(applicationReviewRepository);
  }

  @Test
  void updateScaleSelectionShouldWriteNothingAndRollBackWhenALaterRowIsRejected() {
    stubScaleSelection();
    when(repository.findScaleMutationById("102")).thenReturn(Optional.empty());
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitPersistenceRpcResponseDto result =
        transactionalService(transactionManager)
            .updateScaleSelection(7000123L, List.of("101", "102"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isFalse();
    assertThat(result.errors()).containsExactly("Scale detail not found.");
    verifyNoScaleWrites();
    verify(repository, never()).findScaleDetailsByPermitNumber(anyLong());
    verifyNoInteractions(applicationReviewRepository);
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void updateScaleSelectionShouldRollBackWhenLaterWriteFails() {
    stubScaleSelection();
    when(repository.updateScaleDetailWithoutFeeRecalc(
            any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true, false);
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitPersistenceRpcResponseDto result =
        transactionalService(transactionManager)
            .updateScaleSelection(7000123L, List.of("101", "102"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isFalse();
    assertThat(result.errors()).containsExactly("Unable to update scale detail.");
    verify(repository, times(2)).updateScaleDetailWithoutFeeRecalc(any(), eq("idir\\jsmith"));
    verify(repository, never()).recalculatePermitFees(any());
    verify(repository, never()).findScaleDetailsByPermitNumber(anyLong());
    verifyNoInteractions(applicationReviewRepository);
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void updateScaleSelectionShouldRollBackWhenFinalTotalsWriteFails() {
    stubScaleSelection();
    stubScaleAttachWrites();
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());
    when(repository.updatePermitDetail(any(), eq("idir\\jsmith"), eq(null))).thenReturn(false);
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitPersistenceRpcResponseDto result =
        transactionalService(transactionManager)
            .updateScaleSelection(7000123L, List.of("101", "102"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isFalse();
    assertThat(result.errors()).containsExactly("Unable to recalculate permit totals.");
    verifyOneFeeRecalcOnLastAttachedRow(7000123L, "101", "102");
    verify(repository).findScaleDetailsByPermitNumber(7000123L);
    verify(repository).updatePermitDetail(any(), eq("idir\\jsmith"), eq(null));
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void updateScaleSelectionShouldRejectContradictoryChangesBeforeWriting() {
    PermitPersistenceRpcResponseDto result =
        service.updateScaleSelection(7000123L, List.of("101"), List.of("101"), "idir\\jsmith");
    assertThat(result.success()).isFalse();
    verifyNoInteractions(repository);
  }

  @ParameterizedTest
  @ValueSource(strings = {"COM", "EXP", "CAN"})
  void updateScaleSelectionShouldPreserveLockedStatuses(String status) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow(status)));
    PermitPersistenceRpcResponseDto result =
        service.updateScaleSelection(7000123L, List.of("101"), List.of(), "idir\\jsmith");
    assertThat(result.success()).isFalse();
    verifyNoScaleWrites();
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void updateScaleSelectionShouldRefuseNewApplicationOnPaymentPendingPermit(
      boolean attachmentRoute) {
    permitTotalsUpdateSucceeds();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("PPD")));
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L));
    when(repository.findScaleMutationById("201"))
        .thenReturn(
            Optional.of(
                scaleMutation("201", 1000457L, null, Timestamp.valueOf("2026-01-01 10:00:00"))));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(
            List.of(
                new PackageCandidateRow(1000456L, "PKG-903"),
                new PackageCandidateRow(1000457L, "PKG-903")));
    lenient()
        .when(repository.findApplicationStatusCodeByNumber(1000457L))
        .thenReturn(Optional.of("EXE"));
    lenient()
        .when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    lenient()
        .when(applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            1000457L, "PMT", null, "idir\\jsmith", List.of("EXE")))
        .thenReturn(
            new ApplicationReviewRepository.ApplicationStatusTransitionRow(
                true, true, true, "EXE", null));
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();
    PermitDetailsRpcService transactional = transactionalService(transactionManager);

    PermitPersistenceRpcResponseDto result =
        attachmentRoute
            ? transactional.updateScaleAttachment("201", 7000123L, true, "idir\\jsmith")
            : transactional.updateScaleSelection(
                7000123L, List.of("201"), List.of(), "idir\\jsmith");

    assertThat(result.success()).isFalse();
    assertThat(result.errors())
        .containsExactly(
            "Applications cannot be added to a completed, payment-pending, expired, or cancelled permit.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
    verifyNoScaleWrites();
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verifyNoInteractions(applicationReviewRepository);
  }

  @Test
  void updateScaleSelectionShouldReplaceLinkedApplicationScalesOnPaymentPendingPermit() {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("PPD")));
    when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
        .thenReturn(List.of(1000456L));
    when(repository.findScaleMutationById("101"))
        .thenReturn(Optional.of(scaleMutation("101", 1000456L, 7000123L, entryTimestamp)));
    when(repository.findScaleMutationById("102"))
        .thenReturn(Optional.of(scaleMutation("102", 1000456L, null, entryTimestamp)));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.updateScaleDetail(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);

    PermitPersistenceRpcResponseDto result =
        service.updateScaleSelection(7000123L, List.of("102"), List.of("101"), "idir\\jsmith");

    assertThat(result.success()).isTrue();
    var order = inOrder(repository);
    order.verify(repository).findApplicationNumbersByPermitNumberRequired(7000123L);
    order.verify(repository).updateScaleDetail(scaleRow("101"), eq("idir\\jsmith"));
    order.verify(repository).updateScaleDetailWithoutFeeRecalc(scaleRow("102"), eq("idir\\jsmith"));
    order.verify(repository).recalculatePermitFees(7000123L);
    verifyNoInteractions(applicationReviewRepository);
  }

  private void stubScaleAttachWrites() {
    when(repository.updateScaleDetailWithoutFeeRecalc(
            any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
  }

  /** Attached rows skip UPDATE_SCALE; the permit's fees are recalculated once, after the last. */
  private void verifyOneFeeRecalcOnLastAttachedRow(Long permitNumber, String... scaleIdsInOrder) {
    var order = inOrder(repository);
    for (String scaleId : scaleIdsInOrder) {
      order
          .verify(repository)
          .updateScaleDetailWithoutFeeRecalc(
              attachedScaleRow(scaleId, permitNumber), eq("idir\\jsmith"));
    }
    order.verify(repository).recalculatePermitFees(permitNumber);
    verify(repository, times(scaleIdsInOrder.length))
        .updateScaleDetailWithoutFeeRecalc(any(), any());
    verify(repository).recalculatePermitFees(any());
    verify(repository, never()).updateScaleDetail(any(), any());
  }

  /** The attached rows skip UPDATE_SCALE, and the permit's fees are recalculated once after them. */
  private void verifyOneFeeRecalcOnAttach(Long permitNumber, String... attachedScaleIdsInOrder) {
    var order = inOrder(repository);
    for (String scaleId : attachedScaleIdsInOrder) {
      order
          .verify(repository)
          .updateScaleDetailWithoutFeeRecalc(
              attachedScaleRow(scaleId, permitNumber), eq("idir\\jsmith"));
    }
    order.verify(repository).recalculatePermitFees(permitNumber);
    verify(repository, times(attachedScaleIdsInOrder.length))
        .updateScaleDetailWithoutFeeRecalc(any(), any());
    verify(repository).recalculatePermitFees(any());
  }

  private void stubFeeRecalcAfterEveryRowWrites() {
    when(repository.updateScaleDetail(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
  }

  /** Rows sharing a fee key keep legacy's UPDATE_SCALE, and its recalc, after every row. */
  private void verifyFeeRecalcAfterEveryRow(Long permitNumber, String... scaleIdsInOrder) {
    var order = inOrder(repository);
    for (String scaleDetailId : scaleIdsInOrder) {
      order
          .verify(repository)
          .updateScaleDetail(attachedScaleRow(scaleDetailId, permitNumber), eq("idir\\jsmith"));
    }
    verify(repository, times(scaleIdsInOrder.length)).updateScaleDetail(any(), any());
    verify(repository, never()).updateScaleDetailWithoutFeeRecalc(any(), any());
    verify(repository, never()).recalculatePermitFees(any());
  }

  /** A second physical row with the same timber mark, species, grade and package. */
  private static ScaleMutationRow sameFeeKeyAs(ScaleMutationRow scale, String scaleDetailId) {
    return new ScaleMutationRow(
        scaleDetailId,
        scale.timberMark(),
        scale.piecesCount(),
        scale.speciesGradeVolume(),
        scale.packageNumber(),
        scale.exportSpeciesCode(),
        scale.exportGradeCode(),
        scale.applicationNumber(),
        scale.exportPermitDetailNumber(),
        scale.entryUserId(),
        scale.entryTimestamp());
  }

  private static ScaleFeeKeyRow feeKeyOf(ScaleMutationRow scale) {
    return new ScaleFeeKeyRow(
        scale.scaleDetailId(),
        scale.timberMark(),
        scale.exportSpeciesCode(),
        scale.exportGradeCode(),
        scale.packageNumber());
  }

  private void verifyNoScaleWrites() {
    verify(repository, never()).updateScaleDetail(any(), any());
    verify(repository, never()).updateScaleDetailWithoutFeeRecalc(any(), any());
  }

  private static ScaleMutationRecord scaleRow(String scaleDetailId) {
    return argThat(row -> row != null && scaleDetailId.equals(row.scaleDetailId()));
  }

  private static ScaleMutationRecord attachedScaleRow(String scaleDetailId, Long permitNumber) {
    return argThat(
        row ->
            row != null
                && scaleDetailId.equals(row.scaleDetailId())
                && permitNumber.equals(row.exportPermitDetailNumber()));
  }

  private void stubScaleSelection() {
    permitTotalsUpdateSucceeds();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    for (String id : List.of("101", "102")) {
      when(repository.findScaleMutationById(id))
          .thenReturn(
              Optional.of(
                  new ScaleMutationRow(
                      id,
                      "TM" + id,
                      1L,
                      1d,
                      "PKG-903",
                      "HEM",
                      "J",
                      1000456L,
                      null,
                      "entry-user",
                      Timestamp.valueOf("2026-01-01 10:00:00"))));
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"ACT", "PPD"})
  void updateScaleAttachmentShouldPersistScaleAndRecalculatePermitTotals(String permitStatus) {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findScaleMutationById("101"))
        .thenReturn(
            Optional.of(
                new ScaleMutationRow(
                    "101",
                    "TM1",
                    12L,
                    34.5d,
                    "PKG-903",
                    "HEM",
                    "J",
                    1000456L,
                    null,
                    "entry-user",
                    entryTimestamp)));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.updateScaleDetailWithoutFeeRecalc(
            org.mockito.ArgumentMatchers.any(ScaleMutationRecord.class),
            org.mockito.ArgumentMatchers.eq("idir\\jsmith")))
        .thenReturn(true);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow(permitStatus)));
    boolean paymentPending = "PPD".equals(permitStatus);
    if (paymentPending) {
      when(repository.findApplicationNumbersByPermitNumberRequired(7000123L))
          .thenReturn(List.of(1000456L));
    }
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                scale("101", "TM1", "HEM", "J", 34.5d, 12L, "7000123", "PKG-903"),
                scale("102", "TM2", "CED", "B", 8.25d, 4L, "7000123", "PKG-903")));

    PermitPersistenceRpcResponseDto response =
        service.updateScaleAttachment("101", 7000123L, true, "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.message()).isEqualTo("Scale detail was added to the permit.");
    verify(repository, paymentPending ? times(1) : never())
        .findApplicationNumbersByPermitNumberRequired(7000123L);

    org.mockito.ArgumentCaptor<ScaleMutationRecord> scaleCaptor =
        org.mockito.ArgumentCaptor.forClass(ScaleMutationRecord.class);
    verify(repository)
        .updateScaleDetailWithoutFeeRecalc(
            scaleCaptor.capture(), org.mockito.ArgumentMatchers.eq("idir\\jsmith"));
    assertThat(scaleCaptor.getValue().scaleDetailId()).isEqualTo("101");
    assertThat(scaleCaptor.getValue().exportPermitDetailNumber()).isEqualTo(7000123L);
    verify(repository).recalculatePermitFees(7000123L);
    assertThat(scaleCaptor.getValue().entryUserId()).isEqualTo("entry-user");
    assertThat(scaleCaptor.getValue().entryTimestamp()).isEqualTo(entryTimestamp);
    // Attaching a scale leaves the application's status as it is.
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verifyNoInteractions(applicationReviewRepository);

    org.mockito.ArgumentCaptor<PermitMutationRow> permitCaptor =
        org.mockito.ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), org.mockito.ArgumentMatchers.eq("idir\\jsmith"), org.mockito.ArgumentMatchers.isNull());
    assertThat(permitCaptor.getValue().permitVolume()).isEqualTo(42.75d);
    assertThat(permitCaptor.getValue().numberOfPieces()).isEqualTo(16L);
  }

  @Test
  void updateScaleAttachmentShouldPropagateEligibilityLookupFailureBeforeWriting() {
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    DataAccessResourceFailureException failure =
        new DataAccessResourceFailureException("Oracle packages unavailable");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findScaleMutationById("101"))
        .thenReturn(Optional.of(scaleMutation("101", 1000456L, null, entryTimestamp)));
    when(repository.findPackagesByExemptionNumberRequired("EX-700")).thenThrow(failure);

    assertThatThrownBy(
            () -> service.updateScaleAttachment("101", 7000123L, true, "idir\\jsmith"))
        .isSameAs(failure);
    verifyNoScaleWrites();
  }

  @Test
  void updateScaleAttachmentShouldDetachScaleAndRecalculatePermitTotals() {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findScaleMutationById("101"))
        .thenReturn(
            Optional.of(
                new ScaleMutationRow(
                    "101",
                    "TM1",
                    12L,
                    34.5d,
                    "PKG-903",
                    "HEM",
                    "J",
                    1000456L,
                    7000123L,
                    "entry-user",
                    entryTimestamp)));
    when(repository.updateScaleDetail(
            org.mockito.ArgumentMatchers.any(ScaleMutationRecord.class),
            org.mockito.ArgumentMatchers.eq("idir\\jsmith")))
        .thenReturn(true);
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(scale("102", "TM2", "CED", "B", 8.25d, 4L, "7000123", "PKG-903")));

    PermitPersistenceRpcResponseDto response =
        service.updateScaleAttachment("101", 7000123L, false, "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.message()).isEqualTo("Scale detail was removed from the permit.");

    org.mockito.ArgumentCaptor<ScaleMutationRecord> scaleCaptor =
        org.mockito.ArgumentCaptor.forClass(ScaleMutationRecord.class);
    verify(repository)
        .updateScaleDetail(
            scaleCaptor.capture(), org.mockito.ArgumentMatchers.eq("idir\\jsmith"));
    assertThat(scaleCaptor.getValue().scaleDetailId()).isEqualTo("101");
    assertThat(scaleCaptor.getValue().exportPermitDetailNumber()).isNull();
    assertThat(scaleCaptor.getValue().entryUserId()).isEqualTo("entry-user");
    assertThat(scaleCaptor.getValue().entryTimestamp()).isEqualTo(entryTimestamp);
    // Detaching a scale leaves the application's status as it is.
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verify(repository, never()).findScaleMutationDetailsByApplicationNumber(anyLong());
    verifyNoInteractions(applicationReviewRepository);

    org.mockito.ArgumentCaptor<PermitMutationRow> permitCaptor =
        org.mockito.ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), org.mockito.ArgumentMatchers.eq("idir\\jsmith"), org.mockito.ArgumentMatchers.isNull());
    assertThat(permitCaptor.getValue().permitVolume()).isEqualTo(8.25d);
    assertThat(permitCaptor.getValue().numberOfPieces()).isEqualTo(4L);
  }

  @Test
  void updateScaleAttachmentShouldRejectScaleAssignedToAnotherPermit() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findScaleMutationById("101"))
        .thenReturn(
            Optional.of(
                new ScaleMutationRow(
                    "101",
                    "TM1",
                    12L,
                    34.5d,
                    "PKG-903",
                    "HEM",
                    "J",
                    1000456L,
                    7000999L,
                    "entry-user",
                    Timestamp.valueOf("2026-01-01 10:00:00"))));

    PermitPersistenceRpcResponseDto response =
        service.updateScaleAttachment("101", 7000123L, true, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("Scale detail is already assigned to another permit.");
    verify(repository, never())
        .updateScaleDetail(
            org.mockito.ArgumentMatchers.any(ScaleMutationRecord.class),
            org.mockito.ArgumentMatchers.any());
  }

  @Test
  void updateScaleAttachmentShouldRejectExpiredPermit() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("EXP")));

    PermitPersistenceRpcResponseDto response =
        service.updateScaleAttachment("101", 7000123L, true, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Scale rows cannot be changed for a completed, expired, or cancelled permit.");
    verify(repository, never()).findScaleMutationById("101");
    verify(repository, never())
        .updateScaleDetail(
            org.mockito.ArgumentMatchers.any(ScaleMutationRecord.class),
            org.mockito.ArgumentMatchers.any());
  }

  @Test
  void updateScaleAttachmentShouldRejectCompletedPermit() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("COM")));

    PermitPersistenceRpcResponseDto response =
        service.updateScaleAttachment("101", 7000123L, true, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Scale rows cannot be changed for a completed, expired, or cancelled permit.");
    verify(repository, never()).findScaleMutationById("101");
    verifyNoScaleWrites();
  }

  @Test
  void addApplicationsToPermitShouldAttachUnassignedScaleRowsAndMarkApplicationsPermitted() {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(
            List.of(
                scaleMutation("101", 1000456L, null, entryTimestamp),
                scaleMutation("102", 1000456L, 7000999L, entryTimestamp)));
    when(repository.findApplicationStatusCodeByNumber(1000456L))
        .thenReturn(Optional.of("EXE"));
    when(repository.updateScaleDetailWithoutFeeRecalc(
            org.mockito.ArgumentMatchers.any(ScaleMutationRecord.class),
            org.mockito.ArgumentMatchers.eq("idir\\jsmith")))
        .thenReturn(true);
    when(applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            1000456L, "PMT", null, "idir\\jsmith", List.of("EXE")))
        .thenReturn(
            new ApplicationReviewRepository.ApplicationStatusTransitionRow(
                true, true, true, "EXE", null));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(scale("101", "TM1", "HEM", "J", 34.5d, 12L, "7000123", "PKG-903")));

    PermitPersistenceRpcResponseDto response =
        service.addApplicationsToPermit(7000123L, "1000456", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.message()).isEqualTo("Application scale row was added to the permit.");

    org.mockito.ArgumentCaptor<ScaleMutationRecord> scaleCaptor =
        org.mockito.ArgumentCaptor.forClass(ScaleMutationRecord.class);
    verify(repository)
        .updateScaleDetailWithoutFeeRecalc(
            scaleCaptor.capture(), org.mockito.ArgumentMatchers.eq("idir\\jsmith"));
    assertThat(scaleCaptor.getValue().scaleDetailId()).isEqualTo("101");
    assertThat(scaleCaptor.getValue().exportPermitDetailNumber()).isEqualTo(7000123L);
    verify(repository).recalculatePermitFees(7000123L);
    verify(applicationReviewRepository)
        .updateStatusWithRemarkFromAllowedSources(
            1000456L, "PMT", null, "idir\\jsmith", List.of("EXE"));
  }

  @Test
  void addApplicationsToPermitShouldPropagateEligibilityLookupFailureBeforeWriting() {
    DataAccessResourceFailureException failure =
        new DataAccessResourceFailureException("Oracle packages unavailable");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findPackagesByExemptionNumberRequired("EX-700")).thenThrow(failure);

    assertThatThrownBy(
            () -> service.addApplicationsToPermit(7000123L, "1000456", "idir\\jsmith"))
        .isSameAs(failure);
    verifyNoScaleWrites();
  }

  @Test
  void addApplicationsToPermitShouldPreserveAlreadyPermittedStatus() {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, null, entryTimestamp)));
    when(repository.findApplicationStatusCodeByNumber(1000456L))
        .thenReturn(Optional.of("PMT"));
    when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(scale("101", "TM1", "HEM", "J", 34.5d, 12L, "7000123", "PKG-903")));

    PermitPersistenceRpcResponseDto response =
        service.addApplicationsToPermit(7000123L, "1000456", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(applicationReviewRepository, never())
        .updateStatusWithRemarkFromAllowedSources(anyLong(), any(), any(), any(), any());
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void addApplicationsToPermitShouldAddApplicationsInAnyStatusAndSetThemPermitted(
      boolean sharedFeeKeyOnPermit) {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000456L, 1000457L));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(
            List.of(
                new PackageCandidateRow(1000456L, "PKG-903"),
                new PackageCandidateRow(1000457L, "PKG-904")));
    ScaleMutationRow first = scaleMutation("101", 1000456L, null, entryTimestamp);
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(first));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000457L))
        .thenReturn(
            List.of(
                scaleMutation(
                    "102", 1000457L, "PKG-904", null, entryTimestamp)));
    when(repository.findApplicationStatusCodeByNumber(1000456L))
        .thenReturn(Optional.of("EXE"));
    when(repository.findApplicationStatusCodeByNumber(1000457L))
        .thenReturn(Optional.of("APP"));
    if (sharedFeeKeyOnPermit) {
      when(repository.findScaleFeeKeysByPermitNumber(7000123L))
          .thenReturn(List.of(feeKeyOf(sameFeeKeyAs(first, "900"))));
      stubFeeRecalcAfterEveryRowWrites();
    } else {
      stubScaleAttachWrites();
    }
    when(applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            anyLong(), eq("PMT"), isNull(), eq("idir\\jsmith"), any()))
        .thenReturn(
            new ApplicationReviewRepository.ApplicationStatusTransitionRow(
                true, true, true, "EXE", null));
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());

    PermitPersistenceRpcResponseDto response =
        service.addApplicationsToPermit(7000123L, "1000456,1000457", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.message()).isEqualTo("Application scale rows were added to the permit.");
    if (sharedFeeKeyOnPermit) {
      verifyFeeRecalcAfterEveryRow(7000123L, "101", "102");
    } else {
      verifyOneFeeRecalcOnLastAttachedRow(7000123L, "101", "102");
    }
    var order = inOrder(repository, applicationReviewRepository);
    if (sharedFeeKeyOnPermit) {
      order.verify(repository).updateScaleDetail(scaleRow("101"), eq("idir\\jsmith"));
    } else {
      order.verify(repository).updateScaleDetailWithoutFeeRecalc(scaleRow("101"), eq("idir\\jsmith"));
    }
    order.verify(applicationReviewRepository)
        .updateStatusWithRemarkFromAllowedSources(
            1000456L, "PMT", null, "idir\\jsmith", List.of("EXE"));
    if (sharedFeeKeyOnPermit) {
      order.verify(repository).updateScaleDetail(scaleRow("102"), eq("idir\\jsmith"));
    } else {
      order.verify(repository).updateScaleDetailWithoutFeeRecalc(scaleRow("102"), eq("idir\\jsmith"));
      order.verify(repository).recalculatePermitFees(7000123L);
    }
    order.verify(applicationReviewRepository)
        .updateStatusWithRemarkFromAllowedSources(
            1000457L, "PMT", null, "idir\\jsmith", List.of("APP"));
  }

  @Test
  void addApplicationsToPermitShouldFailWhenTheAttachedApplicationStatusCannotBeRead() {
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, null, entryTimestamp)));
    when(repository.findApplicationStatusCodeByNumber(1000456L))
        .thenReturn(Optional.empty());
    when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);

    PermitPersistenceRpcResponseDto response =
        service.addApplicationsToPermit(7000123L, "1000456", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Unable to reconcile application 1000456 status.");
    verify(repository, never()).findScaleDetailsByPermitNumber(7000123L);
  }

  @Test
  void addApplicationsToPermitShouldLeaveAnApplicationWithNothingToAttachAlone() {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, 7000999L, entryTimestamp)));
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());

    PermitPersistenceRpcResponseDto response =
        service.addApplicationsToPermit(7000123L, "1000456", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.message())
        .isEqualTo("The selected applications have no unassigned scale rows to add to the permit.");
    verifyNoScaleWrites();
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verifyNoInteractions(applicationReviewRepository);
  }

  @Test
  void addApplicationsToPermitShouldStillAddTheOtherApplicationsWhenOneHasNothingToAttach() {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000456L, 1000457L));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(
            List.of(
                new PackageCandidateRow(1000456L, "PKG-903"),
                new PackageCandidateRow(1000457L, "PKG-904")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, 7000999L, entryTimestamp)));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000457L))
        .thenReturn(
            List.of(scaleMutation("102", 1000457L, "PKG-904", null, entryTimestamp)));
    when(repository.findApplicationStatusCodeByNumber(1000457L))
        .thenReturn(Optional.of("EXE"));
    when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            1000457L, "PMT", null, "idir\\jsmith", List.of("EXE")))
        .thenReturn(
            new ApplicationReviewRepository.ApplicationStatusTransitionRow(
                true, true, true, "EXE", null));
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());

    PermitPersistenceRpcResponseDto response =
        service.addApplicationsToPermit(7000123L, "1000456,1000457", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository, times(1)).updateScaleDetailWithoutFeeRecalc(any(), eq("idir\\jsmith"));
    verify(repository).recalculatePermitFees(7000123L);
    verify(repository, never()).findApplicationStatusCodeByNumber(1000456L);
    verify(applicationReviewRepository, times(1))
        .updateStatusWithRemarkFromAllowedSources(anyLong(), any(), any(), any(), any());
  }

  @Test
  void addApplicationsToPermitShouldRefuseAnApplicationOutsideThePermitExemption() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));

    PermitPersistenceRpcResponseDto response =
        service.addApplicationsToPermit(7000123L, "1000456,1009999", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Applications are not eligible for this permit: 1009999.");
    verifyNoScaleWrites();
  }

  @Test
  void addApplicationsToPermitShouldReadOnlyCommaSeparatedApplicationNumbers() {
    PermitPersistenceRpcResponseDto response =
        service.addApplicationsToPermit(7000123L, "1000456\n1000457", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("Select at least one application.");
    verifyNoScaleWrites();
  }

  @Test
  void addApplicationsToPermitShouldTakeTheOwnerAndAgentFromTheFirstPackageApplication() {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("O"));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, null, entryTimestamp)));
    when(repository.findApplicationStatusCodeByNumber(1000456L))
        .thenReturn(Optional.of("PMT"));
    when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-903", 1000456L)));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000456L,
                    "EX-700",
                    1835L,
                    "00077999",
                    "05",
                    "00077998",
                    "06",
                    "T",
                    "S")));
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());

    PermitPersistenceRpcResponseDto response =
        service.addApplicationsToPermit(7000123L, "1000456", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor = ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository, atLeastOnce())
        .updatePermitDetail(permitCaptor.capture(), eq("idir\\jsmith"), isNull());
    assertThat(permitCaptor.getAllValues())
        .anySatisfy(
            row -> {
              assertThat(row.clientNumber()).isEqualTo("00077999");
              assertThat(row.clientLocationCode()).isEqualTo("05");
              assertThat(row.agentNumber()).isEqualTo("00077998");
              assertThat(row.agentLocationCode()).isEqualTo("06");
            });
  }

  @Test
  void addApplicationsToPermitShouldFailWhenExemptedStatusChangesConcurrently() {
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, null, entryTimestamp)));
    when(repository.findApplicationStatusCodeByNumber(1000456L))
        .thenReturn(Optional.of("EXE"));
    when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            1000456L, "PMT", null, "idir\\jsmith", List.of("EXE")))
        .thenReturn(
            ApplicationReviewRepository.ApplicationStatusTransitionRow.notAllowed("APP"));

    PermitPersistenceRpcResponseDto response =
        service.addApplicationsToPermit(7000123L, "1000456", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Unable to reconcile application 1000456 status.");
    verify(repository, never()).findScaleDetailsByPermitNumber(7000123L);
  }

  @Test
  void addApplicationsToPermitShouldStopAndFailWhenAnyScaleWriteFails() {
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(
            List.of(
                scaleMutation("101", 1000456L, null, entryTimestamp),
                scaleMutation("102", 1000456L, null, entryTimestamp)));
    when(repository.updateScaleDetailWithoutFeeRecalc(
            any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true, false);

    PermitPersistenceRpcResponseDto response =
        service.addApplicationsToPermit(7000123L, "1000456", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Unable to add application 1000456 to the permit.");
    verify(repository, times(2)).updateScaleDetailWithoutFeeRecalc(any(), eq("idir\\jsmith"));
    verify(repository, never()).recalculatePermitFees(any());
    verify(applicationReviewRepository, never())
        .updateStatusWithRemarkFromAllowedSources(anyLong(), any(), any(), any(), any());
    verify(repository, never()).findScaleDetailsByPermitNumber(7000123L);
  }

  @Test
  void removeApplicationFromPermitShouldDetachTheScaleRowsWithoutChangingTheApplicationStatus() {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(
            List.of(
                scaleMutation("101", 1000456L, 7000123L, entryTimestamp),
                scaleMutation("102", 1000456L, 7000999L, entryTimestamp)));
    when(repository.updateScaleDetail(
            org.mockito.ArgumentMatchers.any(ScaleMutationRecord.class),
            org.mockito.ArgumentMatchers.eq("idir\\jsmith")))
        .thenReturn(true);
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());

    PermitPersistenceRpcResponseDto response =
        service.removeApplicationFromPermit(7000123L, 1000456L, "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.message()).isEqualTo("Application scale row was removed from the permit.");

    org.mockito.ArgumentCaptor<ScaleMutationRecord> scaleCaptor =
        org.mockito.ArgumentCaptor.forClass(ScaleMutationRecord.class);
    verify(repository)
        .updateScaleDetail(
            scaleCaptor.capture(), org.mockito.ArgumentMatchers.eq("idir\\jsmith"));
    assertThat(scaleCaptor.getValue().scaleDetailId()).isEqualTo("101");
    assertThat(scaleCaptor.getValue().exportPermitDetailNumber()).isNull();
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verifyNoInteractions(applicationReviewRepository);
    // Detaching an application refreshes the totals without the fee mask date.
    verify(repository, never()).updatePermitDetail(any(), any(), eq(FEE_MASK_EFFECTIVE_DATE));
  }

  @ParameterizedTest
  @ValueSource(strings = {"ACT", "PPD"})
  void removeApplicationFromPermitShouldNotRevertThePermittedStatusOfTheLastDetachedApplication(
      String permitStatus) {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow(permitStatus)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, 7000123L, entryTimestamp)));
    when(repository.updateScaleDetail(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);

    PermitPersistenceRpcResponseDto response =
        service.removeApplicationFromPermit(7000123L, 1000456L, "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verifyNoInteractions(applicationReviewRepository);
  }

  @Test
  void removeApplicationFromPermitShouldTakeTheOwnerAndAgentFromTheFirstRemainingApplication() {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("O"));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, 7000123L, entryTimestamp)));
    when(repository.updateScaleDetail(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-904", 1000457L)));
    when(repository.findApplicationInfoByNumber(1000457L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000457L,
                    "EX-700",
                    1835L,
                    "00077881",
                    "01",
                    null,
                    null,
                    "T",
                    "S")));

    PermitPersistenceRpcResponseDto response =
        service.removeApplicationFromPermit(7000123L, 1000456L, "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor = ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository, atLeastOnce())
        .updatePermitDetail(permitCaptor.capture(), eq("idir\\jsmith"), isNull());
    assertThat(permitCaptor.getAllValues())
        .anySatisfy(
            row -> {
              assertThat(row.clientNumber()).isEqualTo("00077881");
              assertThat(row.agentNumber()).isNull();
              assertThat(row.agentLocationCode()).isNull();
            });
  }

  @ParameterizedTest
  @ValueSource(strings = {"COM", "EXP", "CAN"})
  void removeApplicationFromPermitShouldRejectCompletedExpiredOrCancelledPermits(
      String permitStatus) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow(permitStatus)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));

    PermitPersistenceRpcResponseDto response =
        service.removeApplicationFromPermit(7000123L, 1000456L, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Applications cannot be removed from a completed, expired, or cancelled permit.");
    verifyNoScaleWrites();
  }

  @ParameterizedTest
  @ValueSource(strings = {"COM", "PPD", "EXP", "CAN"})
  void addApplicationsToPermitShouldRejectPermitsThatAreNotActive(String permitStatus) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow(permitStatus)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));

    PermitPersistenceRpcResponseDto response =
        service.addApplicationsToPermit(7000123L, "1000456", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Applications cannot be added to a completed, payment-pending, expired, or cancelled permit.");
    verifyNoScaleWrites();
  }

  @Test
  void removeApplicationFromPermitShouldNotReconcileStatusWithoutAnActualDetach() {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(
            List.of(scaleMutation("102", 1000456L, 7000999L, entryTimestamp)));

    PermitPersistenceRpcResponseDto response =
        service.removeApplicationFromPermit(7000123L, 1000456L, "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository, times(1)).findScaleMutationDetailsByApplicationNumber(1000456L);
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verify(applicationReviewRepository, never())
        .updateStatusWithRemarkFromAllowedSources(anyLong(), any(), any(), any(), any());
  }

  @Test
  void updatePermitApplicationsShouldDetachRemovedAndAttachAddedApplicationsInOneSave() {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000456L, 1000457L));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(
            List.of(
                new PackageCandidateRow(1000456L, "PKG-903"),
                new PackageCandidateRow(1000457L, "PKG-904")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(
            List.of(
                scaleMutation("101", 1000456L, 7000123L, entryTimestamp),
                scaleMutation("102", 1000456L, 7000999L, entryTimestamp)));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000457L))
        .thenReturn(
            List.of(
                scaleMutation("201", 1000457L, "PKG-904", null, entryTimestamp),
                scaleMutation("202", 1000457L, "PKG-904", 7000999L, entryTimestamp)));
    when(repository.findApplicationStatusCodeByNumber(1000457L)).thenReturn(Optional.of("APP"));
    when(repository.updateScaleDetail(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            1000457L, "PMT", null, "idir\\jsmith", List.of("APP")))
        .thenReturn(
            new ApplicationReviewRepository.ApplicationStatusTransitionRow(
                true, true, true, "APP", null));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(scale("201", "TM1", "HEM", "J", 34.5d, 12L, "7000123", "PKG-904")));

    PermitPersistenceRpcResponseDto response =
        service.updatePermitApplications(7000123L, "1000457", "1000456", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.message()).isEqualTo("Application changes were saved.");
    assertThat(response.warnings()).isEmpty();
    ArgumentCaptor<ScaleMutationRecord> detached =
        ArgumentCaptor.forClass(ScaleMutationRecord.class);
    verify(repository).updateScaleDetail(detached.capture(), eq("idir\\jsmith"));
    assertThat(detached.getValue())
        .extracting(
            ScaleMutationRecord::scaleDetailId, ScaleMutationRecord::exportPermitDetailNumber)
        .containsExactly("101", null);
    verifyOneFeeRecalcOnAttach(7000123L, "201");
    // The added application becomes Permitted from its own status; the removed one keeps its own.
    verify(applicationReviewRepository)
        .updateStatusWithRemarkFromAllowedSources(
            1000457L, "PMT", null, "idir\\jsmith", List.of("APP"));
    verify(applicationReviewRepository, never())
        .updateStatusWithRemarkFromAllowedSources(eq(1000456L), any(), any(), any(), any());
    verify(repository, never()).findApplicationStatusCodeByNumber(1000456L);
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository).updatePermitDetail(permitCaptor.capture(), eq("idir\\jsmith"), isNull());
    assertThat(permitCaptor.getValue().permitVolume()).isEqualTo(34.5d);
    assertThat(permitCaptor.getValue().numberOfPieces()).isEqualTo(12L);
  }

  @Test
  void updatePermitApplicationsShouldLeaveAnAddedApplicationWithNothingToAttachAndSaySo() {
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, 7000999L, entryTimestamp)));

    PermitPersistenceRpcResponseDto response =
        service.updatePermitApplications(7000123L, "1000456", "", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.warnings())
        .containsExactly(
            "Application 1000456 has no unassigned scale rows, so it was not added to the permit.");
    verifyNoScaleWrites();
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verifyNoInteractions(applicationReviewRepository);
  }

  @Test
  void updatePermitApplicationsShouldRefuseANetAdditionBeyondTheExemptionBalance() {
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000456L, 1000457L));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000457L, "PKG-904")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000457L))
        .thenReturn(
            List.of(
                scaleMutation("201", 1000457L, "PKG-904", null, entryTimestamp),
                scaleMutation("202", 1000457L, "PKG-904", null, entryTimestamp)));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, 7000123L, entryTimestamp)));
    stubExemptionBalanceRemaining("EX-700", 30.0d);

    PermitPersistenceRpcResponseDto response =
        service.updatePermitApplications(7000123L, "1000457", "1000456", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "The added scales total 34.5 m³, but the exemption has 30.0 m³ remaining.");
    verifyNoScaleWrites();
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verifyNoInteractions(applicationReviewRepository);
  }

  @Test
  void updatePermitApplicationsShouldAllowASwapWhoseRemovedVolumeFreesTheBalance() {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000456L, 1000457L));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000457L, "PKG-904")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000457L))
        .thenReturn(List.of(scaleMutation("201", 1000457L, "PKG-904", null, entryTimestamp)));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, 7000123L, entryTimestamp)));
    when(repository.findApplicationStatusCodeByNumber(1000457L)).thenReturn(Optional.of("PMT"));
    when(repository.updateScaleDetail(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    stubExemptionBalanceRemaining("EX-700", 10.0d);

    PermitPersistenceRpcResponseDto response =
        service.updatePermitApplications(7000123L, "1000457", "1000456", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository).updateScaleDetail(scaleRow("101"), eq("idir\\jsmith"));
    verifyOneFeeRecalcOnAttach(7000123L, "201");
  }

  @ParameterizedTest
  @ValueSource(strings = {"PPD", "COM", "EXP", "CAN"})
  void updatePermitApplicationsShouldRefuseAdditionsToAPermitThatIsNotActive(
      String permitStatus) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow(permitStatus)));

    PermitPersistenceRpcResponseDto response =
        service.updatePermitApplications(7000123L, "1000456", "", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Applications cannot be added to a completed, payment-pending, expired, or cancelled permit.");
    verifyNoScaleWrites();
  }

  @Test
  void updatePermitApplicationsShouldRemoveApplicationsFromAPaymentPendingPermit() {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow("PPD")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, 7000123L, entryTimestamp)));
    when(repository.updateScaleDetail(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);

    PermitPersistenceRpcResponseDto response =
        service.updatePermitApplications(7000123L, "", "1000456", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verify(repository).updateScaleDetail(any(), eq("idir\\jsmith"));
    verifyNoInteractions(applicationReviewRepository);
  }

  @ParameterizedTest
  @ValueSource(strings = {"COM", "EXP", "CAN"})
  void updatePermitApplicationsShouldRefuseRemovalsFromACompletedExpiredOrCancelledPermit(
      String permitStatus) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow(permitStatus)));

    PermitPersistenceRpcResponseDto response =
        service.updatePermitApplications(7000123L, "", "1000456", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Applications cannot be removed from a completed, expired, or cancelled permit.");
    verify(repository, never()).findScaleMutationDetailsByApplicationNumber(anyLong());
    verifyNoScaleWrites();
  }

  @Test
  void updatePermitApplicationsShouldRefuseBlanketOicPermits() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));

    PermitPersistenceRpcResponseDto response =
        service.updatePermitApplications(7000123L, "1000456", "1000457", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "Application associations are not changed this way for Blanket OIC permits.");
    verifyNoScaleWrites();
  }

  @Test
  void updatePermitApplicationsShouldRefuseAnApplicationOutsideThePermitExemption() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));

    PermitPersistenceRpcResponseDto response =
        service.updatePermitApplications(7000123L, "1000456,1009999", "", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Applications are not eligible for this permit: 1009999.");
    verify(repository, never()).findPackagesByExemptionNumberRequired(any());
    verifyNoScaleWrites();
  }

  @Test
  void updatePermitApplicationsShouldRefuseAnEmptyRequest() {
    PermitPersistenceRpcResponseDto response =
        service.updatePermitApplications(7000123L, " , ", "", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Select at least one application to add or remove.");
    verify(repository, never()).findPermitMutationByPermitNumber(any());
  }

  @Test
  void updatePermitApplicationsShouldRefuseAnApplicationBothAddedAndRemoved() {
    PermitPersistenceRpcResponseDto response =
        service.updatePermitApplications(
            7000123L, "1000456,1000457", "1000457", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("An application can't be added and removed in the same save.");
    verify(repository, never()).findPermitMutationByPermitNumber(any());
  }

  @Test
  void updatePermitApplicationsShouldRollBackWhenADetachFails() {
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, 7000123L, entryTimestamp)));
    when(repository.updateScaleDetail(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(false);
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitPersistenceRpcResponseDto response =
        transactionalService(transactionManager)
            .updatePermitApplications(7000123L, "", "1000456", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Unable to remove application 1000456 from the permit.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitApplicationsShouldRollBackWhenAnAttachFails() {
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, null, entryTimestamp)));
    when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(false);
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitPersistenceRpcResponseDto response =
        transactionalService(transactionManager)
            .updatePermitApplications(7000123L, "1000456", "", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Unable to add application 1000456 to the permit.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
    verifyNoInteractions(applicationReviewRepository);
  }

  @Test
  void updatePermitApplicationsShouldRollBackWhenTheStatusWriteFails() {
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findPackagesByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(new PackageCandidateRow(1000456L, "PKG-903")));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, null, entryTimestamp)));
    when(repository.updateScaleDetailWithoutFeeRecalc(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            1000456L, "PMT", null, "idir\\jsmith", List.of("EXE")))
        .thenReturn(
            ApplicationReviewRepository.ApplicationStatusTransitionRow.notAllowed("APP"));
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitPersistenceRpcResponseDto response =
        transactionalService(transactionManager)
            .updatePermitApplications(7000123L, "1000456", "", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Unable to reconcile application 1000456 status.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void updatePermitApplicationsShouldTakeTheOwnerAndAgentFromTheFirstRemainingApplication() {
    permitTotalsUpdateSucceeds();
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("O"));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("101", 1000456L, 7000123L, entryTimestamp)));
    when(repository.updateScaleDetail(any(ScaleMutationRecord.class), eq("idir\\jsmith")))
        .thenReturn(true);
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-904", 1000457L)));
    when(repository.findApplicationInfoByNumber(1000457L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000457L, "EX-700", 1835L, "00077881", "01", null, null, "T", "S")));

    PermitPersistenceRpcResponseDto response =
        service.updatePermitApplications(7000123L, "", "1000456", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    ArgumentCaptor<PermitMutationRow> permitCaptor =
        ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository, atLeastOnce())
        .updatePermitDetail(permitCaptor.capture(), eq("idir\\jsmith"), isNull());
    assertThat(permitCaptor.getAllValues())
        .anySatisfy(
            row -> {
              assertThat(row.clientNumber()).isEqualTo("00077881");
              assertThat(row.agentNumber()).isNull();
              assertThat(row.agentLocationCode()).isNull();
            });
  }

  @Test
  void updatePermitApplicationsShouldWriteNothingForARemovedApplicationWithNoRowsOnThePermit() {
    Timestamp entryTimestamp = Timestamp.valueOf("2026-01-01 10:00:00");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findScaleMutationDetailsByApplicationNumber(1000456L))
        .thenReturn(List.of(scaleMutation("102", 1000456L, 7000999L, entryTimestamp)));

    PermitPersistenceRpcResponseDto response =
        service.updatePermitApplications(7000123L, "", "1000456", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    verifyNoScaleWrites();
    verify(repository, never()).updatePermitDetail(any(), any(), any());
    verifyNoInteractions(applicationReviewRepository);
  }

  @Test
  void addBlanketOicScaleShouldRejectAPaddedSiblingOutsideThePermit() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findPackageNumbersByOicPermitNumber(7000123L)).thenReturn(List.of("PKG-903"));

    var response = service.addBlanketOicScale(
        7000123L, "PKG-903  ", "TM3", "12.5", 7L, "HE", "A", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("Package is not available for this Blanket OIC permit.");
    verify(repository, never()).insertBoicScaleDetail(any());
    verify(repository, never()).findScaleDetailsByPackageNumber(any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"ACT", "PPD"})
  void addBlanketOicScaleShouldPersistScaleAndRecalculatePermitTotals(String permitStatus) {
    permitTotalsUpdateSucceeds();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRowWithStatus(permitStatus)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findPackageNumbersByOicPermitNumber(7000123L)).thenReturn(List.of("PKG-903  "));
    when(repository.findValidBoicTimberMarkRequired("TM3", "EX-700"))
        .thenReturn(Optional.of(boicTimberMark("ACT", "B01")));
    when(repository.isSpeciesCodeValidRequired("HE")).thenReturn(true);
    when(repository.isGradeCodeValidRequired("A")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903  ")).thenReturn(List.of());
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903  "))
        .thenReturn(
            Optional.of(
                new PackageDetailsRow(
                    "PKG-903  ", 100.0d, 10.0d, 20.0d, "ACT", null, "N", "S")));
    stubOicApplicationBinding("EX-700");
    when(repository.findFixedExemptionRate("EX-700")).thenReturn(Optional.of(BigDecimal.valueOf(2.5d)));
    when(repository.insertBoicScaleDetail(
            org.mockito.ArgumentMatchers.any(BoicScaleMutationRecord.class)))
        .thenReturn(
            Optional.of(
                scale(
                    "103", "TM3", "HE", "A", 12.5d, 7L, "7000123", "PKG-903  ", 1000999L)));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(),
            List.of(
                scale(
                    "103", "TM3", "HE", "A", 12.5d, 7L, "7000123", "PKG-903  ", 1000999L)));

    PermitPersistenceRpcResponseDto response =
        service.addBlanketOicScale(
            7000123L, "PKG-903  ", "TM3", "12.5", 7L, "HE", "A", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.message()).isEqualTo("Blanket OIC scale detail was added.");

    org.mockito.ArgumentCaptor<BoicScaleMutationRecord> scaleCaptor =
        org.mockito.ArgumentCaptor.forClass(BoicScaleMutationRecord.class);
    verify(repository).insertBoicScaleDetail(scaleCaptor.capture());
    assertThat(scaleCaptor.getValue().timberMark()).isEqualTo("TM3");
    assertThat(scaleCaptor.getValue().piecesCount()).isEqualTo(7L);
    assertThat(scaleCaptor.getValue().speciesGradeVolume()).isEqualTo(12.5d);
    assertThat(scaleCaptor.getValue().packageNumber()).isEqualTo("PKG-903  ");
    assertThat(scaleCaptor.getValue().exportSpeciesCode()).isEqualTo("HE");
    assertThat(scaleCaptor.getValue().exportGradeCode()).isEqualTo("A");
    assertThat(scaleCaptor.getValue().applicationNumber()).isEqualTo(1000999L);
    assertThat(scaleCaptor.getValue().exportPermitDetailNumber()).isEqualTo(7000123L);
    assertThat(scaleCaptor.getValue().exemptionOverrideRate()).isEqualTo(2.5d);
    // The hidden application keeps its status when a scale is added.
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verifyNoInteractions(applicationReviewRepository);

    org.mockito.ArgumentCaptor<PermitMutationRow> permitCaptor =
        org.mockito.ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(
            permitCaptor.capture(), org.mockito.ArgumentMatchers.eq("idir\\jsmith"), org.mockito.ArgumentMatchers.isNull());
    assertThat(permitCaptor.getValue().permitVolume()).isEqualTo(12.5d);
    assertThat(permitCaptor.getValue().numberOfPieces()).isEqualTo(7L);
  }

  @Test
  void addBlanketOicScaleShouldRollBackWhenInsertReturnsNoRow() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findPackageNumbersByOicPermitNumber(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findValidBoicTimberMarkRequired("TM3", "EX-700"))
        .thenReturn(Optional.of(boicTimberMark("ACT", "B01")));
    when(repository.isSpeciesCodeValidRequired("HE")).thenReturn(true);
    when(repository.isGradeCodeValidRequired("A")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new PackageDetailsRow(
                    "PKG-903", 100.0d, 10.0d, 20.0d, "ACT", null, "N", "S")));
    stubOicApplicationBinding("EX-700");
    when(repository.findFixedExemptionRate("EX-700"))
        .thenReturn(Optional.of(BigDecimal.valueOf(2.5d)));
    when(repository.insertBoicScaleDetail(any(BoicScaleMutationRecord.class)))
        .thenReturn(Optional.empty());
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitPersistenceRpcResponseDto response =
        transactionalService(transactionManager)
            .addBlanketOicScale(
                7000123L,
                "PKG-903",
                "TM3",
                "12.5",
                7L,
                "HE",
                "A",
                "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Unable to add Blanket OIC scale detail.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
    verifyNoInteractions(applicationReviewRepository);
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void addBlanketOicScaleShouldRollBackWhenInsertReturnsMismatchedParent(boolean paddedSibling) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findPackageNumbersByOicPermitNumber(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findValidBoicTimberMarkRequired("TM3", "EX-700"))
        .thenReturn(Optional.of(boicTimberMark("ACT", "B01")));
    when(repository.isSpeciesCodeValidRequired("HE")).thenReturn(true);
    when(repository.isGradeCodeValidRequired("A")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new PackageDetailsRow(
                    "PKG-903", 100.0d, 10.0d, 20.0d, "ACT", null, "N", "S")));
    stubOicApplicationBinding("EX-700");
    when(repository.findFixedExemptionRate("EX-700"))
        .thenReturn(Optional.of(BigDecimal.valueOf(2.5d)));
    when(repository.insertBoicScaleDetail(any(BoicScaleMutationRecord.class)))
        .thenReturn(
            Optional.of(
                scale(
                    "103",
                    "TM3",
                    "HE",
                    "A",
                    12.5d,
                    7L,
                    "7000123",
                    paddedSibling ? "PKG-903  " : "PKG-OTHER",
                    paddedSibling ? 1000999L : 1000456L)));
    RecordingTransactionManager transactionManager = new RecordingTransactionManager();

    PermitPersistenceRpcResponseDto response =
        transactionalService(transactionManager)
            .addBlanketOicScale(
                7000123L,
                "PKG-903",
                "TM3",
                "12.5",
                7L,
                "HE",
                "A",
                "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Unable to add Blanket OIC scale detail.");
    assertThat(transactionManager.commits).isZero();
    assertThat(transactionManager.rollbacks).isEqualTo(1);
    verifyNoInteractions(applicationReviewRepository);
    verify(repository, never()).updatePermitDetail(any(), any(), any());
  }

  @Test
  void addBlanketOicScaleShouldRejectAHiddenApplicationOutsideThePermitExemption() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findPackageNumbersByOicPermitNumber(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findValidBoicTimberMarkRequired("TM3", "EX-700"))
        .thenReturn(Optional.of(boicTimberMark("ACT", "B01")));
    when(repository.isSpeciesCodeValidRequired("HE")).thenReturn(true);
    when(repository.isGradeCodeValidRequired("A")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new PackageDetailsRow(
                    "PKG-903", 100.0d, 10.0d, 20.0d, "ACT", null, "N", "S")));
    stubOicApplicationBinding("BOIC-OTHER");

    PermitPersistenceRpcResponseDto response =
        service.addBlanketOicScale(
            7000123L, "PKG-903", "TM3", "12.5", 7L, "HE", "A", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "The hidden OIC application does not belong to this permit's exemption.");
    verify(repository, never())
        .insertBoicScaleDetail(any(BoicScaleMutationRecord.class));
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
  }

  @Test
  void addBlanketOicScaleShouldRejectInvalidTimberMarkForExemption() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findPackageNumbersByOicPermitNumber(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findValidBoicTimberMarkRequired("TM3", "EX-700")).thenReturn(Optional.empty());
    when(repository.isSpeciesCodeValidRequired("HE")).thenReturn(true);
    when(repository.isGradeCodeValidRequired("A")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new PackageDetailsRow(
                    "PKG-903", 100.0d, 10.0d, 20.0d, "ACT", null, "N", "S")));

    PermitPersistenceRpcResponseDto response =
        service.addBlanketOicScale(
            7000123L, "PKG-903", "TM3", "12.5", 7L, "HE", "A", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly("Timber mark TM3 is not valid for exemption EX-700.");
    verify(repository, never())
        .insertBoicScaleDetail(org.mockito.ArgumentMatchers.any(BoicScaleMutationRecord.class));
  }

  @ParameterizedTest(name = "mark status {0} with file type {1}")
  @CsvSource(
      delimiter = '|',
      value = {
        "ACT|B08|Timber mark TM3 is not valid for provincial applications.",
        "ACT|B14|Timber mark TM3 is not valid for provincial applications.",
        "PI|B01|Timber mark TM3 is not valid for this scale due to a status of PI.",
        "PI|B08|Timber mark TM3 is not valid for provincial applications."
      })
  void addBlanketOicScaleShouldRefuseATimberMarkByFileTypeBeforeStatus(
      String markStatus, String fileTypeCode, String expectedError) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findPackageNumbersByOicPermitNumber(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findValidBoicTimberMarkRequired("TM3", "EX-700"))
        .thenReturn(Optional.of(boicTimberMark(markStatus, fileTypeCode)));
    when(repository.isSpeciesCodeValidRequired("HE")).thenReturn(true);
    when(repository.isGradeCodeValidRequired("A")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new PackageDetailsRow(
                    "PKG-903", 100.0d, 10.0d, 20.0d, "ACT", null, "N", "S")));

    PermitPersistenceRpcResponseDto response =
        service.addBlanketOicScale(
            7000123L, "PKG-903", "TM3", "12.5", 7L, "HE", "A", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly(expectedError);
    verify(repository, never())
        .insertBoicScaleDetail(org.mockito.ArgumentMatchers.any(BoicScaleMutationRecord.class));
  }

  @Test
  void addBlanketOicScaleShouldEnforceDuplicateAndAggregateCeilings() {
    PermitScaleDetailRow existingScale =
        scale("102", "TM3", "HE", "A", 95.0d, 95L, "7000123", "PKG-903");
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findPackageNumbersByOicPermitNumber(7000123L))
        .thenReturn(List.of("PKG-903"));
    when(repository.findValidBoicTimberMarkRequired("TM3", "EX-700"))
        .thenReturn(Optional.of(boicTimberMark("ACT", "B01")));
    when(repository.isSpeciesCodeValidRequired("HE")).thenReturn(true);
    when(repository.isGradeCodeValidRequired("A")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903"))
        .thenReturn(List.of(existingScale));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(List.of(existingScale));
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new PackageDetailsRow(
                    "PKG-903", 100.0d, 10.0d, 20.0d, "ACT", null, "N", "S")));

    PermitPersistenceRpcResponseDto response =
        service.addBlanketOicScale(
            7000123L, "PKG-903", "TM3", "10.0", 10L, "HE", "A", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .contains(
            "A scale with the same timber mark/species/grade combination already exists.",
            "The total scale volume exceeds the package volume.",
            "The total scale pieces exceed the permit request pieces.");
    verify(repository, never())
        .insertBoicScaleDetail(org.mockito.ArgumentMatchers.any(BoicScaleMutationRecord.class));
  }

  @Test
  void addBlanketOicScaleShouldAllowScalesOverThePermitRequestVolumeWithinThePackage() {
    permitTotalsUpdateSucceeds();
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRowWithStatus("ACT", 100L, 5.0d)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findPackageNumbersByOicPermitNumber(7000123L)).thenReturn(List.of("PKG-903"));
    when(repository.findValidBoicTimberMarkRequired("TM3", "EX-700"))
        .thenReturn(Optional.of(boicTimberMark("ACT", "B01")));
    when(repository.isSpeciesCodeValidRequired("HE")).thenReturn(true);
    when(repository.isGradeCodeValidRequired("A")).thenReturn(true);
    when(repository.findScaleDetailsByPackageNumber("PKG-903")).thenReturn(List.of());
    when(repository.findPackageDetailsByPackageNumberRequired("PKG-903"))
        .thenReturn(
            Optional.of(
                new PackageDetailsRow(
                    "PKG-903", 100.0d, 10.0d, 20.0d, "ACT", null, "N", "S")));
    stubOicApplicationBinding("EX-700");
    when(repository.insertBoicScaleDetail(any(BoicScaleMutationRecord.class)))
        .thenReturn(
            Optional.of(
                scale("103", "TM3", "HE", "A", 12.5d, 7L, "7000123", "PKG-903", 1000999L)));
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(),
            List.of(scale("103", "TM3", "HE", "A", 12.5d, 7L, "7000123", "PKG-903", 1000999L)));

    PermitPersistenceRpcResponseDto response =
        service.addBlanketOicScale(
            7000123L, "PKG-903", "TM3", "12.5", 7L, "HE", "A", "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.errors()).isEmpty();
    verify(repository).insertBoicScaleDetail(any(BoicScaleMutationRecord.class));
  }

  @Test
  void addBlanketOicScaleShouldEnforceLegacyNumericMaxima() {
    PermitPersistenceRpcResponseDto response =
        service.addBlanketOicScale(
            7000123L,
            "PKG-903",
            "TM3",
            "100000.0",
            1_000_000_000L,
            "HE",
            "A",
            "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .satisfiesExactly(
            error ->
                assertThat(error)
                    .matches("The scale pieces must be less than( or equal to)? 999999999\\."),
            error ->
                assertThat(error)
                    .matches("The scale volume must be less than( or equal to)? 99999\\.9\\."));
    verify(repository, never()).findPermitMutationByPermitNumber(org.mockito.ArgumentMatchers.anyLong());
  }

  @Test
  void addBlanketOicScaleShouldRejectPermitWithoutOicApplicationNumber() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(permitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));

    PermitPersistenceRpcResponseDto response =
        service.addBlanketOicScale(
            7000123L, "PKG-903", "TM3", "12.5", 7L, "HE", "A", "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors()).containsExactly("The permit does not have an OIC application number.");
    verify(repository, never())
        .insertBoicScaleDetail(org.mockito.ArgumentMatchers.any(BoicScaleMutationRecord.class));
  }

  @ParameterizedTest
  @ValueSource(strings = {"ACT", "PPD"})
  void deleteBlanketOicScaleShouldRemoveTheScaleAndRefreshTheTotalsWithTheFeeMaskDate(
      String permitStatus) {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRowWithStatus(permitStatus)));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findScaleMutationById("103"))
        .thenReturn(
            Optional.of(
                new ScaleMutationRow(
                    "103",
                    "TM3",
                    7L,
                    12.5d,
                    "PKG-903",
                    "HE",
                    "A",
                    1000999L,
                    7000123L,
                    "entry-user",
                    Timestamp.valueOf("2026-01-01 10:00:00"))));
    stubOicApplicationBinding("EX-700");
    when(repository.deleteScaleDetailById("103", "idir\\jsmith")).thenReturn(true);
    when(repository.findScaleDetailsByPermitNumber(7000123L)).thenReturn(List.of());
    when(repository.updatePermitDetail(
            any(PermitMutationRow.class), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE)))
        .thenReturn(true);

    PermitPersistenceRpcResponseDto response =
        service.deleteBlanketOicScale("103", 7000123L, "idir\\jsmith");

    assertThat(response.success()).isTrue();
    assertThat(response.message()).isEqualTo("Blanket OIC scale detail was removed.");
    verify(repository).deleteScaleDetailById("103", "idir\\jsmith");
    ArgumentCaptor<PermitMutationRow> totals = ArgumentCaptor.forClass(PermitMutationRow.class);
    verify(repository)
        .updatePermitDetail(totals.capture(), eq("idir\\jsmith"), eq(FEE_MASK_EFFECTIVE_DATE));
    assertThat(totals.getValue().permitVolume()).isZero();
    assertThat(totals.getValue().numberOfPieces()).isZero();
    // The hidden application keeps its status when a scale is deleted.
    verify(repository, never()).findApplicationStatusCodeByNumber(anyLong());
    verifyNoInteractions(applicationReviewRepository);
  }

  @Test
  void deleteBlanketOicScaleShouldRejectAHiddenApplicationOutsideThePermitExemption() {
    when(repository.findPermitMutationByPermitNumber(7000123L))
        .thenReturn(Optional.of(blanketOicPermitMutationRow()));
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("B"));
    when(repository.findScaleMutationById("103"))
        .thenReturn(
            Optional.of(
                new ScaleMutationRow(
                    "103",
                    "TM3",
                    7L,
                    12.5d,
                    "PKG-903",
                    "HE",
                    "A",
                    1000999L,
                    7000123L,
                    "entry-user",
                    Timestamp.valueOf("2026-01-01 10:00:00"))));
    stubOicApplicationBinding("BOIC-OTHER");

    PermitPersistenceRpcResponseDto response =
        service.deleteBlanketOicScale("103", 7000123L, "idir\\jsmith");

    assertThat(response.success()).isFalse();
    assertThat(response.errors())
        .containsExactly(
            "The hidden OIC application does not belong to this permit's exemption.");
    verify(repository, never()).deleteScaleDetailById(any(), any());
  }

  private BoicTimberMarkRow boicTimberMark(String markStatus, String fileTypeCode) {
    return new BoicTimberMarkRow("TM3", markStatus, fileTypeCode);
  }

  private void permitTotalsUpdateSucceeds() {
    lenient()
        .when(repository.updatePermitDetail(
            org.mockito.ArgumentMatchers.any(PermitMutationRow.class),
            org.mockito.ArgumentMatchers.eq("idir\\jsmith"),
            org.mockito.ArgumentMatchers.isNull()))
        .thenReturn(true);
  }

  private PermitScaleDetailRow scale(
      String id,
      String timbermark,
      String species,
      String grade,
      double volume,
      long pieces,
      String permitNumber,
      String packageNumber) {
    return scale(
        id,
        timbermark,
        species,
        grade,
        volume,
        pieces,
        permitNumber,
        packageNumber,
        1000456L);
  }

  private PermitScaleDetailRow scale(
      String id,
      String timbermark,
      String species,
      String grade,
      double volume,
      long pieces,
      String permitNumber,
      String packageNumber,
      Long applicationNumber) {
    return new PermitScaleDetailRow(
        id,
        timbermark,
        species,
        grade,
        volume,
        pieces,
        applicationNumber,
        permitNumber,
        packageNumber,
        "C",
        "100.00",
        "12.0",
        "1.5");
  }

  private PermitCorePackageRow corePackage(String packageNumber, Long applicationNumber) {
    return new PermitCorePackageRow(
        packageNumber,
        applicationNumber,
        10.0d,
        5.0d,
        2.0d,
        "ACT",
        "",
        "N",
        "S",
        "T");
  }

  private PermitCorePackageContextRow coreContext(
      String packageNumber, Long applicationNumber, boolean assignedToPermit) {
    return coreContext(packageNumber, applicationNumber, assignedToPermit, "S", "S");
  }

  // An application growth of "MISSING" leaves the context without its application row.
  private PermitCorePackageContextRow coreContext(
      String packageNumber,
      Long applicationNumber,
      boolean assignedToPermit,
      String applicationGrowth,
      String packageGrowth) {
    ApplicationInfoRow applicationInfo =
        "MISSING".equals(applicationGrowth)
            ? null
            : new ApplicationInfoRow(
                applicationNumber,
                "EX-700",
                1835L,
                "Coast Region",
                "T",
                applicationGrowth,
                null,
                "00000001",
                "00",
                "00000002",
                "00",
                "N");
    return new PermitCorePackageContextRow(
        new PermitCorePackageRow(
            packageNumber,
            applicationNumber,
            10.0d,
            5.0d,
            2.0d,
            "ACT",
            "Notes for " + packageNumber,
            "N",
            packageGrowth,
            "T"),
        applicationInfo,
        "P",
        "M",
        "Unmanufactured Timber",
        "Unmanufactured Timber",
        growthDescription(applicationGrowth),
        growthDescription(packageGrowth),
        "Active",
        assignedToPermit,
        null);
  }

  private static String growthDescription(String growthTypeCode) {
    return "O".equals(growthTypeCode)
        ? "Old Growth"
        : "S".equals(growthTypeCode) ? "Second Growth" : null;
  }

  private PermitCoreScaleRow coreScale(PermitScaleDetailRow scale) {
    return new PermitCoreScaleRow(scale, scale.exportSpeciesCode());
  }

  private ScaleMutationRow scaleMutation(
      String id, Long applicationNumber, Long permitNumber, Timestamp entryTimestamp) {
    return scaleMutation(id, applicationNumber, "PKG-903", permitNumber, entryTimestamp);
  }

  private ScaleMutationRow scaleMutation(
      String id, Long applicationNumber, String packageNumber, Long permitNumber) {
    return scaleMutation(id, applicationNumber, packageNumber, permitNumber, null);
  }

  private ScaleMutationRow scaleMutation(
      String id,
      Long applicationNumber,
      String packageNumber,
      Long permitNumber,
      Timestamp entryTimestamp) {
    return new ScaleMutationRow(
        id,
        "TM" + id,
        12L,
        34.5d,
        packageNumber,
        "HEM",
        "J",
        applicationNumber,
        permitNumber,
        "entry-user",
        entryTimestamp);
  }

  private PermitMutationRow permitMutationRow() {
    return permitMutationRow("ACT");
  }

  private PermitMutationRow permitMutationRow(String permitStatusCode) {
    return permitMutationRow(7000123L, permitStatusCode);
  }

  private PermitMutationRow permitMutationRow(
      Long permitNumber, String permitStatusCode) {
    return permitMutationRow(permitNumber, permitStatusCode, 1835L);
  }

  private PermitMutationRow permitMutationRow(
      Long permitNumber, String permitStatusCode, Long orgUnitNumber) {
    return new PermitMutationRow(
        permitNumber,
        "Destination Co",
        "MV North",
        LocalDate.of(2026, 4, 1),
        null,
        LocalDate.of(2026, 3, 15),
        LocalDate.of(2026, 3, 15),
        LocalDate.of(2026, 3, 16),
        "RCPT-100",
        LocalDate.of(2026, 12, 31),
        100.0d,
        42L,
        0L,
        null,
        "Legacy notes",
        "idir\\jsmith",
        null,
        "S",
        "W",
        "00077881",
        "01",
        "00077880",
        "01",
        "EX-700",
        orgUnitNumber,
        "VA",
        permitStatusCode,
        "S",
        "US",
        null,
        null,
        null,
        null,
        null,
        "T");
  }

  private PermitMutationRow withInvoiceContext(
      PermitMutationRow current,
      LocalDate applicationDate,
      String countryCode,
      String agentNumber,
      String agentLocationCode) {
    return new PermitMutationRow(
        current.permitNumber(),
        current.destinationCompanyName(),
        current.transportName(),
        current.estimatedShippingDate(),
        current.otherPortOfExport(),
        applicationDate,
        current.receivedDate(),
        current.permitIssueDate(),
        current.receiptNumber(),
        current.expiryDate(),
        current.permitVolume(),
        current.numberOfPieces(),
        current.feeInLieuVolume(),
        current.federalPermitNumber(),
        current.remarks(),
        current.entryUserId(),
        current.entryTimestamp(),
        current.transportTypeCode(),
        current.scaleMethodCode(),
        current.clientNumber(),
        current.clientLocationCode(),
        agentNumber,
        agentLocationCode,
        current.exemptionNumber(),
        current.orgUnitNo(),
        current.portOfExportCode(),
        current.permitStatusCode(),
        current.growthTypeCode(),
        countryCode,
        current.overrideFee(),
        current.overrideComment(),
        current.oicApplicationNumber(),
        current.oicRequestPieces(),
        current.oicRequestVolume(),
        current.productTypeCode());
  }

  private PermitMutationRow permitMutationRowWithIssueAndReceipt(
      String permitStatusCode, LocalDate issueDate, String receiptNumber) {
    PermitMutationRow current = permitMutationRow(permitStatusCode);
    return new PermitMutationRow(
        current.permitNumber(),
        current.destinationCompanyName(),
        current.transportName(),
        current.estimatedShippingDate(),
        current.otherPortOfExport(),
        current.applicationDate(),
        current.receivedDate(),
        issueDate,
        receiptNumber,
        current.expiryDate(),
        current.permitVolume(),
        current.numberOfPieces(),
        current.feeInLieuVolume(),
        current.federalPermitNumber(),
        current.remarks(),
        current.entryUserId(),
        current.entryTimestamp(),
        current.transportTypeCode(),
        current.scaleMethodCode(),
        current.clientNumber(),
        current.clientLocationCode(),
        current.agentNumber(),
        current.agentLocationCode(),
        current.exemptionNumber(),
        current.orgUnitNo(),
        current.portOfExportCode(),
        current.permitStatusCode(),
        current.growthTypeCode(),
        current.countryCode(),
        current.overrideFee(),
        current.overrideComment(),
        current.oicApplicationNumber(),
        current.oicRequestPieces(),
        current.oicRequestVolume(),
        current.productTypeCode());
  }

  private PermitMutationRow permitMutationRowWithClients(
      String clientNumber,
      String clientLocationCode,
      String agentNumber,
      String agentLocationCode) {
    return permitMutationRowWithClients(
        clientNumber, clientLocationCode, agentNumber, agentLocationCode, "ACT");
  }

  private PermitMutationRow withAggregateRelationships(
      PermitMutationRow current, String exemptionNumber, Long oicApplicationNumber) {
    return new PermitMutationRow(
        current.permitNumber(),
        current.destinationCompanyName(),
        current.transportName(),
        current.estimatedShippingDate(),
        current.otherPortOfExport(),
        current.applicationDate(),
        current.receivedDate(),
        current.permitIssueDate(),
        current.receiptNumber(),
        current.expiryDate(),
        current.permitVolume(),
        current.numberOfPieces(),
        current.feeInLieuVolume(),
        current.federalPermitNumber(),
        current.remarks(),
        current.entryUserId(),
        current.entryTimestamp(),
        current.transportTypeCode(),
        current.scaleMethodCode(),
        current.clientNumber(),
        current.clientLocationCode(),
        current.agentNumber(),
        current.agentLocationCode(),
        exemptionNumber,
        current.orgUnitNo(),
        current.portOfExportCode(),
        current.permitStatusCode(),
        current.growthTypeCode(),
        current.countryCode(),
        current.overrideFee(),
        current.overrideComment(),
        oicApplicationNumber,
        current.oicRequestPieces(),
        current.oicRequestVolume(),
        current.productTypeCode());
  }

  private PermitMutationRow permitMutationRowWithClients(
      String clientNumber,
      String clientLocationCode,
      String agentNumber,
      String agentLocationCode,
      String permitStatusCode) {
    PermitMutationRow current = permitMutationRow(permitStatusCode);
    return new PermitMutationRow(
        current.permitNumber(),
        current.destinationCompanyName(),
        current.transportName(),
        current.estimatedShippingDate(),
        current.otherPortOfExport(),
        current.applicationDate(),
        current.receivedDate(),
        current.permitIssueDate(),
        current.receiptNumber(),
        current.expiryDate(),
        current.permitVolume(),
        current.numberOfPieces(),
        current.feeInLieuVolume(),
        current.federalPermitNumber(),
        current.remarks(),
        current.entryUserId(),
        current.entryTimestamp(),
        current.transportTypeCode(),
        current.scaleMethodCode(),
        clientNumber,
        clientLocationCode,
        agentNumber,
        agentLocationCode,
        current.exemptionNumber(),
        current.orgUnitNo(),
        current.portOfExportCode(),
        current.permitStatusCode(),
        current.growthTypeCode(),
        current.countryCode(),
        current.overrideFee(),
        current.overrideComment(),
        current.oicApplicationNumber(),
        current.oicRequestPieces(),
        current.oicRequestVolume(),
        current.productTypeCode());
  }

  private PermitMutationRow interiorPermitMutationRowWithReceipt() {
    PermitMutationRow current = permitMutationRow("ACT");
    return new PermitMutationRow(
        current.permitNumber(),
        current.destinationCompanyName(),
        current.transportName(),
        current.estimatedShippingDate(),
        current.otherPortOfExport(),
        current.applicationDate(),
        current.receivedDate(),
        current.permitIssueDate(),
        current.receiptNumber(),
        current.expiryDate(),
        current.permitVolume(),
        current.numberOfPieces(),
        current.feeInLieuVolume(),
        current.federalPermitNumber(),
        current.remarks(),
        current.entryUserId(),
        current.entryTimestamp(),
        current.transportTypeCode(),
        current.scaleMethodCode(),
        current.clientNumber(),
        current.clientLocationCode(),
        current.agentNumber(),
        current.agentLocationCode(),
        current.exemptionNumber(),
        1903L,
        current.portOfExportCode(),
        current.permitStatusCode(),
        current.growthTypeCode(),
        current.countryCode(),
        current.overrideFee(),
        current.overrideComment(),
        current.oicApplicationNumber(),
        current.oicRequestPieces(),
        current.oicRequestVolume(),
        current.productTypeCode());
  }

  private PermitMutationRow permitMutationRowWithOverride(
      Double overrideFee, String overrideComment) {
    return permitMutationRowWithOverride("ACT", overrideFee, overrideComment);
  }

  private PermitMutationRow permitMutationRowWithOverride(
      String permitStatus, Double overrideFee, String overrideComment) {
    PermitMutationRow current = permitMutationRow(permitStatus);
    return new PermitMutationRow(
        current.permitNumber(),
        current.destinationCompanyName(),
        current.transportName(),
        current.estimatedShippingDate(),
        current.otherPortOfExport(),
        current.applicationDate(),
        current.receivedDate(),
        current.permitIssueDate(),
        current.receiptNumber(),
        current.expiryDate(),
        current.permitVolume(),
        current.numberOfPieces(),
        current.feeInLieuVolume(),
        current.federalPermitNumber(),
        current.remarks(),
        current.entryUserId(),
        current.entryTimestamp(),
        current.transportTypeCode(),
        current.scaleMethodCode(),
        current.clientNumber(),
        current.clientLocationCode(),
        current.agentNumber(),
        current.agentLocationCode(),
        current.exemptionNumber(),
        current.orgUnitNo(),
        current.portOfExportCode(),
        current.permitStatusCode(),
        current.growthTypeCode(),
        current.countryCode(),
        overrideFee,
        overrideComment,
        current.oicApplicationNumber(),
        current.oicRequestPieces(),
        current.oicRequestVolume(),
        current.productTypeCode());
  }

  private PermitMutationRequestDto feeOverrideRequest(
      String permitStatus,
      String overrideIndicator,
      String overrideFee,
      String overrideComment) {
    return new PermitMutationRequestDto(
        "7000123",
        permitStatus,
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
        null,
        null,
        null,
        null,
        null,
        overrideIndicator,
        overrideFee,
        overrideComment);
  }

  private PermitMutationRow permitMutationRowWithClearableFields() {
    PermitMutationRow current = permitMutationRowWithOverride(1.5d, "Override reason");
    return new PermitMutationRow(
        current.permitNumber(),
        current.destinationCompanyName(),
        current.transportName(),
        current.estimatedShippingDate(),
        "Blaine",
        current.applicationDate(),
        current.receivedDate(),
        current.permitIssueDate(),
        current.receiptNumber(),
        current.expiryDate(),
        current.permitVolume(),
        current.numberOfPieces(),
        current.feeInLieuVolume(),
        current.federalPermitNumber(),
        current.remarks(),
        current.entryUserId(),
        current.entryTimestamp(),
        current.transportTypeCode(),
        current.scaleMethodCode(),
        current.clientNumber(),
        current.clientLocationCode(),
        current.agentNumber(),
        current.agentLocationCode(),
        current.exemptionNumber(),
        current.orgUnitNo(),
        "OT",
        current.permitStatusCode(),
        current.growthTypeCode(),
        current.countryCode(),
        current.overrideFee(),
        current.overrideComment(),
        current.oicApplicationNumber(),
        current.oicRequestPieces(),
        current.oicRequestVolume(),
        current.productTypeCode());
  }

  private PermitMutationRow blanketOicPermitMutationRow() {
    return blanketOicPermitMutationRow(LocalDate.of(2026, 3, 15));
  }

  private PermitMutationRow blanketOicPermitMutationRow(LocalDate receivedDate) {
    return blanketOicPermitMutationRow(receivedDate, "ACT");
  }

  private PermitMutationRow blanketOicPermitMutationRowWithStatus(String permitStatus) {
    return blanketOicPermitMutationRowWithStatus(permitStatus, 100L, 100.0d);
  }

  private PermitMutationRow blanketOicPermitMutationRowWithStatus(
      String permitStatus, Long oicRequestPieces, Double oicRequestVolume) {
    return blanketOicPermitMutationRow(
        LocalDate.of(2026, 3, 15), permitStatus, oicRequestPieces, oicRequestVolume);
  }

  private PermitMutationRow blanketOicPermitMutationRow(
      LocalDate receivedDate, String permitStatus) {
    return blanketOicPermitMutationRow(receivedDate, permitStatus, 100L, 100.0d);
  }

  private PermitMutationRow blanketOicPermitMutationRow(
      LocalDate receivedDate,
      String permitStatus,
      Long oicRequestPieces,
      Double oicRequestVolume) {
    return new PermitMutationRow(
        7000123L,
        "Destination Co",
        "MV North",
        LocalDate.of(2026, 4, 1),
        null,
        LocalDate.of(2026, 3, 15),
        receivedDate,
        LocalDate.of(2026, 3, 16),
        "RCPT-100",
        LocalDate.of(2026, 12, 31),
        100.0d,
        42L,
        0L,
        null,
        "Legacy notes",
        "idir\\jsmith",
        null,
        "S",
        "W",
        "00077881",
        "01",
        "00077880",
        "01",
        "EX-700",
        1835L,
        "VA",
        permitStatus,
        "S",
        "US",
        null,
        null,
        1000999L,
        oicRequestPieces,
        oicRequestVolume,
        "T");
  }

  private PermitMutationRequestDto formCheckRequest(
      String permitStatus, String permitNumberOfPieces, String permitRemarks) {
    return formCheckRequest(
        permitStatus, permitNumberOfPieces, permitRemarks, "RCPT-100");
  }

  private PermitMutationRequestDto formCheckRequest(
      String permitStatus,
      String permitNumberOfPieces,
      String permitRemarks,
      String receiptNumber) {
    return formCheckRequest(
        permitStatus, permitNumberOfPieces, permitRemarks, receiptNumber, "1835");
  }

  private PermitMutationRequestDto formCheckRequest(
      String permitStatus,
      String permitNumberOfPieces,
      String permitRemarks,
      String receiptNumber,
      String orgUnitNumber) {
    return new PermitMutationRequestDto(
        "7000123",
        permitStatus,
        "03/15/2026",
        "03/16/2026",
        "12/31/2026",
        null,
        null,
        "Destination Co",
        "US",
        "S",
        "MV North",
        "04/01/2026",
        "VA",
        null,
        receiptNumber,
        permitRemarks,
        null,
        null,
        permitNumberOfPieces,
        orgUnitNumber,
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
        null);
  }

  private PermitMutationRequestDto withExpiryAndPort(
      PermitMutationRequestDto request, String permitExpiryDate, String portOfExport) {
    return new PermitMutationRequestDto(
        request.permitNumber(),
        request.permitStatus(),
        request.permitSubmitDate(),
        request.permitIssueDate(),
        permitExpiryDate,
        request.permitRequestDate(),
        request.exemptionNumber(),
        request.destinationCompanyName(),
        request.destinationCountry(),
        request.transportType(),
        request.transportName(),
        request.estimatedShippingDate(),
        portOfExport,
        request.otherPortOfExport(),
        request.permitReceiptNo(),
        request.permitRemarks(),
        request.permitGrowthType(),
        request.permitTotalVolume(),
        request.permitNumberOfPieces(),
        request.orgUnitNumber(),
        request.ownerClientNumber(),
        request.ownerClientLocation(),
        request.agentClientNumber(),
        request.agentClientLocation(),
        request.oicApplicationNumber(),
        request.oicRegion(),
        request.oicPermitTotalPieces(),
        request.oicPermitTotalVolume(),
        request.packageAgeClass(),
        request.packageProductType(),
        request.overrideInd(),
        request.overrideFee(),
        request.overrideComment());
  }

  private PermitMutationRequestDto withShipping(
      PermitMutationRequestDto request,
      String destinationCompanyName,
      String destinationCountry,
      String transportName) {
    return new PermitMutationRequestDto(
        request.permitNumber(),
        request.permitStatus(),
        request.permitSubmitDate(),
        request.permitIssueDate(),
        request.permitExpiryDate(),
        request.permitRequestDate(),
        request.exemptionNumber(),
        destinationCompanyName,
        destinationCountry,
        request.transportType(),
        transportName,
        request.estimatedShippingDate(),
        request.portOfExport(),
        request.otherPortOfExport(),
        request.permitReceiptNo(),
        request.permitRemarks(),
        request.permitGrowthType(),
        request.permitTotalVolume(),
        request.permitNumberOfPieces(),
        request.orgUnitNumber(),
        request.ownerClientNumber(),
        request.ownerClientLocation(),
        request.agentClientNumber(),
        request.agentClientLocation(),
        request.oicApplicationNumber(),
        request.oicRegion(),
        request.oicPermitTotalPieces(),
        request.oicPermitTotalVolume(),
        request.packageAgeClass(),
        request.packageProductType(),
        request.overrideInd(),
        request.overrideFee(),
        request.overrideComment());
  }

  private PermitMutationRequestDto withClientLocations(
      PermitMutationRequestDto request, String ownerClientLocation, String agentClientLocation) {
    return new PermitMutationRequestDto(
        request.permitNumber(),
        request.permitStatus(),
        request.permitSubmitDate(),
        request.permitIssueDate(),
        request.permitExpiryDate(),
        request.permitRequestDate(),
        request.exemptionNumber(),
        request.destinationCompanyName(),
        request.destinationCountry(),
        request.transportType(),
        request.transportName(),
        request.estimatedShippingDate(),
        request.portOfExport(),
        request.otherPortOfExport(),
        request.permitReceiptNo(),
        request.permitRemarks(),
        request.permitGrowthType(),
        request.permitTotalVolume(),
        request.permitNumberOfPieces(),
        request.orgUnitNumber(),
        request.ownerClientNumber(),
        ownerClientLocation,
        request.agentClientNumber(),
        agentClientLocation,
        request.oicApplicationNumber(),
        request.oicRegion(),
        request.oicPermitTotalPieces(),
        request.oicPermitTotalVolume(),
        request.packageAgeClass(),
        request.packageProductType(),
        request.overrideInd(),
        request.overrideFee(),
        request.overrideComment());
  }

  private PermitMutationRequestDto updateShippingRequest(String estimatedShippingDate) {
    return updateShippingRequest(estimatedShippingDate, null);
  }

  private PermitMutationRequestDto updateShippingRequest(
      String estimatedShippingDate, String destinationCompanyName) {
    return updateShippingRequest(estimatedShippingDate, destinationCompanyName, null);
  }

  private PermitMutationRequestDto updateShippingRequest(
      String estimatedShippingDate,
      String destinationCompanyName,
      String destinationCountry) {
    return new PermitMutationRequestDto(
        "7000123",
        null,
        null,
        null,
        null,
        null,
        null,
        destinationCompanyName,
        destinationCountry,
        null,
        null,
        estimatedShippingDate,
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
        null);
  }

  private ExemptionDetailDto exemptionDetail(String exemptionNumber, double remainingVolume) {
    return exemptionDetail(exemptionNumber, remainingVolume, false);
  }

  private void stubValidMinisterialPermitCreationContext() {
    stubMinisterialPermitCreationContext(
        "00077881", "00077880", permitCreationApplication());
  }

  private void stubValidOrderInCouncilPermitCreationContext() {
    stubPermitCreationExemption("EX-700", "O", "ACT", null, null);
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000456L));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(Optional.of(permitCreationApplication()));
    lenient().when(repository.findGrowthTypeDescription("S"))
        .thenReturn(Optional.of("Standing"));
    lenient().when(repository.findProductTypeDescription("T"))
        .thenReturn(Optional.of("Unmanufactured Timber"));
  }

  private void stubMinisterialPermitCreationContext(
      String exemptionOwnerClientNumber,
      String exemptionAgentClientNumber,
      ApplicationInfoRow application) {
    stubPermitCreationExemption(
        "EX-700",
        "M",
        "ACT",
        exemptionOwnerClientNumber,
        exemptionAgentClientNumber);
    when(repository.findApplicationNumbersByExemptionNumberRequired("EX-700"))
        .thenReturn(List.of(1000456L));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(Optional.of(application));
    lenient().when(repository.findGrowthTypeDescription("S"))
        .thenReturn(Optional.of("Standing"));
    lenient().when(repository.findProductTypeDescription("T"))
        .thenReturn(Optional.of("Unmanufactured Timber"));
  }

  private void stubPermitCreationExemption(
      String exemptionNumber,
      String exemptionType,
      String exemptionStatus,
      String ownerClientNumber,
      String agentClientNumber) {
    when(repository.findExemptionTypeCode(exemptionNumber))
        .thenReturn(Optional.of(exemptionType));
    when(exemptionService.findByExemptionNumber(exemptionNumber))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClientsAndStatus(
                    exemptionNumber,
                    exemptionType,
                    exemptionStatus,
                    ownerClientNumber,
                    agentClientNumber)));
    if ("B".equalsIgnoreCase(exemptionType)) {
      lenient()
          .when(exemptionDetailsRpcRepository.findExemptionOrgUnitNumbers(exemptionNumber))
          .thenReturn(List.of(1909L));
    }
  }

  private ApplicationInfoRow permitCreationApplication() {
    return permitCreationApplication(
        1000456L,
        "EX-700",
        1835L,
        "00077881",
        "01",
        "00077880",
        "02",
        "T",
        "S");
  }

  private ApplicationInfoRow permitCreationApplication(
      Long applicationNumber,
      String exemptionNumber,
      Long orgUnitNo,
      String ownerClientNumber,
      String ownerClientLocationCode,
      String agentClientNumber,
      String agentClientLocationCode,
      String productTypeCode,
      String growthTypeCode) {
    return new ApplicationInfoRow(
        applicationNumber,
        exemptionNumber,
        orgUnitNo,
        "Coast",
        productTypeCode,
        growthTypeCode,
        "HE/OT",
        ownerClientNumber,
        ownerClientLocationCode,
        agentClientNumber,
        agentClientLocationCode);
  }

  private PermitMutationRow withPermitNumber(PermitMutationRow row, Long permitNumber) {
    return new PermitMutationRow(
        permitNumber,
        row.destinationCompanyName(),
        row.transportName(),
        row.estimatedShippingDate(),
        row.otherPortOfExport(),
        row.applicationDate(),
        row.receivedDate(),
        row.permitIssueDate(),
        row.receiptNumber(),
        row.expiryDate(),
        row.permitVolume(),
        row.numberOfPieces(),
        row.feeInLieuVolume(),
        row.federalPermitNumber(),
        row.remarks(),
        row.entryUserId(),
        row.entryTimestamp(),
        row.transportTypeCode(),
        row.scaleMethodCode(),
        row.clientNumber(),
        row.clientLocationCode(),
        row.agentNumber(),
        row.agentLocationCode(),
        row.exemptionNumber(),
        row.orgUnitNo(),
        row.portOfExportCode(),
        row.permitStatusCode(),
        row.growthTypeCode(),
        row.countryCode(),
        row.overrideFee(),
        row.overrideComment(),
        row.oicApplicationNumber(),
        row.oicRequestPieces(),
        row.oicRequestVolume(),
        row.productTypeCode());
  }

  private PermitMutationRow withOrgUnit(PermitMutationRow row, Long orgUnitNo) {
    return new PermitMutationRow(
        row.permitNumber(),
        row.destinationCompanyName(),
        row.transportName(),
        row.estimatedShippingDate(),
        row.otherPortOfExport(),
        row.applicationDate(),
        row.receivedDate(),
        row.permitIssueDate(),
        row.receiptNumber(),
        row.expiryDate(),
        row.permitVolume(),
        row.numberOfPieces(),
        row.feeInLieuVolume(),
        row.federalPermitNumber(),
        row.remarks(),
        row.entryUserId(),
        row.entryTimestamp(),
        row.transportTypeCode(),
        row.scaleMethodCode(),
        row.clientNumber(),
        row.clientLocationCode(),
        row.agentNumber(),
        row.agentLocationCode(),
        row.exemptionNumber(),
        orgUnitNo,
        row.portOfExportCode(),
        row.permitStatusCode(),
        row.growthTypeCode(),
        row.countryCode(),
        row.overrideFee(),
        row.overrideComment(),
        row.oicApplicationNumber(),
        row.oicRequestPieces(),
        row.oicRequestVolume(),
        row.productTypeCode());
  }

  private PermitMutationRow withDestinationCompanyName(
      PermitMutationRow row, String destinationCompanyName) {
    return new PermitMutationRow(
        row.permitNumber(),
        destinationCompanyName,
        row.transportName(),
        row.estimatedShippingDate(),
        row.otherPortOfExport(),
        row.applicationDate(),
        row.receivedDate(),
        row.permitIssueDate(),
        row.receiptNumber(),
        row.expiryDate(),
        row.permitVolume(),
        row.numberOfPieces(),
        row.feeInLieuVolume(),
        row.federalPermitNumber(),
        row.remarks(),
        row.entryUserId(),
        row.entryTimestamp(),
        row.transportTypeCode(),
        row.scaleMethodCode(),
        row.clientNumber(),
        row.clientLocationCode(),
        row.agentNumber(),
        row.agentLocationCode(),
        row.exemptionNumber(),
        row.orgUnitNo(),
        row.portOfExportCode(),
        row.permitStatusCode(),
        row.growthTypeCode(),
        row.countryCode(),
        row.overrideFee(),
        row.overrideComment(),
        row.oicApplicationNumber(),
        row.oicRequestPieces(),
        row.oicRequestVolume(),
        row.productTypeCode());
  }

  private PermitMutationRow withPermitCodes(
      PermitMutationRow row,
      String scaleMethodCode,
      String growthTypeCode,
      String productTypeCode) {
    return new PermitMutationRow(
        row.permitNumber(),
        row.destinationCompanyName(),
        row.transportName(),
        row.estimatedShippingDate(),
        row.otherPortOfExport(),
        row.applicationDate(),
        row.receivedDate(),
        row.permitIssueDate(),
        row.receiptNumber(),
        row.expiryDate(),
        row.permitVolume(),
        row.numberOfPieces(),
        row.feeInLieuVolume(),
        row.federalPermitNumber(),
        row.remarks(),
        row.entryUserId(),
        row.entryTimestamp(),
        row.transportTypeCode(),
        scaleMethodCode,
        row.clientNumber(),
        row.clientLocationCode(),
        row.agentNumber(),
        row.agentLocationCode(),
        row.exemptionNumber(),
        row.orgUnitNo(),
        row.portOfExportCode(),
        row.permitStatusCode(),
        growthTypeCode,
        row.countryCode(),
        row.overrideFee(),
        row.overrideComment(),
        row.oicApplicationNumber(),
        row.oicRequestPieces(),
        row.oicRequestVolume(),
        productTypeCode);
  }

  private PermitMutationRow withoutAgent(PermitMutationRow row) {
    return new PermitMutationRow(
        row.permitNumber(),
        row.destinationCompanyName(),
        row.transportName(),
        row.estimatedShippingDate(),
        row.otherPortOfExport(),
        row.applicationDate(),
        row.receivedDate(),
        row.permitIssueDate(),
        row.receiptNumber(),
        row.expiryDate(),
        row.permitVolume(),
        row.numberOfPieces(),
        row.feeInLieuVolume(),
        row.federalPermitNumber(),
        row.remarks(),
        row.entryUserId(),
        row.entryTimestamp(),
        row.transportTypeCode(),
        row.scaleMethodCode(),
        row.clientNumber(),
        row.clientLocationCode(),
        null,
        null,
        row.exemptionNumber(),
        row.orgUnitNo(),
        row.portOfExportCode(),
        row.permitStatusCode(),
        row.growthTypeCode(),
        row.countryCode(),
        row.overrideFee(),
        row.overrideComment(),
        row.oicApplicationNumber(),
        row.oicRequestPieces(),
        row.oicRequestVolume(),
        row.productTypeCode());
  }

  private ExemptionDetailDto exemptionDetail(
      String exemptionNumber, double remainingVolume, boolean blanketOic) {
    return new ExemptionDetailDto(
        exemptionNumber,
        blanketOic ? "B" : "M",
        blanketOic ? "Blanket OIC" : "Ministerial",
        "ACT",
        "Active",
        "00077881",
        "00055667",
        1000456L,
        "APP",
        LocalDate.of(2026, 1, 1),
        LocalDate.of(2026, 12, 31),
        100.0d,
        44.5d,
        remainingVolume,
        "",
        blanketOic,
        List.of(),
        List.of());
  }

  private ExemptionDetailDto exemptionDetailWithClients(
      String exemptionNumber,
      String exemptionType,
      String ownerClientNumber,
      String agentClientNumber) {
    return exemptionDetailWithClientsAndStatus(
        exemptionNumber, exemptionType, "ACT", ownerClientNumber, agentClientNumber);
  }

  private ExemptionDetailDto exemptionDetailWithClientsAndStatus(
      String exemptionNumber,
      String exemptionType,
      String exemptionStatus,
      String ownerClientNumber,
      String agentClientNumber) {
    boolean blanketOic = "B".equalsIgnoreCase(exemptionType);
    String exemptionTypeDescription =
        blanketOic
            ? "Blanket OIC"
            : "O".equalsIgnoreCase(exemptionType) ? "Order in Council" : "Ministerial";
    return new ExemptionDetailDto(
        exemptionNumber,
        exemptionType,
        exemptionTypeDescription,
        exemptionStatus,
        "ACT".equalsIgnoreCase(exemptionStatus) ? "Active" : exemptionStatus,
        ownerClientNumber,
        agentClientNumber,
        1000456L,
        "APP",
        LocalDate.of(2026, 1, 1),
        LocalDate.of(2026, 12, 31),
        100.0d,
        0.0d,
        100.0d,
        "",
        blanketOic,
        List.of(),
        List.of());
  }

  private PermitMutationRequestDto permitMutationRequest(
      String exemptionNumber,
      String ownerClientNumber,
      String agentClientNumber,
      String oicApplicationNumber) {
    return permitMutationRequest(
        exemptionNumber, ownerClientNumber, agentClientNumber, oicApplicationNumber, "ACT");
  }

  private PermitMutationRequestDto permitMutationRequest(
      String exemptionNumber,
      String ownerClientNumber,
      String agentClientNumber,
      String oicApplicationNumber,
      String permitStatus) {
    return permitMutationRequest(
        exemptionNumber,
        ownerClientNumber,
        agentClientNumber,
        oicApplicationNumber,
        permitStatus,
        "2026-05-27",
        "2026-05-27",
        "2026-06-27");
  }

  private PermitMutationRequestDto permitMutationRequest(
      String exemptionNumber,
      String ownerClientNumber,
      String agentClientNumber,
      String oicApplicationNumber,
      String permitStatus,
      String permitSubmitDate,
      String permitIssueDate,
      String permitExpiryDate) {
    return permitMutationRequest(
        exemptionNumber,
        ownerClientNumber,
        agentClientNumber,
        oicApplicationNumber,
        permitStatus,
        permitSubmitDate,
        permitIssueDate,
        permitExpiryDate,
        "S",
        "S");
  }

  private PermitMutationRequestDto permitMutationRequest(
      String exemptionNumber,
      String ownerClientNumber,
      String agentClientNumber,
      String oicApplicationNumber,
      String permitStatus,
      String permitSubmitDate,
      String permitIssueDate,
      String permitExpiryDate,
      String permitGrowthType,
      String packageAgeClass) {
    return permitMutationRequest(
        exemptionNumber,
        ownerClientNumber,
        agentClientNumber,
        oicApplicationNumber,
        permitStatus,
        permitSubmitDate,
        permitIssueDate,
        permitExpiryDate,
        permitGrowthType,
        packageAgeClass,
        null,
        null);
  }

  private PermitMutationRequestDto permitMutationRequest(
      String exemptionNumber,
      String ownerClientNumber,
      String agentClientNumber,
      String oicApplicationNumber,
      String permitStatus,
      String permitSubmitDate,
      String permitIssueDate,
      String permitExpiryDate,
      String permitGrowthType,
      String packageAgeClass,
      String oicRequestPieces,
      String oicRequestVolume) {
    return permitMutationRequest(
        exemptionNumber,
        ownerClientNumber,
        agentClientNumber,
        oicApplicationNumber,
        permitStatus,
        permitSubmitDate,
        permitIssueDate,
        permitExpiryDate,
        permitGrowthType,
        packageAgeClass,
        oicRequestPieces,
        oicRequestVolume,
        "1835");
  }

  private PermitMutationRequestDto permitMutationRequest(
      String exemptionNumber,
      String ownerClientNumber,
      String agentClientNumber,
      String oicApplicationNumber,
      String permitStatus,
      String permitSubmitDate,
      String permitIssueDate,
      String permitExpiryDate,
      String permitGrowthType,
      String packageAgeClass,
      String oicRequestPieces,
      String oicRequestVolume,
      String orgUnitNumber) {
    return new PermitMutationRequestDto(
        "7000123",
        permitStatus,
        permitSubmitDate,
        permitIssueDate,
        permitExpiryDate,
        null,
        exemptionNumber,
        "Acme Lumber",
        "US",
        "S",
        "Hauler 1",
        "2026-06-01",
        "VA",
        null,
        null,
        null,
        permitGrowthType,
        "100.0",
        "25",
        orgUnitNumber,
        ownerClientNumber,
        "01",
        agentClientNumber,
        "02",
        oicApplicationNumber,
        null,
        oicRequestPieces,
        oicRequestVolume,
        packageAgeClass,
        "T",
        null,
        null,
        null);
  }

  private PermitMutationRequestDto blanketOicCreateRequest(
      String oicRequestPieces, String oicRequestVolume, String orgUnitNumber) {
    return permitMutationRequest(
        "BOIC-1",
        "00070001",
        "00070002",
        null,
        "ACT",
        "2026-05-27",
        "",
        "",
        "S",
        "S",
        oicRequestPieces,
        oicRequestVolume,
        orgUnitNumber);
  }

  private void stubExemptionBalanceRemaining(String exemptionNumber, double remainingVolume) {
    ExemptionDetailDto stubbed =
        exemptionService
            .findByExemptionNumber(exemptionNumber)
            .orElseGet(
                () -> exemptionDetailWithClients(exemptionNumber, "M", "00077881", "00077880"));
    when(exemptionService.findByExemptionNumber(exemptionNumber))
        .thenReturn(Optional.of(withRemainingVolume(stubbed, remainingVolume)));
  }

  private ExemptionDetailDto withRemainingVolume(ExemptionDetailDto detail, double remainingVolume) {
    return new ExemptionDetailDto(
        detail.exemptionNumber(),
        detail.exemptionTypeCode(),
        detail.exemptionTypeDescription(),
        detail.exemptionStatusCode(),
        detail.exemptionStatusDescription(),
        detail.ownerClientNumber(),
        detail.agentClientNumber(),
        detail.applicationNumber(),
        detail.applicationStatus(),
        detail.approvalDate(),
        detail.expiryDate(),
        detail.approvedVolume(),
        detail.approvedVolume() - remainingVolume,
        remainingVolume,
        detail.otherConditions(),
        detail.blanketOic(),
        detail.permitNumbers(),
        detail.remarks(),
        detail.author());
  }

  private void stubMinisterialApplicationClients(
      String ownerClientNumber,
      String ownerClientLocationCode,
      String agentClientNumber,
      String agentClientLocationCode) {
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    "EX-700", "M", ownerClientNumber, agentClientNumber)));
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-903", 1000456L)));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000456L,
                    "EX-700",
                    1835L,
                    ownerClientNumber,
                    ownerClientLocationCode,
                    agentClientNumber,
                    agentClientLocationCode,
                    "T",
                    "S")));
  }

  private void stubOrderInCouncilFirstApplication(
      String ownerClientNumber,
      String ownerClientLocationCode,
      String agentClientNumber,
      String agentClientLocationCode) {
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("O"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(Optional.of(exemptionDetailWithClients("EX-700", "O", null, null)));
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-903", 1000456L)));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000456L,
                    "EX-700",
                    1835L,
                    ownerClientNumber,
                    ownerClientLocationCode,
                    agentClientNumber,
                    agentClientLocationCode,
                    "T",
                    "S")));
  }

  private void stubTargetMinisterialExemption(String exemptionNumber) {
    when(repository.findExemptionTypeCode(exemptionNumber)).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber(exemptionNumber))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients(
                    exemptionNumber, "M", "00077881", "00077880")));
  }

  private void stubMinisterialExemptionOwnedBy(String ownerClientNumber) {
    when(repository.findExemptionTypeCode("EX-700")).thenReturn(Optional.of("M"));
    when(exemptionService.findByExemptionNumber("EX-700"))
        .thenReturn(
            Optional.of(
                exemptionDetailWithClients("EX-700", "M", ownerClientNumber, "00077880")));
  }

  private void stubFirstPackageApplicationClients(
      Long orgUnitNo,
      String ownerClientNumber,
      String ownerClientLocationCode,
      String agentClientNumber,
      String agentClientLocationCode) {
    when(repository.findFirstPackageApplicationByPermitNumberRequired(7000123L))
        .thenReturn(Optional.of(new PermitPackageApplicationRow("PKG-902", 1000457L)));
    when(repository.findApplicationInfoByNumber(1000457L))
        .thenReturn(
            Optional.of(
                permitCreationApplication(
                    1000457L,
                    "EX-700",
                    orgUnitNo,
                    ownerClientNumber,
                    ownerClientLocationCode,
                    agentClientNumber,
                    agentClientLocationCode,
                    "T",
                    "S")));
  }

  private PermitDetailsRpcService transactionalService(
      RecordingTransactionManager transactionManager) {
    TransactionInterceptor transactionInterceptor =
        new TransactionInterceptor(
            transactionManager, new AnnotationTransactionAttributeSource());
    ProxyFactory proxyFactory = new ProxyFactory(service);
    proxyFactory.addAdvice(transactionInterceptor);
    return (PermitDetailsRpcService) proxyFactory.getProxy();
  }

  private void stubOicApplicationBinding(String exemptionNumber) {
    stubOicApplicationBinding(exemptionNumber, "Y");
  }

  private void stubOicApplicationBinding(String exemptionNumber, String oicIndicator) {
    stubOicApplicationBinding(exemptionNumber, oicIndicator, 1835L);
  }

  private void stubOicApplicationBinding(
      String exemptionNumber, String oicIndicator, Long orgUnitNo) {
    when(repository.findApplicationInfoByNumber(1000999L))
        .thenReturn(
            Optional.of(
                new ApplicationInfoRow(
                    1000999L,
                    exemptionNumber,
                    orgUnitNo,
                    "RCO",
                    "T",
                    "S",
                    "HE/OT",
                    null,
                    null,
                    null,
                    null,
                    oicIndicator)));
  }

  private void stubCanadianInvoiceApplication(Long orgUnitNo, String exemptionNumber) {
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationInfoRow(
                    1000456L,
                    exemptionNumber,
                    orgUnitNo,
                    "RCO",
                    "T",
                    "S",
                    "HE/UT")));
  }

  private void stubNonCanadianInvoiceSnapshot(Long orgUnitNo) {
    when(repository.findScaleDetailsByPermitNumber(7000123L))
        .thenReturn(
            List.of(
                scale(
                    "INV-101",
                    "TM-INV",
                    "FI",
                    "A",
                    10.0d,
                    20L,
                    "7000123",
                    "PKG-INV")));
    when(repository.findApplicationInfoByNumber(1000456L))
        .thenReturn(
            Optional.of(
                new ApplicationInfoRow(
                    1000456L, "EX-700", orgUnitNo, "Region", "T", "S", "FI/UT")));
    when(repository.findFeePolicyPercentIncrease(any(LocalDate.class), eq(orgUnitNo)))
        .thenReturn(BigDecimal.ZERO);
    when(repository.findAverageMarketValueByScaleId("INV-101"))
        .thenReturn(Optional.of(BigDecimal.ONE));
  }

  private void stubInvoiceOrchestration() {
    stubInvoiceOrchestrationAvailability();
    when(permitInvoiceOrchestrationService.orchestrate(any(), eq("idir\\jsmith")))
        .thenReturn(PermitInvoiceOrchestrationService.TransitionResult.succeeded());
  }

  private void stubInvoiceOrchestrationAvailability() {
    when(permitInvoiceOrchestrationServiceProvider.getIfAvailable())
        .thenReturn(permitInvoiceOrchestrationService);
    lenient().when(permitInvoiceOrchestrationService.supportsCountry(any())).thenReturn(true);
  }

  private PermitMutationRequestDto updatePermitRequest(
      String exemptionNumber,
      String ownerClientNumber,
      String agentClientNumber,
      String oicApplicationNumber) {
    return updatePermitRequest(
        exemptionNumber,
        ownerClientNumber,
        agentClientNumber,
        oicApplicationNumber,
        null,
        null,
        null);
  }

  private PermitMutationRequestDto updatePermitRequest(
      String exemptionNumber,
      String ownerClientNumber,
      String ownerClientLocation,
      String agentClientNumber,
      String agentClientLocation,
      String oicApplicationNumber) {
    return new PermitMutationRequestDto(
        "7000123",
        null,
        null,
        null,
        null,
        null,
        exemptionNumber,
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
        ownerClientNumber,
        ownerClientLocation,
        agentClientNumber,
        agentClientLocation,
        oicApplicationNumber,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }

  private PermitMutationRequestDto updatePermitRequest(
      String exemptionNumber,
      String ownerClientNumber,
      String agentClientNumber,
      String oicApplicationNumber,
      String permitSubmitDate,
      String permitIssueDate,
      String permitExpiryDate) {
    return new PermitMutationRequestDto(
        "7000123",
        null,
        permitSubmitDate,
        permitIssueDate,
        permitExpiryDate,
        null,
        exemptionNumber,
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
        ownerClientNumber,
        null,
        agentClientNumber,
        null,
        oicApplicationNumber,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }

  private PermitMutationRequestDto malformedPermitDateUpdateRequest(String fieldName) {
    String invalidDate = "02/30/2024";
    return new PermitMutationRequestDto(
        "7000123",
        null,
        "permitSubmitDate".equals(fieldName) ? invalidDate : null,
        "permitIssueDate".equals(fieldName) ? invalidDate : null,
        "permitExpiryDate".equals(fieldName) ? invalidDate : null,
        "permitRequestDate".equals(fieldName) ? invalidDate : null,
        null,
        null,
        null,
        null,
        null,
        "estimatedShippingDate".equals(fieldName) ? invalidDate : null,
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
        null);
  }

  private PermitMutationRequestDto invoiceMaterialChangeRequest(
      String permitStatus, String destinationCountry) {
    return new PermitMutationRequestDto(
        "7000123",
        permitStatus,
        null,
        null,
        null,
        null,
        null,
        null,
        destinationCountry,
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
        null);
  }

  private PermitMutationRequestDto clearOptionalPermitStringsRequest() {
    return new PermitMutationRequestDto(
        "7000123",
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
        "VA",
        "",
        null,
        "",
        null,
        null,
        null,
        null,
        null,
        null,
        "",
        "",
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        "");
  }

  private PermitMutationRequestDto invalidPermitVolumesRequest() {
    return numericPermitMutationRequest("NaN", "Infinity", null, null);
  }

  private PermitMutationRequestDto ordinaryTotalsEditRequest(
      String permitVolume, String permitPieces) {
    return new PermitMutationRequestDto(
        "7000123",
        "ACT",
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
        permitVolume,
        permitPieces,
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
        null);
  }

  private PermitMutationRequestDto blanketOicEditRequest() {
    return new PermitMutationRequestDto(
        "7000123",
        "ACT",
        "03/14/2026",
        null,
        null,
        "03/13/2026",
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
        "999.9",
        "999",
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        "101",
        "101.0",
        null,
        null,
        null,
        null,
        null);
  }

  private PermitMutationRequestDto invalidOverrideFeeRequest() {
    return numericPermitMutationRequest(null, null, "true", "NaN");
  }

  private PermitMutationRequestDto oicRequestLimitsRequest(
      String permitStatus, String oicRequestPieces, String oicRequestVolume) {
    return new PermitMutationRequestDto(
        "7000123",
        permitStatus,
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
        null,
        oicRequestPieces,
        oicRequestVolume,
        null,
        null,
        null,
        null,
        null);
  }

  private PermitMutationRequestDto numericPermitMutationRequest(
      String permitVolume,
      String oicPermitVolume,
      String overrideIndicator,
      String overrideFee) {
    return new PermitMutationRequestDto(
        "7000123",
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
        permitVolume,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        oicPermitVolume,
        null,
        null,
        overrideIndicator,
        overrideFee,
        null);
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
}
