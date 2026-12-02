package ca.bc.gov.mof.lexis.service.permit;

import static ca.bc.gov.mof.lexis.util.DateUtils.parseIsoOrLegacyDate;
import static ca.bc.gov.mof.lexis.util.SafeLogFormatter.controlSafe;
import static ca.bc.gov.mof.lexis.util.SafeLogFormatter.exceptionType;
import static ca.bc.gov.mof.lexis.util.SafeLogFormatter.fingerprint;
import static ca.bc.gov.mof.lexis.util.TextUtils.trimToNull;
import static ca.bc.gov.mof.lexis.util.ValueUtils.firstNonNull;
import static ca.bc.gov.mof.lexis.util.ValueUtils.parseDouble;
import static ca.bc.gov.mof.lexis.util.ValueUtils.parseNonNegativeLong;
import static ca.bc.gov.mof.lexis.util.ValueUtils.parsePositiveLong;

import ca.bc.gov.mof.lexis.dto.application.LexisPackageLookupDto;
import ca.bc.gov.mof.lexis.dto.application.ApplicationAccessContextDto;
import ca.bc.gov.mof.lexis.dto.exemption.ExemptionDetailDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitAllScaleFeesRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitApplicationListRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitApplicationTotalsRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitApprovedExemptionVolumeRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitAvailableApplicationItemRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitAvailableApplicationListRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitCountryItemRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitCountryListRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitCorePackageRpcResponseDto;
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
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitPackageScaleFeesRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitPackageVolumeSumRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitPersistenceRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitRpcScaleItemDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitScaleItemRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitScaleFeesRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitScalesForPackageRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitSummaryRpcResponseDto;
import ca.bc.gov.mof.lexis.dto.permit.rpc.PermitTotalFeesRpcResponseDto;
import ca.bc.gov.mof.lexis.repository.exemption.ExemptionDetailsRpcRepository;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.CountryCodeRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.DocumentRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.GbmsInvoiceHistoryRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.ApplicationInfoRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.EndUsePairRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PackageInfoRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PackageDetailsRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.BoicScaleMutationRecord;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.BoicTimberMarkRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitCoreEndUseRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitCorePackageContextRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitPolicyContextRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitCorePackageRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitCoreScaleRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitFeeScaleRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitDocumentContextRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitPackageApplicationRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitScaleDetailRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PackageCandidateRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.PermitMutationRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.ScaleFeeKeyRow;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.ScaleMutationRecord;
import ca.bc.gov.mof.lexis.repository.permit.PermitRpcRepository.ScaleMutationRow;
import ca.bc.gov.mof.lexis.repository.review.ApplicationReviewRepository;
import ca.bc.gov.mof.lexis.service.ScaleDomainValidator;
import ca.bc.gov.mof.lexis.service.ScaleDomainValidator.ScaleValues;
import ca.bc.gov.mof.lexis.service.application.ApplicationDetailsRpcService;
import ca.bc.gov.mof.lexis.service.application.ApplicationNotificationRecipientResolver;
import ca.bc.gov.mof.lexis.service.application.LexisApplicationService;
import ca.bc.gov.mof.lexis.service.client.ClientLookupService;
import ca.bc.gov.mof.lexis.service.exemption.ExemptionService;
import ca.bc.gov.mof.lexis.service.mail.MailRecipientValidator;
import ca.bc.gov.mof.lexis.service.mail.RegionalMailRoute;
import ca.bc.gov.mof.lexis.service.permit.PermitInvoiceOrchestrationService.GbmsInvoiceLine;
import ca.bc.gov.mof.lexis.service.permit.PermitInvoiceOrchestrationService.GbmsInvoiceSnapshot;
import ca.bc.gov.mof.lexis.service.permit.PermitInvoiceOrchestrationService.InternalInvoiceDetail;
import ca.bc.gov.mof.lexis.service.permit.PermitInvoiceOrchestrationService.InternalInvoiceSnapshot;
import ca.bc.gov.mof.lexis.service.permit.ProvincialPermitMutationValidator.ValidationResult;
import ca.bc.gov.mof.lexis.util.LegacyExcolSort;
import ca.bc.gov.mof.lexis.util.LexisBusinessTime;
import ca.bc.gov.mof.lexis.util.TextUtils;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

@Service
@Profile("oracle")
public class OraclePermitDetailsRpcService implements PermitDetailsRpcService {

  private static final Logger LOGGER = LoggerFactory.getLogger(OraclePermitDetailsRpcService.class);

  private static final DateTimeFormatter LEGACY_GBMS_DATE_FORMATTER =
      DateTimeFormatter.ISO_LOCAL_DATE;
  private static final LocalDate FEE_MASK_EFFECTIVE_DATE = LocalDate.of(2024, 6, 27);
  private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
  private static final String EXEMPTION_TYPE_MINISTERIAL = "M";
  private static final String EXEMPTION_TYPE_ORDER_IN_COUNCIL = "O";
  private static final String EXEMPTION_TYPE_BLANKET_OIC = "B";
  private static final String EXPORT_SCALE_METHOD_WEIGHT = "W";
  private static final String EXPORT_PERMIT_STATUS_ACTIVE = "ACT";
  private static final String EXPORT_PERMIT_STATUS_COMPLETE = "COM";
  private static final String EXPORT_PERMIT_STATUS_PAYMENT_PENDING = "PPD";
  private static final String EXPORT_PERMIT_STATUS_EXPIRED = "EXP";
  private static final String EXPORT_PERMIT_STATUS_CANCELLED = "CAN";
  private static final String REGIONAL_OFFICE_NOTIFY_WARNING =
      "Warning: Regional Office must be otherwise notified.";
  private static final String REQUEST_EMAIL_NOT_SENT_MESSAGE =
      "Email was not sent. " + REGIONAL_OFFICE_NOTIFY_WARNING;
  private static final String APPLICATION_ADDITION_LOCKED_MESSAGE =
      "Applications cannot be added to a completed, payment-pending, expired, or cancelled permit.";
  private static final String APPLICATION_REMOVAL_LOCKED_MESSAGE =
      "Applications cannot be removed from a completed, expired, or cancelled permit.";
  private static final String BLANKET_OIC_APPLICATION_ASSOCIATION_MESSAGE =
      "Application associations are not changed this way for Blanket OIC permits.";
  private static final String APPLICATION_STATUS_PERMITTED = "PMT";
  private static final String APPLICATION_STATUS_EXEMPTED = "EXE";
  private static final String EXEMPTION_STATUS_ACTIVE = "ACT";
  private static final String SPECIES_FIR = "FI";
  private static final Set<String> VALID_TIMBER_MARK_STATUSES =
      Set.of("HI", "HA", "HB", "HC", "HN", "HP", "LC", "HX", "ACT");
  private static final long MAX_OIC_REQUEST_PIECES = 9_999_999_999L;
  // THE.EXPORT_PERMIT_DETAIL.OIC_REQUEST_VOLUME is VARCHAR2(9), not a numeric column.
  private static final int MAX_OIC_REQUEST_VOLUME_LENGTH = 9;
  private static final Pattern OIC_REQUEST_VOLUME_PATTERN =
      Pattern.compile("\\d+(?:\\.\\d+)?|\\.\\d+");
  private static final long RCO_REGION_CODE = 1835L;
  private static final Set<Long> GBMS_INTERIOR_ORG_UNITS =
      Set.of(1833L, 1834L, 1903L, 1904L, 1905L, 1906L, 1907L, 1908L);
  private static final Set<Long> GBMS_COASTAL_ORG_UNITS = Set.of(1835L, 1909L, 1910L);
  private static final List<Set<Long>> BLANKET_OIC_REGION_GROUPS =
      List.of(
          Set.of(1909L, 1910L),
          Set.of(1905L, 1906L, 1908L),
          Set.of(1903L, 1904L, 1907L));
  private static final long RSK_REGION_CODE = 1908L;
  private static final long RSC_REGION_CODE = 1909L;
  private static final long RWC_REGION_CODE = 1910L;
  private static final Pattern RSK_NON_Z_GRADE_PATTERN = Pattern.compile("[A-Y]");
  private static final Set<String> DECIDUOUS_SPECIES_CODES =
      Set.of("AL", "AR", "AS", "BI", "CO", "MA");
  private static final Set<String> LOW_CONIFEROUS_GRADE_CODES = Set.of("U", "X", "Y", "Z");

  private final PermitRpcRepository repository;
  private final LexisApplicationService applicationService;
  private final ExemptionService exemptionService;
  private final ExemptionDetailsRpcRepository exemptionDetailsRpcRepository;
  private final ApplicationReviewRepository applicationReviewRepository;
  private final ClientLookupService clientLookupService;
  private final ApplicationNotificationRecipientResolver notificationRecipientResolver;
  private final PermitNotificationEmailService permitEmailService;
  private final ApplicationDetailsRpcService applicationDetailsRpcService;
  private final ProvincialPermitMutationValidator permitMutationValidator;
  private final ObjectProvider<PermitInvoiceOrchestrationService>
      permitInvoiceOrchestrationServiceProvider;

  public OraclePermitDetailsRpcService(
      PermitRpcRepository repository,
      LexisApplicationService applicationService,
      ExemptionService exemptionService,
      ExemptionDetailsRpcRepository exemptionDetailsRpcRepository,
      ApplicationReviewRepository applicationReviewRepository,
      ClientLookupService clientLookupService,
      ApplicationNotificationRecipientResolver notificationRecipientResolver,
      PermitNotificationEmailService permitEmailService,
      ApplicationDetailsRpcService applicationDetailsRpcService,
      ObjectProvider<PermitInvoiceOrchestrationService>
          permitInvoiceOrchestrationServiceProvider) {
    this.repository = repository;
    this.applicationService = applicationService;
    this.exemptionService = exemptionService;
    this.exemptionDetailsRpcRepository = exemptionDetailsRpcRepository;
    this.applicationReviewRepository = applicationReviewRepository;
    this.clientLookupService = clientLookupService;
    this.notificationRecipientResolver = notificationRecipientResolver;
    this.permitEmailService = permitEmailService;
    this.applicationDetailsRpcService = applicationDetailsRpcService;
    this.permitInvoiceOrchestrationServiceProvider =
        permitInvoiceOrchestrationServiceProvider;
    this.permitMutationValidator =
        new ProvincialPermitMutationValidator(repository, clientLookupService);
  }

  @Override
  public PermitRequestEmailDefaults getRequestPermitEmailDefaults(Long permitNumber) {
    return repository
        .findPermitMutationByPermitNumber(permitNumber)
        .map(
            permit ->
                new PermitRequestEmailDefaults(
                    String.join(", ", permitEmailService.requestRecipients(permit.orgUnitNo())),
                    resolveClientLocationEmail(permit.agentNumber(), permit.agentLocationCode())
                        .or(
                            () ->
                                resolveClientLocationEmail(
                                    permit.clientNumber(), permit.clientLocationCode()))
                        .orElse("")))
        .orElseGet(() -> new PermitRequestEmailDefaults("", ""));
  }

  private Optional<String> resolveClientLocationEmail(String clientNumber, String locationCode) {
    String normalizedClientNumber = trimToNull(clientNumber);
    String normalizedLocationCode = trimToNull(locationCode);
    if (normalizedClientNumber == null || normalizedLocationCode == null) {
      return Optional.empty();
    }
    return notificationRecipientResolver.resolveClientLocation(
        normalizedClientNumber, normalizedLocationCode);
  }

  @Override
  @Transactional
  public PermitEmailResult sendRequestPermitEmail(
      Long permitNumber, String copyToAddress, String userId) {
    Optional<PermitMutationRow> permitResult =
        repository.findPermitMutationByPermitNumber(permitNumber);
    if (permitResult.isEmpty()) {
      return new PermitEmailResult(false, "Permit not found.");
    }

    PermitMutationRow permit = permitResult.get();
    if (!isReviewRequestEligible(permit)) {
      return new PermitEmailResult(
          false,
          "The permit is not ready for review. An active permit must have an application, package, and scale detail.");
    }

    String additionalRecipient = trimToNull(copyToAddress);
    if (additionalRecipient != null) {
      additionalRecipient = MailRecipientValidator.normalize(additionalRecipient).orElse(null);
      if (additionalRecipient == null) {
        return new PermitEmailResult(false, "Copy-to email address must contain one valid email address.");
      }
    }
    boolean sent = permitEmailService.sendRequest(permitNumber, permit.orgUnitNo(), additionalRecipient);
    if (!sent) {
      boolean regionalAddressFound =
          !permitEmailService.requestRecipients(permit.orgUnitNo()).isEmpty();
      return new PermitEmailResult(
          false,
          regionalAddressFound
              ? REQUEST_EMAIL_NOT_SENT_MESSAGE
              : "Your email request for Permit Number "
                  + permitNumber
                  + " has NOT been sent to the Regional office for review. Regional Office Email"
                  + " address not found. "
                  + REGIONAL_OFFICE_NOTIFY_WARNING);
    }

    // The request date is returned only when this request stamps the first Blanket OIC request.
    String requestDate = null;
    if (isBlanketOicPermit(permit) && permit.receivedDate() == null) {
      LocalDate firstRequestDate = LexisBusinessTime.today();
      if (!updateFirstBlanketOicRequestDate(permit, firstRequestDate, userId)) {
        markRollbackOnly();
        return new PermitEmailResult(
            false,
            "Permit review request email could not be sent because the first request date could not be recorded.",
            null);
      }
      requestDate = firstRequestDate.toString();
    }

    return new PermitEmailResult(
        true,
        "Your email request for Permit Number "
            + permitNumber
            + " has been sent to the Regional office for review. You will be notified when the"
            + " Permit to Transport Unmanufactured Timber from BC has been issued.",
        requestDate);
  }

  private boolean isReviewRequestEligible(PermitMutationRow permit) {
    if (permit == null
        || permit.permitNumber() == null
        || !EXPORT_PERMIT_STATUS_ACTIVE.equalsIgnoreCase(
            nonNull(trimToNull(permit.permitStatusCode())))) {
      return false;
    }

    boolean blanketOic = isBlanketOicPermit(permit);
    boolean hasApplication =
        blanketOic
            ? isOicApplicationBoundToExemption(
                permit.oicApplicationNumber(), permit.exemptionNumber())
            : !repository
                .findApplicationNumbersByPermitNumberRequired(permit.permitNumber())
                .isEmpty();
    boolean hasPackage =
        blanketOic
            ? !repository.findPackageNumbersByOicPermitNumber(permit.permitNumber()).isEmpty()
            : !repository.findPackageNumbersByPermitNumberRequired(permit.permitNumber()).isEmpty();
    boolean hasScale =
        !repository.findScaleDetailsByPermitNumber(permit.permitNumber()).isEmpty();
    return hasApplication && hasPackage && hasScale;
  }

  private boolean updateFirstBlanketOicRequestDate(
      PermitMutationRow current, LocalDate requestDate, String userId) {
    PermitMutationRow updated =
        new PermitMutationRow(
            current.permitNumber(),
            current.destinationCompanyName(),
            current.transportName(),
            current.estimatedShippingDate(),
            current.otherPortOfExport(),
            requestDate,
            requestDate,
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
            current.overrideFee(),
            current.overrideComment(),
            current.oicApplicationNumber(),
            current.oicRequestPieces(),
            current.oicRequestVolume(),
            current.productTypeCode());
    return repository.updatePermitDetail(updated, trimToNull(userId), null);
  }

  @Override
  public Optional<String> getApprovalPermitEmailDefault(Long permitNumber) {
    return repository
        .findPermitMutationByPermitNumber(permitNumber)
        .flatMap(this::resolvePermitOwnerEmail);
  }

  @Override
  public PermitEmailResult sendApprovalPermitEmail(
      Long permitNumber, String clientEmailAddress) {
    Optional<PermitMutationRow> permit = repository.findPermitMutationByPermitNumber(permitNumber);
    if (permit.isEmpty()) {
      return new PermitEmailResult(false, "Permit not found.");
    }
    String permitStatus = trimToNull(permit.get().permitStatusCode());
    if (!EXPORT_PERMIT_STATUS_COMPLETE.equalsIgnoreCase(permitStatus)) {
      return new PermitEmailResult(
          false, "Permit approval email is only available for completed permits.");
    }
    String requestedRecipient = trimToNull(clientEmailAddress);
    String recipient =
        requestedRecipient == null
            ? resolvePermitOwnerEmail(permit.get()).orElse(null)
            : MailRecipientValidator.normalize(requestedRecipient).orElse(null);
    if (recipient == null) {
      return new PermitEmailResult(
          false,
          requestedRecipient == null
              ? "No valid email address is available for the permit applicant."
              : "Client email address must contain one valid email address.");
    }
    RegionalMailRoute senderRoute;
    try {
      senderRoute =
          RegionalMailRoute.forPermitOrOffer(
              permit.get().orgUnitNo(),
              RegionalMailRoute.isSkeena(permit.get().orgUnitNo())
                  ? repository.findScaleDetailsByPermitNumber(permitNumber).stream()
                      .map(PermitRpcRepository.PermitScaleDetailRow::exportGradeCode)
                      .toList()
                  : List.of());
    } catch (IllegalArgumentException ex) {
      LOGGER.warn(
          "event=lexis_permit_approval_email operation=prepare outcome=not_queued permitRef={} failureType={}",
          fingerprint(permitNumber == null ? null : permitNumber.toString()),
          exceptionType(ex));
      return new PermitEmailResult(false, "Permit approval email could not be sent.");
    }
    boolean sent =
        permitEmailService.sendApproval(
            permitNumber,
            permit.get().permitStatusCode(),
            repository.findPackageNumbersByPermitNumberRequired(permitNumber),
            recipient,
            senderRoute);
    return new PermitEmailResult(
        sent,
        sent ? "Permit approval email sent." : "Permit approval email could not be sent.");
  }

  private Optional<String> resolvePermitOwnerEmail(PermitMutationRow permit) {
    return resolveClientLocationEmail(permit.clientNumber(), permit.clientLocationCode());
  }

  @Override
  public PermitEditContext getEditContext(Long permitNumber) {
    return repository
        .findPermitFeeOverrideByPermitNumber(permitNumber)
        .map(
            permit -> {
              Double overrideFee = permit.overrideFee();
              boolean overrideEnabled = overrideFee != null && overrideFee > 0.0d;
              return new PermitEditContext(
                  overrideEnabled,
                  overrideEnabled
                      ? BigDecimal.valueOf(overrideFee)
                          .setScale(2, RoundingMode.HALF_UP)
                          .toPlainString()
                      : "",
                  nonNull(permit.overrideComment()),
                  permitMutationValidator.isInterior(permit.orgUnitNo(), permitNumber));
            })
        .orElseGet(() -> new PermitEditContext(false, "", "", false));
  }

  @Override
  public PermitSummaryRpcResponseDto getPermitSummary(
      Long permitNumber,
      String countryCode,
      String applicationDate,
      String packageNumber,
      boolean ministryUser) {
    if (permitNumber == null || permitNumber < 1) {
      return new PermitSummaryRpcResponseDto("0.0", 0L, "$0.00", List.of(), "$0.00", "");
    }

    List<PermitScaleDetailRow> allPermitScales = repository.findScaleDetailsByPermitNumber(permitNumber);
    FeeCalculationContext feeContext = buildFeeContext(permitNumber, countryCode, applicationDate);

    String persistedPackageNumber = preservePackageNumber(packageNumber);
    String permitNumberString = permitNumber.toString();
    double totalVolume = 0.0d;
    long totalPieces = 0L;
    BigDecimal totalFees = BigDecimal.ZERO;
    BigDecimal totalFeeForPackage = BigDecimal.ZERO;
    List<PermitRpcScaleItemDto> scaleList = new ArrayList<>();
    for (PermitScaleDetailRow scale : allPermitScales) {
      BigDecimal fee = calculateRoundedFeeForScale(scale, feeContext);
      totalVolume += scale.speciesGradeVolume();
      totalPieces += scale.piecesCount();
      totalFees = totalFees.add(fee);
      if (persistedPackageNumber != null && persistedPackageNumber.equals(scale.packageNumber())) {
        totalFeeForPackage = totalFeeForPackage.add(fee);
        scaleList.add(
            toSummaryScaleItem(
                scale,
                permitNumberString,
                ministryUser,
                fee,
                getAverageMarketValueForScale(scale, feeContext)));
      }
    }

    boolean maskFees =
        shouldMaskFees(
            firstNonNull(countryCode, feeContext.exportCountryCode()),
            firstNonNull(parseDate(applicationDate), feeContext.permitApplicationDate()));
    return new PermitSummaryRpcResponseDto(
        formatVolume(totalVolume),
        totalPieces,
        maskFees ? null : formatCurrency(totalFees),
        scaleList,
        maskFees ? null : formatCurrency(totalFeeForPackage),
        resolveGrowthType(packageNumber, feeContext.exemptionTypeCode()));
  }

  @Override
  public PermitTotalFeesRpcResponseDto getTotalFeesForPermit(
      Long permitNumber,
      String countryCode,
      String applicationDate) {
    if (permitNumber == null || permitNumber < 1) {
      return new PermitTotalFeesRpcResponseDto("$0.00");
    }

    FeeCalculationContext feeContext = buildFeeContext(permitNumber, countryCode, applicationDate);
    BigDecimal totalFees = sumFees(repository.findScaleDetailsByPermitNumber(permitNumber), feeContext);
    if (shouldMaskFees(
        firstNonNull(countryCode, feeContext.exportCountryCode()),
        firstNonNull(parseDate(applicationDate), feeContext.permitApplicationDate()))) {
      return new PermitTotalFeesRpcResponseDto(null);
    }
    return new PermitTotalFeesRpcResponseDto(formatCurrency(totalFees));
  }

  @Override
  public PermitScaleFeesRpcResponseDto getScaleFeesForPackage(
      String packageNumber,
      Long permitNumber,
      boolean ministryUser) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null || permitNumber == null || permitNumber < 1) {
      return new PermitScaleFeesRpcResponseDto("$0.00", List.of(), "");
    }

    String permitNumberString = permitNumber.toString();
    FeeCalculationContext feeContext = buildFeeContext(permitNumber, null, null);

    List<PermitScaleDetailRow> scales =
        repository.findScaleDetailsByPackageNumber(persistedPackageNumber).stream()
            .filter(scale -> permitNumberString.equals(trimToNull(scale.exportPermitDetailNumber())))
            .toList();

    boolean maskScaleFees = shouldMaskScaleFeesForPackageView(feeContext);
    boolean maskTotalFeeForPackage = shouldMaskTotalFeeForPackage(feeContext);
    boolean countryCanada = isCanadaCountryCode(feeContext.exportCountryCode());
    Map<String, String> speciesDescriptionByCode = new HashMap<>();
    List<PermitRpcScaleItemDto> scaleList = new ArrayList<>(scales.size());
    BigDecimal totalFeeForPackage = BigDecimal.ZERO;
    for (PermitScaleDetailRow scale : scales) {
      String species =
          resolveSpeciesDescription(scale.exportSpeciesCode(), speciesDescriptionByCode);
      String grade = nonNull(trimToNull(scale.exportGradeCode()));
      BigDecimal fee = calculateRoundedFeeForScale(scale, feeContext);
      BigDecimal amv = getScaleDisplayAmv(scale, feeContext);
      String ewb = countryCanada ? "" : formatCurrencyNoScale(trimToNull(scale.ewb()));
      String fil = countryCanada ? "" : appendPercent(trimToNull(scale.fil()));
      String mf = countryCanada ? "" : nonNull(scale.mf());

      totalFeeForPackage = totalFeeForPackage.add(fee);
      scaleList.add(
          new PermitRpcScaleItemDto(
              nonNull(scale.timberMark()),
              species,
              grade,
              formatCurrency(amv),
              formatVolume(scale.speciesGradeVolume()),
              ministryUser,
              ewb,
              scale.piecesCount(),
              fil,
              mf,
              maskScaleFees ? null : formatCurrency(fee),
              "",
              nonNull(scale.exportScaleDetailId()),
              nonNull(scale.exportPermitDetailNumber())));
    }

    return new PermitScaleFeesRpcResponseDto(
        maskTotalFeeForPackage ? null : formatCurrency(totalFeeForPackage),
        scaleList,
        resolveGrowthType(packageNumber, feeContext.exemptionTypeCode()));
  }

  @Override
  public PermitAllScaleFeesRpcResponseDto getAllScaleFees(
      Long permitNumber, boolean ministryUser) {
    if (permitNumber == null || permitNumber < 1) {
      return new PermitAllScaleFeesRpcResponseDto(List.of(), "0.0", false);
    }

    List<PermitFeeScaleRow> feeRows = repository.findPermitFeeScaleRows(permitNumber);
    FeeCalculationContext feeContext = buildFeeContext(permitNumber, null, null);
    Map<String, String> speciesDescriptionByCode = new HashMap<>();
    for (PermitFeeScaleRow feeRow : feeRows) {
      PermitScaleDetailRow scale = feeRow.scaleRow();
      if (scale == null) {
        continue;
      }
      if (scale.applicationNumber() != null && scale.applicationNumber() > 0) {
        feeContext.unmanufacturedByApplicationNumber().putIfAbsent(
            scale.applicationNumber(),
            "T".equalsIgnoreCase(trimToNull(feeRow.applicationProductTypeCode())));
      }
      String scaleId = trimToNull(scale.exportScaleDetailId());
      if (scaleId != null) {
        // A present key with a null value records that the bulk lookup found no applicable AMV.
        feeContext.amvByScaleId().put(scaleId, feeRow.averageMarketValue());
      }
      cacheDescription(
          speciesDescriptionByCode, scale.exportSpeciesCode(), feeRow.speciesDescription());
    }

    boolean maskScaleFees = shouldMaskScaleFeesForPackageView(feeContext);
    boolean maskPackageTotals = shouldMaskTotalFeeForPackage(feeContext);
    boolean countryCanada = isCanadaCountryCode(feeContext.exportCountryCode());
    boolean blanketOic =
        EXEMPTION_TYPE_BLANKET_OIC.equalsIgnoreCase(feeContext.exemptionTypeCode());
    Map<String, List<PermitRpcScaleItemDto>> scalesByPackage = new LinkedHashMap<>();
    Map<String, BigDecimal> totalsByPackage = new LinkedHashMap<>();
    Map<String, String> growthTypeByPackage = new LinkedHashMap<>();
    BigDecimal totalVolume = BigDecimal.ZERO;

    // BOIC packages belong to the permit before any scale rows are attached.
    for (PermitCorePackageContextRow packageContext :
        repository.findCorePackageContexts(permitNumber, blanketOic)) {
      PermitCorePackageRow packageRow = packageContext.packageRow();
      ApplicationInfoRow applicationInfo = packageContext.applicationInfo();
      String packageNumber = packageRow.packageNumber();
      scalesByPackage.put(packageNumber, new ArrayList<>());
      // An ordinary permit's fee caption takes the application's age class. A Blanket OIC
      // package carries its own.
      growthTypeByPackage.put(
          packageNumber,
          nonNull(
              blanketOic
                  ? firstNonNull(
                      trimToNull(packageContext.packageGrowthTypeDescription()),
                      trimToNull(packageRow.growthTypeCode()))
                  : firstNonNull(
                      trimToNull(packageContext.applicationGrowthTypeDescription()),
                      applicationInfo == null
                          ? null
                          : trimToNull(applicationInfo.growthTypeCode()))));
    }

    for (PermitFeeScaleRow feeRow : feeRows) {
      PermitScaleDetailRow scale = feeRow.scaleRow();
      String packageNumber = scale == null ? null : preservePackageNumber(scale.packageNumber());
      if (packageNumber == null) {
        continue;
      }

      totalVolume = totalVolume.add(BigDecimal.valueOf(scale.speciesGradeVolume()));
      BigDecimal fee = calculateRoundedFeeForScale(scale, feeContext);
      BigDecimal amv = getScaleDisplayAmv(scale, feeContext);
      String ewb = countryCanada ? "" : formatCurrencyNoScale(trimToNull(scale.ewb()));
      String fil = countryCanada ? "" : appendPercent(trimToNull(scale.fil()));
      String mf = countryCanada ? "" : nonNull(scale.mf());
      scalesByPackage
          .computeIfAbsent(packageNumber, ignored -> new ArrayList<>())
          .add(
              new PermitRpcScaleItemDto(
                  nonNull(scale.timberMark()),
                  resolveSpeciesDescription(
                      scale.exportSpeciesCode(), speciesDescriptionByCode),
                  nonNull(trimToNull(scale.exportGradeCode())),
                  formatCurrency(amv),
                  formatVolume(scale.speciesGradeVolume()),
                  ministryUser,
                  ewb,
                  scale.piecesCount(),
                  fil,
                  mf,
                  maskScaleFees ? null : formatCurrency(fee),
                  "",
                  nonNull(scale.exportScaleDetailId()),
                  nonNull(scale.exportPermitDetailNumber())));
      totalsByPackage.merge(packageNumber, fee, BigDecimal::add);
      growthTypeByPackage.putIfAbsent(
          packageNumber,
          blanketOic
              ? firstNonNull(
                  trimToNull(feeRow.packageGrowthTypeDescription()),
                  nonNull(trimToNull(feeRow.packageGrowthTypeCode())))
              : "");
    }

    List<PermitPackageScaleFeesRpcResponseDto> packages = new ArrayList<>(scalesByPackage.size());
    for (Map.Entry<String, List<PermitRpcScaleItemDto>> entry : scalesByPackage.entrySet()) {
      String packageNumber = entry.getKey();
      packages.add(
          new PermitPackageScaleFeesRpcResponseDto(
              packageNumber,
              maskPackageTotals
                  ? null
                  : formatCurrency(totalsByPackage.getOrDefault(packageNumber, BigDecimal.ZERO)),
              List.copyOf(entry.getValue()),
              nonNull(growthTypeByPackage.get(packageNumber))));
    }
    return new PermitAllScaleFeesRpcResponseDto(
        List.copyOf(packages),
        formatVolume(totalVolume),
        feeContext.fixedExemptionRate() != null);
  }

  @Override
  public PermitScalesForPackageRpcResponseDto getScalesForPackage(String packageNumber) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return new PermitScalesForPackageRpcResponseDto(List.of());
    }

    return new PermitScalesForPackageRpcResponseDto(
        toPermitScaleItems(
            repository.findScaleDetailsByPackageNumber(persistedPackageNumber),
            new PermitCoreLookupContext()));
  }

  @Override
  public PermitPackageVolumeSumRpcResponseDto getPackageVolumeSum(Long permitNumber, String packageNumber) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (permitNumber == null || permitNumber < 1 || persistedPackageNumber == null) {
      return new PermitPackageVolumeSumRpcResponseDto("0.0");
    }

    String permitNumberString = permitNumber.toString();
    double packageVolume =
        repository.findScaleDetailsByPermitNumber(permitNumber).stream()
            .filter(scale -> permitNumberString.equals(trimToNull(scale.exportPermitDetailNumber())))
            .filter(scale -> persistedPackageNumber.equals(preservePackageNumber(scale.packageNumber())))
            .mapToDouble(PermitScaleDetailRow::speciesGradeVolume)
            .sum();

    return new PermitPackageVolumeSumRpcResponseDto(formatVolume(packageVolume));
  }

  @Override
  public PermitPackageInfoRpcResponseDto getPackageInfo(String packageNumber) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return emptyPackageInfo();
    }

    PackageInfoRow packageInfo = repository.findPackageInfoByPackageNumber(persistedPackageNumber).orElse(null);
    return toPermitPackageInfo(packageInfo, new PermitCoreLookupContext());
  }

  @Override
  public PermitPackageDetailsRpcResponseDto getPackageDetails(String packageNumber) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return emptyPackageDetails();
    }

    PackageDetailsRow packageDetails =
        repository.findPackageDetailsByPackageNumberRequired(persistedPackageNumber).orElse(null);
    return toPermitPackageDetails(
        packageDetails,
        repository.findScaleDetailsByPackageNumber(persistedPackageNumber),
        new PermitCoreLookupContext());
  }

  @Override
  public PermitPackageListRpcResponseDto getPackageList(Long permitNumber) {
    List<String> packageList = repository.findPackageNumbersByPermitNumberRequired(permitNumber);
    if (packageList.isEmpty()) {
      return new PermitPackageListRpcResponseDto(List.of("No Packages"));
    }
    return new PermitPackageListRpcResponseDto(packageList);
  }

  @Override
  public PermitPackageListRpcResponseDto getOicPackageList(Long permitNumber) {
    List<String> packageList = repository.findPackageNumbersByOicPermitNumber(permitNumber);
    if (packageList.isEmpty()) {
      return new PermitPackageListRpcResponseDto(List.of("No Packages"));
    }
    return new PermitPackageListRpcResponseDto(packageList);
  }

  @Override
  public boolean packageBelongsToPermit(String packageNumber, Long permitNumber) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null || permitNumber == null || permitNumber < 1) {
      return false;
    }
    return repository.isPackageAssignedToPermitRequired(persistedPackageNumber, permitNumber);
  }

  @Override
  public PermitHasApplicationsRpcResponseDto getPermitHasApplications(Long permitNumber) {
    boolean hasApplications =
        !repository.findPackageNumbersByPermitNumberRequired(permitNumber).isEmpty();
    return new PermitHasApplicationsRpcResponseDto(hasApplications);
  }

  @Override
  public PermitCountryListRpcResponseDto getCountryList() {
    List<PermitCountryItemRpcResponseDto> countries =
        repository.findAllCountryCodesRequired().stream()
            .sorted(
                Comparator.comparingLong((CountryCodeRow row) -> sortGroup(row.groupBy()))
                    .thenComparingLong(CountryCodeRow::orderBy)
                    .thenComparing(row -> nonNull(trimToNull(row.code()))))
            .map(row -> new PermitCountryItemRpcResponseDto(nonNull(row.description()), nonNull(row.code())))
            .toList();
    return new PermitCountryListRpcResponseDto(countries);
  }

  @Override
  public PermitApplicationListRpcResponseDto getApplicationList(
      Long permitNumber, Predicate<Long> applicationAccess) {
    if (permitNumber == null || permitNumber < 1) {
      return new PermitApplicationListRpcResponseDto(List.of());
    }

    List<String> applications =
        repository.findApplicationNumbersByPermitNumberRequired(permitNumber).stream()
            .filter(
                applicationNumber ->
                    applicationNumber != null
                        && applicationNumber > 0
                        && applicationAccess.test(applicationNumber))
            .map(String::valueOf)
            .toList();
    return new PermitApplicationListRpcResponseDto(applications);
  }

  @Override
  public PermitCoreTabsRpcResponseDto getCoreTabs(
      Long permitNumber,
      boolean blanketOic,
      Predicate<ApplicationAccessContextDto> applicationAccess) {
    if (permitNumber == null || permitNumber < 1) {
      return new PermitCoreTabsRpcResponseDto(List.of(), List.of());
    }

    List<PermitCorePackageContextRow> contextRows =
        nonNullList(repository.findCorePackageContexts(permitNumber, blanketOic));
    List<PermitCorePackageRow> packageRows =
        contextRows.stream().map(PermitCorePackageContextRow::packageRow).toList();
    List<String> packageNumbers =
        packageRows.stream()
            .map(PermitCorePackageRow::packageNumber)
            .map(this::preservePackageNumber)
            .filter(java.util.Objects::nonNull)
            .distinct()
            .sorted()
            .toList();
    Map<Long, PermitCorePackageContextRow> applicationContexts = new TreeMap<>();
    for (PermitCorePackageContextRow contextRow : contextRows) {
      Long applicationNumber = contextRow.packageRow().applicationNumber();
      if ((!blanketOic || contextRow.assignedToPermit())
          && applicationNumber != null
          && applicationNumber > 0) {
        applicationContexts.putIfAbsent(applicationNumber, contextRow);
      }
    }
    List<String> applicationList =
        applicationContexts.values().stream()
            .map(this::toApplicationAccessContext)
            .filter(applicationAccess)
            .map(ApplicationAccessContextDto::applicationNumber)
            .map(String::valueOf)
            .toList();
    List<PermitCoreScaleRow> coreScaleRows =
        nonNullList(repository.findCoreScaleRows(packageNumbers, permitNumber, blanketOic));
    PermitCoreLookupContext lookupContext =
        buildCoreLookupContext(
            contextRows,
            coreScaleRows,
            nonNullList(repository.findCoreEndUseRows(
                contextRows.stream()
                    .map(PermitCorePackageContextRow::packageRow)
                    .map(PermitCorePackageRow::applicationNumber)
                    .filter(value -> value != null && value > 0)
                    .distinct()
                    .toList(),
                packageNumbers)));

    Map<String, String> applicationStatuses = new LinkedHashMap<>();
    for (PermitCorePackageContextRow contextRow : applicationContexts.values()) {
      String applicationNumber = String.valueOf(contextRow.packageRow().applicationNumber());
      String statusDescription = trimToNull(contextRow.applicationStatusDescription());
      if (statusDescription != null && applicationList.contains(applicationNumber)) {
        applicationStatuses.put(applicationNumber, statusDescription);
      }
    }

    return new PermitCoreTabsRpcResponseDto(
        applicationList,
        loadCorePackages(permitNumber, blanketOic, packageRows, lookupContext),
        blanketOic
            ? List.of()
            : permitApplicationTotals(permitNumber, applicationList, coreScaleRows),
        applicationStatuses);
  }

  /**
   * Each listed application's pieces and volume on this permit, summed from the scale rows assigned
   * to it. Unassigned rows and rows on other permits don't count.
   */
  private List<PermitApplicationTotalsRpcResponseDto> permitApplicationTotals(
      Long permitNumber, List<String> applicationList, List<PermitCoreScaleRow> coreScaleRows) {
    String permitNumberText = String.valueOf(permitNumber);
    Map<String, Long> piecesByApplication = new HashMap<>();
    Map<String, BigDecimal> volumeByApplication = new HashMap<>();
    for (PermitCoreScaleRow coreScale : coreScaleRows) {
      PermitScaleDetailRow scale = coreScale == null ? null : coreScale.scaleRow();
      if (scale == null
          || scale.applicationNumber() == null
          || !permitNumberText.equals(trimToNull(scale.exportPermitDetailNumber()))) {
        continue;
      }
      String applicationNumber = String.valueOf(scale.applicationNumber());
      piecesByApplication.merge(applicationNumber, scale.piecesCount(), Long::sum);
      volumeByApplication.merge(
          applicationNumber, BigDecimal.valueOf(scale.speciesGradeVolume()), BigDecimal::add);
    }
    return applicationList.stream()
        .map(
            applicationNumber ->
                new PermitApplicationTotalsRpcResponseDto(
                    applicationNumber,
                    piecesByApplication.getOrDefault(applicationNumber, 0L),
                    volumeByApplication
                        .getOrDefault(applicationNumber, BigDecimal.ZERO)
                        .setScale(2, RoundingMode.HALF_UP)
                        .doubleValue()))
        .toList();
  }

  private ApplicationAccessContextDto toApplicationAccessContext(
      PermitCorePackageContextRow contextRow) {
    PermitCorePackageRow packageRow = contextRow.packageRow();
    ApplicationInfoRow applicationInfo = contextRow.applicationInfo();
    return new ApplicationAccessContextDto(
        packageRow.applicationNumber(),
        contextRow.jurisdictionCode(),
        applicationInfo == null ? null : applicationInfo.orgUnitNo(),
        applicationInfo == null ? null : applicationInfo.ownerClientNumber(),
        applicationInfo == null ? null : applicationInfo.agentClientNumber());
  }

  private List<PermitCorePackageRpcResponseDto> loadCorePackages(
      Long permitNumber,
      boolean blanketOic,
      List<PermitCorePackageRow> packageRows,
      PermitCoreLookupContext lookupContext) {
    List<PermitCorePackageRpcResponseDto> packages = new ArrayList<>(packageRows.size());
    for (PermitCorePackageRow packageRow : packageRows) {
      packages.add(buildCorePackage(permitNumber, blanketOic, packageRow, lookupContext));
    }
    return packages;
  }

  private PermitCoreLookupContext buildCoreLookupContext(
      List<PermitCorePackageContextRow> packageContexts,
      List<PermitCoreScaleRow> scaleRows,
      List<PermitCoreEndUseRow> endUseRows) {
    PermitCoreLookupContext context = new PermitCoreLookupContext();
    for (PermitCorePackageContextRow packageContext : packageContexts) {
      PermitCorePackageRow packageRow = packageContext.packageRow();
      Long applicationNumber = packageRow.applicationNumber();
      if (applicationNumber != null && applicationNumber > 0) {
        context.applicationInfoByNumber.putIfAbsent(
            applicationNumber, Optional.ofNullable(packageContext.applicationInfo()));
        context.applicationEndUsesByNumber.computeIfAbsent(
            applicationNumber, ignored -> new ArrayList<>());
        context.candidateExcolCodesByApplication.computeIfAbsent(
            applicationNumber, ignored -> new ArrayList<>());
      }
      String packageNumber = preservePackageNumber(packageRow.packageNumber());
      if (packageNumber != null) {
        context.packageEndUsesByNumber.computeIfAbsent(
            packageNumber, ignored -> new ArrayList<>());
      }
      ApplicationInfoRow applicationInfo = packageContext.applicationInfo();
      if (applicationInfo != null) {
        String exemptionNumber = trimToNull(applicationInfo.exemptionNumber());
        if (exemptionNumber != null) {
          context.exemptionTypeByNumber.putIfAbsent(
              exemptionNumber, nonNull(packageContext.exemptionTypeCode()));
        }
        cacheDescription(
            context.productTypeDescriptionByCode,
            applicationInfo.productTypeCode(),
            packageContext.applicationProductTypeDescription());
        cacheDescription(
            context.growthTypeDescriptionByCode,
            applicationInfo.growthTypeCode(),
            packageContext.applicationGrowthTypeDescription());
      }
      cacheDescription(
          context.productTypeDescriptionByCode,
          packageRow.productTypeCode(),
          packageContext.packageProductTypeDescription());
      cacheDescription(
          context.growthTypeDescriptionByCode,
          packageRow.growthTypeCode(),
          packageContext.packageGrowthTypeDescription());
      cacheDescription(
          context.packageStatusDescriptionByCode,
          packageRow.packageStatusCode(),
          packageContext.packageStatusDescription());
    }

    for (PermitCoreScaleRow coreScale : scaleRows) {
      PermitScaleDetailRow scale = coreScale.scaleRow();
      String packageNumber = scale == null ? null : preservePackageNumber(scale.packageNumber());
      if (packageNumber == null) {
        continue;
      }
      context.scalesByPackage
          .computeIfAbsent(packageNumber, ignored -> new ArrayList<>())
          .add(scale);
      cacheDescription(
          context.speciesDescriptionByCode,
          scale.exportSpeciesCode(),
          coreScale.speciesDescription());
    }
    context.scalesByPackage.replaceAll(
        (packageNumber, rows) -> sortCoreScaleRows(rows));

    for (PermitCoreEndUseRow row : endUseRows) {
      String rowKind = trimToNull(row.rowKind());
      if ("APPLICATION".equalsIgnoreCase(rowKind)
          && row.applicationNumber() != null
          && row.applicationNumber() > 0) {
        addCoreEndUse(context.applicationEndUsesByNumber, row.applicationNumber(), row);
      } else if ("PACKAGE".equalsIgnoreCase(rowKind)) {
        String packageNumber = preservePackageNumber(row.packageNumber());
        if (packageNumber != null) {
          addCoreEndUse(context.packageEndUsesByNumber, packageNumber, row);
        }
      } else if ("CANDIDATE".equalsIgnoreCase(rowKind)
          && row.applicationNumber() != null
          && row.applicationNumber() > 0) {
        String candidate = trimToNull(row.candidateExcolCode());
        if (candidate != null) {
          context.candidateExcolCodesByApplication
              .computeIfAbsent(row.applicationNumber(), ignored -> new ArrayList<>())
              .add(candidate);
        }
      }
    }
    return context;
  }

  private <K> void addCoreEndUse(
      Map<K, List<EndUsePairRow>> endUsesByKey, K key, PermitCoreEndUseRow row) {
    String speciesCode = trimToNull(row.speciesCode());
    String endUseCode = trimToNull(row.endUseCode());
    if (speciesCode != null && endUseCode != null) {
      endUsesByKey
          .computeIfAbsent(key, ignored -> new ArrayList<>())
          .add(new EndUsePairRow(speciesCode, endUseCode));
    }
  }

  private void cacheDescription(
      Map<String, String> descriptions, String code, String description) {
    String normalizedCode = trimToNull(code);
    if (normalizedCode != null) {
      descriptions.putIfAbsent(normalizedCode, firstNonNull(trimToNull(description), normalizedCode));
    }
  }

  private PermitCorePackageRpcResponseDto buildCorePackage(
      Long permitNumber,
      boolean blanketOic,
      PermitCorePackageRow packageRow,
      PermitCoreLookupContext lookupContext) {
    String packageNumber = packageRow.packageNumber();
    List<PermitScaleDetailRow> scaleRows = findCorePackageScaleRows(packageRow, lookupContext);
    PermitPackageInfoRpcResponseDto packageInfo =
        toPermitPackageInfo(toPackageInfoRow(packageRow), lookupContext);
    PermitPackageDetailsRpcResponseDto packageDetails =
        blanketOic
            ? toPermitPackageDetails(toPackageDetailsRow(packageRow), scaleRows, lookupContext)
            : null;
    String permitNumberString = permitNumber.toString();
    List<PermitScaleItemRpcResponseDto> scaleList = toPermitScaleItems(scaleRows, lookupContext);
    if (!blanketOic) {
      scaleList =
          scaleList.stream()
              .filter(
                  scale -> {
                    String scalePermitNumber = trimToNull(scale.permit());
                    return scalePermitNumber == null || permitNumberString.equals(scalePermitNumber);
                  })
              .toList();
    }
    return new PermitCorePackageRpcResponseDto(
        packageNumber, nonNull(packageRow.comments()), packageInfo, packageDetails, scaleList);
  }

  private List<String> getApplicationList(
      List<PermitCorePackageRow> packageRows,
      Long permitNumber,
      Predicate<Long> applicationAccess) {
    if (packageRows.stream()
        .anyMatch(row -> row.applicationNumber() == null || row.applicationNumber() < 1)) {
      throw new DataRetrievalFailureException(
          "An invalid application relationship was returned for permit " + permitNumber + ".");
    }
    return packageRows.stream()
        .map(PermitCorePackageRow::applicationNumber)
        .distinct()
        .sorted()
        .filter(applicationAccess)
        .map(String::valueOf)
        .toList();
  }

  @Override
  public PermitAvailableApplicationListRpcResponseDto getAvailableApplicationList(
      String exemptionNumber,
      String selectedApplicationsCsv,
      Predicate<Long> applicationAccess) {
    String normalizedExemptionNumber = trimToNull(exemptionNumber);
    if (normalizedExemptionNumber == null) {
      return new PermitAvailableApplicationListRpcResponseDto(
          List.of(), "No applications are currently available.");
    }

    Set<String> selectedApplications = parseCsvSet(selectedApplicationsCsv);
    Map<Long, Boolean> applicationAccessByNumber = new HashMap<>();
    Predicate<Long> cachedApplicationAccess =
        applicationNumber ->
            canAccessApplication(applicationNumber, applicationAccess, applicationAccessByNumber);
    // Every accessible application with a package in the exemption is a candidate, whatever its
    // status. Applications already on the permit are left out.
    Map<Long, List<ScaleMutationRow>> unassignedScalesByApplication =
        findUnassignedScalesByApplication(
            normalizedExemptionNumber,
            applicationNumber ->
                !selectedApplications.contains(String.valueOf(applicationNumber))
                    && cachedApplicationAccess.test(applicationNumber));

    List<PermitAvailableApplicationItemRpcResponseDto> applicationItems =
        unassignedScalesByApplication.entrySet().stream()
            .map(this::toAvailableApplicationItem)
            .sorted(Comparator.comparing(PermitAvailableApplicationItemRpcResponseDto::applicationNumber))
            .toList();
    List<String> applicationList =
        applicationItems.stream()
            .filter(item -> !item.disabled())
            .map(PermitAvailableApplicationItemRpcResponseDto::applicationNumber)
            .toList();

    return new PermitAvailableApplicationListRpcResponseDto(
        applicationList,
        applicationList.isEmpty() ? "No applications are currently available." : null,
        applicationItems);
  }

  private PermitAvailableApplicationItemRpcResponseDto toAvailableApplicationItem(
      Map.Entry<Long, List<ScaleMutationRow>> entry) {
    List<ScaleMutationRow> unassignedScales = entry.getValue();
    return new PermitAvailableApplicationItemRpcResponseDto(
        String.valueOf(entry.getKey()),
        false,
        null,
        sumUnassignedPieces(unassignedScales),
        sumUnassignedVolume(unassignedScales));
  }

  private Long sumUnassignedPieces(List<ScaleMutationRow> unassignedScales) {
    if (unassignedScales.isEmpty()
        || unassignedScales.stream().anyMatch(scale -> scale.piecesCount() == null)) {
      return null;
    }
    return unassignedScales.stream().mapToLong(ScaleMutationRow::piecesCount).sum();
  }

  private Double sumUnassignedVolume(List<ScaleMutationRow> unassignedScales) {
    if (unassignedScales.isEmpty()
        || unassignedScales.stream().anyMatch(scale -> scale.speciesGradeVolume() == null)) {
      return null;
    }
    return unassignedScales.stream().mapToDouble(ScaleMutationRow::speciesGradeVolume).sum();
  }

  private boolean canAccessApplication(
      Long applicationNumber,
      Predicate<Long> applicationAccess,
      Map<Long, Boolean> applicationAccessByNumber) {
    return applicationNumber != null
        && applicationNumber > 0
        && applicationAccessByNumber.computeIfAbsent(
            applicationNumber, applicationAccess::test);
  }

  private Map<Long, List<ScaleMutationRow>> findUnassignedScalesByApplication(
      String exemptionNumber, Predicate<Long> applicationAccess) {
    Map<Long, Set<String>> packagesByApplication = new LinkedHashMap<>();
    for (PackageCandidateRow candidate :
        repository.findPackagesByExemptionNumberRequired(exemptionNumber)) {
      Long applicationNumber = candidate.applicationNumber();
      String packageNumber = preservePackageNumber(candidate.packageNumber());
      if (applicationNumber == null || applicationNumber < 1 || packageNumber == null) {
        throw new DataRetrievalFailureException(
            "Oracle returned an invalid package relationship for exemption "
                + exemptionNumber
                + ".");
      }
      packagesByApplication
          .computeIfAbsent(applicationNumber, ignored -> new HashSet<>())
          .add(packageNumber);
    }

    Map<Long, Boolean> applicationAccessByNumber = new HashMap<>();
    Map<Long, List<ScaleMutationRow>> result = new LinkedHashMap<>();
    for (Map.Entry<Long, Set<String>> entry : packagesByApplication.entrySet()) {
      Long applicationNumber = entry.getKey();
      if (!canAccessApplication(
          applicationNumber, applicationAccess, applicationAccessByNumber)) {
        continue;
      }
      List<ScaleMutationRow> scaleRows =
          repository.findScaleMutationDetailsByApplicationNumber(applicationNumber);
      if (scaleRows.stream()
          .anyMatch(
              scale ->
                  scale == null
                      || !applicationNumber.equals(scale.applicationNumber())
                      || (scale.exportPermitDetailNumber() != null
                          && scale.exportPermitDetailNumber() < 1))) {
        throw new DataRetrievalFailureException(
            "Oracle returned an invalid scale relationship for application "
                + applicationNumber
                + ".");
      }
      List<ScaleMutationRow> unassignedScales =
          scaleRows.stream()
              .filter(
                  scale -> entry.getValue().contains(preservePackageNumber(scale.packageNumber())))
              .filter(scale -> scale.exportPermitDetailNumber() == null)
              .toList();
      result.put(applicationNumber, unassignedScales);
    }
    return result;
  }

  @Override
  public PermitApprovedExemptionVolumeRpcResponseDto getApprovedExemptionVolume(
      String exemptionNumber) {
    double approvedVolume =
        exemptionService
            .findByExemptionNumber(exemptionNumber)
            .map(exemption -> exemption.approvedVolume())
            .orElse(0.0d);
    return new PermitApprovedExemptionVolumeRpcResponseDto(approvedVolume);
  }

  @Override
  public PermitExemptionVolumeRemainingRpcResponseDto getExemptionVolumeRemaining(
      String exemptionNumber) {
    double remainingVolume =
        exemptionService
            .findByExemptionNumber(exemptionNumber)
            .map(exemption -> exemption.remainingVolume())
            .orElse(0.0d);
    return new PermitExemptionVolumeRemainingRpcResponseDto(remainingVolume);
  }

  @Override
  public List<PermitGbmsInvoiceHistoryItemRpcResponseDto> getGbmsInvoiceHistory(
      String receiptNumber,
      Long permitNumber,
      boolean readOnlyUser,
      Predicate<Long> permitAccess) {
    // Keeps the requested permit's rows, and receipt-fallback rows from another permit only when
    // that permit is accessible.
    return repository
        .findGbmsInvoiceHistoryForDisplay(receiptNumber, permitNumber, readOnlyUser)
        .stream()
        .filter(
            row ->
                java.util.Objects.equals(permitNumber, row.permitNumber())
                    || permitAccess.test(row.permitNumber()))
        .map(this::toGbmsInvoiceHistoryItem)
        .toList();
  }

  @Override
  public boolean hasFormChanges(PermitMutationRequestDto request) {
    if (request == null) {
      return false;
    }

    Long permitNumber = parsePositiveLong(request.permitNumber());
    if (permitNumber == null) {
      return false;
    }

    Optional<PermitMutationRow> storedPermitOptional =
        repository.findPermitMutationByPermitNumber(permitNumber);
    if (storedPermitOptional.isEmpty()) {
      return false;
    }

    PermitMutationRow storedPermit = storedPermitOptional.get();
    return hasStringChanged(storedPermit.permitStatusCode(), request.permitStatus())
        || hasDateChanged(storedPermit.expiryDate(), parseDate(request.permitExpiryDate()))
        || hasDateChanged(storedPermit.permitIssueDate(), parseDate(request.permitIssueDate()))
        || hasDateChanged(storedPermit.applicationDate(), parseDate(request.permitSubmitDate()))
        || hasLongChanged(
            storedPermit.orgUnitNo(),
            parseLongOrZero(firstNonNull(request.orgUnitNumber(), request.oicRegion())))
        || hasStringChanged(storedPermit.remarks(), request.permitRemarks())
        || hasStringChanged(storedPermit.destinationCompanyName(), request.destinationCompanyName())
        || hasStringChanged(storedPermit.countryCode(), request.destinationCountry())
        || hasStringChanged(storedPermit.transportTypeCode(), request.transportType())
        || hasStringChanged(storedPermit.transportName(), request.transportName())
        || hasDateChanged(
            storedPermit.estimatedShippingDate(), parseDate(request.estimatedShippingDate()))
        || hasStringChanged(storedPermit.portOfExportCode(), request.portOfExport())
        || hasStringChanged(storedPermit.receiptNumber(), request.permitReceiptNo());
  }

  @Override
  @Transactional
  public PermitMutationRpcResponseDto createPermitFromExemption(
      String exemptionNumber, String userId) {
    String normalizedExemptionNumber = trimToNull(exemptionNumber);
    String normalizedUserId = trimToNull(userId);
    List<String> errors = new ArrayList<>();
    if (normalizedExemptionNumber == null) {
      errors.add("A valid exemption number is required.");
    }
    if (normalizedUserId == null) {
      errors.add("A valid user identifier is required.");
    }

    ValidatedExemptionBinding exemption =
        normalizedExemptionNumber == null
            ? null
            : validateExemptionBinding(normalizedExemptionNumber, errors);
    List<Long> applicationNumbers = List.of();
    if (exemption != null) {
      if (!isApplicationBackedExemptionType(exemption.exemptionTypeCode())) {
        errors.add(
            "Only a Ministerial or Order in Council exemption can use the one-step permit creation action.");
      } else {
        applicationNumbers = validatePermitCreationEligibility(exemption, errors);
      }
    }

    ApplicationInfoRow application =
        errors.isEmpty()
            ? resolveApplicationBackedPermitCreationContext(
                exemption, applicationNumbers, errors)
            : null;
    if (!errors.isEmpty()) {
      return failureMutationResponse(List.copyOf(errors), null);
    }

    PermitMutationRow insertRow =
        new PermitMutationRow(
            null,
            null,
            null,
            null,
            null,
            LexisBusinessTime.today(),
            null,
            null,
            null,
            exemption.detail().expiryDate(),
            0.0d,
            0L,
            0L,
            null,
            null,
            normalizedUserId,
            null,
            null,
            EXPORT_SCALE_METHOD_WEIGHT,
            trimToNull(application.ownerClientNumber()),
            trimToNull(application.ownerClientLocationCode()),
            trimToNull(application.agentClientNumber()),
            trimToNull(application.agentClientLocationCode()),
            normalizedExemptionNumber,
            application.orgUnitNo(),
            null,
            EXPORT_PERMIT_STATUS_ACTIVE,
            trimToNull(application.growthTypeCode()),
            null,
            null,
            null,
            null,
            null,
            null,
            trimToNull(application.productTypeCode()));

    Optional<PermitMutationRow> inserted =
        repository.insertPermitDetail(insertRow, normalizedUserId);
    if (inserted.filter(row -> matchesInsertedPermit(row, insertRow)).isEmpty()) {
      markRollbackOnly();
      return failureMutationResponse(List.of("Unable to create permit."), null);
    }

    PermitMutationRow permit = inserted.get();
    // Intentional legacy divergence: MINISTERIAL_PERMIT_EMPTY_CREATION.
    if (!EXEMPTION_TYPE_MINISTERIAL.equalsIgnoreCase(exemption.exemptionTypeCode())) {
      List<ScaleMutationRow> unassignedScales =
          findUnassignedScalesByApplication(normalizedExemptionNumber, ignored -> true).values()
              .stream()
              .flatMap(List::stream)
              .toList();
      BigDecimal addedVolume =
          unassignedScales.stream()
              .map(OraclePermitDetailsRpcService::scaleVolume)
              .reduce(BigDecimal.ZERO, BigDecimal::add);
      Optional<String> balanceError =
          balanceRemainingForAddedScales(permit)
              .flatMap(remaining -> addedScalesBalanceError(remaining, addedVolume));
      if (balanceError.isPresent()) {
        markRollbackOnly();
        return failureMutationResponse(List.of(balanceError.get()), null);
      }
      boolean recalcFeesAfterEveryRow =
          recalcFeesAfterEveryRow(permit.permitNumber(), unassignedScales);
      for (int index = 0; index < unassignedScales.size(); index++) {
        if (!attachScaleToPermit(
            unassignedScales.get(index),
            permit.permitNumber(),
            normalizedUserId,
            recalcFeesAfterEveryRow || index == unassignedScales.size() - 1)) {
          markRollbackOnly();
          return failureMutationResponse(
              List.of("Unable to attach exemption scales to the new permit."), permit.permitNumber());
        }
      }
      if (!unassignedScales.isEmpty()
          && !synchronizePermitClientsWithFirstApplication(
              permit.permitNumber(), normalizedUserId)) {
        markRollbackOnly();
        return failureMutationResponse(
            List.of("Unable to update the permit owner and agent."), permit.permitNumber());
      }
      if (!unassignedScales.isEmpty()
          && !updatePermitTotals(permit.permitNumber(), normalizedUserId)) {
        markRollbackOnly();
        return failureMutationResponse(
            List.of("Unable to recalculate the new permit totals."), permit.permitNumber());
      }
    }

    return new PermitMutationRpcResponseDto(
        true,
        "The permit was created successfully.",
        List.of(),
        List.of(),
        permit.permitNumber(),
        permit.permitStatusCode(),
        permit.receiptNumber(),
        false,
        false,
        null);
  }

  private void validatePermitCreationContext(
      ValidatedExemptionBinding exemption,
      Long expectedApplicationNumber,
      ApplicationInfoRow application,
      List<String> errors) {
    if (!isExpectedPermitCreationApplication(
        exemption, expectedApplicationNumber, application)) {
      errors.add("The permit application context could not be verified.");
      return;
    }

    String ownerClientNumber = trimToNull(application.ownerClientNumber());
    String ownerLocationCode = trimToNull(application.ownerClientLocationCode());
    String agentClientNumber = trimToNull(application.agentClientNumber());
    String agentLocationCode = trimToNull(application.agentClientLocationCode());
    validatePermitCreationClientBinding(exemption, ownerClientNumber, errors);
    if (application.orgUnitNo() == null || application.orgUnitNo() < 1) {
      errors.add("The application region could not be verified.");
    }
    if (ownerClientNumber == null
        || ownerLocationCode == null
        || clientLookupService
            .getClientDataRequired(ownerClientNumber, ownerLocationCode)
            .isEmpty()) {
      errors.add("The application owner and location could not be verified.");
    }
    if ((agentClientNumber == null) != (agentLocationCode == null)
        || (agentClientNumber != null
            && clientLookupService
                .getClientDataRequired(agentClientNumber, agentLocationCode)
                .isEmpty())) {
      errors.add("The application agent and location could not be verified.");
    }
    if (!repository.isPermitStatusCodeValidRequired(EXPORT_PERMIT_STATUS_ACTIVE)) {
      errors.add("The active permit status code could not be verified.");
    }
    if (!repository.isScaleMethodCodeValidRequired(EXPORT_SCALE_METHOD_WEIGHT)) {
      errors.add("The weight scale method code could not be verified.");
    }
    String growthTypeCode = trimToNull(application.growthTypeCode());
    if (growthTypeCode != null
        && repository.findGrowthTypeDescription(growthTypeCode).isEmpty()) {
      errors.add("The application growth type could not be verified.");
    }
    String productTypeCode = trimToNull(application.productTypeCode());
    if (productTypeCode != null
        && repository.findProductTypeDescription(productTypeCode).isEmpty()) {
      errors.add("The application product type could not be verified.");
    }
  }

  private ApplicationInfoRow resolveApplicationBackedPermitCreationContext(
      ValidatedExemptionBinding exemption,
      List<Long> applicationNumbers,
      List<String> errors) {
    if (exemption == null
        || applicationNumbers == null
        || applicationNumbers.isEmpty()
        || errors == null) {
      return null;
    }

    List<ApplicationInfoRow> applicationContexts = new ArrayList<>();
    for (Long applicationNumber : applicationNumbers) {
      ApplicationInfoRow context =
          repository.findApplicationInfoByNumber(applicationNumber).orElse(null);
      if (!isExpectedPermitCreationApplication(exemption, applicationNumber, context)) {
        errors.add("The permit application context could not be verified.");
        return null;
      }
      applicationContexts.add(context);
    }

    // The permit takes its owner, agent, region, age class and product type from the application
    // with the lowest number; the other linked applications are not compared with it.
    ApplicationInfoRow primaryApplication =
        applicationContexts.stream()
            .min(Comparator.comparing(ApplicationInfoRow::applicationNumber))
            .orElseThrow();
    validatePermitCreationContext(
        exemption,
        primaryApplication.applicationNumber(),
        primaryApplication,
        errors);
    return errors.isEmpty() ? primaryApplication : null;
  }

  private boolean isExpectedPermitCreationApplication(
      ValidatedExemptionBinding exemption,
      Long expectedApplicationNumber,
      ApplicationInfoRow application) {
    return exemption != null
        && application != null
        && java.util.Objects.equals(expectedApplicationNumber, application.applicationNumber())
        && sameIgnoreCase(
            exemption.detail().exemptionNumber(), application.exemptionNumber());
  }

  private void validatePermitCreationClientBinding(
      ValidatedExemptionBinding exemption, String ownerClientNumber, List<String> errors) {
    if (!EXEMPTION_TYPE_MINISTERIAL.equalsIgnoreCase(exemption.exemptionTypeCode())) {
      return;
    }

    String exemptionOwner = trimToNull(exemption.detail().ownerClientNumber());
    if (!java.util.Objects.equals(ownerClientNumber, exemptionOwner)) {
      errors.add("The permit owner does not match the selected exemption.");
    }
  }

  @Override
  @Transactional
  public PermitMutationRpcResponseDto addPermit(PermitMutationRequestDto request, String userId) {
    if (request == null) {
      return failureMutationResponse(List.of("Permit details are required."), null);
    }
    String normalizedUserId = trimToNull(userId);
    List<String> errors = new ArrayList<>();
    if (normalizedUserId == null) {
      errors.add("A valid user identifier is required.");
    }
    errors.addAll(validateSubmittedPermitDates(request));

    String exemptionNumber = trimToNull(request.exemptionNumber());
    if (exemptionNumber == null) {
      errors.add("A valid exemption number is required.");
    }

    ValidatedExemptionBinding exemptionBinding =
        exemptionNumber == null ? null : validateExemptionBinding(exemptionNumber, errors);
    List<Long> applicationNumbers = List.of();
    if (exemptionBinding != null) {
      applicationNumbers = validatePermitCreationEligibility(exemptionBinding, errors);
    }
    boolean blanketOic = exemptionBinding != null && exemptionBinding.blanketOic();
    ApplicationInfoRow application =
        exemptionBinding != null
                && isApplicationBackedExemptionType(exemptionBinding.exemptionTypeCode())
                && errors.isEmpty()
            ? resolveApplicationBackedPermitCreationContext(
                exemptionBinding, applicationNumbers, errors)
            : null;

    Long submittedOrgUnitNumber =
        parsePositiveLong(
            blanketOic
                ? firstNonNull(request.oicRegion(), request.orgUnitNumber())
                : request.orgUnitNumber());
    Long orgUnitNumber =
        application == null
            ? submittedOrgUnitNumber
            : application.orgUnitNo();
    if (orgUnitNumber == null) {
      errors.add("A valid region is required.");
    } else if (blanketOic) {
      validateBlanketOicRegion(
          exemptionBinding.detail().exemptionNumber(), orgUnitNumber, errors);
    }

    String permitStatus =
        normalizeCode(
            firstNonNull(trimToNull(request.permitStatus()), EXPORT_PERMIT_STATUS_ACTIVE));
    if (!EXPORT_PERMIT_STATUS_ACTIVE.equalsIgnoreCase(permitStatus)) {
      errors.add("A new permit must have active status.");
    }
    LocalDate submitDate = parseDate(request.permitSubmitDate());
    LocalDate issueDate = parseDate(request.permitIssueDate());
    LocalDate expiryDate = parseDate(request.permitExpiryDate());
    LocalDate receivedDate = blanketOic ? parseDate(request.permitRequestDate()) : submitDate;
    LocalDate estimatedShippingDate = parseDate(request.estimatedShippingDate());
    Double submittedPermitVolume = parseDouble(request.permitTotalVolume());
    Double permitVolume = firstNonNull(submittedPermitVolume, 0.0d);
    Long numberOfPieces = firstNonNull(parsePositiveLong(request.permitNumberOfPieces()), 0L);
    Long oicRequestPieces = parseNonNegativeLong(request.oicPermitTotalPieces());
    Double oicRequestVolume = parseDouble(request.oicPermitTotalVolume());
    String submittedOicApplicationNumber = trimToNull(request.oicApplicationNumber());
    Long oicApplicationNumber = null;
    if (submittedOicApplicationNumber != null) {
      errors.add(
          "The OIC application relationship is assigned when the first Blanket OIC package is created.");
    }
    if (isInvalidSubmittedDouble(request.permitTotalVolume(), submittedPermitVolume)) {
      errors.add("A valid permit volume is required.");
    }
    if (blanketOic
        && isInvalidSubmittedDouble(request.oicPermitTotalVolume(), oicRequestVolume)) {
      errors.add("A valid permit request volume is required.");
    }
    validateSubmittedOicRequestLimits(request, blanketOic, errors);
    validateRequiredBlanketOicRequestLimitsOnCreate(request, blanketOic, errors);

    // A new Blanket OIC permit has no package yet, so its age class and product type stay blank
    // until it is saved with one.
    String growthTypeCode =
        blanketOic
            ? null
            : firstNonNull(
                trimToNull(request.packageAgeClass()), trimToNull(request.permitGrowthType()));
    String productTypeCode = blanketOic ? null : trimToNull(request.packageProductType());

    String clientNumber = trimToNull(request.ownerClientNumber());
    String clientLocationCode = trimToNull(request.ownerClientLocation());
    String agentNumber = trimToNull(request.agentClientNumber());
    String agentLocationCode = trimToNull(request.agentClientLocation());

    if (exemptionBinding != null) {
      validateClientBinding(exemptionBinding, clientNumber, errors);
    }

    if (application != null) {
      clientNumber = trimToNull(application.ownerClientNumber());
      clientLocationCode = trimToNull(application.ownerClientLocationCode());
      agentNumber = trimToNull(application.agentClientNumber());
      agentLocationCode = trimToNull(application.agentClientLocationCode());
      productTypeCode = trimToNull(application.productTypeCode());
      growthTypeCode = trimToNull(application.growthTypeCode());
    }

    if (!blanketOic && exemptionNumber != null) {
      Optional<LocalDate> exemptionExpiryDate =
          repository.findExemptionExpiryDate(exemptionNumber);
      if (exemptionExpiryDate.isPresent()) {
        expiryDate = exemptionExpiryDate.get();
      }
    }

    if (permitStatus == null) {
      errors.add("A valid permit status is required.");
    }
    if (!blanketOic && issueDate == null && trimToNull(request.permitIssueDate()) == null) {
      errors.add("A valid permit issue date is required.");
    }
    if (submitDate == null && trimToNull(request.permitSubmitDate()) == null) {
      errors.add("A valid permit submit date is required.");
    }
    if (!errors.isEmpty()) {
      return failureMutationResponse(errors, null);
    }

    Double overrideFee = parseDouble(request.overrideFee());
    String overrideComment = trimToNull(request.overrideComment());
    String overrideIndicator = trimToNull(request.overrideInd());
    if (isInvalidSubmittedDouble(request.overrideFee(), overrideFee)) {
      return failureMutationResponse(List.of("Override fee must be greater than zero."), null);
    }
    if ("true".equalsIgnoreCase(overrideIndicator)
        && (overrideFee == null || overrideFee <= 0.0d)) {
      return failureMutationResponse(
          List.of("Override fee must be greater than zero."), null);
    }
    if ("false".equalsIgnoreCase(overrideIndicator)) {
      overrideFee = null;
      overrideComment = null;
    }

    PermitMutationRow insertRow =
        new PermitMutationRow(
            null,
            trimToNull(request.destinationCompanyName()),
            trimToNull(request.transportName()),
            estimatedShippingDate,
            trimToNull(request.otherPortOfExport()),
            submitDate,
            receivedDate,
            issueDate,
            trimToNull(request.permitReceiptNo()),
            expiryDate,
            permitVolume,
            numberOfPieces,
            0L,
            null,
            trimToNull(request.permitRemarks()),
            normalizedUserId,
            null,
            trimToNull(request.transportType()),
            EXPORT_SCALE_METHOD_WEIGHT,
            clientNumber,
            clientLocationCode,
            agentNumber,
            agentLocationCode,
            exemptionNumber,
            orgUnitNumber,
            trimToNull(request.portOfExport()),
            permitStatus,
            growthTypeCode,
            trimToNull(request.destinationCountry()),
            overrideFee,
            overrideComment,
            oicApplicationNumber,
            oicRequestPieces,
            oicRequestVolume,
            productTypeCode);

    ValidationResult validation =
        permitMutationValidator.validate(insertRow, exemptionBinding.detail());
    if (!validation.valid()) {
      return validationFailureResponse(validation, null);
    }
    insertRow = validation.permit();

    Optional<PermitMutationRow> inserted = repository.insertPermitDetail(insertRow, normalizedUserId);
    PermitMutationRow expectedInsert = insertRow;
    if (inserted.filter(row -> matchesInsertedPermit(row, expectedInsert)).isEmpty()) {
      markRollbackOnly();
      return failureMutationResponse(List.of("Unable to save permit."), null);
    }

    PermitMutationRow permit = inserted.get();
    return new PermitMutationRpcResponseDto(
        true,
        "The permit was saved successfully.",
        List.of(),
        validation.warnings(),
        permit.permitNumber(),
        permit.permitStatusCode(),
        permit.receiptNumber(),
        false,
        false,
        null);
  }

  @Override
  @Transactional
  public PermitMutationRpcResponseDto updatePermit(PermitMutationRequestDto request, String userId) {
    return updatePermit(request, userId, false);
  }

  @Override
  @Transactional
  public PermitMutationRpcResponseDto updatePermitWithAgentChange(
      PermitMutationRequestDto request, String userId) {
    return updatePermit(request, userId, true);
  }

  private PermitMutationRpcResponseDto updatePermit(
      PermitMutationRequestDto request, String userId, boolean agentChangeAllowed) {
    if (request == null) {
      return failureMutationResponse(List.of("Permit details are required."), null);
    }
    String normalizedUserId = trimToNull(userId);
    Long permitNumber = parsePositiveLong(request.permitNumber());
    if (normalizedUserId == null) {
      return failureMutationResponse(List.of("A valid user identifier is required."), permitNumber);
    }
    if (permitNumber == null) {
      return failureMutationResponse(List.of("A valid permit number is required."), null);
    }

    Optional<PermitMutationRow> existing = repository.findPermitMutationByPermitNumber(permitNumber);
    if (existing.isEmpty()) {
      return failureMutationResponse(List.of("Permit not found."), permitNumber);
    }

    PermitMutationRow current = existing.get();
    if (EXPORT_PERMIT_STATUS_EXPIRED.equalsIgnoreCase(current.permitStatusCode())) {
      return failureMutationResponse(
          List.of("Expired permits are read-only."), permitNumber);
    }
    // A cancelled permit stays cancelled; only its shipping details and documents can change.
    if (EXPORT_PERMIT_STATUS_CANCELLED.equalsIgnoreCase(current.permitStatusCode())) {
      return failureMutationResponse(
          List.of("Cancelled permits are read-only."), permitNumber);
    }
    List<String> dateErrors = validateSubmittedPermitDates(request);
    if (!dateErrors.isEmpty()) {
      return failureMutationResponse(dateErrors, permitNumber);
    }
    String currentExemptionNumber = trimToNull(current.exemptionNumber());
    if (currentExemptionNumber == null) {
      return failureMutationResponse(
          List.of("A valid exemption number is required."), permitNumber);
    }
    boolean exemptionWasSubmitted = request.exemptionNumber() != null;
    String requestedExemptionNumber = trimToNull(request.exemptionNumber());
    if (exemptionWasSubmitted && requestedExemptionNumber == null) {
      return failureMutationResponse(
          List.of("A valid exemption number is required."), permitNumber);
    }
    if (requestedExemptionNumber != null
        && !requestedExemptionNumber.equalsIgnoreCase(currentExemptionNumber)) {
      return failureMutationResponse(
          List.of("The permit exemption cannot be changed through ordinary permit edit."),
          permitNumber);
    }
    String targetExemptionNumber = currentExemptionNumber;

    String submittedOicApplicationNumber = trimToNull(request.oicApplicationNumber());
    Long requestedOicApplicationNumber = parsePositiveLong(submittedOicApplicationNumber);
    List<String> exemptionErrors = new ArrayList<>();
    if (submittedOicApplicationNumber != null && requestedOicApplicationNumber == null) {
      exemptionErrors.add("A valid OIC application number is required.");
    } else if (submittedOicApplicationNumber != null
        && !java.util.Objects.equals(
            requestedOicApplicationNumber, current.oicApplicationNumber())) {
      exemptionErrors.add(
          "The OIC application relationship cannot be changed through permit update.");
    }
    ValidatedExemptionBinding targetExemption =
        validateExemptionBinding(targetExemptionNumber, exemptionErrors);
    if (!exemptionErrors.isEmpty()) {
      return failureMutationResponse(exemptionErrors, permitNumber);
    }
    boolean targetBlanketOic = targetExemption != null && targetExemption.blanketOic();
    String targetPermitStatusCode =
        normalizeCode(mergeSubmittedText(request.permitStatus(), current.permitStatusCode()));
    Optional<PermitClientBinding> targetClientsResult =
        resolvePermitUpdateClientBinding(
            targetExemption, request, current, targetPermitStatusCode, agentChangeAllowed);
    if (targetClientsResult.isEmpty()) {
      return failureMutationResponse(
          List.of("The first linked package application could not be loaded."), permitNumber);
    }
    PermitClientBinding targetClients = targetClientsResult.get();
    String targetOwnerClientNumber = targetClients.ownerClientNumber();
    String targetOwnerClientLocation = targetClients.ownerClientLocation();
    String targetAgentClientNumber = targetClients.agentClientNumber();
    String targetAgentClientLocation = targetClients.agentClientLocation();

    Double submittedOicRequestVolume = parseDouble(request.oicPermitTotalVolume());
    List<String> numericErrors = new ArrayList<>();
    if (targetBlanketOic
        && isInvalidSubmittedDouble(
            request.oicPermitTotalVolume(), submittedOicRequestVolume)) {
      numericErrors.add("A valid permit request volume is required.");
    }
    if (targetBlanketOic) {
      // An invoiced permit saved without request totals may keep them blank.
      boolean invoiced = isInvoicedPermitStatus(current.permitStatusCode());
      validateExplicitBlanketOicRequestLimitClears(
          request,
          !invoiced || current.oicRequestPieces() != null,
          !invoiced || current.oicRequestVolume() != null,
          numericErrors);
    }
    validateSubmittedOicRequestLimits(request, targetBlanketOic, numericErrors);
    if (!numericErrors.isEmpty()) {
      return failureMutationResponse(numericErrors, permitNumber);
    }

    boolean allowActiveDraftDateClear =
        EXPORT_PERMIT_STATUS_ACTIVE.equalsIgnoreCase(current.permitStatusCode())
            && EXPORT_PERMIT_STATUS_ACTIVE.equals(targetPermitStatusCode);
    Long targetOrgUnitNumber =
        firstNonNull(
            parsePositiveLong(firstNonNull(request.orgUnitNumber(), request.oicRegion())),
            current.orgUnitNo());
    if (targetBlanketOic
        && current.oicApplicationNumber() == null
        && !java.util.Objects.equals(current.orgUnitNo(), targetOrgUnitNumber)) {
      validateBlanketOicRegion(
          targetExemption.detail().exemptionNumber(), targetOrgUnitNumber, exemptionErrors);
      if (!exemptionErrors.isEmpty()) {
        return failureMutationResponse(exemptionErrors, permitNumber);
      }
    }

    Double overrideFee = parseDouble(request.overrideFee());
    String overrideComment = trimToNull(request.overrideComment());
    String overrideIndicator = trimToNull(request.overrideInd());
    if (isInvalidSubmittedDouble(request.overrideFee(), overrideFee)) {
      return failureMutationResponse(
          List.of("Override fee must be greater than zero."), permitNumber);
    }
    if ("true".equalsIgnoreCase(overrideIndicator)
        && (overrideFee == null || overrideFee <= 0.0d)) {
      return failureMutationResponse(
          List.of("Override fee must be greater than zero."), permitNumber);
    }
    if ("false".equalsIgnoreCase(overrideIndicator)) {
      overrideFee = null;
      overrideComment = null;
    } else if ("true".equalsIgnoreCase(overrideIndicator)) {
      overrideComment =
          mergeSubmittedText(request.overrideComment(), current.overrideComment());
    } else {
      // INTENTIONAL_LEGACY_DIVERGENCE(PERMIT_OVERRIDE_COMMENT_KEPT)
      overrideFee = firstNonNull(overrideFee, enabledOverrideFee(current.overrideFee()));
      overrideComment =
          mergeSubmittedText(request.overrideComment(), current.overrideComment());
    }

    LocalDate targetSubmitDate =
        firstNonNull(parseDate(request.permitSubmitDate()), current.applicationDate());
    LocalDate targetReceivedDate =
        targetBlanketOic ? current.receivedDate() : targetSubmitDate;
    List<PermitScaleDetailRow> linkedScales =
        repository.findScaleDetailsByPermitNumber(permitNumber);
    // An invoiced permit keeps the volume and pieces it was invoiced with. Any other permit takes
    // them from its linked scales.
    boolean invoicedPermit = isInvoicedPermitStatus(current.permitStatusCode());
    Double targetPermitVolume =
        invoicedPermit
            ? current.permitVolume()
            : Double.valueOf(
                linkedScales.stream().mapToDouble(PermitScaleDetailRow::speciesGradeVolume).sum());
    Long targetPermitPieces =
        invoicedPermit
            ? current.numberOfPieces()
            : Long.valueOf(
                linkedScales.stream().mapToLong(PermitScaleDetailRow::piecesCount).sum());
    String targetGrowthTypeCode =
        mergeSubmittedText(
            firstNonNull(request.packageAgeClass(), request.permitGrowthType()),
            current.growthTypeCode());
    String targetProductTypeCode =
        mergeSubmittedText(request.packageProductType(), current.productTypeCode());
    // An invoiced permit keeps the classification it was invoiced with.
    if (targetBlanketOic && !isInvoicedPermitStatus(current.permitStatusCode())) {
      PackageClassification packageClassification =
          blanketOicPackageClassification(permitNumber);
      targetGrowthTypeCode = packageClassification.growthTypeCode();
      targetProductTypeCode = packageClassification.productTypeCode();
    }

    PermitMutationRow updated =
        new PermitMutationRow(
            permitNumber,
            mergeSubmittedText(
                request.destinationCompanyName(), current.destinationCompanyName()),
            mergeSubmittedText(request.transportName(), current.transportName()),
            mergeSubmittedDate(
                request.estimatedShippingDate(), current.estimatedShippingDate()),
            mergeSubmittedText(request.otherPortOfExport(), current.otherPortOfExport()),
            targetSubmitDate,
            targetReceivedDate,
            mergeSubmittedDate(
                request.permitIssueDate(), current.permitIssueDate(), allowActiveDraftDateClear),
            mergeSubmittedText(request.permitReceiptNo(), current.receiptNumber()),
            mergeSubmittedDate(
                request.permitExpiryDate(), current.expiryDate(), allowActiveDraftDateClear),
            targetPermitVolume,
            targetPermitPieces,
            firstNonNull(current.feeInLieuVolume(), 0L),
            current.federalPermitNumber(),
            mergeSubmittedText(request.permitRemarks(), current.remarks()),
            current.entryUserId(),
            current.entryTimestamp(),
            mergeSubmittedText(request.transportType(), current.transportTypeCode()),
            EXPORT_SCALE_METHOD_WEIGHT,
            targetOwnerClientNumber,
            targetOwnerClientLocation,
            targetAgentClientNumber,
            targetAgentClientLocation,
            targetExemptionNumber,
            targetOrgUnitNumber,
            mergeSubmittedText(request.portOfExport(), current.portOfExportCode()),
            normalizeCode(
                mergeSubmittedText(request.permitStatus(), current.permitStatusCode())),
            targetGrowthTypeCode,
            mergeSubmittedText(request.destinationCountry(), current.countryCode()),
            overrideFee,
            overrideComment,
            current.oicApplicationNumber(),
            firstNonNull(
                parseNonNegativeLong(request.oicPermitTotalPieces()), current.oicRequestPieces()),
            firstNonNull(submittedOicRequestVolume, current.oicRequestVolume()),
            targetProductTypeCode);

    List<String> oicBindingErrors = new ArrayList<>();
    validateOicApplicationBinding(
        targetExemption, current.oicApplicationNumber(), true, oicBindingErrors);
    if (!oicBindingErrors.isEmpty()) {
      return failureMutationResponse(oicBindingErrors, permitNumber);
    }

    if (!java.util.Objects.equals(current.applicationDate(), updated.applicationDate())
        && !EXPORT_PERMIT_STATUS_ACTIVE.equalsIgnoreCase(current.permitStatusCode())) {
      return failureMutationResponse(
          List.of("The permit submit date can only be changed while the permit is active and uninvoiced."),
          permitNumber);
    }

    PermitMutationRow submittedPermit = updated;
    String submittedPermitStatusCode = normalizeCode(submittedPermit.permitStatusCode());
    ValidationResult validation =
        permitMutationValidator.validate(submittedPermit, current, targetExemption.detail());
    if (!validation.valid()) {
      return validationFailureResponse(validation, permitNumber);
    }
    updated = validation.permit();
    if (!java.util.Objects.equals(current.orgUnitNo(), updated.orgUnitNo())
        && !targetOrganizationMatchesLinkedApplications(updated)) {
      return failureMutationResponse(
          List.of("The permit organization must match every linked application."),
          permitNumber);
    }
    if (isInvoicedPermitStatus(current.permitStatusCode())
        && hasFeeOverrideDelta(current, updated)) {
      return failureMutationResponse(
          List.of("Fee overrides cannot be changed after permit invoicing."), permitNumber);
    }
    if (isInvoicedPermitStatus(current.permitStatusCode())
        && hasInvoiceMaterialDelta(current, updated, !targetBlanketOic)) {
      return failureMutationResponse(
          List.of(
              "Invoice-related permit details cannot be changed after permit invoicing. Restore their saved values, or save the permit as Active first."),
          permitNumber);
    }
    if (EXPORT_PERMIT_STATUS_PAYMENT_PENDING.equals(submittedPermitStatusCode)
        && !EXPORT_PERMIT_STATUS_PAYMENT_PENDING.equalsIgnoreCase(
            current.permitStatusCode())) {
      return failureMutationResponse(
          List.of(
              "Payment pending is assigned automatically when an interior permit is completed without a receipt."),
          permitNumber);
    }
    if (isEnteringInvoiceStatus(
            current.permitStatusCode(), updated.permitStatusCode())
        && hasInvoicePolicyContextDelta(current, updated)) {
      return failureMutationResponse(
          List.of(
              "Invoice policy and billing fields must be saved while the permit is active before it can be completed."),
          permitNumber);
    }

    PermitInvoiceOrchestrationService invoiceOrchestrationService = null;
    if (requiresInvoiceOrchestration(current.permitStatusCode(), updated.permitStatusCode())) {
      invoiceOrchestrationService =
          permitInvoiceOrchestrationServiceProvider == null
              ? null
              : permitInvoiceOrchestrationServiceProvider.getIfAvailable();
      if (invoiceOrchestrationService == null
          || (isEnteringInvoiceStatus(current.permitStatusCode(), updated.permitStatusCode())
              && !supportsInvoiceDestination(
                  invoiceOrchestrationService, updated.countryCode()))) {
        return failureMutationResponse(
            List.of(
                "Invoice processing is unavailable for this destination; the permit was not changed."),
            permitNumber);
      }
    }

    boolean saved =
        repository.updatePermitDetail(updated, normalizedUserId, FEE_MASK_EFFECTIVE_DATE);
    if (!saved) {
      return failureMutationResponse(List.of("Unable to update permit."), permitNumber);
    }
    if (!synchronizePermitTransitionState(current, updated, normalizedUserId)) {
      markRollbackOnly();
      return failureMutationResponse(
          List.of("Unable to synchronize linked application or package data."), permitNumber);
    }
    if (!updateLinkedApplicationStatusesForPermitTransition(
        permitNumber,
        current.permitStatusCode(),
        updated.permitStatusCode(),
        normalizedUserId)) {
      markRollbackOnly();
      return failureMutationResponse(
          List.of("Unable to update linked application statuses."), permitNumber);
    }
    if (invoiceOrchestrationService != null) {
      PermitInvoiceOrchestrationService.TransitionResult invoiceResult =
          orchestrateInvoiceTransition(
              invoiceOrchestrationService,
              current,
              updated,
              normalizedUserId);
      if (!invoiceResult.success()) {
        markRollbackOnly();
        String message = trimToNull(invoiceResult.message());
        return failureMutationResponse(
            List.of(
                message == null
                    ? "Unable to coordinate the permit invoice status change."
                    : message),
            permitNumber);
      }
    }
    return new PermitMutationRpcResponseDto(
        true,
        "The permit was updated successfully.",
        List.of(),
        validation.warnings(),
        permitNumber,
        updated.permitStatusCode(),
        updated.receiptNumber(),
        false,
        false,
        null,
        updated.permitVolume(),
        updated.numberOfPieces());
  }

  @Override
  public PermitMutationRpcResponseDto updateShipping(PermitMutationRequestDto request, String userId) {
    return updateShipping(request, userId, false);
  }

  @Override
  public PermitMutationRpcResponseDto updateShipping(
      PermitMutationRequestDto request, String userId, boolean ministryUser) {
    String normalizedUserId = trimToNull(userId);
    Long permitNumber = parsePositiveLong(request.permitNumber());
    if (normalizedUserId == null) {
      return failureMutationResponse(List.of("A valid user identifier is required."), permitNumber);
    }
    if (permitNumber == null) {
      return failureMutationResponse(List.of("A valid permit number is required."), null);
    }

    Optional<PermitMutationRow> existing = repository.findPermitMutationByPermitNumber(permitNumber);
    if (existing.isEmpty()) {
      return failureMutationResponse(List.of("Permit not found."), permitNumber);
    }

    String rawShippingDate = trimToNull(request.estimatedShippingDate());
    LocalDate parsedShippingDate = parseDate(rawShippingDate);
    if (rawShippingDate != null && parsedShippingDate == null) {
      return failureMutationResponse(List.of("Invalid date format."), permitNumber);
    }

    PermitMutationRow current = existing.get();
    if (EXPORT_PERMIT_STATUS_EXPIRED.equalsIgnoreCase(current.permitStatusCode())) {
      return failureMutationResponse(
          List.of("Expired permits are read-only."), permitNumber);
    }
    List<String> exemptionErrors = new ArrayList<>();
    // A shipping save keeps the saved owner, so the owner is not checked against the exemption.
    ValidatedExemptionBinding exemption =
        validateExemptionBinding(current.exemptionNumber(), exemptionErrors);
    if (!exemptionErrors.isEmpty()) {
      return failureMutationResponse(exemptionErrors, permitNumber);
    }
    PermitMutationRow updated =
        new PermitMutationRow(
            permitNumber,
            mergeSubmittedText(
                request.destinationCompanyName(), current.destinationCompanyName()),
            mergeSubmittedText(request.transportName(), current.transportName()),
            request.estimatedShippingDate() == null
                ? current.estimatedShippingDate()
                : parsedShippingDate,
            mergeSubmittedText(request.otherPortOfExport(), current.otherPortOfExport()),
            current.applicationDate(),
            current.receivedDate(),
            current.permitIssueDate(),
            current.receiptNumber(),
            current.expiryDate(),
            current.permitVolume(),
            current.numberOfPieces(),
            firstNonNull(current.feeInLieuVolume(), 0L),
            current.federalPermitNumber(),
            current.remarks(),
            current.entryUserId(),
            current.entryTimestamp(),
            mergeSubmittedText(request.transportType(), current.transportTypeCode()),
            firstNonNull(trimToNull(current.scaleMethodCode()), EXPORT_SCALE_METHOD_WEIGHT),
            current.clientNumber(),
            current.clientLocationCode(),
            current.agentNumber(),
            current.agentLocationCode(),
            current.exemptionNumber(),
            current.orgUnitNo(),
            mergeSubmittedText(request.portOfExport(), current.portOfExportCode()),
            current.permitStatusCode(),
            current.growthTypeCode(),
            mergeSubmittedText(request.destinationCountry(), current.countryCode()),
            enabledOverrideFee(current.overrideFee()),
            current.overrideComment(),
            current.oicApplicationNumber(),
            current.oicRequestPieces(),
            current.oicRequestVolume(),
            current.productTypeCode());

    if (EXPORT_PERMIT_STATUS_CANCELLED.equalsIgnoreCase(current.permitStatusCode())
        && hasStringChanged(current.portOfExportCode(), updated.portOfExportCode())) {
      return failureMutationResponse(
          List.of("Customs port of export cannot be changed on a cancelled permit."),
          permitNumber);
    }

    ValidationResult validation =
        permitMutationValidator.validate(updated, current, exemption.detail());
    if (!validation.valid()) {
      return validationFailureResponse(validation, permitNumber);
    }
    updated = validation.permit();
    // Validation moves an Interior Complete permit with a blank receipt to Payment pending. That
    // change is saved through the permit details once Payment pending is confirmed, so a shipping
    // save that would make it is refused.
    if (!sameIgnoreCase(current.permitStatusCode(), updated.permitStatusCode())) {
      return failureMutationResponse(
          List.of(ProvincialPermitMutationValidator.PAYMENT_PENDING_SHIPPING_MESSAGE),
          permitNumber);
    }

    // A country change refreshes the stored fee-in-lieu values on an active or payment-pending
    // permit, and on a completed permit when ministry staff save it. Every other shipping save
    // leaves them alone.
    String currentStatus = normalizeCode(current.permitStatusCode());
    boolean refreshesFees =
        EXPORT_PERMIT_STATUS_ACTIVE.equals(currentStatus)
            || EXPORT_PERMIT_STATUS_PAYMENT_PENDING.equals(currentStatus)
            || (ministryUser && EXPORT_PERMIT_STATUS_COMPLETE.equals(currentStatus));
    LocalDate feeMaskEffectiveDate =
        refreshesFees && !sameIgnoreCase(current.countryCode(), updated.countryCode())
            ? FEE_MASK_EFFECTIVE_DATE
            : null;
    boolean saved = repository.updatePermitDetail(updated, normalizedUserId, feeMaskEffectiveDate);
    if (!saved) {
      return failureMutationResponse(List.of("Unable to save permit."), permitNumber);
    }

    return new PermitMutationRpcResponseDto(
        true,
        "The permit was saved successfully.",
        List.of(),
        validation.warnings(),
        permitNumber,
        updated.permitStatusCode(),
        updated.receiptNumber(),
        false,
        false,
        null);
  }

  @Override
  public String getExemptionNumberForPermitMutation(Long permitNumber) {
    PermitMutationRow permit = requiredPermitMutationRow(permitNumber);
    String exemptionNumber = trimToNull(permit.exemptionNumber());
    if (exemptionNumber == null) {
      throw new DataRetrievalFailureException(
          "Permit " + permitNumber + " has no authoritative exemption relationship.");
    }
    return exemptionNumber;
  }

  @Override
  public PermitDetailsRpcService.PermitMutationClientScope getClientScopeForPermitMutation(
      Long permitNumber) {
    PermitMutationRow permit = requiredPermitMutationRow(permitNumber);
    return new PermitDetailsRpcService.PermitMutationClientScope(
        trimToNull(permit.clientNumber()), trimToNull(permit.agentNumber()));
  }

  @Override
  public List<Long> getApplicationNumbersForPermitMutation(Long permitNumber) {
    java.util.SortedSet<Long> applicationNumbers =
        new java.util.TreeSet<>(
            repository.findApplicationNumbersByPermitNumberRequired(permitNumber));
    PermitMutationRow permit = requiredPermitMutationRow(permitNumber);
    Long oicApplicationNumber = permit.oicApplicationNumber();
    if (oicApplicationNumber != null) {
      if (!isOicApplicationBoundToExemption(
          oicApplicationNumber, permit.exemptionNumber())) {
        throw new DataRetrievalFailureException(
            "Permit " + permitNumber + " has an invalid OIC application relationship.");
      }
      applicationNumbers.add(oicApplicationNumber);
    }
    return List.copyOf(applicationNumbers);
  }

  @Override
  public boolean isHiddenApplicationForPermitMutation(Long permitNumber, Long applicationNumber) {
    if (applicationNumber == null || applicationNumber < 1) {
      return false;
    }
    return repository
        .findPermitMutationByPermitNumber(permitNumber)
        .filter(
            permit ->
                applicationNumber.equals(permit.oicApplicationNumber())
                    && isBlanketOicPermit(permit)
                    && trimToNull(permit.exemptionNumber()) != null)
        .flatMap(
            permit ->
                repository
                    .findApplicationInfoByNumber(applicationNumber)
                    .filter(
                        application ->
                            applicationNumber.equals(application.applicationNumber())
                                && "Y".equals(trimToNull(application.oicIndicator()))
                                && sameIgnoreCase(
                                    permit.exemptionNumber(), application.exemptionNumber())))
        .isPresent();
  }

  @Override
  public List<Long> getApplicationNumbersForExemptionMutation(String exemptionNumber) {
    String normalizedExemptionNumber = trimToNull(exemptionNumber);
    if (normalizedExemptionNumber == null) {
      throw new DataRetrievalFailureException(
          "A valid exemption relationship is required for permit mutation.");
    }
    return List.copyOf(
        new java.util.TreeSet<>(
            repository.findApplicationNumbersByExemptionNumberRequired(
                normalizedExemptionNumber)));
  }

  @Override
  public boolean isBlanketOicExemption(String exemptionNumber) {
    String normalizedExemptionNumber = trimToNull(exemptionNumber);
    if (normalizedExemptionNumber == null) {
      throw new DataRetrievalFailureException(
          "A valid exemption relationship is required for permit mutation.");
    }
    return repository
        .findExemptionTypeCode(normalizedExemptionNumber)
        .filter(EXEMPTION_TYPE_BLANKET_OIC::equalsIgnoreCase)
        .isPresent();
  }

  private PermitMutationRow requiredPermitMutationRow(Long permitNumber) {
    if (permitNumber == null || permitNumber < 1) {
      throw new DataRetrievalFailureException(
          "A valid permit number is required for aggregate mutation.");
    }
    return repository
        .findPermitMutationByPermitNumber(permitNumber)
        .orElseThrow(
            () ->
                new DataRetrievalFailureException(
                    "Permit " + permitNumber + " could not be loaded for mutation."));
  }

  @Override
  public Optional<Long> getApplicationNumberForScaleMutation(String scaleDetailId) {
    return repository
        .findScaleMutationById(trimToNull(scaleDetailId))
        .map(ScaleMutationRow::applicationNumber)
        .filter(applicationNumber -> applicationNumber != null && applicationNumber > 0);
  }

  @Override
  @Transactional
  public PermitPersistenceRpcResponseDto updateScaleAttachment(
      String scaleDetailId, Long permitNumber, boolean attachInd, String userId) {
    String normalizedUserId = trimToNull(userId);
    String normalizedScaleDetailId = trimToNull(scaleDetailId);
    if (normalizedUserId == null) {
      return failurePersistenceResponse(List.of("A valid user identifier is required."), permitNumber);
    }
    if (permitNumber == null || permitNumber < 1) {
      return failurePersistenceResponse(List.of("A valid permit number is required."), permitNumber);
    }
    if (normalizedScaleDetailId == null) {
      return failurePersistenceResponse(List.of("A valid scale detail id is required."), permitNumber);
    }

    PermitPersistenceRpcResponseDto result =
        updateScaleSelection(
            permitNumber,
            attachInd ? List.of(normalizedScaleDetailId) : List.of(),
            attachInd ? List.of() : List.of(normalizedScaleDetailId),
            normalizedUserId);
    if (!result.success()) {
      return result;
    }
    return new PermitPersistenceRpcResponseDto(
        true,
        attachInd ? "Scale detail was added to the permit." : "Scale detail was removed from the permit.",
        List.of(),
        List.of(),
        permitNumber);
  }

  @Override
  @Transactional
  public PermitPersistenceRpcResponseDto updateScaleSelection(
      Long permitNumber, List<String> includedScaleIds, List<String> excludedScaleIds, String userId) {
    if (includedScaleIds == null
        || excludedScaleIds == null
        || (includedScaleIds.isEmpty() && excludedScaleIds.isEmpty())
        || java.util.stream.Stream.concat(includedScaleIds.stream(), excludedScaleIds.stream())
            .anyMatch(id -> id == null || id.isBlank())) {
      return failurePersistenceResponse(
          List.of("Select at least one valid scale change."), permitNumber);
    }
    List<String> included = includedScaleIds.stream().map(String::trim).distinct().toList();
    List<String> excluded = excludedScaleIds.stream().map(String::trim).distinct().toList();
    if (included.stream().anyMatch(excluded::contains)) {
      return failurePersistenceResponse(
          List.of("A scale cannot be included and excluded in the same change."), permitNumber);
    }
    String normalizedUserId = trimToNull(userId);
    if (normalizedUserId == null) {
      return failurePersistenceResponse(List.of("A valid user identifier is required."), permitNumber);
    }
    if (permitNumber == null || permitNumber < 1) {
      return failurePersistenceResponse(List.of("A valid permit number is required."), permitNumber);
    }
    PermitPersistenceRpcResponseDto result =
        persistScaleSelection(permitNumber, included, excluded, normalizedUserId);
    if (!result.success()) {
      markRollbackOnly();
    }
    return result;
  }

  private PermitPersistenceRpcResponseDto persistScaleSelection(
      Long permitNumber, List<String> included, List<String> excluded, String userId) {
    Optional<PermitMutationRow> permit = repository.findPermitMutationByPermitNumber(permitNumber);
    if (permit.isEmpty()) {
      return failurePersistenceResponse(List.of("Permit not found."), permitNumber);
    }
    boolean blanketOic = isBlanketOicPermit(permit.get());
    if (blanketOic
        && !isOicApplicationBoundToExemption(
            permit.get().oicApplicationNumber(), permit.get().exemptionNumber())) {
      return failurePersistenceResponse(
          List.of("The hidden OIC application does not belong to this permit's exemption."),
          permitNumber);
    }
    if (isScaleAttachmentLockedStatus(permit.get().permitStatusCode())) {
      return failurePersistenceResponse(
          List.of(
              "Scale rows cannot be changed for a completed, expired, or cancelled permit."),
          permitNumber);
    }

    // Read before any removal below so a replacement row keeps its application on the permit.
    Set<Long> linkedApplicationNumbers =
        !blanketOic
                && !included.isEmpty()
                && isApplicationAdditionLockedStatus(permit.get().permitStatusCode())
            ? new HashSet<>(repository.findApplicationNumbersByPermitNumberRequired(permitNumber))
            : null;
    Set<PackageCandidateRow> eligiblePackages = null;
    Optional<BigDecimal> balanceRemaining =
        included.isEmpty() || blanketOic
            ? Optional.empty()
            : balanceRemainingForAddedScales(permit.get());
    BigDecimal addedVolume = BigDecimal.ZERO;
    List<ScaleMutationRow> includedScales = new ArrayList<>(included.size());
    for (boolean attach : List.of(false, true)) {
      for (String scaleId : attach ? included : excluded) {
        Optional<ScaleMutationRow> existing = repository.findScaleMutationById(scaleId);
        if (existing.isEmpty()) {
          return failurePersistenceResponse(List.of("Scale detail not found."), permitNumber);
        }

        ScaleMutationRow scale = existing.get();
        Long applicationNumber = scale.applicationNumber();
        if (applicationNumber == null || applicationNumber < 1) {
          return failurePersistenceResponse(
              List.of("Scale detail application could not be verified."), permitNumber);
        }

        Long currentPermitNumber = scale.exportPermitDetailNumber();
        if (attach) {
          if (currentPermitNumber != null && !permitNumber.equals(currentPermitNumber)) {
            return failurePersistenceResponse(
                List.of("Scale detail is already assigned to another permit."), permitNumber);
          }
          String packageNumber = preservePackageNumber(scale.packageNumber());
          if (packageNumber == null) {
            return failurePersistenceResponse(
                List.of("Scale detail is not eligible for this permit."), permitNumber);
          }
          // Load once on the first inclusion; removal-only saves need no eligibility lookup.
          if (eligiblePackages == null) {
            eligiblePackages = findEligibleScalePackages(permit.get(), blanketOic);
          }
          if (!eligiblePackages.contains(new PackageCandidateRow(applicationNumber, packageNumber))) {
            return failurePersistenceResponse(
                List.of("Scale detail is not eligible for this permit."), permitNumber);
          }
          if (linkedApplicationNumbers != null
              && !linkedApplicationNumbers.contains(applicationNumber)) {
            return failurePersistenceResponse(
                List.of(APPLICATION_ADDITION_LOCKED_MESSAGE), permitNumber);
          }
          if (currentPermitNumber == null) {
            addedVolume = addedVolume.add(scaleVolume(scale));
          }
        } else {
          if (currentPermitNumber == null || !permitNumber.equals(currentPermitNumber)) {
            return failurePersistenceResponse(
                List.of("Scale detail is not assigned to this permit."), permitNumber);
          }
          addedVolume = addedVolume.subtract(scaleVolume(scale));
        }

        if (attach) {
          includedScales.add(scale);
        } else if (!updateScalePermitAssignment(scale, null, userId)) {
          return failurePersistenceResponse(List.of("Unable to update scale detail."), permitNumber);
        }
      }
    }

    BigDecimal netAddedVolume = addedVolume;
    Optional<String> balanceError =
        balanceRemaining.flatMap(remaining -> addedScalesBalanceError(remaining, netAddedVolume));
    if (balanceError.isPresent()) {
      return failurePersistenceResponse(List.of(balanceError.get()), permitNumber);
    }

    // Written after the removals above, once every included row is known.
    boolean recalcFeesAfterEveryRow = recalcFeesAfterEveryRow(permitNumber, includedScales);
    for (int index = 0; index < includedScales.size(); index++) {
      if (!attachScaleToPermit(
          includedScales.get(index),
          permitNumber,
          userId,
          recalcFeesAfterEveryRow || index == includedScales.size() - 1)) {
        return failurePersistenceResponse(List.of("Unable to update scale detail."), permitNumber);
      }
    }

    if (!updatePermitTotals(permitNumber, userId)) {
      return failurePersistenceResponse(
          List.of("Unable to recalculate permit totals."), permitNumber);
    }
    return new PermitPersistenceRpcResponseDto(
        true, "Scale selection was saved.", List.of(), List.of(), permitNumber);
  }

  @Override
  @Transactional
  public PermitPersistenceRpcResponseDto addApplicationsToPermit(
      Long permitNumber, String selectedApplicationsCsv, String userId) {
    String normalizedUserId = trimToNull(userId);
    List<Long> applicationNumbers =
        parseCsvSet(selectedApplicationsCsv).stream()
            .map(ca.bc.gov.mof.lexis.util.ValueUtils::parsePositiveLong)
            .filter(java.util.Objects::nonNull)
            .toList();

    List<String> validationErrors =
        validateApplicationAssociationRequest(permitNumber, normalizedUserId, applicationNumbers);
    if (!validationErrors.isEmpty()) {
      return failurePersistenceResponse(validationErrors, permitNumber);
    }

    PermitMutationRow permit =
        repository
            .findPermitMutationByPermitNumber(permitNumber)
            .orElseThrow(
                () ->
                    new DataRetrievalFailureException(
                        "Permit " + permitNumber + " was unavailable after validation."));
    // An application with no unassigned scale rows has nothing to attach and is left as it is.
    List<ApplicationScalePlan> attachmentPlans =
        unassignedScalePlans(
            applicationNumbers,
            findUnassignedScalesByApplication(permit.exemptionNumber(), ignored -> true));
    BigDecimal addedVolume = planVolume(attachmentPlans);
    Optional<String> balanceError =
        balanceRemainingForAddedScales(permit)
            .flatMap(remaining -> addedScalesBalanceError(remaining, addedVolume));
    if (balanceError.isPresent()) {
      return failurePersistenceResponse(List.of(balanceError.get()), permitNumber);
    }

    Optional<PermitPersistenceRpcResponseDto> attachFailure =
        attachApplicationScales(permitNumber, attachmentPlans, normalizedUserId);
    if (attachFailure.isPresent()) {
      return attachFailure.get();
    }
    Optional<PermitPersistenceRpcResponseDto> refreshFailure =
        refreshPermitAfterApplicationChange(permitNumber, normalizedUserId);
    if (refreshFailure.isPresent()) {
      return refreshFailure.get();
    }
    int attachedScaleCount = planScaleCount(attachmentPlans);
    return new PermitPersistenceRpcResponseDto(
        true,
        attachedScaleCount == 0
            ? "The selected applications have no unassigned scale rows to add to the permit."
            : attachedScaleCount == 1
                ? "Application scale row was added to the permit."
                : "Application scale rows were added to the permit.",
        List.of(),
        List.of(),
        permitNumber);
  }

  @Override
  @Transactional
  public PermitPersistenceRpcResponseDto removeApplicationFromPermit(
      Long permitNumber, Long applicationNumber, String userId) {
    String normalizedUserId = trimToNull(userId);
    if (normalizedUserId == null) {
      return failurePersistenceResponse(List.of("A valid user identifier is required."), permitNumber);
    }
    if (permitNumber == null || permitNumber < 1) {
      return failurePersistenceResponse(List.of("A valid permit number is required."), permitNumber);
    }
    if (applicationNumber == null || applicationNumber < 1) {
      return failurePersistenceResponse(List.of("A valid application number is required."), permitNumber);
    }

    Optional<PermitMutationRow> existing = repository.findPermitMutationByPermitNumber(permitNumber);
    if (existing.isEmpty()) {
      return failurePersistenceResponse(List.of("Permit not found."), permitNumber);
    }
    PermitMutationRow permit = existing.get();
    if (isBlanketOicPermit(permit)) {
      return failurePersistenceResponse(
          List.of(BLANKET_OIC_APPLICATION_ASSOCIATION_MESSAGE), permitNumber);
    }
    if (isScaleAttachmentLockedStatus(permit.permitStatusCode())) {
      return failurePersistenceResponse(
          List.of(APPLICATION_REMOVAL_LOCKED_MESSAGE), permitNumber);
    }

    ApplicationScalePlan detachmentPlan = permitScalePlan(permitNumber, applicationNumber);
    Optional<PermitPersistenceRpcResponseDto> detachFailure =
        detachApplicationScales(permitNumber, List.of(detachmentPlan), normalizedUserId);
    if (detachFailure.isPresent()) {
      return detachFailure.get();
    }
    Optional<PermitPersistenceRpcResponseDto> refreshFailure =
        refreshPermitAfterApplicationChange(permitNumber, normalizedUserId);
    if (refreshFailure.isPresent()) {
      return refreshFailure.get();
    }
    return new PermitPersistenceRpcResponseDto(
        true,
        detachmentPlan.scales().size() == 1
            ? "Application scale row was removed from the permit."
            : "Application scale rows were removed from the permit.",
        List.of(),
        List.of(),
        permitNumber);
  }

  /**
   * Adds and removes a permit's applications in one transaction.
   * Every check runs before the first write, so a refusal changes nothing. Removed applications
   * detach first and keep their status; added applications then attach their unassigned scale rows
   * and become Permitted. The scale volume added, less the volume removed, must fit the
   * exemption's balance remaining.
   */
  @Override
  @Transactional
  public PermitPersistenceRpcResponseDto updatePermitApplications(
      Long permitNumber,
      String addedApplicationsCsv,
      String removedApplicationsCsv,
      String userId) {
    String normalizedUserId = trimToNull(userId);
    if (normalizedUserId == null) {
      return failurePersistenceResponse(List.of("A valid user identifier is required."), permitNumber);
    }
    if (permitNumber == null || permitNumber < 1) {
      return failurePersistenceResponse(List.of("A valid permit number is required."), permitNumber);
    }
    List<Long> addedApplications = parsePositiveApplicationNumbers(addedApplicationsCsv);
    List<Long> removedApplications = parsePositiveApplicationNumbers(removedApplicationsCsv);
    if (addedApplications.isEmpty() && removedApplications.isEmpty()) {
      return failurePersistenceResponse(
          List.of("Select at least one application to add or remove."), permitNumber);
    }
    if (addedApplications.stream().anyMatch(removedApplications::contains)) {
      return failurePersistenceResponse(
          List.of("An application can't be added and removed in the same save."), permitNumber);
    }

    Optional<PermitMutationRow> existing = repository.findPermitMutationByPermitNumber(permitNumber);
    if (existing.isEmpty()) {
      return failurePersistenceResponse(List.of("Permit not found."), permitNumber);
    }
    PermitMutationRow permit = existing.get();
    if (isBlanketOicPermit(permit)) {
      return failurePersistenceResponse(
          List.of(BLANKET_OIC_APPLICATION_ASSOCIATION_MESSAGE), permitNumber);
    }
    if (!removedApplications.isEmpty()
        && isScaleAttachmentLockedStatus(permit.permitStatusCode())) {
      return failurePersistenceResponse(
          List.of(APPLICATION_REMOVAL_LOCKED_MESSAGE), permitNumber);
    }
    if (!addedApplications.isEmpty()) {
      List<String> validationErrors =
          validateApplicationAssociationRequest(
              permitNumber, normalizedUserId, addedApplications);
      if (!validationErrors.isEmpty()) {
        return failurePersistenceResponse(validationErrors, permitNumber);
      }
    }

    List<ApplicationScalePlan> attachmentPlans =
        addedApplications.isEmpty()
            ? List.of()
            : unassignedScalePlans(
                addedApplications,
                findUnassignedScalesByApplication(
                    permit.exemptionNumber(), addedApplications::contains));
    List<ApplicationScalePlan> detachmentPlans =
        removedApplications.stream()
            .map(applicationNumber -> permitScalePlan(permitNumber, applicationNumber))
            .toList();
    if (!attachmentPlans.isEmpty()) {
      BigDecimal netAddedVolume =
          planVolume(attachmentPlans).subtract(planVolume(detachmentPlans));
      Optional<String> balanceError =
          balanceRemainingForAddedScales(permit)
              .flatMap(remaining -> addedScalesBalanceError(remaining, netAddedVolume));
      if (balanceError.isPresent()) {
        return failurePersistenceResponse(List.of(balanceError.get()), permitNumber);
      }
    }

    Optional<PermitPersistenceRpcResponseDto> detachFailure =
        detachApplicationScales(permitNumber, detachmentPlans, normalizedUserId);
    if (detachFailure.isPresent()) {
      return detachFailure.get();
    }
    Optional<PermitPersistenceRpcResponseDto> attachFailure =
        attachApplicationScales(permitNumber, attachmentPlans, normalizedUserId);
    if (attachFailure.isPresent()) {
      return attachFailure.get();
    }
    // Nothing to attach or detach leaves the permit as it is.
    if (planScaleCount(attachmentPlans) + planScaleCount(detachmentPlans) > 0) {
      Optional<PermitPersistenceRpcResponseDto> refreshFailure =
          refreshPermitAfterApplicationChange(permitNumber, normalizedUserId);
      if (refreshFailure.isPresent()) {
        return refreshFailure.get();
      }
    }
    List<String> warnings =
        attachmentPlans.stream()
            .filter(plan -> plan.scales().isEmpty())
            .map(
                plan ->
                    "Application "
                        + plan.applicationNumber()
                        + " has no unassigned scale rows, so it was not added to the permit.")
            .toList();
    return new PermitPersistenceRpcResponseDto(
        true, "Application changes were saved.", List.of(), warnings, permitNumber);
  }

  private List<Long> parsePositiveApplicationNumbers(String csv) {
    return parseCsvSet(csv).stream()
        .map(ca.bc.gov.mof.lexis.util.ValueUtils::parsePositiveLong)
        .filter(java.util.Objects::nonNull)
        .distinct()
        .sorted()
        .toList();
  }

  /** Each application's unassigned scale rows in the exemption, the rows adding it attaches. */
  private List<ApplicationScalePlan> unassignedScalePlans(
      List<Long> applicationNumbers,
      Map<Long, List<ScaleMutationRow>> unassignedScalesByApplication) {
    List<ApplicationScalePlan> plans = new ArrayList<>(applicationNumbers.size());
    for (Long applicationNumber : applicationNumbers) {
      plans.add(
          new ApplicationScalePlan(
              applicationNumber,
              unassignedScalesByApplication.getOrDefault(applicationNumber, List.of())));
    }
    return plans;
  }

  /** The application's scale rows on this permit, the rows removing it detaches. */
  private ApplicationScalePlan permitScalePlan(Long permitNumber, Long applicationNumber) {
    return new ApplicationScalePlan(
        applicationNumber,
        repository.findScaleMutationDetailsByApplicationNumber(applicationNumber).stream()
            .filter(scale -> permitNumber.equals(scale.exportPermitDetailNumber()))
            .toList());
  }

  private static BigDecimal planVolume(List<ApplicationScalePlan> plans) {
    return plans.stream()
        .flatMap(plan -> plan.scales().stream())
        .map(OraclePermitDetailsRpcService::scaleVolume)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  private static int planScaleCount(List<ApplicationScalePlan> plans) {
    return plans.stream().mapToInt(plan -> plan.scales().size()).sum();
  }

  /**
   * Attaches each plan's scale rows to the permit and sets an application that gained a row to
   * Permitted, whatever status it had. A failed write marks the transaction for rollback.
   */
  private Optional<PermitPersistenceRpcResponseDto> attachApplicationScales(
      Long permitNumber, List<ApplicationScalePlan> plans, String userId) {
    List<ScaleMutationRow> attachingScales =
        plans.stream().flatMap(plan -> plan.scales().stream()).toList();
    boolean recalcFeesAfterEveryRow = recalcFeesAfterEveryRow(permitNumber, attachingScales);
    int scalesLeftToAttach = attachingScales.size();
    for (ApplicationScalePlan plan : plans) {
      for (ScaleMutationRow scale : plan.scales()) {
        scalesLeftToAttach--;
        if (!attachScaleToPermit(
            scale, permitNumber, userId, recalcFeesAfterEveryRow || scalesLeftToAttach == 0)) {
          markRollbackOnly();
          return Optional.of(
              failurePersistenceResponse(
                  List.of(
                      "Unable to add application " + plan.applicationNumber() + " to the permit."),
                  permitNumber));
        }
      }

      if (!plan.scales().isEmpty() && !markApplicationPermitted(plan.applicationNumber(), userId)) {
        markRollbackOnly();
        return Optional.of(
            failurePersistenceResponse(
                List.of("Unable to reconcile application " + plan.applicationNumber() + " status."),
                permitNumber));
      }
    }
    return Optional.empty();
  }

  /**
   * Detaches each plan's scale rows from the permit. The applications keep their status. A failed
   * write marks the transaction for rollback.
   */
  private Optional<PermitPersistenceRpcResponseDto> detachApplicationScales(
      Long permitNumber, List<ApplicationScalePlan> plans, String userId) {
    for (ApplicationScalePlan plan : plans) {
      for (ScaleMutationRow scale : plan.scales()) {
        if (!updateScalePermitAssignment(scale, null, userId)) {
          markRollbackOnly();
          return Optional.of(
              failurePersistenceResponse(
                  List.of(
                      "Unable to remove application "
                          + plan.applicationNumber()
                          + " from the permit."),
                  permitNumber));
        }
      }
    }
    return Optional.empty();
  }

  /**
   * After the permit's applications change, its owner and agent follow its first application and
   * its totals are recalculated from its scale rows. A failed write marks the transaction for
   * rollback.
   */
  private Optional<PermitPersistenceRpcResponseDto> refreshPermitAfterApplicationChange(
      Long permitNumber, String userId) {
    if (!synchronizePermitClientsWithFirstApplication(permitNumber, userId)) {
      markRollbackOnly();
      return Optional.of(
          failurePersistenceResponse(
              List.of("Unable to update the permit owner and agent."), permitNumber));
    }
    if (!updatePermitTotals(permitNumber, userId)) {
      markRollbackOnly();
      return Optional.of(
          failurePersistenceResponse(
              List.of("Unable to recalculate permit totals."), permitNumber));
    }
    return Optional.empty();
  }

  private boolean transitionApplicationStatus(
      Long applicationNumber,
      String requiredStatus,
      String targetStatus,
      String updateUserId) {
    ApplicationReviewRepository.ApplicationStatusTransitionRow transition =
        applicationReviewRepository.updateStatusWithRemarkFromAllowedSources(
            applicationNumber,
            targetStatus,
            null,
            updateUserId,
            List.of(requiredStatus));
    return transition.applicationFound()
        && transition.transitionAllowed()
        && transition.updated();
  }

  // Adding an application to a permit sets it to Permitted whatever status it had.
  private boolean markApplicationPermitted(Long applicationNumber, String updateUserId) {
    String currentStatus =
        repository
            .findApplicationStatusCodeByNumber(applicationNumber)
            .map(this::normalizeCode)
            .filter(status -> !status.isBlank())
            .orElse(null);
    if (currentStatus == null) {
      return false;
    }
    return APPLICATION_STATUS_PERMITTED.equals(currentStatus)
        || transitionApplicationStatus(
            applicationNumber, currentStatus, APPLICATION_STATUS_PERMITTED, updateUserId);
  }

  // Owner and agent follow the permit's first package application, as the next permit save
  // derives them.
  private boolean synchronizePermitClientsWithFirstApplication(Long permitNumber, String userId) {
    Optional<PermitMutationRow> existing = repository.findPermitMutationByPermitNumber(permitNumber);
    if (existing.isEmpty()) {
      return false;
    }
    PermitMutationRow current = existing.get();
    Optional<PermitPackageApplicationRow> firstPackage =
        repository.findFirstPackageApplicationByPermitNumberRequired(permitNumber);
    if (firstPackage.isEmpty()) {
      return true;
    }
    Optional<ApplicationInfoRow> firstApplication =
        repository.findApplicationInfoByNumber(firstPackage.get().applicationNumber());
    if (firstApplication.isEmpty()) {
      return true;
    }

    ApplicationInfoRow application = firstApplication.get();
    boolean ministerial =
        repository
            .findExemptionTypeCode(current.exemptionNumber())
            .map(EXEMPTION_TYPE_MINISTERIAL::equalsIgnoreCase)
            .orElse(false);
    // A Ministerial permit keeps its saved locations for a client that has not changed.
    String ownerLocation =
        ministerial && sameText(application.ownerClientNumber(), current.clientNumber())
            ? current.clientLocationCode()
            : application.ownerClientLocationCode();
    String agentLocation =
        ministerial && sameText(application.agentClientNumber(), current.agentNumber())
            ? current.agentLocationCode()
            : application.agentClientLocationCode();
    if (sameText(application.ownerClientNumber(), current.clientNumber())
        && sameText(ownerLocation, current.clientLocationCode())
        && sameText(application.agentClientNumber(), current.agentNumber())
        && sameText(agentLocation, current.agentLocationCode())) {
      return true;
    }

    PermitMutationRow updated =
        new PermitMutationRow(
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
            application.ownerClientNumber(),
            ownerLocation,
            application.agentClientNumber(),
            agentLocation,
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
    return repository.updatePermitDetail(updated, userId, null);
  }

  @Override
  @Transactional
  public PermitPersistenceRpcResponseDto addBlanketOicScale(
      Long permitNumber,
      String packageNumber,
      String timberMark,
      String scaleVolume,
      Long scalePieces,
      String speciesCode,
      String gradeCode,
      String userId) {
    String normalizedUserId = trimToNull(userId);
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    String normalizedTimberMark = trimToNull(timberMark);
    String normalizedSpeciesCode = trimToNull(speciesCode);
    String normalizedGradeCode = trimToNull(gradeCode);
    Double normalizedVolume = parseDouble(scaleVolume);
    List<String> errors = new ArrayList<>();

    if (normalizedUserId == null) {
      errors.add("A valid user identifier is required.");
    }
    if (permitNumber == null || permitNumber < 1) {
      errors.add("A valid permit number is required.");
    }
    if (persistedPackageNumber == null) {
      errors.add("A valid package number is required.");
    }
    if (normalizedTimberMark == null) {
      errors.add("A valid timber mark is required.");
    }
    if (normalizedSpeciesCode == null) {
      errors.add("A valid species code is required.");
    }
    if (normalizedGradeCode == null) {
      errors.add("A valid grade code is required.");
    }
    if (scalePieces == null) {
      errors.add("A valid pieces count is required.");
    }
    boolean volumeMissing =
        normalizedVolume == null || !Double.isFinite(normalizedVolume) || normalizedVolume <= 0.0d;
    if (volumeMissing) {
      errors.add("A valid scale volume is required.");
    }
    // Zero pieces are accepted. The shared checks still apply the negative and upper limits to
    // the values that were entered.
    errors.addAll(
        ScaleDomainValidator.validateNumericValues(
            scalePieces == null ? Long.valueOf(0L) : scalePieces,
            volumeMissing ? Double.valueOf(1.0d) : normalizedVolume,
            false));
    if (!errors.isEmpty()) {
      return failurePersistenceResponse(errors, permitNumber);
    }

    Optional<PermitMutationRow> existing = repository.findPermitMutationByPermitNumber(permitNumber);
    if (existing.isEmpty()) {
      return failurePersistenceResponse(List.of("Permit not found."), permitNumber);
    }

    PermitMutationRow current = existing.get();
    if (!isBlanketOicPermit(current)) {
      return failurePersistenceResponse(
          List.of("Scale rows can only be added here for Blanket OIC permits."), permitNumber);
    }
    if (isScaleAttachmentLockedStatus(current.permitStatusCode())) {
      return failurePersistenceResponse(
          List.of(
              "Scale rows cannot be changed for a completed, expired, or cancelled permit."),
          permitNumber);
    }
    if (current.oicApplicationNumber() == null || current.oicApplicationNumber() < 1) {
      return failurePersistenceResponse(
          List.of("The permit does not have an OIC application number."), permitNumber);
    }
    Long applicationNumber = current.oicApplicationNumber();
    if (!repository.findPackageNumbersByOicPermitNumber(permitNumber).contains(persistedPackageNumber)) {
      return failurePersistenceResponse(
          List.of("Package is not available for this Blanket OIC permit."), permitNumber);
    }

    Optional<BoicTimberMarkRow> markRow =
        repository.findValidBoicTimberMarkRequired(
            normalizedTimberMark, current.exemptionNumber());
    if (markRow.isEmpty()) {
      errors.add(
          "Timber mark "
              + normalizedTimberMark
              + " is not valid for exemption "
              + current.exemptionNumber()
              + ".");
    } else {
      validateBoicTimberMark(normalizedTimberMark, markRow.get(), errors);
    }
    if (!repository.isSpeciesCodeValidRequired(normalizedSpeciesCode)) {
      errors.add("Species code " + normalizedSpeciesCode + " does not exist.");
    }
    if (!repository.isGradeCodeValidRequired(normalizedGradeCode)) {
      errors.add("Grade code " + normalizedGradeCode + " does not exist.");
    }

    ScaleValues candidate =
        new ScaleValues(
            normalizedTimberMark,
            normalizedSpeciesCode,
            normalizedGradeCode,
            scalePieces,
            normalizedVolume);
    List<ScaleValues> packageScales =
        repository.findScaleDetailsByPackageNumber(persistedPackageNumber).stream()
            .map(this::toScaleValues)
            .toList();
    List<ScaleValues> permitScales =
        repository.findScaleDetailsByPermitNumber(permitNumber).stream()
            .map(this::toScaleValues)
            .toList();

    if (ScaleDomainValidator.containsCombination(packageScales, candidate)) {
      errors.add(
          "A scale with the same timber mark/species/grade combination already exists.");
    }

    Optional<PackageDetailsRow> packageDetails =
        repository.findPackageDetailsByPackageNumberRequired(persistedPackageNumber);
    if (packageDetails.isEmpty()) {
      errors.add("Package details are unavailable.");
    } else if (ScaleDomainValidator.exceedsVolume(
        packageScales, normalizedVolume, packageDetails.get().packageVolume())) {
      errors.add("The total scale volume exceeds the package volume.");
    }

    if (current.oicRequestPieces() == null) {
      errors.add("The permit request pieces limit is unavailable.");
    } else if (ScaleDomainValidator.exceedsPieces(
        permitScales, scalePieces, current.oicRequestPieces())) {
      errors.add("The total scale pieces exceed the permit request pieces.");
    }
    if (!errors.isEmpty()) {
      return failurePersistenceResponse(errors, permitNumber);
    }
    if (!isOicApplicationBoundToExemption(applicationNumber, current.exemptionNumber())) {
      return failurePersistenceResponse(
          List.of("The hidden OIC application does not belong to this permit's exemption."),
          permitNumber);
    }

    Double fixedExemptionRate =
        repository.findFixedExemptionRate(current.exemptionNumber()).map(BigDecimal::doubleValue).orElse(null);
    BoicScaleMutationRecord scaleRecord =
        new BoicScaleMutationRecord(
            normalizedTimberMark,
            scalePieces,
            normalizedVolume,
            persistedPackageNumber,
            normalizedSpeciesCode,
            normalizedGradeCode,
            applicationNumber,
            permitNumber,
            fixedExemptionRate,
            normalizedUserId,
            new Timestamp(System.currentTimeMillis()));
    Optional<PermitScaleDetailRow> inserted = repository.insertBoicScaleDetail(scaleRecord);

    if (inserted.filter(row -> matchesInsertedBoicScale(row, scaleRecord)).isEmpty()) {
      markRollbackOnly();
      return failurePersistenceResponse(List.of("Unable to add Blanket OIC scale detail."), permitNumber);
    }

    if (!updatePermitTotals(permitNumber, normalizedUserId)) {
      markRollbackOnly();
      return failurePersistenceResponse(
          List.of("Unable to recalculate permit totals."), permitNumber);
    }
    return new PermitPersistenceRpcResponseDto(
        true, "Blanket OIC scale detail was added.", List.of(), List.of(), permitNumber);
  }

  // Blanket OIC scales sit on a provincial application, so a federal or reserve mark file type is
  // refused, and the mark must be in a status that can be scaled.
  private void validateBoicTimberMark(
      String timberMark, BoicTimberMarkRow mark, List<String> errors) {
    String fileTypeCode = normalizeCode(mark.fileTypeCode());
    if ("B08".equals(fileTypeCode) || "B14".equals(fileTypeCode)) {
      errors.add("Timber mark " + timberMark + " is not valid for provincial applications.");
      return;
    }
    String status = normalizeCode(mark.markStatus());
    if (status == null || !VALID_TIMBER_MARK_STATUSES.contains(status)) {
      errors.add(
          "Timber mark "
              + timberMark
              + " is not valid for this scale"
              + (status == null ? "." : " due to a status of " + mark.markStatus().trim() + "."));
    }
  }

  @Override
  @Transactional
  public PermitPersistenceRpcResponseDto deleteBlanketOicScale(
      String scaleDetailId, Long permitNumber, String userId) {
    String normalizedUserId = trimToNull(userId);
    String normalizedScaleDetailId = trimToNull(scaleDetailId);
    if (normalizedUserId == null) {
      return failurePersistenceResponse(List.of("A valid user identifier is required."), permitNumber);
    }
    if (permitNumber == null || permitNumber < 1) {
      return failurePersistenceResponse(List.of("A valid permit number is required."), permitNumber);
    }
    if (normalizedScaleDetailId == null) {
      return failurePersistenceResponse(List.of("A valid scale detail id is required."), permitNumber);
    }

    Optional<PermitMutationRow> existingPermit = repository.findPermitMutationByPermitNumber(permitNumber);
    if (existingPermit.isEmpty()) {
      return failurePersistenceResponse(List.of("Permit not found."), permitNumber);
    }

    PermitMutationRow currentPermit = existingPermit.get();
    if (!isBlanketOicPermit(currentPermit)) {
      return failurePersistenceResponse(
          List.of("Scale rows can only be removed here for Blanket OIC permits."), permitNumber);
    }
    if (isScaleAttachmentLockedStatus(currentPermit.permitStatusCode())) {
      return failurePersistenceResponse(
          List.of(
              "Scale rows cannot be changed for a completed, expired, or cancelled permit."),
          permitNumber);
    }

    Optional<ScaleMutationRow> existingScale = repository.findScaleMutationById(normalizedScaleDetailId);
    if (existingScale.isEmpty()) {
      return failurePersistenceResponse(List.of("Scale detail not found."), permitNumber);
    }

    Long scalePermitNumber = existingScale.get().exportPermitDetailNumber();
    if (!permitNumber.equals(scalePermitNumber)) {
      return failurePersistenceResponse(
          List.of("Scale detail is not assigned to this permit."), permitNumber);
    }
    Long applicationNumber = existingScale.get().applicationNumber();
    if (applicationNumber == null
        || !applicationNumber.equals(currentPermit.oicApplicationNumber())) {
      return failurePersistenceResponse(
          List.of("Scale detail is not assigned to this permit's hidden OIC application."),
          permitNumber);
    }
    if (!isOicApplicationBoundToExemption(
        applicationNumber, currentPermit.exemptionNumber())) {
      return failurePersistenceResponse(
          List.of("The hidden OIC application does not belong to this permit's exemption."),
          permitNumber);
    }

    if (!repository.deleteScaleDetailById(normalizedScaleDetailId, normalizedUserId)) {
      markRollbackOnly();
      return failurePersistenceResponse(List.of("Unable to remove Blanket OIC scale detail."), permitNumber);
    }

    // Deleting a scale refreshes the stored fee-in-lieu values with the fee mask date.
    if (!updatePermitTotals(permitNumber, normalizedUserId, FEE_MASK_EFFECTIVE_DATE)) {
      markRollbackOnly();
      return failurePersistenceResponse(
          List.of("Unable to recalculate permit totals."), permitNumber);
    }
    return new PermitPersistenceRpcResponseDto(
        true, "Blanket OIC scale detail was removed.", List.of(), List.of(), permitNumber);
  }

  @Override
  public List<PermitDocumentItemRpcResponseDto> getDocumentDetails(Long permitNumber) {
    if (permitNumber == null || permitNumber < 1) {
      return List.of();
    }

    return repository.findPermitDocumentContextRows(permitNumber).stream()
        .map(this::toDocumentItem)
        .toList();
  }

  private PermitDocumentItemRpcResponseDto toDocumentItem(PermitDocumentContextRow context) {
    DocumentRow row = context.documentRow();
    String typeCode = nonNull(trimToNull(row.attachmentTypeCode()));
    String source = nonNull(trimToNull(context.source()));
    if ("unknown".equals(source)) {
      LOGGER.warn(
          "event=lexis_permit_attachment operation=resolve_provenance outcome=inconsistent attachmentFingerprint={} type={}",
          fingerprint(Long.toString(row.id())),
          controlSafe(typeCode.toUpperCase(Locale.ROOT)));
    }
    return new PermitDocumentItemRpcResponseDto(
        nonNull(row.fileName()),
        nonNull(row.description()),
        firstNonNull(trimToNull(context.attachmentTypeDescription()), typeCode),
        typeCode,
        row.id(),
        source,
        context.sourceApplicationNumber(),
        context.sourcePermitNumber(),
        context.deletable());
  }

  @Override
  public Optional<DocumentStreamer> streamDocument(Long fileId) {
    if (fileId == null || fileId < 1) {
      return Optional.empty();
    }
    return Optional.of(
        outputStream -> {
          if (!repository.streamFileAttachment(fileId, outputStream)) {
            throw new java.io.FileNotFoundException("Permit attachment was not found.");
          }
        });
  }

  @Override
  public boolean removePermitDocument(Long documentId) {
    return repository.deletePermitFile(documentId);
  }

  @Override
  public Optional<Long> getApplicationNumberForDocumentMutation(
      Long documentId, Long permitNumber) {
    if (documentId == null || documentId < 1 || permitNumber == null || permitNumber < 1) {
      return Optional.empty();
    }
    List<Long> matches =
        repository.findApplicationNumbersByPermitNumberRequired(permitNumber).stream()
            .filter(
                applicationNumber ->
                    repository
                        .findApplicationDocumentDetailsByApplicationNumberRequired(
                            applicationNumber)
                        .stream()
                        .anyMatch(document -> documentId.equals(document.id())))
            .toList();
    if (matches.size() > 1) {
      throw new DataRetrievalFailureException(
          "Application document ownership is ambiguous for document " + documentId + ".");
    }
    return matches.stream().findFirst();
  }

  @Override
  public boolean removeApplicationDocument(Long documentId) {
    return repository.deleteApplicationFile(documentId);
  }

  @Override
  public boolean removeInvoiceDocument(Long documentId) {
    return repository.deleteInvoiceFile(documentId);
  }

  private PermitPackageInfoRpcResponseDto emptyPackageInfo() {
    return new PermitPackageInfoRpcResponseDto(
        "", "", "", "", "", "", "", List.of(), List.of(), List.of(), "");
  }

  private PermitPackageDetailsRpcResponseDto emptyPackageDetails() {
    return new PermitPackageDetailsRpcResponseDto(
        false, "", "", 0.0d, "", "", "", "", "", "", "", "");
  }

  private PermitPackageInfoRpcResponseDto toPermitPackageInfo(
      PackageInfoRow packageInfo, PermitCoreLookupContext lookupContext) {
    if (packageInfo == null) {
      return emptyPackageInfo();
    }

    ApplicationInfoRow applicationInfo =
        findCoreApplicationInfo(packageInfo.applicationNumber(), lookupContext);
    if (applicationInfo == null) {
      return new PermitPackageInfoRpcResponseDto(
          "",
          "",
          "",
          formatVolume(packageInfo.packageVolume()),
          formatVolume(packageInfo.averageLength()),
          formatVolume(packageInfo.averageDiameter()),
          "",
          List.of(),
          List.of(),
          List.of(),
          "");
    }

    boolean blanketOic =
        EXEMPTION_TYPE_BLANKET_OIC.equalsIgnoreCase(
            resolveExemptionTypeCode(applicationInfo.exemptionNumber(), lookupContext));
    String productTypeCode =
        blanketOic
            ? firstNonNull(
                trimToNull(packageInfo.productTypeCode()),
                trimToNull(applicationInfo.productTypeCode()))
            : firstNonNull(
                trimToNull(applicationInfo.productTypeCode()),
                trimToNull(packageInfo.productTypeCode()));
    String growthTypeCode =
        blanketOic
            ? firstNonNull(trimToNull(packageInfo.growthTypeCode()), trimToNull(applicationInfo.growthTypeCode()))
            : firstNonNull(trimToNull(applicationInfo.growthTypeCode()), trimToNull(packageInfo.growthTypeCode()));
    String endUseDescription =
        blanketOic
            ? resolveBlanketPackageEndUseSort(packageInfo.packageNumber(), lookupContext)
            : resolveApplicationEndUseSort(applicationInfo, lookupContext);
    List<EndUsePairRow> packageEndUses =
        getCorePackageEndUses(packageInfo.packageNumber(), lookupContext);
    List<String> packageEndUseCodes =
        packageEndUses.stream()
            .map(EndUsePairRow::endUseCode)
            .map(value -> trimToNull(value))
            .filter(java.util.Objects::nonNull)
            .distinct()
            .toList();

    return new PermitPackageInfoRpcResponseDto(
        nonNull(applicationInfo.regionName()),
        nonNull(endUseDescription),
        resolveGrowthTypeDescription(growthTypeCode, lookupContext),
        formatVolume(packageInfo.packageVolume()),
        formatVolume(packageInfo.averageLength()),
        formatVolume(packageInfo.averageDiameter()),
        resolveProductTypeDescription(productTypeCode, lookupContext),
        packageEndUses.stream()
            .map(EndUsePairRow::speciesCode)
            .map(value -> trimToNull(value))
            .filter(java.util.Objects::nonNull)
            .distinct()
            .toList(),
        packageEndUseCodes,
        packageEndUseCodes.stream()
            .map(code -> resolveEndUseDescription(code, lookupContext))
            .toList(),
        nonNull(productTypeCode));
  }

  private List<EndUsePairRow> getCorePackageEndUses(
      String packageNumber, PermitCoreLookupContext lookupContext) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    return persistedPackageNumber == null
        ? List.of()
        : lookupContext.packageEndUsesByNumber.getOrDefault(persistedPackageNumber, List.of());
  }

  private PermitPackageDetailsRpcResponseDto toPermitPackageDetails(
      PackageDetailsRow packageDetails,
      List<PermitScaleDetailRow> scaleRows,
      PermitCoreLookupContext lookupContext) {
    if (packageDetails == null) {
      return emptyPackageDetails();
    }

    BigDecimal scaledVolume = BigDecimal.ZERO;
    for (PermitScaleDetailRow scale : scaleRows) {
      scaledVolume = scaledVolume.add(BigDecimal.valueOf(scale.speciesGradeVolume()));
    }
    // The scale save check compares exact sums, so its limit must not use the rounded totals.
    BigDecimal remainingVolume =
        BigDecimal.valueOf(packageDetails.packageVolume())
            .subtract(scaledVolume)
            .max(BigDecimal.ZERO);
    scaledVolume = scaledVolume.setScale(2, RoundingMode.HALF_UP);

    return new PermitPackageDetailsRpcResponseDto(
        true,
        nonNull(packageDetails.packageNumber()),
        formatVolume(packageDetails.packageVolume()),
        scaledVolume.doubleValue(),
        formatVolume(packageDetails.averageLength()),
        formatVolume(packageDetails.averageDiameter()),
        nonNull(trimToNull(packageDetails.packageStatusCode())),
        nonNull(packageDetails.comments()),
        resolvePackageStatusDescription(packageDetails.packageStatusCode(), lookupContext),
        nonNull(trimToNull(packageDetails.reprocessedIndicator())),
        resolveGrowthTypeDescription(packageDetails.growthTypeCode(), lookupContext),
        remainingVolume.stripTrailingZeros().toPlainString());
  }

  private PackageInfoRow toPackageInfoRow(PermitCorePackageRow packageRow) {
    return new PackageInfoRow(
        packageRow.packageNumber(),
        packageRow.applicationNumber(),
        packageRow.packageVolume(),
        packageRow.averageLength(),
        packageRow.averageDiameter(),
        packageRow.growthTypeCode(),
        packageRow.productTypeCode());
  }

  private PackageDetailsRow toPackageDetailsRow(PermitCorePackageRow packageRow) {
    return new PackageDetailsRow(
        packageRow.packageNumber(),
        packageRow.packageVolume(),
        packageRow.averageLength(),
        packageRow.averageDiameter(),
        packageRow.packageStatusCode(),
        packageRow.comments(),
        packageRow.reprocessedIndicator(),
        packageRow.growthTypeCode());
  }

  private List<PermitScaleDetailRow> findCorePackageScaleRows(
      PermitCorePackageRow packageRow, PermitCoreLookupContext lookupContext) {
    String packageNumber = preservePackageNumber(packageRow.packageNumber());
    if (packageNumber == null) {
      return List.of();
    }
    return lookupContext.scalesByPackage.getOrDefault(packageNumber, List.of());
  }

  private List<PermitScaleDetailRow> sortCoreScaleRows(
      List<PermitScaleDetailRow> scaleRows) {
    return scaleRows.stream()
        .sorted(
            Comparator.comparing(
                    (PermitScaleDetailRow scale) -> trimToNull(scale.timberMark()),
                    Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(
                    scale -> trimToNull(scale.exportGradeCode()),
                    Comparator.nullsLast(Comparator.naturalOrder())))
        .toList();
  }

  private List<PermitScaleItemRpcResponseDto> toPermitScaleItems(
      List<PermitScaleDetailRow> scaleRows, PermitCoreLookupContext lookupContext) {
    return scaleRows.stream()
        .map(
            scale ->
                new PermitScaleItemRpcResponseDto(
                    nonNull(scale.timberMark()),
                    scale.piecesCount(),
                    resolveSpeciesDescription(
                        scale.exportSpeciesCode(), lookupContext.speciesDescriptionByCode),
                    nonNull(trimToNull(scale.exportGradeCode())),
                    formatVolume(scale.speciesGradeVolume()),
                    firstNonNull(trimToNull(scale.exportPermitDetailNumber()), ""),
                    nonNull(scale.exportScaleDetailId()),
                    nonNull(scale.cascadeSplitCode()),
                    resolveRegionForApplication(scale.applicationNumber(), lookupContext)))
        .toList();
  }

  private ApplicationInfoRow findCoreApplicationInfo(
      Long applicationNumber, PermitCoreLookupContext lookupContext) {
    if (applicationNumber == null || applicationNumber < 1) {
      return null;
    }
    return lookupContext.applicationInfoByNumber
        .computeIfAbsent(applicationNumber, repository::findApplicationInfoByNumber)
        .orElse(null);
  }

  private String resolveExemptionTypeCode(
      String exemptionNumber, PermitCoreLookupContext lookupContext) {
    String normalizedExemptionNumber = trimToNull(exemptionNumber);
    if (normalizedExemptionNumber == null) {
      return "";
    }
    return lookupContext.exemptionTypeByNumber.computeIfAbsent(
        normalizedExemptionNumber,
        value -> repository.findExemptionTypeCode(value).orElse(""));
  }

  private String resolveProductTypeDescription(
      String productTypeCode, PermitCoreLookupContext lookupContext) {
    String normalizedProductTypeCode = trimToNull(productTypeCode);
    if (normalizedProductTypeCode == null) {
      return "";
    }
    return lookupContext.productTypeDescriptionByCode.computeIfAbsent(
        normalizedProductTypeCode,
        value -> repository.findProductTypeDescription(value).orElse(value));
  }

  private String resolveGrowthTypeDescription(
      String growthTypeCode, PermitCoreLookupContext lookupContext) {
    String normalizedGrowthTypeCode = trimToNull(growthTypeCode);
    if (normalizedGrowthTypeCode == null) {
      return "";
    }
    return lookupContext.growthTypeDescriptionByCode.computeIfAbsent(
        normalizedGrowthTypeCode,
        value -> repository.findGrowthTypeDescription(value).orElse(value));
  }

  private String resolveEndUseDescription(
      String endUseCode, PermitCoreLookupContext lookupContext) {
    String normalizedEndUseCode = trimToNull(endUseCode);
    if (normalizedEndUseCode == null) {
      return "";
    }
    return lookupContext.endUseDescriptionByCode.computeIfAbsent(
        normalizedEndUseCode,
        value -> repository.findEndUseDescription(value).orElse(value));
  }

  private String resolvePackageStatusDescription(
      String packageStatusCode, PermitCoreLookupContext lookupContext) {
    String normalizedPackageStatusCode = trimToNull(packageStatusCode);
    if (normalizedPackageStatusCode == null) {
      return "";
    }
    return lookupContext.packageStatusDescriptionByCode.computeIfAbsent(
        normalizedPackageStatusCode,
        value -> repository.findPackageStatusDescription(value).orElse(value));
  }

  private String resolveApplicationEndUseSort(
      ApplicationInfoRow applicationInfo, PermitCoreLookupContext lookupContext) {
    Long applicationNumber = applicationInfo.applicationNumber();
    if (applicationNumber == null || applicationNumber < 1) {
      return buildApplicationEndUseSort(applicationInfo);
    }
    return lookupContext.applicationEndUseByNumber.computeIfAbsent(
        applicationNumber,
        value -> buildApplicationEndUseSort(applicationInfo, lookupContext));
  }

  private String resolveBlanketPackageEndUseSort(
      String packageNumber, PermitCoreLookupContext lookupContext) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return "";
    }
    return lookupContext.packageEndUseByNumber.computeIfAbsent(
        persistedPackageNumber,
        value -> buildBlanketPackageEndUseSort(value, lookupContext));
  }

  private String resolveRegionForApplication(
      Long applicationNumber, PermitCoreLookupContext lookupContext) {
    if (applicationNumber == null || applicationNumber < 1) {
      return "";
    }
    return lookupContext.regionByApplication.computeIfAbsent(
        applicationNumber,
        value -> {
          ApplicationInfoRow applicationInfo = findCoreApplicationInfo(value, lookupContext);
          return applicationInfo == null ? "" : nonNull(applicationInfo.regionName());
        });
  }

  private static final class PermitCoreLookupContext {
    private final Map<Long, Optional<ApplicationInfoRow>> applicationInfoByNumber = new HashMap<>();
    private final Map<String, List<PermitScaleDetailRow>> scalesByPackage = new HashMap<>();
    private final Map<Long, String> regionByApplication = new HashMap<>();
    private final Map<String, String> exemptionTypeByNumber = new HashMap<>();
    private final Map<String, String> productTypeDescriptionByCode = new HashMap<>();
    private final Map<String, String> growthTypeDescriptionByCode = new HashMap<>();
    private final Map<String, String> packageStatusDescriptionByCode = new HashMap<>();
    private final Map<String, String> endUseDescriptionByCode = new HashMap<>();
    private final Map<String, String> speciesDescriptionByCode = new HashMap<>();
    private final Map<Long, String> applicationEndUseByNumber = new HashMap<>();
    private final Map<String, String> packageEndUseByNumber = new HashMap<>();
    private final Map<Long, List<EndUsePairRow>> applicationEndUsesByNumber = new HashMap<>();
    private final Map<String, List<EndUsePairRow>> packageEndUsesByNumber = new HashMap<>();
    private final Map<Long, List<String>> candidateExcolCodesByApplication = new HashMap<>();
  }

  private String buildApplicationEndUseSort(ApplicationInfoRow applicationInfo) {
    return buildApplicationEndUseSort(applicationInfo, new PermitCoreLookupContext());
  }

  private String buildApplicationEndUseSort(
      ApplicationInfoRow applicationInfo, PermitCoreLookupContext lookupContext) {
    String endUseSort = trimToNull(applicationInfo.endUseSort());
    if (endUseSort != null) {
      return endUseSort;
    }

    Long applicationNumber = applicationInfo.applicationNumber();
    List<EndUsePairRow> endUses =
        lookupContext.applicationEndUsesByNumber.containsKey(applicationNumber)
            ? lookupContext.applicationEndUsesByNumber.get(applicationNumber)
            : repository.findEndUsesByApplicationNumber(applicationNumber);
    if (endUses.isEmpty()) {
      return "";
    }

    EndUsePairRow firstEndUse = endUses.get(0);
    List<String> candidateExcolCodes =
        lookupContext.candidateExcolCodesByApplication.containsKey(applicationNumber)
            ? lookupContext.candidateExcolCodesByApplication.get(applicationNumber)
            : repository.findCandidateExcolCodes(
                endUses.size(),
                firstEndUse.speciesCode(),
                firstEndUse.endUseCode(),
                applicationInfo.orgUnitNo());

    return LegacyExcolSort.select(
            applicationInfo.productTypeCode(),
            endUses.stream().map(EndUsePairRow::speciesCode).toList(),
            firstEndUse.endUseCode(),
            candidateExcolCodes)
        .orElse("");
  }

  private String buildBlanketPackageEndUseSort(
      String packageNumber, PermitCoreLookupContext lookupContext) {
    List<EndUsePairRow> endUses =
        lookupContext.packageEndUsesByNumber.containsKey(packageNumber)
            ? lookupContext.packageEndUsesByNumber.get(packageNumber)
            : repository.findEndUsesByPackageNumber(packageNumber);
    return buildLegacyPackageEndUseSort(endUses);
  }

  private String buildLegacyPackageEndUseSort(List<EndUsePairRow> endUses) {
    String endUseSort = "";
    for (EndUsePairRow endUse : endUses) {
      endUseSort = nonNull(endUse.speciesCode()) + "/" + nonNull(endUse.endUseCode()) + "\n";
    }
    return endUseSort;
  }

  private String resolveSpeciesDescription(String speciesCode, Map<String, String> speciesDescriptionByCode) {
    String normalizedCode = trimToNull(speciesCode);
    if (normalizedCode == null) {
      return "";
    }
    return speciesDescriptionByCode.computeIfAbsent(
        normalizedCode, value -> repository.findSpeciesDescription(value).orElse(value));
  }

  private PermitGbmsInvoiceHistoryItemRpcResponseDto toGbmsInvoiceHistoryItem(
      GbmsInvoiceHistoryRow row) {
    return new PermitGbmsInvoiceHistoryItemRpcResponseDto(
        nonNull(row.invoiceNumber()),
        nonNull(row.cancelledByInvoice()),
        nonNull(row.replacedByInvoice()),
        formatDecimal(BigDecimal.valueOf(row.invoiceAmount()), 2),
        formatLegacyGbmsDate(row.printedDate()),
        formatLegacyGbmsDate(row.entryDate()),
        formatLegacyGbmsDate(row.updateDate()));
  }

  private String formatLegacyGbmsDate(LocalDate value) {
    return value == null ? "" : LEGACY_GBMS_DATE_FORMATTER.format(value);
  }

  private long sortGroup(long groupBy) {
    return groupBy == 0L ? 9999L : groupBy;
  }

  private PermitRpcScaleItemDto toSummaryScaleItem(
      PermitScaleDetailRow scale,
      String permitNumber,
      boolean ministryUser,
      BigDecimal fee,
      BigDecimal amv) {
    return new PermitRpcScaleItemDto(
        nonNull(scale.timberMark()),
        nonNull(scale.exportSpeciesCode()),
        nonNull(scale.exportGradeCode()),
        formatDecimal(amv, 2),
        formatVolume(scale.speciesGradeVolume()),
        ministryUser,
        nonNull(scale.ewb()),
        scale.piecesCount(),
        nonNull(scale.fil()),
        nonNull(scale.mf()),
        formatCurrency(fee),
        nonNull(scale.cascadeSplitCode()),
        nonNull(scale.exportScaleDetailId()),
        trimToNull(scale.exportPermitDetailNumber()) == null ? "" : permitNumber);
  }

  private ScaleValues toScaleValues(PermitScaleDetailRow scale) {
    return new ScaleValues(
        scale.timberMark(),
        scale.exportSpeciesCode(),
        scale.exportGradeCode(),
        scale.piecesCount(),
        scale.speciesGradeVolume());
  }

  // An ordinary permit's caption is the age class of the package's application. A Blanket OIC
  // permit's is the package's own.
  private String resolveGrowthType(String packageNumber, String exemptionTypeCode) {
    String persistedPackageNumber = preservePackageNumber(packageNumber);
    if (persistedPackageNumber == null) {
      return "";
    }

    Optional<LexisPackageLookupDto> packageLookup =
        applicationService.findPackageByPackageNumber(persistedPackageNumber);
    String growthTypeCode =
        EXEMPTION_TYPE_BLANKET_OIC.equalsIgnoreCase(exemptionTypeCode)
            ? packageLookup
                .map(LexisPackageLookupDto::growthTypeCode)
                .map(TextUtils::trimToNull)
                .orElse(null)
            : packageLookup
                .map(LexisPackageLookupDto::applicationNumber)
                .filter(applicationNumber -> applicationNumber > 0)
                .flatMap(repository::findApplicationInfoByNumber)
                .map(ApplicationInfoRow::growthTypeCode)
                .map(TextUtils::trimToNull)
                .orElse(null);
    if (growthTypeCode == null) {
      return "";
    }
    return repository.findGrowthTypeDescription(growthTypeCode).orElse(growthTypeCode);
  }

  private BigDecimal sumFees(List<PermitScaleDetailRow> scales, FeeCalculationContext context) {
    BigDecimal total = BigDecimal.ZERO;
    for (PermitScaleDetailRow scale : scales) {
      total = total.add(calculateRoundedFeeForScale(scale, context));
    }
    return total;
  }

  private BigDecimal calculateRoundedFeeForScale(
      PermitScaleDetailRow scale, FeeCalculationContext context) {
    return calculateFeeForScale(scale, context).setScale(2, RoundingMode.HALF_UP);
  }

  private BigDecimal calculateFeeForScale(PermitScaleDetailRow scale, FeeCalculationContext context) {
    if (trimToNull(scale.exportPermitDetailNumber()) == null) {
      return BigDecimal.ZERO;
    }

    BigDecimal volume = BigDecimal.valueOf(scale.speciesGradeVolume());
    boolean ministerialPostTwoEleven =
        isMinisterialPostTwoElevenCoastalRule(scale, context.permitApplicationDate(), context);

    if (ministerialPostTwoEleven) {
      if (context.fixedExemptionRate() != null) {
        return volume.multiply(context.fixedExemptionRate());
      }
      if (isApplicationUnmanufactured(scale.applicationNumber(), context)) {
        return volume;
      }
      if (isPostTwoElevenCoastalEligible(scale.exportGradeCode(), context.orgUnitNo())) {
        BigDecimal amv = getAverageMarketValueForScale(scale, context);
        return calculateFeeWithFilAndMf(amv, volume, scale.fil(), scale.mf());
      }
      return BigDecimal.ZERO;
    }

    if (context.fixedExemptionRate() != null) {
      return volume.multiply(context.fixedExemptionRate());
    }

    BigDecimal scaleFee;
    if (isApplicationUnmanufactured(scale.applicationNumber(), context)) {
      scaleFee = volume;
    } else if (isGeneralCoastalRegion(context.orgUnitNo())) {
      if (DECIDUOUS_SPECIES_CODES.contains(normalizeCode(scale.exportSpeciesCode()))) {
        scaleFee = volume;
      } else {
        BigDecimal amv = getAverageMarketValueForScale(scale, context);
        BigDecimal feePercentage = rcoFeePercentage(scale.exportSpeciesCode(), scale.exportGradeCode());
        if (amv.multiply(feePercentage).compareTo(BigDecimal.ONE) < 0) {
          scaleFee = volume;
        } else {
          scaleFee = amv.multiply(feePercentage).multiply(volume);
        }
      }
    } else {
      scaleFee = volume;
    }

    BigDecimal policyIncrease = context.feePolicyPercentIncrease();
    return scaleFee.add(scaleFee.multiply(policyIncrease).divide(ONE_HUNDRED, 8, RoundingMode.HALF_UP));
  }

  private BigDecimal calculateFeeWithFilAndMf(
      BigDecimal amv, BigDecimal volume, String filValue, String mfValue) {
    BigDecimal fil = parseDecimal(filValue);
    BigDecimal mf = parseDecimal(mfValue);

    if (fil != null && mf != null) {
      BigDecimal fee = amv.multiply(fil.divide(ONE_HUNDRED, 8, RoundingMode.HALF_UP)).multiply(volume);
      if (mf.compareTo(BigDecimal.ZERO) != 0) {
        return fee.add(fee.multiply(mf).divide(ONE_HUNDRED, 8, RoundingMode.HALF_UP));
      }
      return fee;
    }

    if (fil != null) {
      return amv.multiply(fil.divide(ONE_HUNDRED, 8, RoundingMode.HALF_UP)).multiply(volume);
    }

    if (mf != null) {
      BigDecimal fee = amv.multiply(volume);
      if (mf.compareTo(BigDecimal.ZERO) != 0) {
        return fee.add(fee.multiply(mf).divide(ONE_HUNDRED, 8, RoundingMode.HALF_UP));
      }
      return fee;
    }

    return amv.multiply(volume);
  }

  // INTENTIONAL_LEGACY_DIVERGENCE(PERMIT_FEE_NO_AMOUNT): a masked fee has no amount, so responses
  // leave it null instead of a bare "$".
  private boolean shouldMaskFees(String countryCode, LocalDate applicationDate) {
    String normalizedCountryCode = trimToNull(countryCode);
    return "CA".equalsIgnoreCase(normalizedCountryCode)
        && applicationDate != null
        && !applicationDate.isBefore(FEE_MASK_EFFECTIVE_DATE);
  }

  private boolean shouldMaskScaleFeesForPackageView(FeeCalculationContext context) {
    if (context.overrideFee() > 0.0d) {
      return true;
    }
    return isCanadaCountryCode(context.exportCountryCode())
        && context.permitApplicationDate() != null
        && !context.permitApplicationDate().isBefore(FEE_MASK_EFFECTIVE_DATE);
  }

  private boolean shouldMaskTotalFeeForPackage(FeeCalculationContext context) {
    if (context.permitApplicationDate() != null
        && context.permitApplicationDate().isBefore(FEE_MASK_EFFECTIVE_DATE)) {
      return true;
    }
    return shouldMaskScaleFeesForPackageView(context);
  }

  private BigDecimal getAverageMarketValueForScale(
      PermitScaleDetailRow scale, FeeCalculationContext context) {
    if (trimToNull(scale.exportPermitDetailNumber()) == null) {
      return BigDecimal.ZERO;
    }

    String species = normalizeCode(scale.exportSpeciesCode());
    if (DECIDUOUS_SPECIES_CODES.contains(species)) {
      return BigDecimal.ONE;
    }

    String scaleId = trimToNull(scale.exportScaleDetailId());
    if (scaleId == null) {
      throw new DataRetrievalFailureException(
          "A scale identifier is required to calculate average market value.");
    }

    if (context.amvByScaleId().containsKey(scaleId)) {
      BigDecimal amv = context.amvByScaleId().get(scaleId);
      if (amv == null) {
        throw new DataRetrievalFailureException(
            "Average market value was unavailable for scale " + scaleId + ".");
      }
      return amv;
    }

    BigDecimal amv =
        repository
            .findAverageMarketValueByScaleId(scaleId)
            .orElseThrow(
                () ->
                    new DataRetrievalFailureException(
                        "Average market value was unavailable for scale " + scaleId + "."));
    context.amvByScaleId().put(scaleId, amv);
    return amv;
  }

  private BigDecimal getScaleDisplayAmv(PermitScaleDetailRow scale, FeeCalculationContext context) {
    if ("B".equalsIgnoreCase(context.exemptionTypeCode()) && context.fixedExemptionRate() != null) {
      return context.fixedExemptionRate().setScale(2, RoundingMode.HALF_UP);
    }
    return getAverageMarketValueForScale(scale, context).setScale(2, RoundingMode.HALF_UP);
  }

  private boolean isApplicationUnmanufactured(Long applicationNumber, FeeCalculationContext context) {
    if (applicationNumber == null || applicationNumber < 1) {
      throw new DataRetrievalFailureException(
          "An application number is required to determine the permit fee policy.");
    }

    if (context.unmanufacturedByApplicationNumber().containsKey(applicationNumber)) {
      return context.unmanufacturedByApplicationNumber().get(applicationNumber);
    }

    boolean unmanufactured = repository.isApplicationUnmanufactured(applicationNumber);
    context.unmanufacturedByApplicationNumber().put(applicationNumber, unmanufactured);
    return unmanufactured;
  }

  private boolean isMinisterialPostTwoElevenCoastalRule(
      PermitScaleDetailRow scale, LocalDate permitApplicationDate, FeeCalculationContext context) {
    return permitApplicationDate != null
        && !permitApplicationDate.isBefore(FEE_MASK_EFFECTIVE_DATE)
        && EXEMPTION_TYPE_MINISTERIAL.equalsIgnoreCase(context.exemptionTypeCode())
        && isPostTwoElevenCoastalEligible(scale.exportGradeCode(), context.orgUnitNo());
  }

  private boolean isPostTwoElevenCoastalEligible(String gradeCode, Long orgUnitNo) {
    if (orgUnitNo == null) {
      return false;
    }
    return orgUnitNo == RCO_REGION_CODE
        || orgUnitNo == RSC_REGION_CODE
        || orgUnitNo == RWC_REGION_CODE
        || (orgUnitNo == RSK_REGION_CODE && isRskNonZGrade(gradeCode));
  }

  private boolean isGeneralCoastalRegion(Long orgUnitNo) {
    if (orgUnitNo == null) {
      return false;
    }
    return orgUnitNo == RCO_REGION_CODE
        || orgUnitNo == RSK_REGION_CODE
        || orgUnitNo == RSC_REGION_CODE
        || orgUnitNo == RWC_REGION_CODE;
  }

  private boolean isRskNonZGrade(String gradeCode) {
    String normalizedGrade = normalizeCode(gradeCode);
    return normalizedGrade != null && RSK_NON_Z_GRADE_PATTERN.matcher(normalizedGrade).matches();
  }

  private BigDecimal rcoFeePercentage(String speciesCode, String gradeCode) {
    String species = normalizeCode(speciesCode);
    String grade = normalizeCode(gradeCode);
    if (SPECIES_FIR.equals(species)) {
      return BigDecimal.valueOf(0.15d);
    }
    if (LOW_CONIFEROUS_GRADE_CODES.contains(grade)) {
      return BigDecimal.valueOf(0.05d);
    }
    return BigDecimal.valueOf(0.10d);
  }

  private FeeCalculationContext buildFeeContext(
      Long permitNumber, String countryCode, String applicationDate) {
    PermitPolicyContextRow permitContext =
        repository.findPermitPolicyContextByPermitNumber(permitNumber).orElse(null);

    LocalDate permitApplicationDate =
        permitContext == null ? null : firstNonNull(permitContext.applicationDate(), parseDate(applicationDate));
    String resolvedCountryCode =
        firstNonNull(trimToNull(countryCode), permitContext == null ? null : permitContext.exportCountryCode());
    Long orgUnitNo = permitContext == null ? null : permitContext.orgUnitNo();
    String exemptionNumber = permitContext == null ? null : permitContext.exemptionNumber();
    String exemptionTypeCode =
        exemptionNumber == null ? null : repository.findExemptionTypeCode(exemptionNumber).orElse(null);
    BigDecimal fixedExemptionRate =
        exemptionNumber == null ? null : repository.findFixedExemptionRate(exemptionNumber).orElse(null);
    BigDecimal feePolicyPercentIncrease =
        repository.findFeePolicyPercentIncrease(permitApplicationDate, orgUnitNo);
    double overrideFee = permitContext == null ? 0.0d : permitContext.overrideFee();

    return new FeeCalculationContext(
        permitNumber,
        orgUnitNo,
        permitApplicationDate,
        trimToNull(exemptionNumber),
        trimToNull(exemptionTypeCode),
        fixedExemptionRate,
        feePolicyPercentIncrease == null ? BigDecimal.ZERO : feePolicyPercentIncrease,
        trimToNull(resolvedCountryCode),
        overrideFee,
        new HashMap<>(),
        new HashMap<>());
  }

  private FeeCalculationContext buildFeeContext(PermitMutationRow permit) {
    String exemptionNumber = trimToNull(permit.exemptionNumber());
    String exemptionTypeCode =
        exemptionNumber == null
            ? null
            : repository
                .findExemptionTypeCode(exemptionNumber)
                .orElseThrow(
                    () ->
                        new DataRetrievalFailureException(
                            "The permit exemption type was unavailable for invoicing."));
    BigDecimal fixedExemptionRate =
        exemptionNumber == null
            ? null
            : repository.findFixedExemptionRate(exemptionNumber).orElse(null);
    BigDecimal feePolicyPercentIncrease =
        repository.findFeePolicyPercentIncrease(permit.applicationDate(), permit.orgUnitNo());

    return new FeeCalculationContext(
        permit.permitNumber(),
        permit.orgUnitNo(),
        permit.applicationDate(),
        exemptionNumber,
        trimToNull(exemptionTypeCode),
        fixedExemptionRate,
        feePolicyPercentIncrease == null ? BigDecimal.ZERO : feePolicyPercentIncrease,
        trimToNull(permit.countryCode()),
        permit.overrideFee() == null ? 0.0d : permit.overrideFee(),
        new HashMap<>(),
        new HashMap<>());
  }

  private ValidatedExemptionBinding validateExemptionBinding(
      String exemptionNumber, List<String> errors) {
    String normalizedExemptionNumber = trimToNull(exemptionNumber);
    if (normalizedExemptionNumber == null) {
      errors.add("A valid exemption number is required.");
      return null;
    }

    Optional<ExemptionDetailDto> detailResult =
        exemptionService.findByExemptionNumber(normalizedExemptionNumber);
    Optional<String> repositoryTypeResult =
        repository.findExemptionTypeCode(normalizedExemptionNumber);
    if (detailResult.isEmpty() || repositoryTypeResult.isEmpty()) {
      errors.add("A valid exemption number is required.");
      return null;
    }

    ExemptionDetailDto detail = detailResult.get();
    String detailNumber = trimToNull(detail.exemptionNumber());
    String detailType = trimToNull(detail.exemptionTypeCode());
    String repositoryType = trimToNull(repositoryTypeResult.get());
    boolean supportedType =
        isApplicationBackedExemptionType(detailType)
            || EXEMPTION_TYPE_BLANKET_OIC.equalsIgnoreCase(detailType);
    boolean blanketOic = EXEMPTION_TYPE_BLANKET_OIC.equalsIgnoreCase(detailType);
    if (!normalizedExemptionNumber.equalsIgnoreCase(detailNumber)
        || !supportedType
        || !detailType.equalsIgnoreCase(repositoryType)
        || detail.blanketOic() != blanketOic) {
      errors.add("The exemption type or identity could not be verified.");
      return null;
    }

    return new ValidatedExemptionBinding(detail, detailType, blanketOic);
  }

  private Optional<PermitClientBinding> resolvePermitUpdateClientBinding(
      ValidatedExemptionBinding exemption,
      PermitMutationRequestDto request,
      PermitMutationRow current,
      String targetStatus,
      boolean agentChangeAllowed) {
    if (exemption.blanketOic()) {
      String ownerLocation =
          mergeSubmittedLocationUpdate(request.ownerClientLocation(), current.clientLocationCode());
      if (agentChangeAllowed && addsOrRemovesAgent(request, current)) {
        return Optional.of(
            new PermitClientBinding(
                current.clientNumber(),
                ownerLocation,
                trimToNull(request.agentClientNumber()),
                trimToNull(request.agentClientLocation())));
      }
      // Saved Blanket OIC client identities are authoritative; locations remain editable.
      return Optional.of(
          new PermitClientBinding(
              current.clientNumber(),
              ownerLocation,
              current.agentNumber(),
              mergeSubmittedLocationUpdate(request.agentClientLocation(), current.agentLocationCode())));
    }

    // A permit saved as Active, including one reactivated from Completed or Payment pending, takes
    // the owner and agent of its first application. Otherwise a completed permit keeps the owner
    // and agent it was completed with, and a payment-pending permit keeps its owner and owner
    // location, while its agent still follows its first application, which can change the agent
    // until the permit is completed.
    String currentStatus = normalizeCode(current.permitStatusCode());
    boolean savedAsActive = EXPORT_PERMIT_STATUS_ACTIVE.equals(targetStatus);
    Optional<PermitPackageApplicationRow> firstPackage =
        EXPORT_PERMIT_STATUS_COMPLETE.equals(currentStatus) && !savedAsActive
            ? Optional.empty()
            : repository.findFirstPackageApplicationByPermitNumberRequired(current.permitNumber());
    if (firstPackage.isEmpty()) {
      return Optional.of(
          withMinisterialLocationUpdates(
              exemption,
              request,
              current,
              new PermitClientBinding(
                  current.clientNumber(),
                  current.clientLocationCode(),
                  current.agentNumber(),
                  current.agentLocationCode())));
    }

    boolean paymentPending =
        EXPORT_PERMIT_STATUS_PAYMENT_PENDING.equals(currentStatus) && !savedAsActive;
    return repository
        .findApplicationInfoByNumber(firstPackage.get().applicationNumber())
        .map(
            application ->
                withMinisterialLocationUpdates(
                    exemption,
                    request,
                    current,
                    paymentPending
                        ? paymentPendingClientBinding(current, application)
                        : new PermitClientBinding(
                            application.ownerClientNumber(),
                            application.ownerClientLocationCode(),
                            application.agentClientNumber(),
                            application.agentClientLocationCode())));
  }

  // The invoiced owner and owner location stay as saved. The agent is the application's, and an
  // agent that is kept keeps its saved location.
  private PermitClientBinding paymentPendingClientBinding(
      PermitMutationRow current, ApplicationInfoRow application) {
    boolean agentKept = sameText(application.agentClientNumber(), current.agentNumber());
    return new PermitClientBinding(
        current.clientNumber(),
        current.clientLocationCode(),
        application.agentClientNumber(),
        agentKept ? current.agentLocationCode() : application.agentClientLocationCode());
  }

  private PermitClientBinding withMinisterialLocationUpdates(
      ValidatedExemptionBinding exemption,
      PermitMutationRequestDto request,
      PermitMutationRow current,
      PermitClientBinding authoritativeClients) {
    // Intentional legacy divergence: MINISTERIAL_PERMIT_CLIENT_LOCATIONS.
    if (!EXEMPTION_TYPE_MINISTERIAL.equalsIgnoreCase(exemption.exemptionTypeCode())) {
      return authoritativeClients;
    }
    // A submitted owner or agent location belongs to the saved client, so it is dropped once the
    // application's client differs.
    String ownerLocation =
        sameText(authoritativeClients.ownerClientNumber(), current.clientNumber())
            ? mergeSubmittedLocationUpdate(
                request.ownerClientLocation(), current.clientLocationCode())
            : authoritativeClients.ownerClientLocation();
    String agentLocation =
        sameText(authoritativeClients.agentClientNumber(), current.agentNumber())
            ? mergeSubmittedLocationUpdate(
                request.agentClientLocation(), current.agentLocationCode())
            : authoritativeClients.agentClientLocation();
    return new PermitClientBinding(
        authoritativeClients.ownerClientNumber(),
        ownerLocation,
        authoritativeClients.agentClientNumber(),
        agentLocation);
  }

  private String mergeSubmittedLocationUpdate(String submitted, String current) {
    String submittedLocation = trimToNull(submitted);
    return submittedLocation == null ? current : submittedLocation;
  }

  // An agent is added to a permit without one, or the saved agent is removed by a submitted
  // blank. A different agent replacing the saved one is neither.
  private boolean addsOrRemovesAgent(PermitMutationRequestDto request, PermitMutationRow current) {
    String submittedAgent = trimToNull(request.agentClientNumber());
    return trimToNull(current.agentNumber()) == null
        ? submittedAgent != null
        : request.agentClientNumber() != null && submittedAgent == null;
  }

  private void validateClientBinding(
      ValidatedExemptionBinding exemption, String ownerClientNumber, List<String> errors) {
    if (!EXEMPTION_TYPE_MINISTERIAL.equalsIgnoreCase(exemption.exemptionTypeCode())) {
      return;
    }

    String submittedOwner = trimToNull(ownerClientNumber);
    String exemptionOwner = trimToNull(exemption.detail().ownerClientNumber());
    if (submittedOwner != null && !submittedOwner.equals(exemptionOwner)) {
      errors.add("The permit owner does not match the selected exemption.");
    }
  }

  private List<Long> validatePermitCreationEligibility(
      ValidatedExemptionBinding exemption, List<String> errors) {
    String statusCode = normalizeCode(exemption.detail().exemptionStatusCode());
    if (!EXEMPTION_STATUS_ACTIVE.equals(statusCode)) {
      errors.add("A new permit can only be created from an active exemption.");
      return List.of();
    }
    if (!isApplicationBackedExemptionType(exemption.exemptionTypeCode())) {
      return List.of();
    }

    String exemptionNumber = exemption.detail().exemptionNumber();
    String exemptionTypeDescription =
        EXEMPTION_TYPE_ORDER_IN_COUNCIL.equalsIgnoreCase(exemption.exemptionTypeCode())
            ? "Order in Council"
            : "Ministerial";
    List<Long> applicationNumbers =
        repository.findApplicationNumbersByExemptionNumberRequired(exemptionNumber);
    if (applicationNumbers.isEmpty()) {
      errors.add(
          "A "
              + exemptionTypeDescription
              + " exemption must have at least one linked application before a permit can be created.");
      return List.of();
    }

    return applicationNumbers;
  }

  private void validateOicApplicationBinding(
      ValidatedExemptionBinding exemption,
      Long oicApplicationNumber,
      boolean rejectForMinisterial,
      List<String> errors) {
    if (oicApplicationNumber == null) {
      return;
    }
    if (rejectForMinisterial && !exemption.blanketOic()) {
      errors.add("An OIC application can only be linked to a Blanket OIC exemption.");
      return;
    }

    if (!isOicApplicationBoundToExemption(
        oicApplicationNumber, exemption.detail().exemptionNumber())) {
      errors.add("The OIC application does not belong to the selected exemption.");
    }
  }

  private static boolean isApplicationBackedExemptionType(String exemptionTypeCode) {
    return EXEMPTION_TYPE_MINISTERIAL.equalsIgnoreCase(exemptionTypeCode)
        || EXEMPTION_TYPE_ORDER_IN_COUNCIL.equalsIgnoreCase(exemptionTypeCode);
  }

  private boolean isOicApplicationBoundToExemption(
      Long applicationNumber, String exemptionNumber) {
    String normalizedExemptionNumber = trimToNull(exemptionNumber);
    if (applicationNumber == null
        || applicationNumber < 1
        || normalizedExemptionNumber == null) {
      return false;
    }
    return repository
        .findApplicationInfoByNumber(applicationNumber)
        .filter(
            application ->
                normalizedExemptionNumber.equalsIgnoreCase(
                    trimToNull(application.exemptionNumber()))
                    && "Y".equals(trimToNull(application.oicIndicator())))
        .isPresent();
  }

  // Stored package identifiers are exact Oracle keys, including any padding.
  private String preservePackageNumber(String value) {
    return value == null || value.isBlank() ? null : value;
  }

  private PermitMutationRpcResponseDto failureMutationResponse(List<String> errors, Long permitNumber) {
    return new PermitMutationRpcResponseDto(
        false, "", errors, List.of(), permitNumber, null, null, null, null, null);
  }

  private PermitMutationRpcResponseDto validationFailureResponse(
      ValidationResult validation, Long permitNumber) {
    PermitMutationRow permit = validation == null ? null : validation.permit();
    return new PermitMutationRpcResponseDto(
        false,
        "",
        validation == null ? List.of("Permit validation failed.") : validation.errors(),
        validation == null ? List.of() : validation.warnings(),
        permitNumber,
        permit == null ? null : permit.permitStatusCode(),
        permit == null ? null : permit.receiptNumber(),
        false,
        false,
        null);
  }

  private PermitPersistenceRpcResponseDto failurePersistenceResponse(
      List<String> errors, Long permitNumber) {
    return new PermitPersistenceRpcResponseDto(false, "", errors, List.of(), permitNumber);
  }

  // Scale rows and existing applications stay changeable while a permit is Payment pending.
  private boolean isScaleAttachmentLockedStatus(String permitStatusCode) {
    String normalized = trimToNull(permitStatusCode);
    return EXPORT_PERMIT_STATUS_COMPLETE.equalsIgnoreCase(normalized)
        || EXPORT_PERMIT_STATUS_EXPIRED.equalsIgnoreCase(normalized)
        || EXPORT_PERMIT_STATUS_CANCELLED.equalsIgnoreCase(normalized);
  }

  // New applications are added only while a permit is Active.
  private boolean isApplicationAdditionLockedStatus(String permitStatusCode) {
    return isScaleAttachmentLockedStatus(permitStatusCode)
        || EXPORT_PERMIT_STATUS_PAYMENT_PENDING.equalsIgnoreCase(trimToNull(permitStatusCode));
  }

  private List<String> validateApplicationAssociationRequest(
      Long permitNumber, String userId, List<Long> applicationNumbers) {
    List<String> errors = new ArrayList<>();
    if (userId == null) {
      errors.add("A valid user identifier is required.");
    }
    if (permitNumber == null || permitNumber < 1) {
      errors.add("A valid permit number is required.");
    }
    if (applicationNumbers == null || applicationNumbers.isEmpty()) {
      errors.add("Select at least one application.");
    }
    if (!errors.isEmpty()) {
      return errors;
    }

    Optional<PermitMutationRow> existing = repository.findPermitMutationByPermitNumber(permitNumber);
    if (existing.isEmpty()) {
      return List.of("Permit not found.");
    }
    PermitMutationRow permit = existing.get();
    if (isBlanketOicPermit(permit)) {
      return List.of(BLANKET_OIC_APPLICATION_ASSOCIATION_MESSAGE);
    }
    if (isApplicationAdditionLockedStatus(permit.permitStatusCode())) {
      return List.of(APPLICATION_ADDITION_LOCKED_MESSAGE);
    }

    String exemptionNumber = trimToNull(permit.exemptionNumber());
    if (exemptionNumber == null) {
      return List.of("Permit exemption is unavailable.");
    }
    Set<Long> eligibleApplicationNumbers =
        new HashSet<>(repository.findApplicationNumbersByExemptionNumberRequired(exemptionNumber));
    List<Long> ineligibleApplications =
        applicationNumbers.stream()
            .filter(applicationNumber -> !eligibleApplicationNumbers.contains(applicationNumber))
            .toList();
    if (!ineligibleApplications.isEmpty()) {
      return List.of(
          "Applications are not eligible for this permit: "
              + ineligibleApplications.stream()
                  .map(String::valueOf)
                  .collect(java.util.stream.Collectors.joining(", "))
              + ".");
    }
    return List.of();
  }

  private Set<PackageCandidateRow> findEligibleScalePackages(
      PermitMutationRow permit, boolean blanketOic) {
    if (blanketOic) {
      return repository.findPackageNumbersByOicPermitNumber(permit.permitNumber()).stream()
          .map(packageNumber -> new PackageCandidateRow(permit.oicApplicationNumber(), packageNumber))
          .collect(java.util.stream.Collectors.toSet());
    }

    String exemptionNumber = trimToNull(permit.exemptionNumber());
    if (exemptionNumber == null) {
      return Set.of();
    }
    return new HashSet<>(repository.findPackagesByExemptionNumberRequired(exemptionNumber));
  }

  private boolean updateScalePermitAssignment(
      ScaleMutationRow scale, Long permitNumber, String userId) {
    return scale != null
        && repository.updateScaleDetail(scalePermitAssignment(scale, permitNumber), userId);
  }

  /**
   * With {@code runFeeRecalc} the row goes through UPDATE_SCALE and its full-permit fee recalc.
   * Without it the row gets the same audit row and update, and a later row's recalc refreshes it.
   */
  private boolean attachScaleToPermit(
      ScaleMutationRow scale, Long permitNumber, String userId, boolean runFeeRecalc) {
    if (runFeeRecalc) {
      return updateScalePermitAssignment(scale, permitNumber, userId);
    }
    return scale != null
        && repository.updateScaleDetailWithoutFeeRecalc(
            scalePermitAssignment(scale, permitNumber), userId);
  }

  /**
   * SET_FIL_CALULATED_VALUES refreshes only one row per timber mark, species, grade and package.
   * When rows on the permit after this save share that key, a single final recalc would leave the
   * others stale, so the save keeps legacy's recalc after every row. Read after the save's removals.
   */
  private boolean recalcFeesAfterEveryRow(Long permitNumber, List<ScaleMutationRow> attachingScales) {
    if (attachingScales.size() < 2) {
      return false;
    }
    if (auditsARowAnEarlierRecalcRefreshed(permitNumber, attachingScales)) {
      return true;
    }
    // Stored rows by their exact ID, incoming rows by the ID their write matches, so two physical
    // rows never merge into one here.
    Map<String, FeeRecalcKey> keyByScaleId = new HashMap<>();
    for (ScaleFeeKeyRow row : repository.findScaleFeeKeysByPermitNumber(permitNumber)) {
      keyByScaleId.put(
          row.scaleDetailId(),
          FeeRecalcKey.of(
              row.timberMark(), row.exportSpeciesCode(), row.exportGradeCode(), row.packageNumber()));
    }
    for (ScaleMutationRow scale : attachingScales) {
      keyByScaleId.put(
          PermitRpcRepository.scaleDetailWriteKey(scale.scaleDetailId()),
          FeeRecalcKey.of(
              scale.timberMark(),
              scale.exportSpeciesCode(),
              scale.exportGradeCode(),
              scale.packageNumber()));
    }
    return new HashSet<>(keyByScaleId.values()).size() < keyByScaleId.size();
  }

  /**
   * True when a row after the first is already on the permit, or repeats an earlier row. Legacy's
   * earlier recalc refreshed that row before its UPDATE_SCALE copied it to the audit table.
   */
  private static boolean auditsARowAnEarlierRecalcRefreshed(
      Long permitNumber, List<ScaleMutationRow> attachingScales) {
    Set<String> earlierRows = new HashSet<>();
    for (int index = 0; index < attachingScales.size(); index++) {
      ScaleMutationRow scale = attachingScales.get(index);
      String writeKey = PermitRpcRepository.scaleDetailWriteKey(scale.scaleDetailId());
      if (index > 0
          && (permitNumber.equals(scale.exportPermitDetailNumber())
              || earlierRows.contains(writeKey))) {
        return true;
      }
      earlierRows.add(writeKey);
    }
    return false;
  }

  /** Trimmed, so keys Oracle compares as different can only match here, never the reverse. */
  private record FeeRecalcKey(
      String timberMark, String speciesCode, String gradeCode, String packageNumber) {
    static FeeRecalcKey of(
        String timberMark, String speciesCode, String gradeCode, String packageNumber) {
      return new FeeRecalcKey(
          trimToNull(timberMark),
          trimToNull(speciesCode),
          trimToNull(gradeCode),
          trimToNull(packageNumber));
    }
  }

  private static ScaleMutationRecord scalePermitAssignment(
      ScaleMutationRow scale, Long permitNumber) {
    return new ScaleMutationRecord(
        scale.scaleDetailId(),
        scale.timberMark(),
        scale.piecesCount(),
        scale.speciesGradeVolume(),
        scale.packageNumber(),
        scale.exportSpeciesCode(),
        scale.exportGradeCode(),
        permitNumber,
        scale.entryUserId(),
        scale.entryTimestamp());
  }

  private boolean isBlanketOicPermit(PermitMutationRow permit) {
    if (permit == null) {
      return false;
    }
    String exemptionNumber = trimToNull(permit.exemptionNumber());
    return exemptionNumber != null
        && repository
            .findExemptionTypeCode(exemptionNumber)
            .map(EXEMPTION_TYPE_BLANKET_OIC::equalsIgnoreCase)
            .orElse(false);
  }

  /**
   * A Blanket OIC permit takes its age class and product type from its first package by number,
   * the one legacy selected by default. Both are blank while the permit has no package.
   */
  private PackageClassification blanketOicPackageClassification(Long permitNumber) {
    return repository.findPackageNumbersByOicPermitNumber(permitNumber).stream()
        .findFirst()
        .flatMap(repository::findPackageInfoByPackageNumber)
        .map(
            packageInfo ->
                new PackageClassification(
                    trimToNull(packageInfo.growthTypeCode()),
                    trimToNull(packageInfo.productTypeCode())))
        .orElse(new PackageClassification(null, null));
  }

  private record PackageClassification(String growthTypeCode, String productTypeCode) {}

  private boolean updatePermitTotals(Long permitNumber, String userId) {
    return updatePermitTotals(permitNumber, userId, null);
  }

  private boolean updatePermitTotals(
      Long permitNumber, String userId, LocalDate feeMaskEffectiveDate) {
    Optional<PermitMutationRow> existing = repository.findPermitMutationByPermitNumber(permitNumber);
    if (existing.isEmpty()) {
      return false;
    }

    List<PermitScaleDetailRow> permitScales = repository.findScaleDetailsByPermitNumber(permitNumber);
    double totalVolume =
        permitScales.stream().mapToDouble(PermitScaleDetailRow::speciesGradeVolume).sum();
    long totalPieces = permitScales.stream().mapToLong(PermitScaleDetailRow::piecesCount).sum();

    PermitMutationRow current = existing.get();
    Double currentVolume = firstNonNull(current.permitVolume(), 0.0d);
    Long currentPieces = firstNonNull(current.numberOfPieces(), 0L);
    if (Double.compare(currentVolume, totalVolume) == 0 && currentPieces == totalPieces) {
      return true;
    }

    PermitMutationRow updated =
        new PermitMutationRow(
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
            totalVolume,
            totalPieces,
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
    return repository.updatePermitDetail(updated, userId, feeMaskEffectiveDate);
  }

  private boolean updateLinkedApplicationStatusesForPermitTransition(
      Long permitNumber, String previousStatus, String targetStatus, String userId) {
    String normalizedPrevious = normalizeCode(previousStatus);
    String normalizedTarget = normalizeCode(targetStatus);

    String requiredApplicationStatus;
    String newApplicationStatus;
    if ((EXPORT_PERMIT_STATUS_COMPLETE.equals(normalizedPrevious)
            || EXPORT_PERMIT_STATUS_ACTIVE.equals(normalizedPrevious))
        && EXPORT_PERMIT_STATUS_CANCELLED.equals(normalizedTarget)) {
      // Cancelling returns every permitted application to exempted, whatever other permits it is
      // on. Applications stay permitted when a payment-pending permit is cancelled.
      requiredApplicationStatus = APPLICATION_STATUS_PERMITTED;
      newApplicationStatus = APPLICATION_STATUS_EXEMPTED;
    } else if ((EXPORT_PERMIT_STATUS_CANCELLED.equals(normalizedPrevious)
            || EXPORT_PERMIT_STATUS_ACTIVE.equals(normalizedPrevious))
        && (EXPORT_PERMIT_STATUS_COMPLETE.equals(normalizedTarget)
            || EXPORT_PERMIT_STATUS_PAYMENT_PENDING.equals(normalizedTarget))) {
      requiredApplicationStatus = APPLICATION_STATUS_EXEMPTED;
      newApplicationStatus = APPLICATION_STATUS_PERMITTED;
    } else {
      return true;
    }

    // An application in any other status is left as it is.
    for (Long applicationNumber :
        repository.findApplicationNumbersByPermitNumberRequired(permitNumber)) {
      Optional<String> currentStatus =
          repository.findApplicationStatusCodeByNumber(applicationNumber);
      if (currentStatus.isEmpty()) {
        return false;
      }
      if (!requiredApplicationStatus.equals(normalizeCode(currentStatus.get()))) {
        continue;
      }
      if (!transitionApplicationStatus(
          applicationNumber,
          requiredApplicationStatus,
          newApplicationStatus,
          userId)) {
        return false;
      }
    }
    return true;
  }

  private boolean synchronizePermitTransitionState(
      PermitMutationRow previous, PermitMutationRow target, String userId) {
    // The hidden application is created with the permit's current client locations on first package.
    if (isBlanketOicPermit(target)
        && target.oicApplicationNumber() != null
        && (!java.util.Objects.equals(
                trimToNull(previous.clientNumber()), trimToNull(target.clientNumber()))
            || !java.util.Objects.equals(
                trimToNull(previous.clientLocationCode()),
                trimToNull(target.clientLocationCode())))) {
      Long applicationNumber = target.oicApplicationNumber();
      if (applicationDetailsRpcService == null
          || !applicationDetailsRpcService.synchronizeApplicationOwner(
              applicationNumber,
              target.clientNumber(),
              target.clientLocationCode(),
              userId)) {
        return false;
      }
    }

    String targetStatus = normalizeCode(target.permitStatusCode());
    boolean volumeMayChange =
        EXPORT_PERMIT_STATUS_ACTIVE.equals(targetStatus)
            || EXPORT_PERMIT_STATUS_PAYMENT_PENDING.equals(targetStatus)
            || EXPORT_PERMIT_STATUS_COMPLETE.equals(targetStatus);

    List<String> packageNumbers =
        repository.findPackageNumbersByPermitNumberRequired(target.permitNumber()).stream()
            .filter(packageNumber -> preservePackageNumber(packageNumber) != null)
            .distinct()
            .sorted()
            .toList();
    for (String packageNumber : packageNumbers) {
      PackageInfoRow packageInfo =
          repository.findPackageInfoByPackageNumber(packageNumber).orElse(null);
      if (packageInfo == null || packageInfo.applicationNumber() == null) {
        return false;
      }
      ApplicationInfoRow application =
          repository.findApplicationInfoByNumber(packageInfo.applicationNumber()).orElse(null);
      if (application == null) {
        return false;
      }
      // An application on no exemption has no package data to synchronize.
      if (trimToNull(application.exemptionNumber()) == null) {
        continue;
      }
      String exemptionType =
          repository.findExemptionTypeCode(application.exemptionNumber()).orElse(null);
      if (trimToNull(exemptionType) == null) {
        return false;
      }
      // OIC packages keep their volume and classification on permit saves, as legacy did.
      boolean ministerial = EXEMPTION_TYPE_MINISTERIAL.equalsIgnoreCase(exemptionType);
      boolean blanketOic = EXEMPTION_TYPE_BLANKET_OIC.equalsIgnoreCase(exemptionType);
      boolean synchronizePackage =
          ministerial
              || (blanketOic && EXPORT_PERMIT_STATUS_COMPLETE.equals(targetStatus));
      if (!synchronizePackage) {
        continue;
      }

      if (applicationDetailsRpcService == null) {
        return false;
      }

      Double derivedPackageVolume = null;
      if (!ministerial || volumeMayChange) {
        derivedPackageVolume =
            repository.findScaleDetailsByPackageNumber(packageNumber).stream()
                .filter(
                    scale ->
                        target.permitNumber().toString().equals(
                            trimToNull(scale.exportPermitDetailNumber())))
                .mapToDouble(PermitScaleDetailRow::speciesGradeVolume)
                .sum();
      }
      boolean synchronizedPackage =
          ministerial
              ? applicationDetailsRpcService.synchronizePackageForPermitTransition(
                  packageNumber,
                  derivedPackageVolume,
                  application.growthTypeCode(),
                  application.productTypeCode(),
                  userId)
              : applicationDetailsRpcService.synchronizePackageVolumeForPermitTransition(
                  packageNumber, derivedPackageVolume, userId);
      if (!synchronizedPackage) {
        return false;
      }
    }
    return true;
  }

  private boolean requiresInvoiceOrchestration(String previousStatus, String targetStatus) {
    return isEnteringInvoiceStatus(previousStatus, targetStatus)
        || isLeavingInvoiceStatus(previousStatus, targetStatus);
  }

  private boolean isEnteringInvoiceStatus(String previousStatus, String targetStatus) {
    String normalizedPrevious = normalizeCode(previousStatus);
    String normalizedTarget = normalizeCode(targetStatus);
    return (EXPORT_PERMIT_STATUS_CANCELLED.equals(normalizedPrevious)
            || EXPORT_PERMIT_STATUS_ACTIVE.equals(normalizedPrevious))
        && (EXPORT_PERMIT_STATUS_COMPLETE.equals(normalizedTarget)
            || EXPORT_PERMIT_STATUS_PAYMENT_PENDING.equals(normalizedTarget));
  }

  private boolean isLeavingInvoiceStatus(String previousStatus, String targetStatus) {
    String normalizedPrevious = normalizeCode(previousStatus);
    String normalizedTarget = normalizeCode(targetStatus);
    return (EXPORT_PERMIT_STATUS_COMPLETE.equals(normalizedPrevious)
            || EXPORT_PERMIT_STATUS_PAYMENT_PENDING.equals(normalizedPrevious))
        && (EXPORT_PERMIT_STATUS_CANCELLED.equals(normalizedTarget)
            || EXPORT_PERMIT_STATUS_ACTIVE.equals(normalizedTarget));
  }

  private boolean isInvoicedPermitStatus(String status) {
    String normalized = normalizeCode(status);
    return EXPORT_PERMIT_STATUS_COMPLETE.equals(normalized)
        || EXPORT_PERMIT_STATUS_PAYMENT_PENDING.equals(normalized);
  }

  // A stored override fee of 0 means no override.
  private static Double enabledOverrideFee(Double overrideFee) {
    return overrideFee != null && overrideFee > 0.0d ? overrideFee : null;
  }

  private boolean hasFeeOverrideDelta(PermitMutationRow current, PermitMutationRow target) {
    return !java.util.Objects.equals(
            enabledOverrideFee(current.overrideFee()), enabledOverrideFee(target.overrideFee()))
        || !java.util.Objects.equals(current.overrideComment(), target.overrideComment());
  }

  // The destination country and Blanket OIC request totals stay editable after invoicing. While
  // the permit is Payment pending the receipt number can be saved with the status left at
  // Payment pending or completed, and the agent can be added, removed or replaced, but a kept
  // agent's location stays fixed. An application-backed permit saved as Active takes its owner
  // and agent from its first application, so a client replaced that way is not compared; a client
  // that stays the same keeps its location fixed.
  private boolean hasInvoiceMaterialDelta(
      PermitMutationRow current, PermitMutationRow target, boolean applicationBackedPermit) {
    boolean paymentPending =
        EXPORT_PERMIT_STATUS_PAYMENT_PENDING.equals(normalizeCode(current.permitStatusCode()));
    boolean receiptMayChange =
        isPaymentPendingCompletion(current, target)
            || (paymentPending
                && EXPORT_PERMIT_STATUS_PAYMENT_PENDING.equals(
                    normalizeCode(target.permitStatusCode())));
    boolean clientsFromApplication =
        applicationBackedPermit
            && EXPORT_PERMIT_STATUS_ACTIVE.equals(normalizeCode(target.permitStatusCode()));
    boolean agentChanged = hasStringChanged(current.agentNumber(), target.agentNumber());
    return hasStringChanged(current.exemptionNumber(), target.exemptionNumber())
        || !java.util.Objects.equals(current.orgUnitNo(), target.orgUnitNo())
        || !java.util.Objects.equals(current.applicationDate(), target.applicationDate())
        || !java.util.Objects.equals(current.permitIssueDate(), target.permitIssueDate())
        || !java.util.Objects.equals(current.expiryDate(), target.expiryDate())
        || (!receiptMayChange && hasStringChanged(current.receiptNumber(), target.receiptNumber()))
        || !java.util.Objects.equals(current.permitVolume(), target.permitVolume())
        || !java.util.Objects.equals(current.numberOfPieces(), target.numberOfPieces())
        || (clientsFromApplication
            ? (!hasStringChanged(current.clientNumber(), target.clientNumber())
                    && hasStringChanged(current.clientLocationCode(), target.clientLocationCode()))
                || (!agentChanged
                    && hasStringChanged(current.agentLocationCode(), target.agentLocationCode()))
            : (hasStringChanged(current.clientNumber(), target.clientNumber())
                || hasStringChanged(current.clientLocationCode(), target.clientLocationCode())
                || (agentChanged
                    ? !paymentPending
                    : hasStringChanged(current.agentLocationCode(), target.agentLocationCode()))))
        || hasStringChanged(current.growthTypeCode(), target.growthTypeCode())
        || hasStringChanged(current.productTypeCode(), target.productTypeCode())
        || !java.util.Objects.equals(
            current.oicApplicationNumber(), target.oicApplicationNumber());
  }

  private boolean hasInvoicePolicyContextDelta(
      PermitMutationRow current, PermitMutationRow target) {
    return hasStringChanged(current.countryCode(), target.countryCode())
        || hasStringChanged(current.exemptionNumber(), target.exemptionNumber())
        || !java.util.Objects.equals(current.orgUnitNo(), target.orgUnitNo())
        || !java.util.Objects.equals(current.applicationDate(), target.applicationDate())
        || hasStringChanged(current.clientNumber(), target.clientNumber())
        || hasStringChanged(current.clientLocationCode(), target.clientLocationCode())
        || hasStringChanged(current.agentNumber(), target.agentNumber())
        || hasStringChanged(current.agentLocationCode(), target.agentLocationCode());
  }

  private boolean targetOrganizationMatchesLinkedApplications(PermitMutationRow target) {
    if (target == null || target.permitNumber() == null || target.orgUnitNo() == null) {
      return false;
    }
    try {
      java.util.SortedSet<Long> applicationNumbers =
          new java.util.TreeSet<>(
              repository.findApplicationNumbersByPermitNumberRequired(
                  target.permitNumber()));
      if (target.oicApplicationNumber() != null) {
        if (target.oicApplicationNumber() < 1) {
          return false;
        }
        applicationNumbers.add(target.oicApplicationNumber());
      }
      for (Long applicationNumber : applicationNumbers) {
        ApplicationInfoRow application =
            repository.findApplicationInfoByNumber(applicationNumber).orElse(null);
        if (application == null
            || !target.orgUnitNo().equals(application.orgUnitNo())
            || !sameIgnoreCase(
                target.exemptionNumber(), application.exemptionNumber())) {
          return false;
        }
      }
      return true;
    } catch (RuntimeException ex) {
      LOGGER.warn(
          "event=lexis_permit_mutation operation=verify_linked_organizations outcome=failed permitFingerprint={} failureType={}",
          fingerprint(Long.toString(target.permitNumber())),
          exceptionType(ex));
      return false;
    }
  }

  private boolean isPaymentPendingCompletion(
      PermitMutationRow current, PermitMutationRow target) {
    return EXPORT_PERMIT_STATUS_PAYMENT_PENDING.equals(
            normalizeCode(current.permitStatusCode()))
        && EXPORT_PERMIT_STATUS_COMPLETE.equals(normalizeCode(target.permitStatusCode()))
        && trimToNull(current.receiptNumber()) == null
        && trimToNull(target.receiptNumber()) != null
        && java.util.Objects.equals(
            current.permitIssueDate(), target.permitIssueDate());
  }

  private PermitInvoiceOrchestrationService.TransitionResult orchestrateInvoiceTransition(
      PermitInvoiceOrchestrationService service,
      PermitMutationRow previous,
      PermitMutationRow target,
      String userId) {
    try {
      InvoiceSnapshots invoiceSnapshots =
          isEnteringInvoiceStatus(
                  previous.permitStatusCode(), target.permitStatusCode())
              ? buildPermitInvoiceSnapshots(target)
              : null;
      PermitInvoiceOrchestrationService.TransitionResult result =
          service.orchestrate(
              new PermitInvoiceOrchestrationService.Transition(
                  target.permitNumber(),
                  previous.permitStatusCode(),
                  target.permitStatusCode(),
                  target.countryCode(),
                  target.exemptionNumber(),
                  target.orgUnitNo(),
                  target.clientNumber(),
                  target.clientLocationCode(),
                  target.receiptNumber(),
                  invoiceSnapshots == null ? null : invoiceSnapshots.internalInvoice(),
                  invoiceSnapshots == null ? null : invoiceSnapshots.gbmsInvoice()),
              userId);
      if (result == null || !result.success()) {
        LOGGER.warn(
            "event=lexis_permit_invoice operation=orchestrate outcome=rejected permitFingerprint={} fromStatus={} toStatus={} resultState={}",
            fingerprint(Long.toString(target.permitNumber())),
            controlSafe(previous.permitStatusCode()),
            controlSafe(target.permitStatusCode()),
            result == null ? "missing" : "failed");
        return result == null
            ? PermitInvoiceOrchestrationService.TransitionResult.failed(
                "Unable to coordinate the permit invoice status change.")
            : result;
      }
      return result;
    } catch (RuntimeException ex) {
      LOGGER.warn(
          "event=lexis_permit_invoice operation=orchestrate outcome=failed permitFingerprint={} fromStatus={} toStatus={} failureType={}",
          fingerprint(Long.toString(target.permitNumber())),
          controlSafe(previous.permitStatusCode()),
          controlSafe(target.permitStatusCode()),
          exceptionType(ex));
      return PermitInvoiceOrchestrationService.TransitionResult.failed(
          ex instanceof OracleInternalPermitInvoiceService.InvoiceBlockedException
              ? ex.getMessage()
              : "Unable to coordinate the permit invoice status change.");
    }
  }

  private boolean supportsInvoiceDestination(
      PermitInvoiceOrchestrationService service, String countryCode) {
    try {
      return service.supportsCountry(countryCode);
    } catch (RuntimeException ex) {
      LOGGER.warn(
          "event=lexis_permit_invoice operation=destination_check outcome=failed country={} failureType={}",
          controlSafe(countryCode),
          exceptionType(ex));
      return false;
    }
  }

  private InvoiceSnapshots buildPermitInvoiceSnapshots(PermitMutationRow permit) {
    if (permit == null || permit.permitNumber() == null || permit.permitNumber() < 1) {
      throw new DataRetrievalFailureException(
          "A valid permit is required for invoicing.");
    }
    if (permit.applicationDate() == null) {
      throw new OracleInternalPermitInvoiceService.InvoiceBlockedException(
          "Enter a submit date on the Permit tab before completing the permit.");
    }
    if (trimToNull(permit.countryCode()) == null) {
      throw new OracleInternalPermitInvoiceService.InvoiceBlockedException(
          "Select a destination country on the Shipping tab before completing the permit.");
    }

    List<PermitScaleDetailRow> scales =
        repository.findScaleDetailsByPermitNumber(permit.permitNumber());
    if (scales == null || scales.isEmpty()) {
      throw new DataRetrievalFailureException(
          "At least one permit scale is required for invoicing.");
    }

    boolean canadian = isCanadaCountryCode(permit.countryCode());
    FeeCalculationContext context = buildFeeContext(permit);
    String expectedPermitNumber = permit.permitNumber().toString();
    List<InternalInvoiceDetail> details = new ArrayList<>(scales.size());
    Set<String> scaleIds = new HashSet<>();
    Map<Long, ApplicationInfoRow> applicationByNumber = new HashMap<>();
    Set<String> packageNumbers = new LinkedHashSet<>();
    Map<String, BigDecimal> packageTotals = new LinkedHashMap<>();
    BigDecimal total = BigDecimal.ZERO;
    for (PermitScaleDetailRow scale : scales) {
      String scaleId = scale == null ? null : trimToNull(scale.exportScaleDetailId());
      String packageNumber = scale == null ? null : preservePackageNumber(scale.packageNumber());
      // Unmanufactured scales have no timber mark, and a 0.0 volume is invoiced as is.
      if (scale == null
          || !expectedPermitNumber.equals(trimToNull(scale.exportPermitDetailNumber()))
          || scaleId == null
          || !scaleIds.add(scaleId)
          || trimToNull(scale.exportSpeciesCode()) == null
          || trimToNull(scale.exportGradeCode()) == null
          || !Double.isFinite(scale.speciesGradeVolume())
          || scale.speciesGradeVolume() < 0.0d
          || (!canadian && packageNumber == null)) {
        throw new DataRetrievalFailureException(
            "Oracle returned an invalid scale for permit invoicing.");
      }
      Long applicationNumber = scale.applicationNumber();
      if (applicationNumber == null || applicationNumber < 1) {
        throw new DataRetrievalFailureException(
            "A scale application is required for internal permit invoicing.");
      }
      applicationByNumber.computeIfAbsent(
          applicationNumber,
          key ->
              repository
                  .findApplicationInfoByNumber(key)
                  .orElseThrow(
                      () ->
                          new DataRetrievalFailureException(
                              "The scale application was unavailable for invoicing.")));

      BigDecimal amount = calculateRoundedFeeForScale(scale, context);
      BigDecimal amvRate =
          getAverageMarketValueForScale(scale, context).setScale(2, RoundingMode.HALF_UP);
      BigDecimal feePolicyAdmin =
          context.fixedExemptionRate() == null
              ? context.feePolicyPercentIncrease()
              : BigDecimal.ZERO;
      BigDecimal feePercentage = invoiceFeePercentage(scale, context);
      details.add(
          new InternalInvoiceDetail(
              trimToNull(scale.timberMark()),
              normalizeCode(scale.exportSpeciesCode()),
              normalizeCode(scale.exportGradeCode()),
              BigDecimal.valueOf(scale.speciesGradeVolume()),
              amount,
              amvRate,
              feePolicyAdmin,
              feePercentage));
      total = total.add(amount);
      if (packageNumber != null) {
        packageNumbers.add(packageNumber);
        packageTotals.merge(packageNumber, amount, BigDecimal::add);
      }
    }

    String ownerClientNumber = trimToNull(permit.clientNumber());
    String ownerClientLocationCode = trimToNull(permit.clientLocationCode());
    String billingClientNumber =
        canadian
            ? firstNonNull(trimToNull(permit.agentNumber()), ownerClientNumber)
            : ownerClientNumber;
    String billingClientLocationCode =
        canadian
            ? firstNonNull(trimToNull(permit.agentLocationCode()), ownerClientLocationCode)
            : ownerClientLocationCode;
    if (billingClientNumber == null
        || billingClientLocationCode == null
        || permit.orgUnitNo() == null
        || permit.orgUnitNo() < 1) {
      throw new DataRetrievalFailureException(
          "Permit billing client or organization data was unavailable for invoicing.");
    }

    BigDecimal permitOverride =
        permit.overrideFee() == null ? BigDecimal.ZERO : BigDecimal.valueOf(permit.overrideFee());
    BigDecimal invoiceTotal;
    if (shouldMaskFees(permit.countryCode(), permit.applicationDate())) {
      invoiceTotal = BigDecimal.ZERO;
    } else if (!canadian && permitOverride.compareTo(BigDecimal.ZERO) > 0) {
      invoiceTotal = permitOverride;
    } else {
      invoiceTotal = total;
    }
    String ackMask = canadian ? null : gbmsAckMask(permit.orgUnitNo());
    InternalInvoiceSnapshot internal =
        new InternalInvoiceSnapshot(
            invoiceTotal,
            billingClientNumber,
            billingClientLocationCode,
            context.fixedExemptionRate() == null
                ? BigDecimal.ZERO
                : context.fixedExemptionRate(),
            permitOverride,
            permit.orgUnitNo(),
            permit.orgUnitNo(),
            ackMask,
            details);
    if (canadian) {
      return new InvoiceSnapshots(internal, null);
    }
    if (permit.permitIssueDate() == null || packageNumbers.isEmpty()) {
      throw new DataRetrievalFailureException(
          "Permit issue date or package data was unavailable for GBMS invoicing.");
    }

    List<GbmsInvoiceLine> lines = new ArrayList<>();
    if (permitOverride.compareTo(BigDecimal.ZERO) > 0
        || (context.fixedExemptionRate() != null
            && context.fixedExemptionRate().compareTo(BigDecimal.ZERO) > 0)) {
      lines.add(
          new GbmsInvoiceLine(
              invoiceTotal,
              truncateLegacyText("PKGS: " + String.join(", ", packageNumbers), 38)));
    } else {
      for (Map.Entry<String, BigDecimal> entry : packageTotals.entrySet()) {
        lines.add(
            new GbmsInvoiceLine(
                entry.getValue(),
                truncateLegacyText("PACKAGE " + entry.getKey(), 38)));
      }
    }

    String notation =
        "EXPORT FEES FOR PERMIT "
            + permit.permitNumber()
            + " ISSUED "
            + permit.permitIssueDate().format(DateTimeFormatter.ISO_LOCAL_DATE);
    if (trimToNull(permit.receiptNumber()) != null) {
      notation += " RN:" + trimToNull(permit.receiptNumber());
    }
    GbmsInvoiceSnapshot gbms =
        new GbmsInvoiceSnapshot(
            invoiceTotal,
            ownerClientNumber,
            ownerClientLocationCode,
            permit.orgUnitNo(),
            permit.orgUnitNo(),
            ackMask,
            truncateLegacyText(notation, 62),
            lines);
    return new InvoiceSnapshots(internal, gbms);
  }

  private String gbmsAckMask(Long orgUnitNumber) {
    if (GBMS_COASTAL_ORG_UNITS.contains(orgUnitNumber)) {
      return "FLM";
    }
    if (GBMS_INTERIOR_ORG_UNITS.contains(orgUnitNumber)) {
      return "EXF";
    }
    throw new DataRetrievalFailureException(
        "The permit organization is not supported for GBMS invoicing.");
  }

  private String truncateLegacyText(String value, int maxLength) {
    return value.length() <= maxLength ? value : value.substring(0, maxLength);
  }

  private record InvoiceSnapshots(
      InternalInvoiceSnapshot internalInvoice, GbmsInvoiceSnapshot gbmsInvoice) {}

  private BigDecimal invoiceFeePercentage(
      PermitScaleDetailRow scale, FeeCalculationContext context) {
    if (context.fixedExemptionRate() != null
        || isApplicationUnmanufactured(scale.applicationNumber(), context)
        || !isGeneralCoastalRegion(context.orgUnitNo())
        || DECIDUOUS_SPECIES_CODES.contains(normalizeCode(scale.exportSpeciesCode()))) {
      return BigDecimal.ZERO;
    }
    return rcoFeePercentage(scale.exportSpeciesCode(), scale.exportGradeCode());
  }

  private boolean matchesInsertedPermit(PermitMutationRow row, PermitMutationRow expected) {
    return row != null
        && row.permitNumber() != null
        && row.permitNumber() > 0
        && sameText(row.destinationCompanyName(), expected.destinationCompanyName())
        && sameText(row.transportName(), expected.transportName())
        && java.util.Objects.equals(
            row.estimatedShippingDate(), expected.estimatedShippingDate())
        && sameText(row.otherPortOfExport(), expected.otherPortOfExport())
        && sameText(row.exemptionNumber(), expected.exemptionNumber())
        && java.util.Objects.equals(row.oicApplicationNumber(), expected.oicApplicationNumber())
        && sameText(row.clientNumber(), expected.clientNumber())
        && sameText(row.clientLocationCode(), expected.clientLocationCode())
        && sameText(row.agentNumber(), expected.agentNumber())
        && sameText(row.agentLocationCode(), expected.agentLocationCode())
        && java.util.Objects.equals(row.orgUnitNo(), expected.orgUnitNo())
        && sameText(row.permitStatusCode(), expected.permitStatusCode())
        && sameText(row.countryCode(), expected.countryCode())
        && sameText(row.portOfExportCode(), expected.portOfExportCode())
        && sameText(row.transportTypeCode(), expected.transportTypeCode())
        && sameText(row.scaleMethodCode(), expected.scaleMethodCode())
        && java.util.Objects.equals(row.applicationDate(), expected.applicationDate())
        && java.util.Objects.equals(row.receivedDate(), expected.receivedDate())
        && java.util.Objects.equals(row.permitIssueDate(), expected.permitIssueDate())
        && java.util.Objects.equals(row.expiryDate(), expected.expiryDate())
        && sameText(row.receiptNumber(), expected.receiptNumber())
        && sameNumber(row.permitVolume(), expected.permitVolume())
        && java.util.Objects.equals(row.numberOfPieces(), expected.numberOfPieces())
        && java.util.Objects.equals(row.feeInLieuVolume(), expected.feeInLieuVolume())
        && sameText(row.federalPermitNumber(), expected.federalPermitNumber())
        && sameText(row.remarks(), expected.remarks())
        && java.util.Objects.equals(row.oicRequestPieces(), expected.oicRequestPieces())
        && sameNumber(row.oicRequestVolume(), expected.oicRequestVolume())
        && sameNumber(row.overrideFee(), expected.overrideFee())
        && sameText(row.overrideComment(), expected.overrideComment())
        && sameText(row.growthTypeCode(), expected.growthTypeCode())
        && sameText(row.productTypeCode(), expected.productTypeCode());
  }

  private boolean matchesInsertedBoicScale(
      PermitScaleDetailRow row, BoicScaleMutationRecord expected) {
    return row != null
        && parsePositiveLong(row.exportScaleDetailId()) != null
        && java.util.Objects.equals(row.applicationNumber(), expected.applicationNumber())
        && java.util.Objects.equals(
            parsePositiveLong(row.exportPermitDetailNumber()),
            expected.exportPermitDetailNumber())
        && java.util.Objects.equals(row.packageNumber(), expected.packageNumber())
        && sameText(row.timberMark(), expected.timberMark())
        && sameText(row.exportSpeciesCode(), expected.exportSpeciesCode())
        && sameText(row.exportGradeCode(), expected.exportGradeCode())
        && expected.piecesCount() != null
        && row.piecesCount() == expected.piecesCount()
        && sameNumber(row.speciesGradeVolume(), expected.speciesGradeVolume());
  }

  private boolean sameText(String actual, String expected) {
    return java.util.Objects.equals(trimToNull(actual), trimToNull(expected));
  }

  private boolean sameNumber(Double actual, Double expected) {
    if (actual == null || expected == null) {
      return actual == null && expected == null;
    }
    return BigDecimal.valueOf(actual).compareTo(BigDecimal.valueOf(expected)) == 0;
  }

  private void markRollbackOnly() {
    try {
      TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
    } catch (NoTransactionException ignored) {
      // Direct unit calls do not have a surrounding Spring transaction.
    }
  }

  private boolean hasStringChanged(String stored, String formValue) {
    return !java.util.Objects.equals(trimToNull(stored), trimToNull(formValue));
  }

  private boolean sameIgnoreCase(String first, String second) {
    String normalizedFirst = trimToNull(first);
    String normalizedSecond = trimToNull(second);
    return normalizedFirst == null
        ? normalizedSecond == null
        : normalizedSecond != null && normalizedFirst.equalsIgnoreCase(normalizedSecond);
  }

  private boolean hasDateChanged(LocalDate stored, LocalDate formValue) {
    return !java.util.Objects.equals(stored, formValue);
  }

  private boolean hasLongChanged(Long stored, long formValue) {
    return firstNonNull(stored, 0L) != formValue;
  }

  private long parseLongOrZero(String value) {
    String normalized = trimToNull(value);
    if (normalized == null) {
      return 0L;
    }
    try {
      return Long.parseLong(normalized);
    } catch (NumberFormatException ex) {
      return 0L;
    }
  }

  private String mergeSubmittedText(String submitted, String current) {
    return submitted == null ? current : trimToNull(submitted);
  }

  private LocalDate mergeSubmittedDate(String submitted, LocalDate current) {
    return mergeSubmittedDate(submitted, current, true);
  }

  private LocalDate mergeSubmittedDate(
      String submitted, LocalDate current, boolean clearWhenBlank) {
    if (submitted == null) {
      return current;
    }
    LocalDate parsed = parseDate(submitted);
    return clearWhenBlank ? parsed : firstNonNull(parsed, current);
  }

  private List<String> validateSubmittedPermitDates(PermitMutationRequestDto request) {
    List<String> errors = new ArrayList<>();
    validateSubmittedPermitDate(request.permitSubmitDate(), "Permit submit date", errors);
    validateSubmittedPermitDate(request.permitIssueDate(), "Permit issue date", errors);
    validateSubmittedPermitDate(request.permitExpiryDate(), "Permit expiry date", errors);
    validateSubmittedPermitDate(request.permitRequestDate(), "Permit request date", errors);
    validateSubmittedPermitDate(
        request.estimatedShippingDate(), "Estimated shipping date", errors);
    return List.copyOf(errors);
  }

  private void validateSubmittedPermitDate(
      String value, String label, List<String> errors) {
    String normalized = trimToNull(value);
    if (normalized != null && parseDate(normalized) == null) {
      errors.add(label + " must be a valid date.");
    }
  }

  private boolean isInvalidSubmittedDouble(String submitted, Double parsed) {
    return trimToNull(submitted) != null && parsed == null;
  }

  private void validateRequiredBlanketOicRequestLimitsOnCreate(
      PermitMutationRequestDto request, boolean blanketOic, List<String> errors) {
    if (!blanketOic || request == null) {
      return;
    }
    if (trimToNull(request.oicPermitTotalPieces()) == null) {
      errors.add("Permit request pieces is required.");
    }
    if (trimToNull(request.oicPermitTotalVolume()) == null) {
      errors.add("Permit request volume is required.");
    }
  }

  private void validateBlanketOicRegion(
      String exemptionNumber, Long regionNumber, List<String> errors) {
    List<Long> exemptionRegions =
        exemptionDetailsRpcRepository.findExemptionOrgUnitNumbers(exemptionNumber);
    // Every area group that holds one of the exemption's regions is open to the permit.
    Set<Long> allowedRegions = new HashSet<>();
    if (exemptionRegions != null) {
      for (Long exemptionRegion : exemptionRegions) {
        for (Set<Long> regionGroup : BLANKET_OIC_REGION_GROUPS) {
          if (regionGroup.contains(exemptionRegion)) {
            allowedRegions.addAll(regionGroup);
          }
        }
      }
    }

    if (allowedRegions.isEmpty()) {
      errors.add("No recognized region is available for this exemption.");
    } else if (regionNumber == null || !allowedRegions.contains(regionNumber)) {
      errors.add("The selected region is not available for this exemption.");
    }
  }

  private void validateExplicitBlanketOicRequestLimitClears(
      PermitMutationRequestDto request,
      boolean piecesRequired,
      boolean volumeRequired,
      List<String> errors) {
    if (request == null) {
      return;
    }
    if (piecesRequired
        && request.oicPermitTotalPieces() != null
        && trimToNull(request.oicPermitTotalPieces()) == null) {
      errors.add("Permit request pieces is required.");
    }
    if (volumeRequired
        && request.oicPermitTotalVolume() != null
        && trimToNull(request.oicPermitTotalVolume()) == null) {
      errors.add("Permit request volume is required.");
    }
  }

  private void validateSubmittedOicRequestLimits(
      PermitMutationRequestDto request, boolean blanketOic, List<String> errors) {
    if (request == null) {
      return;
    }

    String submittedPieces = trimToNull(request.oicPermitTotalPieces());
    String submittedVolume = trimToNull(request.oicPermitTotalVolume());
    if (!blanketOic) {
      if (submittedPieces != null || submittedVolume != null) {
        errors.add(
            "Blanket OIC request limits can only be changed on Blanket OIC permits.");
      }
      return;
    }

    if (submittedPieces != null) {
      Long pieces = parseNonNegativeLong(submittedPieces);
      if (pieces == null || pieces > MAX_OIC_REQUEST_PIECES) {
        errors.add(
            "Permit request pieces must be a nonnegative whole number no greater than 9999999999.");
      }
    }

    Double volume = parseDouble(submittedVolume);
    if (submittedVolume == null || volume == null) {
      return;
    }
    if (volume < 0.0d
        || submittedVolume.length() > MAX_OIC_REQUEST_VOLUME_LENGTH
        || !OIC_REQUEST_VOLUME_PATTERN.matcher(submittedVolume).matches()) {
      errors.add(
          "Permit request volume must be a nonnegative number of 9 characters or fewer.");
    }
  }

  private LocalDate parseDate(String value) {
    return parseIsoOrLegacyDate(value);
  }

  /**
   * The exemption balance that scales added to this permit draw on. A cancelled permit reserves
   * nothing, so it has none. Blanket OIC permits don't draw on it, so their scale changes skip it.
   */
  private Optional<BigDecimal> balanceRemainingForAddedScales(PermitMutationRow permit) {
    String exemptionNumber = trimToNull(permit.exemptionNumber());
    if (exemptionNumber == null
        || EXPORT_PERMIT_STATUS_CANCELLED.equalsIgnoreCase(permit.permitStatusCode())) {
      return Optional.empty();
    }
    return exemptionService
        .findByExemptionNumber(exemptionNumber)
        .map(exemption -> BigDecimal.valueOf(exemption.remainingVolume()));
  }

  private Optional<String> addedScalesBalanceError(
      BigDecimal balanceRemaining, BigDecimal addedVolume) {
    if (addedVolume.signum() <= 0 || addedVolume.compareTo(balanceRemaining) <= 0) {
      return Optional.empty();
    }
    return Optional.of(
        "The added scales total "
            + formatVolume(addedVolume)
            + " m³, but the exemption has "
            + formatVolume(balanceRemaining.max(BigDecimal.ZERO))
            + " m³ remaining.");
  }

  private static BigDecimal scaleVolume(ScaleMutationRow scale) {
    return BigDecimal.valueOf(firstNonNull(scale.speciesGradeVolume(), 0.0d));
  }

  private String formatVolume(double value) {
    return formatVolume(BigDecimal.valueOf(value));
  }

  /**
   * A stored volume or measurement with one or two decimals: 2 is "2.0" and 0.05 stays "0.05".
   * Columns hold two decimals, so only floating-point noise from sums is rounded away.
   */
  private String formatVolume(BigDecimal value) {
    BigDecimal stored = value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
    return (stored.scale() < 1 ? stored.setScale(1) : stored).toPlainString();
  }

  private String formatCurrency(BigDecimal value) {
    return "$" + value.setScale(2, RoundingMode.HALF_UP).toPlainString();
  }

  private String formatCurrencyNoScale(String value) {
    String normalized = trimToNull(value);
    return normalized == null ? "" : "$" + normalized;
  }

  private String formatDecimal(BigDecimal value, int scale) {
    if (value == null) {
      return "";
    }
    return value.setScale(scale, RoundingMode.HALF_UP).toPlainString();
  }

  private String appendPercent(String value) {
    String normalized = trimToNull(value);
    return normalized == null ? "" : normalized + "%";
  }

  private BigDecimal parseDecimal(String value) {
    String normalized = trimToNull(value);
    if (normalized == null) {
      return null;
    }
    try {
      return new BigDecimal(normalized);
    } catch (NumberFormatException ex) {
      throw new DataRetrievalFailureException(
          "Oracle returned a non-numeric permit fee factor.", ex);
    }
  }

  private Set<String> parseCsvSet(String csv) {
    String normalizedCsv = trimToNull(csv);
    if (normalizedCsv == null) {
      return Set.of();
    }

    return java.util.Arrays.stream(normalizedCsv.split(","))
        .map(String::trim)
        .filter(token -> !token.isEmpty())
        .collect(java.util.stream.Collectors.toCollection(java.util.LinkedHashSet::new));
  }

  private <T> List<T> nonNullList(List<T> values) {
    return values == null ? List.of() : values;
  }

  private String nonNull(String value) {
    return value == null ? "" : value;
  }

  private String normalizeCode(String value) {
    String normalized = trimToNull(value);
    return normalized == null ? null : normalized.toUpperCase();
  }

  private boolean isCanadaCountryCode(String countryCode) {
    return "CA".equalsIgnoreCase(trimToNull(countryCode));
  }

  private record FeeCalculationContext(
      Long permitNumber,
      Long orgUnitNo,
      LocalDate permitApplicationDate,
      String exemptionNumber,
      String exemptionTypeCode,
      BigDecimal fixedExemptionRate,
      BigDecimal feePolicyPercentIncrease,
      String exportCountryCode,
      double overrideFee,
      Map<Long, Boolean> unmanufacturedByApplicationNumber,
      Map<String, BigDecimal> amvByScaleId) {}

  private record ValidatedExemptionBinding(
      ExemptionDetailDto detail, String exemptionTypeCode, boolean blanketOic) {}

  private record PermitClientBinding(
      String ownerClientNumber,
      String ownerClientLocation,
      String agentClientNumber,
      String agentClientLocation) {}

  /** The scale rows an application change attaches to or detaches from the permit. */
  private record ApplicationScalePlan(Long applicationNumber, List<ScaleMutationRow> scales) {}
}
