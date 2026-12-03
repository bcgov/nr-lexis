import {
  RecordField,
  RecordFieldCell,
  RecordFieldGrid,
  RecordFieldRow,
} from '@/pages/shared/RecordFieldGrid'
import {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
  type SetStateAction,
} from 'react'
import {
  Button,
  Checkbox,
  Column,
  FilterableMultiSelect,
  Grid,
  InlineLoading,
  InlineNotification,
  Loading,
  RadioButton,
  RadioButtonGroup,
  Tab,
  TabList,
  TabPanel,
  TabPanels,
  Tabs,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  TextArea,
  TextInput,
  Tile,
} from '@carbon/react'
import {
  Add,
  Box,
  Chat,
  DataDefinition,
  DocumentAttachment,
  Edit,
  Enterprise,
  Result,
  Stamp,
  Tree,
} from '@carbon/icons-react'
import { AddDocument } from '@carbon/pictograms-react'
import { useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import EmptyState from '@/components/EmptyState'
import DetailBreadcrumb from '@/components/DetailBreadcrumb'
import DetailCardTitle from '@/components/DetailCardTitle'
import DetailLoadError from '@/components/DetailLoadError'
import PageHeader from '@/components/PageHeader'
import { formatPermitStatus } from '@/utils/permit'
import RecordHeaderSubtitle from '@/components/RecordHeaderSubtitle'
import PendingIcon from '@/components/PendingIcon'
import AuthoritativeOptionsUnavailableNotification from '@/components/AuthoritativeOptionsUnavailableNotification'
import StatusTag from '@/components/StatusTag'
import TableFrame from '@/components/TableFrame'
import UnsavedChangesGuard, { formValuesEqual } from '@/components/UnsavedChangesGuard'
import ApplicationAccuracyConfirmation from '@/components/ApplicationAccuracyConfirmation'
import ContentLoadingOverlay from '@/components/ContentLoadingOverlay'
import { useDiscardPrompt } from '@/components/DiscardChangesModal'
import { useAuth } from '@/context/auth/useAuth'
import { allowedRegions, withinRegions } from '@/context/auth/region-utils'
import { useAllowedRegionOptions } from '@/context/auth/useAllowedRegionOptions'
import { hasProvincialSubmitterRole } from '@/context/auth/role-utils'
import {
  applicationListDateOptions,
  NO_LIST_DATE_VALUE,
} from '@/pages/shared/application-list-date-options'
import {
  formatBusinessDateTimeLabel,
  formatBusinessIsoDate,
  formatIsoDateLabel,
} from '@/utils/date'
import type { ProvincialApplicationDetail } from '@/interfaces/LexisDetails'
import { useLatestRequestGuard } from '@/pages/shared/useLatestRequestGuard'
import { displayValue } from '@/pages/shared/detail-page-utils'
import {
  applicationSearchReturnTo,
  landingPageReturnTo,
  locationPath,
  readDetailReturnTo,
  withDetailReturnTo,
} from '@/pages/shared/detail-navigation'
import {
  fetchProvincialApplicationDetail,
  releaseApplicationEditLock,
} from '@/service/lexis-detail-service'
import {
  fetchApplicationDocuments,
  openApplicationDocument,
  removeApplicationDocument,
  type ProvincialApplicationDocumentRow,
} from '@/service/provincial-application-documents-service'
import {
  fetchApplicationEndUsesForSpeciesRegion,
  fetchApplicationPermits,
  fetchApplicationSummarySnapshot,
  fetchApplicationRemainingSpecies,
  fetchApplicationSpecies,
  saveApplicationRemark,
  updateApplicationSummary,
  type ApplicationCodeOption,
  type ApplicationPermitRow,
  type ApplicationPackageSpeciesRow,
  type ApplicationSummarySnapshot,
} from '@/service/provincial-application-items-service'
import {
  approveApplicationReview,
  type ApplicationReviewStatusUpdateResult,
} from '@/service/application-review-search-service'
import {
  fetchApplicationClientContactName,
  fetchApplicationClientData,
  fetchApplicationClientLocations,
  type ApplicationClientData,
  type ApplicationClientLocation,
} from '@/service/application-client-lookup-service'
import {
  fetchApplicationReviewOptions,
  fetchProvincialApplicationOptions,
  type SearchOption,
} from '@/service/search-options-service'
import RecordDocumentsSection, {
  DOCUMENT_DELETED_RESULT,
  documentsSavedResult,
} from '@/components/documents/RecordDocumentsSection'
import { useDocumentOpener } from '@/components/documents/useDocumentOpener'
import DetailSidePanel from '@/components/DetailSidePanel'
import IsoDatePicker from '../../components/IsoDatePicker'
import SearchableSelect from '../../components/SearchableSelect'
import SelectedItemTags from '@/components/SelectedItemTags'
import ForestClientComboBox from '@/components/ForestClientComboBox'
import { nonNegativeWholeNumberFieldError } from '@/pages/shared/application-term-utils'
import {
  CLIENT_LOOKUP_UNAVAILABLE_MESSAGE,
  averageLogVolumeFieldError,
  clientLocationKey,
  clientLookupNumbersMatch,
  clientDisplayName,
  clientLocationLabel,
  isAgentApplicant,
  isSelectableClientLocation,
  productTypeRequiresLogDetails,
  resolveClientLocationCode,
} from '@/pages/shared/application-form-utils'
import {
  atMostTwoDecimalFieldError,
  firstValidationError,
  greaterThanFieldError,
  isoDateFieldError,
  maxLengthFieldError,
  maxNumericValueFieldError,
  positiveNumericFieldError,
  requiredFieldError,
  requiredMaxLengthFieldError,
  type FieldErrors,
} from '@/pages/shared/create-form-utils'
import { RemarkTextArea } from '@/pages/shared/RemarkTextArea'
import { storedRemarkLengthError } from '@/pages/shared/remark-storage'
import { useDebouncedValue } from '@/pages/shared/useDebouncedValue'
import { useEditSections } from '@/pages/shared/useEditSections'
import { useReloadPreservedTab } from '@/pages/shared/useReloadPreservedTab'
import DisapproveApplicationModal from '@/pages/ProvincialReview/DisapproveApplicationModal'
import { disapprovalResult } from '@/pages/ProvincialReview/review-results'
import { withoutActionError, type ActionResult } from '@/utils/action-result'
import { fieldErrorText } from '@/utils/field-error'
import { focusFirstInvalidFieldAfterRender } from '@/utils/focus'
import { saveFailureMessage } from '@/utils/http-error'
import { requiredLabel } from '@/utils/required-label'
import {
  displayTableValue,
  displayValueText,
  formatPhoneNumber,
  normalizeUpperText as normalizeReviewStatus,
} from '@/utils/text'
import { ActionResultNotification } from '../../components/ActionResultNotification'
import { AppNotification } from '../../components/AppNotification'
import ProvincialApplicationItemsPanel from './ApplicationItemsPanel'
import RequiredFieldsLegend from '@/components/RequiredFieldsLegend'
import { displayVolume, formatVolumeInput } from '@/utils/volume'

import './ProvincialApplicationDetails.scss'

/** The ISO date the given number of days before an ISO date. */
const isoDateDaysBefore = (isoDate: string, days: number): string => {
  const [year, month, day] = isoDate.split('-').map(Number)
  return new Date(Date.UTC(year, month - 1, day - days)).toISOString().slice(0, 10)
}

const APPLICATION_WRITE_ACTIONS = [
  'createApplication',
  '/editCompletedApplications',
  '/applicationsReview',
]

const DISAPPROVAL_STATUS_CODES = new Set(['REJ', 'WDN'])
// Figma confirms every Applicant, Application and Scale save, including the first, with this title.
const APPLICATION_SAVED_TITLE = 'The application was saved.'

const clientLookupKey = (clientNumber: string, locationCode: string): string =>
  clientNumber && locationCode ? `${clientNumber}|${locationCode}` : ''

const clientLookupContext = (applicationNumber: string, counterpartyClientNumber: string) =>
  counterpartyClientNumber ? { applicationNumber, counterpartyClientNumber } : { applicationNumber }

const REVIEW_STATUSES_WITH_PERSISTED_REMARK = new Set(['EXP', 'REJ', 'WDN'])
const REVIEW_STATUS_REQUIRED_MESSAGE = 'Choose an application status before updating review status.'
const APPROVAL_REMARK_REQUIRED_MESSAGE = fieldErrorText('Remark is required.')
type LookupAvailability = 'loading' | 'available' | 'unavailable'
/** The cards that edit in place; only one edits at a time. */
type ApplicationEditSection = 'owner' | 'summary' | 'scale' | 'review'
const APPLICATION_EDIT_SECTION_CARD_IDS: Record<ApplicationEditSection, string> = {
  owner: 'application-owner-details',
  summary: 'application-summary',
  scale: 'application-item-details',
  review: 'application-review',
}
type ApplicationActionResult = ActionResult & {
  /** Keeps the creation notice through this application's own reloads. */
  createdFor?: string
  /** Section results render beside their controls instead of the page header. */
  source?: 'items' | 'documents' | 'remarks' | ApplicationEditSection
}

const PACKAGE_VOLUME_WARNING =
  'The sum of the package volume is less than the total application volume.'

/** Opening or leaving an editor drops prompts about the old draft but keeps committed results. */
const withoutDraftResult = (
  current: ApplicationActionResult | null,
): ApplicationActionResult | null => withoutActionError(current)

/**
 * Opening a section editor also retires the last save's success notice for the page or an edit
 * section; the creation notice and the items, documents and remarks results stay.
 */
const withoutSavedSectionResult = (
  current: ApplicationActionResult | null,
): ApplicationActionResult | null =>
  current?.kind === 'success' &&
  !current.createdFor &&
  (!current.source || current.source in APPLICATION_EDIT_SECTION_CARD_IDS)
    ? null
    : withoutDraftResult(current)

type ApplicationDetailTabKey =
  | 'owner'
  | 'application'
  | 'items'
  | 'documents'
  | 'remarks'
  | 'offers'
  | 'review'
type ApplicationCreationNavigationState = Record<string, unknown> & {
  applicationCreationNotice?: {
    applicationNumber: string
  }
  /** Survives the notice being stripped, so the search link stays hidden. */
  openedFromApplicationCreate?: true
}
// Carbon indexes the conditional JSX children as well as the visible tabs.
// Keep these slots aligned with the TabList and TabPanels declarations below.
const APPLICATION_DETAIL_TAB_SLOTS: readonly ApplicationDetailTabKey[] = [
  'owner',
  'application',
  'items',
  'documents',
  'remarks',
  'offers',
  'review',
]
const APPROVABLE_SOURCE_STATUS_CODES = new Set(['NEW', 'PND'])
const REVIEWABLE_SOURCE_STATUS_CODES = new Set(['NEW', 'PND', 'APP'])
const APPLICATION_STATUS_LABELS: Record<string, string> = {
  APP: 'Approved',
  EXP: 'Expired',
  NEW: 'New',
  PND: 'Pending',
  REJ: 'Rejected',
  WDN: 'Withdrawn',
}
const optionDescription = (options: SearchOption[], value: string | null | undefined): string => {
  const normalizedValue = value?.trim() ?? ''
  return options.find((option) => option.value === normalizedValue)?.label ?? normalizedValue
}

const applicantTypeLabel = (value: string | null | undefined): string => {
  switch (value?.trim().toUpperCase()) {
    case 'A':
      return 'Agent'
    case 'M':
      return 'Ministerial'
    case 'O':
      return 'Owner'
    default:
      return value?.trim() ?? ''
  }
}

type ReadOnlyClientFieldProps = {
  label: string
  value: string
  error?: string
  errorId: string
}

/** A saved client identity in the edit form: it shows the client, and any error on it. */
function ReadOnlyClientField({ label, value, error, errorId }: ReadOnlyClientFieldProps) {
  return (
    <dl className="detail-field-item">
      <dt className="detail-field-label">{label}</dt>
      <dd
        className="detail-field-value"
        tabIndex={error ? -1 : undefined}
        aria-invalid={!!error || undefined}
        aria-describedby={error ? errorId : undefined}
      >
        {displayValue(value)}
      </dd>
      {error && (
        <dd id={errorId} className="legacy-search-error" role="alert">
          {error}
        </dd>
      )}
    </dl>
  )
}

type ClientDataSummaryProps = {
  title: string
  showTitle?: boolean
  clientData: ApplicationClientData | null
  isLoading: boolean
  detailFields?: Array<[string, ReactNode]>
}

function ClientDataSummary({
  title,
  showTitle = true,
  clientData,
  isLoading,
  detailFields,
}: ClientDataSummaryProps) {
  const clientLookupMessage = clientData?.notfound ?? ''
  const clientLookupMessageKey = `${clientData?.clientNumber ?? ''}:${clientLookupMessage}`
  const [dismissedClientLookupMessageKey, setDismissedClientLookupMessageKey] = useState<
    string | null
  >(null)
  const persistedDetailFields = detailFields ?? []

  if (!clientData && persistedDetailFields.length === 0) {
    return isLoading ? <InlineLoading description={`Loading ${title.toLowerCase()}...`} /> : null
  }

  return (
    <section
      className={`application-client-summary content-loading-region${isLoading ? ' is-loading' : ''}`}
      aria-label={title}
      inert={isLoading ? true : undefined}
      aria-busy={isLoading}
    >
      <ContentLoadingOverlay
        loading={isLoading}
        loadingDescription={`Refreshing ${title.toLowerCase()}...`}
      />
      {showTitle && <h3 className="application-client-summary__title">{title}</h3>}
      {/* Contact, client identity, address and communication details use separate rows. */}
      <div className="application-client-summary__groups">
        {
          <RecordFieldGrid>
            {[
              persistedDetailFields.slice(0, 1),
              persistedDetailFields.slice(1),
              clientData
                ? ([
                    ['Address', displayValue(clientData.address)],
                    ['City', displayValue(clientData.city)],
                    ['Province', displayValue(clientData.province)],
                  ] as Array<[string, string]>)
                : [],
              clientData
                ? ([
                    ['Country', displayValue(clientData.country)],
                    ['Postal code', displayValue(clientData.postalCode)],
                  ] as Array<[string, string]>)
                : [],
              clientData
                ? ([
                    ['Phone number', displayValue(formatPhoneNumber(clientData.phone))],
                    ['Fax number', displayValue(formatPhoneNumber(clientData.fax))],
                    ['Email address', displayValue(clientData.email)],
                  ] as Array<[string, string]>)
                : [],
            ]
              .filter((group) => group.length > 0)
              .map((group) => (
                <RecordFieldRow key={group[0][0]}>
                  {group.map(([label, value]) => (
                    <RecordField
                      key={label}
                      label={label}
                      value={value}
                      span={
                        label === 'Client' ||
                        label === 'Client location' ||
                        label === 'Agent client' ||
                        label === 'Agent location' ||
                        label === 'Address'
                          ? 'wide'
                          : 'field'
                      }
                    />
                  ))}
                </RecordFieldRow>
              ))}
          </RecordFieldGrid>
        }
      </div>
      {!clientData && !isLoading && (
        <InlineNotification
          className="detail-context-notification"
          kind="warning"
          title="Client details unavailable"
          subtitle="The saved application values are shown above. Additional client details could not be loaded."
          lowContrast
          hideCloseButton
        />
      )}
      {clientLookupMessage && dismissedClientLookupMessageKey !== clientLookupMessageKey && (
        <InlineNotification
          className="detail-context-notification"
          kind="warning"
          title="Client lookup"
          subtitle={clientLookupMessage}
          lowContrast
          onCloseButtonClick={() => setDismissedClientLookupMessageKey(clientLookupMessageKey)}
        />
      )}
    </section>
  )
}

const optionsWithCurrentValue = (
  options: SearchOption[],
  currentValue: string,
  currentLabel?: string | null,
): SearchOption[] => {
  const normalizedCurrentValue = currentValue.trim()
  if (
    !normalizedCurrentValue ||
    options.some((option) => option.value === normalizedCurrentValue)
  ) {
    return options
  }

  return [
    {
      value: normalizedCurrentValue,
      label: currentLabel?.trim() || normalizedCurrentValue,
    },
    ...options,
  ]
}

const isActiveOrUnchangedOption = (
  options: SearchOption[],
  currentValue: string,
  baselineValue?: string,
): boolean =>
  (baselineValue !== undefined && currentValue === baselineValue) ||
  options.some((option) => option.value === currentValue)

type ApplicationSummaryFormState = {
  applicationDate: string
  receivedDate: string
  termDays: string
  applicationVolume: string
  averageLogVolume: string
  exemptionReasonCode: string
  productLocation: string
  exportScheduleId: string
  agentClientNumber: string
  agentClientLocationCode: string
  ownerClientNumber: string
  ownerClientLocationCode: string
  applicationStatusCode: string
  applicantTypeCode: string
  orgUnitNumber: string
  productTypeCode: string
  jurisdictionCode: string
  growthTypeCode: string
  agentContactName: string
  ownerContactName: string
  oicIndicator: string
  endUseCode: string
  speciesCodes: string[]
}

type ApplicationSummaryField = keyof ApplicationSummaryFormState & string
type SummarySaveSource = 'summary' | 'summary-items' | 'owner' | 'agent' | 'items'
const SUMMARY_SAVE_FIELDS: Record<
  Exclude<SummarySaveSource, 'summary-items'>,
  ApplicationSummaryField[]
> = {
  summary: [
    'orgUnitNumber',
    'exemptionReasonCode',
    'applicationDate',
    'exportScheduleId',
    'termDays',
  ],
  owner: ['ownerClientNumber', 'ownerClientLocationCode', 'ownerContactName', 'applicantTypeCode'],
  agent: ['agentClientNumber', 'agentClientLocationCode', 'agentContactName'],
  items: [
    'productTypeCode',
    'productLocation',
    'growthTypeCode',
    'averageLogVolume',
    'applicationVolume',
    'speciesCodes',
    'endUseCode',
  ],
}
const summarySaveFields = (source: SummarySaveSource): ApplicationSummaryField[] =>
  source === 'agent'
    ? [...SUMMARY_SAVE_FIELDS.owner, ...SUMMARY_SAVE_FIELDS.agent]
    : source === 'summary-items'
      ? [...SUMMARY_SAVE_FIELDS.summary, ...SUMMARY_SAVE_FIELDS.items]
      : SUMMARY_SAVE_FIELDS[source]
const FIRST_SCALE_REGION_ERROR =
  'The first scale timber mark is not valid for the application region.'
// These cards save the field without showing it, so its error stays in the page notification.
const SUMMARY_FIELDS_WITHOUT_ERROR_DISPLAY: Partial<
  Record<ApplicationEditSection, ApplicationSummaryField[]>
> = {
  scale: ['productTypeCode'],
}
/** Errors from the last save attempt, with the values they were found in. */
type SummarySaveErrors = {
  errors: FieldErrors<ApplicationSummaryField>
  values: ApplicationSummaryFormState
}
type ApplicationClientLookupFailure =
  | 'owner-data'
  | 'agent-data'
  | 'owner-locations'
  | 'agent-locations'

const MAX_APPLICATION_TERM_DAYS = 99_999
const APPLICATION_CONTACT_NAME_MAX_LENGTH = 120
const APPLICATION_PRODUCT_LOCATION_MAX_LENGTH = 250
const APPLICATION_REMARK_MAX_LENGTH = 250
const APPLICATION_CLIENT_NUMBER_PATTERN = /^\d{1,8}$/
const ASCII_PATTERN = /^[\u0000-\u007f]*$/

const applicationClientNumberFieldError = (value: string, label: string): string | undefined =>
  firstValidationError(
    () => requiredFieldError(value, label),
    () =>
      APPLICATION_CLIENT_NUMBER_PATTERN.test(value.trim())
        ? null
        : `${label} must be 1 to 8 digits.`,
  )

// Text equal to the stored value skips the character check, so stored text saves unchanged.
const applicationTextStorageFieldError = (
  value: string,
  maximumLength: number,
  label: string,
  required = false,
  storedValue = '',
): string | undefined =>
  firstValidationError(
    () => (required ? requiredFieldError(value, label) : null),
    () =>
      ASCII_PATTERN.test(value.trim()) || value.trim() === storedValue.trim()
        ? null
        : `${label} contains unsupported characters. Use unaccented letters, numbers, spaces, or standard punctuation.`,
    () => maxLengthFieldError(value, maximumLength, label),
  )

const toSummaryFormState = (detail: ProvincialApplicationDetail): ApplicationSummaryFormState => ({
  applicationDate: detail.applicationDate ?? '',
  receivedDate: detail.receivedDate ?? '',
  termDays: detail.termDays === null ? '' : String(detail.termDays),
  applicationVolume: formatVolumeInput(detail.applicationVolume),
  averageLogVolume: formatVolumeInput(detail.averageLogVolume),
  exemptionReasonCode: detail.exemptionReasonCode ?? '',
  productLocation: '',
  exportScheduleId: '',
  agentClientNumber: detail.agentClientNumber ?? '',
  agentClientLocationCode: '',
  ownerClientNumber: detail.ownerClientNumber ?? '',
  ownerClientLocationCode: '',
  applicationStatusCode: detail.applicationStatusCode ?? '',
  applicantTypeCode: detail.agentClientNumber ? 'A' : 'O',
  orgUnitNumber: detail.orgUnitNumber === null ? '' : String(detail.orgUnitNumber),
  productTypeCode: detail.productTypeCode ?? '',
  jurisdictionCode: 'P',
  growthTypeCode: '',
  agentContactName: '',
  ownerContactName: '',
  oicIndicator: 'N',
  endUseCode: '',
  speciesCodes: [],
})

const toSummarySnapshotFormState = (
  snapshot: ApplicationSummarySnapshot,
): ApplicationSummaryFormState => ({
  applicationDate: snapshot.applicationDate,
  receivedDate: snapshot.receivedDate,
  termDays: snapshot.termDays,
  applicationVolume: formatVolumeInput(snapshot.applicationVolume),
  averageLogVolume: formatVolumeInput(snapshot.averageLogVolume),
  exemptionReasonCode: snapshot.exemptionReasonCode,
  productLocation: snapshot.productLocation,
  exportScheduleId: snapshot.exportScheduleId,
  agentClientNumber: snapshot.agentClientNumber,
  agentClientLocationCode: snapshot.agentClientLocationCode,
  ownerClientNumber: snapshot.ownerClientNumber,
  ownerClientLocationCode: snapshot.ownerClientLocationCode,
  applicationStatusCode: snapshot.applicationStatusCode,
  applicantTypeCode: snapshot.applicantTypeCode,
  orgUnitNumber: snapshot.orgUnitNumber,
  productTypeCode: snapshot.productTypeCode,
  jurisdictionCode: snapshot.jurisdictionCode,
  growthTypeCode: snapshot.growthTypeCode,
  agentContactName: snapshot.agentContactName,
  ownerContactName: snapshot.ownerContactName,
  oicIndicator: snapshot.oicIndicator,
  endUseCode: snapshot.endUseCode ?? '',
  speciesCodes: snapshot.speciesCodes ?? [],
})

const withApplicationSpecies = (
  form: ApplicationSummaryFormState,
  speciesRows: ApplicationPackageSpeciesRow[],
): ApplicationSummaryFormState => {
  const speciesCodes = Array.from(
    new Set(speciesRows.map((row) => row.species.trim()).filter(Boolean)),
  )
  const endUseCode = speciesRows.map((row) => row.endUse.trim()).find(Boolean) ?? form.endUseCode
  return { ...form, speciesCodes, endUseCode }
}

const normalizeSummaryAgentFields = (
  form: ApplicationSummaryFormState,
): ApplicationSummaryFormState =>
  isAgentApplicant(form.applicantTypeCode)
    ? form
    : {
        ...form,
        agentClientNumber: '',
        agentClientLocationCode: '',
        agentContactName: '',
      }

const APPLICATION_STATUS_APPROVED = 'APP'
const APPLICATION_STATUS_EXPIRED = 'EXP'
const COMPLETE_PERMIT_STATUS_TEXT = 'COMPLETE'
const APPLICATION_DOCUMENT_DELETE_ROLES = new Set([
  'ADMIN',
  'LEXIS_ADMIN',
  'APPLICATION_APPROVER',
  'LEXIS_APPLICATION_APPROVER',
])
const APPLICATION_DOCUMENT_INDUSTRY_ROLES = new Set([
  'PROVINCIAL_SUBMITTER',
  'LEXIS_PROVINCIAL_SUBMITTER',
])

const isIndustryApplicationRole = (role: string): boolean => {
  const normalizedRole = role.trim().toUpperCase()
  return (
    APPLICATION_DOCUMENT_INDUSTRY_ROLES.has(normalizedRole) ||
    normalizedRole.startsWith('PROVINCIAL_SUBMITTER_') ||
    normalizedRole.startsWith('LEXIS_PROVINCIAL_SUBMITTER_')
  )
}

const canDeleteApplicationDocuments = (
  detail: ProvincialApplicationDetail | null,
  roles: string[],
  industryDocumentsLocked: boolean,
): boolean => {
  if (!detail) {
    return false
  }
  if (detail.readOnly || detail.locked) {
    return false
  }

  const status = detail.applicationStatusCode?.trim().toUpperCase() ?? ''
  const normalizedRoles = roles.map((role) => role.trim().toUpperCase())
  const approverOrAdmin = normalizedRoles.some((role) =>
    APPLICATION_DOCUMENT_DELETE_ROLES.has(role),
  )

  if (approverOrAdmin) {
    return status.length > 0
  }

  // INTENTIONAL_LEGACY_DIVERGENCE(CLIENT_APPLICATION_DOCUMENTS): industry users add and delete
  // documents until the application is on a Complete permit.
  const industryUser = detail.industryUser || normalizedRoles.some(isIndustryApplicationRole)
  return industryUser && status.length > 0 && !industryDocumentsLocked
}

const hasCompletePermit = (permitRows: ApplicationPermitRow[]): boolean =>
  permitRows.some((row) =>
    row.permitStatusDescription.trim().toUpperCase().includes(COMPLETE_PERMIT_STATUS_TEXT),
  )

const isExpiredApplication = (detail: ProvincialApplicationDetail | null): boolean =>
  detail?.applicationStatusCode?.trim().toUpperCase() === APPLICATION_STATUS_EXPIRED

const applicationDocumentUploadUnavailableMessage = (
  detail: ProvincialApplicationDetail | null,
  permitRows: ApplicationPermitRow[],
  permitLookupAvailability: LookupAvailability,
): string => {
  if (detail?.locked) {
    return (
      detail.lockMessage ||
      'Application document upload is unavailable while this application is locked.'
    )
  }
  if (detail?.readOnly) {
    return 'Application document upload is unavailable for read-only applications.'
  }
  if (detail?.industryUser && hasCompletePermit(permitRows)) {
    return 'Application document upload is unavailable for industry users when the application has a complete permit.'
  }
  if (detail?.industryUser && permitLookupAvailability !== 'available') {
    return 'Application document upload is unavailable while permit information cannot be retrieved.'
  }
  return ''
}

// A volume in whole tenths, rounded half up from its two decimals; null when it isn't a number.
const volumeInTenths = (value: number | string): number | null => {
  const text = String(value).trim()
  const volume = Number(text)
  if (!text || !Number.isFinite(volume) || volume < 0) {
    return null
  }
  return Math.floor((Math.round(volume * 100) + 5) / 10)
}

// The application volume is used unless it exceeds the package volumes, each taken at one decimal.
// The server refuses a volume below the package total, and a volume that isn't a number is left
// for the field checks.
const isApplicationVolumeUsed = (
  applicationVolume: string,
  packages: ProvincialApplicationDetail['packages'],
): boolean => {
  const applicationTenths = volumeInTenths(applicationVolume)
  if (applicationTenths === null) {
    return true
  }
  const packageTenths = packages.reduce(
    (total, item) => total + (volumeInTenths(item.volume) ?? 0),
    0,
  )
  return applicationTenths <= packageTenths
}

// Remark numbers come from a sequence, so the highest is the newest.
const newestRemarksFirst = (
  remarks: ProvincialApplicationDetail['remarks'] | undefined,
): ProvincialApplicationDetail['remarks'] =>
  [...(remarks ?? [])].sort((left, right) => (right.remarkId ?? 0) - (left.remarkId ?? 0))

const latestPersistedRemark = (
  remarks: ProvincialApplicationDetail['remarks'] | undefined,
): string => newestRemarksFirst(remarks).find((remark) => remark.remark.trim())?.remark ?? ''

const latestPersistedReviewRemark = (
  detail: ProvincialApplicationDetail | null | undefined,
): string => {
  const statusCode = normalizeReviewStatus(detail?.applicationStatusCode ?? '')
  if (!REVIEW_STATUSES_WITH_PERSISTED_REMARK.has(statusCode)) {
    return ''
  }

  return latestPersistedRemark(detail?.remarks)
}

const ProvincialApplicationDetailsPage = () => {
  const navigate = useNavigate()
  const location = useLocation()
  const { canPerform, capabilities, defaultRoute } = useAuth()
  const { applicationNumber } = useParams()
  const [searchParams] = useSearchParams()
  const navigationState = location.state as ApplicationCreationNavigationState | null
  const detailReturnTo =
    readDetailReturnTo(navigationState) ??
    (canPerform('/applicationSearch')
      ? applicationSearchReturnTo(searchParams)
      : landingPageReturnTo(defaultRoute))
  const createdApplicationNumber =
    navigationState?.applicationCreationNotice?.applicationNumber.trim()
  const openedFromApplicationCreate =
    !!createdApplicationNumber || navigationState?.openedFromApplicationCreate === true
  // The create page's Save button is gone, so focus starts at the new application's title.
  const [focusCreatedApplicationTitle] = useState(() => !!createdApplicationNumber)
  // Set once the new application first shows, so later refreshes don't pull focus back to the
  // title.
  const createdTitleFocusLatchedRef = useRef(false)
  const [detail, setDetail] = useState<ProvincialApplicationDetail | null>(null)
  const [documentRows, setDocumentRows] = useState<ProvincialApplicationDocumentRow[]>([])
  const [permitRows, setPermitRows] = useState<ApplicationPermitRow[]>([])
  const [documentLookupAvailability, setDocumentLookupAvailability] =
    useState<LookupAvailability>('loading')
  const [permitLookupAvailability, setPermitLookupAvailability] =
    useState<LookupAvailability>('loading')
  const [loading, setLoading] = useState(true)
  const [errorMessage, setErrorMessage] = useState('')
  const [documentsErrorMessage, setDocumentsErrorMessage] = useState('')
  const [partialLoadMessage, setPartialLoadMessage] = useState('')
  // The saved summary the editors start from. Without it the form holds blanks for the fields
  // the detail doesn't carry, such as the List date, and saving would clear them.
  const [loadedSummarySnapshot, setLoadedSummarySnapshot] = useState<{
    applicationNumber: string
    jurisdictionCode: string
  } | null>(null)
  const [clientLookupFailures, setClientLookupFailures] = useState<
    ReadonlySet<ApplicationClientLookupFailure>
  >(() => new Set())
  const updateClientLookupFailure = useCallback(
    (lookup: ApplicationClientLookupFailure, failed: boolean) => {
      setClientLookupFailures((current) => {
        if (current.has(lookup) === failed) {
          return current
        }

        const next = new Set(current)
        if (failed) {
          next.add(lookup)
        } else {
          next.delete(lookup)
        }
        return next
      })
    },
    [],
  )
  const [actionResult, setActionResult] = useState<ApplicationActionResult | null>(() =>
    createdApplicationNumber
      ? {
          kind: 'success',
          title: APPLICATION_SAVED_TITLE,
          message: '',
          createdFor: createdApplicationNumber,
        }
      : null,
  )
  // Item results share this page's single result but render beside the item controls.
  const setItemsActionResult = useCallback((update: SetStateAction<ActionResult | null>) => {
    setActionResult((current) => {
      if (typeof update !== 'function') {
        return update && { ...update, source: 'items' }
      }
      const itemsResult = current?.source === 'items' ? current : null
      const next = update(itemsResult)
      if (next === itemsResult) {
        return current
      }
      return next && { ...next, source: 'items' }
    })
  }, [])
  const itemsActionResult = actionResult?.source === 'items' ? actionResult : null
  const documentActionResult = actionResult?.source === 'documents' ? actionResult : null
  const remarkActionResult = actionResult?.source === 'remarks' ? actionResult : null
  const reviewActionResult = actionResult?.source === 'review' ? actionResult : null
  const ownerActionResult = actionResult?.source === 'owner' ? actionResult : null
  const summaryActionResult = actionResult?.source === 'summary' ? actionResult : null
  const scaleActionResult = actionResult?.source === 'scale' ? actionResult : null
  const pageActionResult = actionResult?.source ? null : actionResult
  const actionErrorMessage = pageActionResult?.kind === 'error' ? pageActionResult.message : ''
  const [isRemovingDocumentId, setIsRemovingDocumentId] = useState<string | null>(null)
  const [documentUploadDirty, setDocumentUploadDirty] = useState(false)
  const [documentUploadBusy, setDocumentUploadBusy] = useState(false)
  const [documentUploadResetKey, setDocumentUploadResetKey] = useState(0)
  const documentRequestSequenceRef = useRef(0)
  const [applicationItemsDirty, setApplicationItemsDirty] = useState(false)
  const [applicationItemsBusy, setApplicationItemsBusy] = useState(false)
  const [applicationItemsEditing, setApplicationItemsEditing] = useState(false)
  const [applicationItemsResetKey, setApplicationItemsResetKey] = useState(0)
  const [remarkBody, setRemarkBody] = useState('')
  const [editingRemarkId, setEditingRemarkId] = useState<string | null>(null)
  const [isSavingRemark, setIsSavingRemark] = useState(false)
  const [remarkValidationMessage, setRemarkValidationMessage] = useState('')
  const remarkLauncherRef = useRef<HTMLButtonElement | null>(null)
  const remarkBodyRef = useRef<HTMLTextAreaElement | null>(null)
  const [summaryForm, setSummaryForm] = useState<ApplicationSummaryFormState | null>(null)
  const [summaryBaselineForm, setSummaryBaselineForm] =
    useState<ApplicationSummaryFormState | null>(null)
  const [summaryVolumeShortfall, setSummaryVolumeShortfall] = useState(false)
  const [isSavingSummary, setIsSavingSummary] = useState(false)
  const [editingSection, setEditingSection] = useState<ApplicationEditSection | null>(null)
  const isEditingSummary = editingSection === 'summary'
  const isEditingOwnerDetails = editingSection === 'owner'
  const isEditingApplicationItems = editingSection === 'scale'
  const [isEditingDocuments, setIsEditingDocuments] = useState(false)
  const [isEditingRemarks, setIsEditingRemarks] = useState(false)
  const isEditingReview = editingSection === 'review'
  const [pendingSummarySaveSource, setPendingSummarySaveSource] =
    useState<SummarySaveSource>('summary')
  const [summaryAccuracyConfirmationOpen, setSummaryAccuracyConfirmationOpen] = useState(false)
  const [summaryAccuracyConfirmed, setSummaryAccuracyConfirmed] = useState(false)
  const [summaryAccuracyApplicationNumber, setSummaryAccuracyApplicationNumber] = useState<
    string | null
  >(null)
  const [summarySaveErrors, setSummarySaveErrors] = useState<SummarySaveErrors | null>(null)
  const [ownerClientLocations, setOwnerClientLocations] = useState<ApplicationClientLocation[]>([])
  const [agentClientLocations, setAgentClientLocations] = useState<ApplicationClientLocation[]>([])
  const [ownerClientData, setOwnerClientData] = useState<ApplicationClientData | null>(null)
  const [agentClientData, setAgentClientData] = useState<ApplicationClientData | null>(null)
  const [isLoadingOwnerClientLocations, setIsLoadingOwnerClientLocations] = useState(false)
  const [isLoadingAgentClientLocations, setIsLoadingAgentClientLocations] = useState(false)
  const [isLoadingOwnerClientData, setIsLoadingOwnerClientData] = useState(false)
  const [isLoadingAgentClientData, setIsLoadingAgentClientData] = useState(false)
  const [settledOwnerClientLookupKey, setSettledOwnerClientLookupKey] = useState('')
  const [settledAgentClientLookupKey, setSettledAgentClientLookupKey] = useState('')
  const [settledOwnerLocationsNumber, setSettledOwnerLocationsNumber] = useState('')
  const [settledAgentLocationsNumber, setSettledAgentLocationsNumber] = useState('')
  const [
    dismissedDocumentUploadUnavailableMessageKey,
    setDismissedDocumentUploadUnavailableMessageKey,
  ] = useState<string | null>(null)
  const [summaryExemptionReasonOptions, setSummaryExemptionReasonOptions] = useState<
    SearchOption[]
  >([])
  const [summaryApplicationStatusOptions, setSummaryApplicationStatusOptions] = useState<
    SearchOption[]
  >([])
  const [summaryProductTypeOptions, setSummaryProductTypeOptions] = useState<SearchOption[]>([])
  const [summaryGrowthTypeOptions, setSummaryGrowthTypeOptions] = useState<SearchOption[]>([])
  const [allSummaryRegionOptions, setAllSummaryRegionOptions] = useState<SearchOption[]>([])
  const summaryRegionOptions = useAllowedRegionOptions(
    allSummaryRegionOptions,
    APPLICATION_WRITE_ACTIONS,
    'value',
  )
  const [summaryScheduleOptions, setSummaryScheduleOptions] = useState<SearchOption[]>([])
  const [applicationSpeciesOptions, setApplicationSpeciesOptions] = useState<
    ApplicationCodeOption[]
  >([])
  const [applicationEndUseOptions, setApplicationEndUseOptions] = useState<ApplicationCodeOption[]>(
    [],
  )
  const [summaryOptionsAvailability, setSummaryOptionsAvailability] = useState<
    'idle' | 'loading' | 'available' | 'unavailable'
  >('idle')
  const [reviewStatusOptions, setReviewStatusOptions] = useState<SearchOption[]>([])
  const [reviewOptionsAvailability, setReviewOptionsAvailability] = useState<
    'loading' | 'available' | 'unavailable'
  >('loading')
  const [reviewStatusCode, setReviewStatusCode] = useState('')
  const [reviewStatusRemark, setReviewStatusRemark] = useState('')
  const [reviewDisapproveTarget, setReviewDisapproveTarget] = useState<{
    applicationNumber: string
    statusCode: string
    remark: string
  } | null>(null)
  const [isRetryingApprovalRemark, setIsRetryingApprovalRemark] = useState(false)
  const [reviewStatusBaselineCode, setReviewStatusBaselineCode] = useState('')
  const [reviewStatusRemarkBaseline, setReviewStatusRemarkBaseline] = useState('')
  const seededReviewFieldsApplicationRef = useRef<string | null>(null)
  const [reviewValidationMessage, setReviewValidationMessage] = useState('')
  const [isSubmittingReviewAction, setIsSubmittingReviewAction] = useState(false)
  const requestedApplicationTab = (searchParams.get('tab') ?? '').trim().toLowerCase()
  const requestedPackageNumber = searchParams.get('packageNumber') ?? ''
  const shouldFocusScaleSection =
    requestedApplicationTab === 'items' &&
    (searchParams.get('section') ?? '').trim().toLowerCase() === 'scales'
  const [focusedPackageNumber] = useState(() =>
    requestedApplicationTab === 'items' ? requestedPackageNumber : '',
  )
  const [focusedPackageRequestId] = useState(() => (requestedApplicationTab === 'items' ? 1 : 0))
  const [selectedApplicationTab, selectApplicationTab] = useReloadPreservedTab({
    tabs: APPLICATION_DETAIL_TAB_SLOTS,
    defaultTab: 'owner',
    initialTab: requestedApplicationTab === 'items' ? 'items' : undefined,
  })
  const beginDetailRequest = useLatestRequestGuard()
  const currentApplicationNumberRef = useRef(applicationNumber)
  currentApplicationNumberRef.current = applicationNumber
  const currentDetailRef = useRef<ProvincialApplicationDetail | null>(null)
  currentDetailRef.current = detail
  const currentSummaryFormRef = useRef<ApplicationSummaryFormState | null>(null)
  currentSummaryFormRef.current = summaryForm
  // The client location each contact name was saved or typed for. The location's contact replaces
  // it only once another location is chosen in the Applicant editor.
  const contactNameTypedForRef = useRef({ owner: '', agent: '' })

  useEffect(() => {
    if (!createdApplicationNumber) {
      return
    }

    const nextNavigationState = { ...(navigationState ?? {}) }
    delete nextNavigationState.applicationCreationNotice
    nextNavigationState.openedFromApplicationCreate = true
    navigate(
      {
        pathname: location.pathname,
        search: location.search,
        hash: location.hash,
      },
      {
        replace: true,
        state: Object.keys(nextNavigationState).length > 0 ? nextNavigationState : null,
      },
    )
  }, [
    createdApplicationNumber,
    location.hash,
    location.pathname,
    location.search,
    location.state,
    navigate,
    navigationState,
  ])

  const loadApplicationDetail = useCallback(
    async ({ preserveRemarkDraft = false, preserveSummaryDraft = false } = {}) => {
      const isLatestRequest = beginDetailRequest()
      const detailDocumentRequestSequence = ++documentRequestSequenceRef.current
      setSummaryAccuracyConfirmationOpen(false)
      setSummaryAccuracyConfirmed(false)
      setSummaryAccuracyApplicationNumber(null)
      setPendingSummarySaveSource('summary')
      if (!applicationNumber) {
        seededReviewFieldsApplicationRef.current = null
        setErrorMessage('Application number is missing from the route.')
        setDetail(null)
        setDocumentRows([])
        setPermitRows([])
        setDocumentLookupAvailability('unavailable')
        setPermitLookupAvailability('unavailable')
        setDocumentsErrorMessage('')
        setPartialLoadMessage('')
        setActionResult(null)
        setLoading(false)
        setLoadedSummarySnapshot(null)
        setSummaryForm(null)
        setSummaryBaselineForm(null)
        setEditingSection(null)
        setApplicationItemsEditing(false)
        setIsEditingDocuments(false)
        setIsEditingRemarks(false)
        setIsRetryingApprovalRemark(false)
        setReviewStatusCode('')
        setReviewStatusRemark('')
        setReviewStatusBaselineCode('')
        setReviewStatusRemarkBaseline('')
        setSummarySaveErrors(null)
        return
      }

      const retainingCurrentDetail =
        !!currentDetailRef.current &&
        String(currentDetailRef.current.applicationNumber) === applicationNumber

      setLoading(true)
      setErrorMessage('')
      setDocumentsErrorMessage('')
      setPartialLoadMessage('')
      setActionResult((current) => (current?.createdFor === applicationNumber ? current : null))
      setPermitLookupAvailability('loading')
      if (!retainingCurrentDetail) {
        setLoadedSummarySnapshot(null)
        setEditingSection(null)
        setApplicationItemsEditing(false)
        setIsEditingDocuments(false)
        setIsEditingRemarks(false)
        setIsRetryingApprovalRemark(false)
        setDocumentRows([])
        setPermitRows([])
        setDocumentLookupAvailability('loading')
      }

      try {
        const response = await fetchProvincialApplicationDetail(applicationNumber)
        if (!isLatestRequest()) {
          return
        }
        let editableSummaryForm = response
          ? normalizeSummaryAgentFields(toSummaryFormState(response))
          : null
        // A first load keeps the page in its loading state until the summary is ready, so the
        // heading is never inside the inert region that a refresh of a shown record uses.
        if (retainingCurrentDetail || !response) {
          setDetail(response)
        }
        if (!preserveSummaryDraft) {
          // A refresh keeps the shown summary until the saved one arrives, so the client details
          // keep their locations instead of clearing and loading again in between.
          if (!retainingCurrentDetail || !response) {
            setSummaryForm(editableSummaryForm)
            setSummaryBaselineForm(editableSummaryForm)
          }
          setSummarySaveErrors(null)
        }
        const persistedReviewStatusCode = response?.applicationStatusCode ?? ''
        const persistedReviewStatusRemark = latestPersistedReviewRemark(response)
        setReviewStatusCode(persistedReviewStatusCode)
        setReviewStatusBaselineCode(persistedReviewStatusCode)
        setReviewStatusRemarkBaseline(persistedReviewStatusRemark)
        if (seededReviewFieldsApplicationRef.current !== applicationNumber) {
          seededReviewFieldsApplicationRef.current = response ? applicationNumber : null
          setReviewStatusRemark(persistedReviewStatusRemark)
        }
        setReviewValidationMessage('')
        if (!preserveRemarkDraft) {
          setRemarkBody('')
          setEditingRemarkId(null)
        }
        if (!response) {
          setLoadedSummarySnapshot(null)
          setErrorMessage(`No provincial application found for ${applicationNumber}.`)
          setDocumentRows([])
          setPermitRows([])
          setDocumentLookupAvailability('unavailable')
          setPermitLookupAvailability('unavailable')
          return
        }

        const [summarySnapshotResult, applicationSpeciesResult] = await Promise.allSettled([
          fetchApplicationSummarySnapshot(applicationNumber),
          fetchApplicationSpecies(applicationNumber),
        ])
        if (!isLatestRequest()) {
          return
        }

        const summarySnapshot =
          summarySnapshotResult.status === 'fulfilled' &&
          summarySnapshotResult.value &&
          String(summarySnapshotResult.value.applicationNumber) === applicationNumber
            ? summarySnapshotResult.value
            : null
        setLoadedSummarySnapshot(
          summarySnapshot && {
            applicationNumber,
            jurisdictionCode: summarySnapshot.jurisdictionCode.trim().toUpperCase(),
          },
        )
        if (summarySnapshot) {
          editableSummaryForm = normalizeSummaryAgentFields(
            toSummarySnapshotFormState(summarySnapshot),
          )
        } else {
          setPartialLoadMessage(
            "Unable to retrieve complete application summary fields. Application details can't be edited until they load.",
          )
        }

        if (applicationSpeciesResult.status === 'fulfilled' && editableSummaryForm) {
          editableSummaryForm = withApplicationSpecies(
            editableSummaryForm,
            applicationSpeciesResult.value,
          )
        } else if (applicationSpeciesResult.status === 'rejected') {
          setPartialLoadMessage('Unable to retrieve species and end-use fields.')
        }

        if (editableSummaryForm && !preserveSummaryDraft) {
          setSummaryForm(editableSummaryForm)
          setSummaryBaselineForm(editableSummaryForm)
        }

        // The core application and its editable summary are now stable. Permit and document reads
        // remain serial to avoid multiplying Oracle demand, but no longer keep the whole page inert.
        if (!retainingCurrentDetail) {
          setDetail(response)
        }
        setLoading(false)
        const loadSecondarySections = async () => {
          try {
            const permitsResult = await fetchApplicationPermits(applicationNumber)
            if (!isLatestRequest()) {
              return
            }
            setPermitRows(permitsResult)
            setPermitLookupAvailability('available')
          } catch {
            if (!isLatestRequest()) {
              return
            }
            if (!retainingCurrentDetail) {
              setPermitRows([])
            }
            setPermitLookupAvailability('unavailable')
            setPartialLoadMessage('Unable to retrieve application permits.')
          }

          if (detailDocumentRequestSequence !== documentRequestSequenceRef.current) {
            return
          }
          try {
            const documentsResult = await fetchApplicationDocuments(applicationNumber)
            if (
              !isLatestRequest() ||
              detailDocumentRequestSequence !== documentRequestSequenceRef.current
            ) {
              return
            }
            setDocumentRows(documentsResult.rows)
            setDocumentLookupAvailability('available')
          } catch {
            if (
              !isLatestRequest() ||
              detailDocumentRequestSequence !== documentRequestSequenceRef.current
            ) {
              return
            }
            if (!retainingCurrentDetail) {
              setDocumentRows([])
              setDocumentLookupAvailability('unavailable')
            }
            setDocumentsErrorMessage('Unable to retrieve application documents.')
          }
        }
        void loadSecondarySections()
      } catch {
        if (isLatestRequest()) {
          setErrorMessage('Unable to retrieve provincial application detail.')
          if (!retainingCurrentDetail) {
            setDetail(null)
            setSummaryForm(null)
            setSummaryBaselineForm(null)
            setSummarySaveErrors(null)
            setDocumentRows([])
            setPermitRows([])
            setDocumentLookupAvailability('unavailable')
            setPermitLookupAvailability('unavailable')
            setDocumentsErrorMessage('')
          }
        }
      } finally {
        if (isLatestRequest()) {
          setLoading(false)
        }
      }
    },
    [applicationNumber, beginDetailRequest],
  )

  useEffect(() => {
    void loadApplicationDetail()
  }, [loadApplicationDetail])

  useEffect(() => {
    return () => {
      if (applicationNumber) {
        void releaseApplicationEditLock(applicationNumber)
      }
    }
  }, [applicationNumber])

  const applicationTotalPieces = (detail?.packages ?? []).reduce(
    (total, item) => total + item.pieceCount,
    0,
  )

  // Writes also need the application's region when the user's grant is regional.
  const applicationOrgUnit = detail?.orgUnitNumber ?? null
  const canUploadApplicationDocuments = canPerform('/fileApplicationUpload', applicationOrgUnit)
  const documentUploadUnavailableMessage = applicationDocumentUploadUnavailableMessage(
    detail,
    permitRows,
    permitLookupAvailability,
  )
  // Document deletion stays role-based, limited to the application's region for regional grants;
  // it does not depend on holding the upload action.
  const canDeleteDocuments =
    canDeleteApplicationDocuments(
      detail,
      capabilities?.roles ?? [],
      !!documentUploadUnavailableMessage,
    ) && withinRegions(allowedRegions(capabilities, '/fileApplicationUpload'), applicationOrgUnit)
  const documentUploadUnavailableMessageKey = `${detail?.applicationNumber ?? ''}:${documentUploadUnavailableMessage}`
  const showDocumentUploadUnavailableMessage = Boolean(
    documentUploadUnavailableMessage &&
    dismissedDocumentUploadUnavailableMessageKey !== documentUploadUnavailableMessageKey,
  )
  const canAddApplicationDocuments =
    canUploadApplicationDocuments && !documentUploadUnavailableMessage
  const hasApplicationDocuments =
    documentLookupAvailability === 'available' && documentRows.length > 0
  const canViewRemarks = canPerform('/applicationRemarks', applicationOrgUnit)
  const isApplicationExpired = isExpiredApplication(detail)
  const canUseApplicationMutations =
    canPerform('createApplication', applicationOrgUnit) &&
    !detail?.locked &&
    !detail?.readOnly &&
    !isApplicationExpired
  // Exemption Approvers don't hold createApplication; their item rights also need their approval
  // region.
  const canUseApplicationItemMutations =
    (canPerform('createApplication', applicationOrgUnit) ||
      (!!detail?.exemptionApprover && canPerform('approveExemption', applicationOrgUnit))) &&
    !detail?.locked &&
    !detail?.readOnly &&
    !isApplicationExpired
  const canEditPackages = canUseApplicationItemMutations && !!detail?.canEditPackages
  const canAddPackages = canUseApplicationItemMutations && !!detail?.canAddPackages
  const canDeletePackages =
    canUseApplicationItemMutations && (detail?.canDeletePackages ?? !!detail?.canAddPackages)
  const canAddScales = canUseApplicationItemMutations && !!detail?.canAddScales
  const canDeleteScales =
    canUseApplicationItemMutations && (detail?.canDeleteScales ?? !!detail?.canAddScales)
  const canEditApplicationRecord = canUseApplicationMutations && !!detail?.canEditApplicationDetails
  // The summary editors save the whole form, so they open only from the saved summary.
  const hasLoadedSummary = loadedSummarySnapshot?.applicationNumber === applicationNumber
  const canEditSummary = canEditApplicationRecord && hasLoadedSummary
  const needsApplicationOptions =
    Boolean(summaryForm) ||
    canEditSummary ||
    canEditPackages ||
    canAddPackages ||
    canDeletePackages ||
    canAddScales ||
    canDeleteScales
  const canUpdatePackageNumber = canEditPackages && !!detail?.canUpdatePackageNumber
  const canManageRemarks = canViewRemarks && canEditApplicationRecord
  // Saved remarks stay editable after the application details lock.
  const canEditSavedRemarks =
    canViewRemarks &&
    canPerform('createApplication', applicationOrgUnit) &&
    !detail?.locked &&
    !detail?.readOnly &&
    !isApplicationExpired
  const canOpenRemarkEditor = canManageRemarks || canEditSavedRemarks
  const remarkBaselineBody = editingRemarkId
    ? (detail?.remarks.find((remark) => String(remark.remarkId) === editingRemarkId)?.remark ?? '')
    : ''
  const remarkDirty = canOpenRemarkEditor && isEditingRemarks && remarkBody !== remarkBaselineBody
  const isProvincialSubmitter = hasProvincialSubmitterRole(capabilities?.roles)
  const requiresApplicationAccuracyAcknowledgement =
    detail?.industryUser === true || isProvincialSubmitter
  // Clients cannot change the application date; staff can while the details are editable. An
  // Administrator who also holds a client role counts as staff, as on the server.
  const applicationDateLocked = detail?.industryUser === true
  const canChangeApplicantType = canPerform('/changeApplicantType', applicationOrgUnit)
  // After the other details lock, an Application Approver can still add or remove the agent on
  // a Ministerial or Blanket OIC application while every permit it is on is Active or Payment
  // pending.
  const canChangeAgentOnly =
    canUseApplicationMutations &&
    hasLoadedSummary &&
    !canEditApplicationRecord &&
    canChangeApplicantType &&
    !!detail?.canChangeAgent
  const canEditApplicant = canEditSummary || canChangeAgentOnly
  // A federal application opened at the provincial address moves to its own page.
  const isFederalApplication = hasLoadedSummary && loadedSummarySnapshot?.jurisdictionCode === 'F'
  useEffect(() => {
    if (!isFederalApplication || !applicationNumber) return
    navigate(
      {
        pathname: `/federal/application/${encodeURIComponent(applicationNumber)}`,
        search: location.search,
        hash: location.hash,
      },
      { replace: true, state: location.state },
    )
  }, [
    applicationNumber,
    isFederalApplication,
    location.hash,
    location.search,
    location.state,
    navigate,
  ])
  const canReviewApplication = canPerform('/applicationsReview', applicationOrgUnit)
  // Clients cannot change the list date once the application is approved.
  const listDateLocked =
    !canReviewApplication &&
    detail?.applicationStatusCode?.trim().toUpperCase() === APPLICATION_STATUS_APPROVED
  const reviewSourceStatusCode = normalizeReviewStatus(detail?.applicationStatusCode ?? '')
  // An Approved application's status can change only while its list date is less than six days
  // ago.
  const approvedReviewWindowOpen =
    !detail?.listingDate?.trim() ||
    detail.listingDate.trim() > isoDateDaysBefore(formatBusinessIsoDate(), 6)
  const canEditApplicationReview =
    canReviewApplication &&
    !detail?.locked &&
    !isApplicationExpired &&
    REVIEWABLE_SOURCE_STATUS_CODES.has(reviewSourceStatusCode) &&
    (reviewSourceStatusCode !== APPLICATION_STATUS_APPROVED || approvedReviewWindowOpen)
  const canApproveApplicationReview =
    canEditApplicationReview &&
    APPROVABLE_SOURCE_STATUS_CODES.has(normalizeReviewStatus(detail?.applicationStatusCode ?? ''))
  // The reviewed Figma opens the review form on Approved when approval is available.
  const reviewFormDefaultStatusCode = canApproveApplicationReview ? 'APP' : ''
  const canViewReview = canViewRemarks && canReviewApplication
  const normalizedReviewStatusCode = useMemo(
    () => normalizeReviewStatus(reviewStatusCode),
    [reviewStatusCode],
  )
  const disapproveStatusOptions = reviewStatusOptions
    .map((option) => ({ ...option, value: normalizeReviewStatus(option.value) }))
    .filter((option) => DISAPPROVAL_STATUS_CODES.has(option.value))
  const isReviewStatusInvalid = reviewValidationMessage === REVIEW_STATUS_REQUIRED_MESSAGE
  const isReviewRemarkInvalid = reviewValidationMessage === APPROVAL_REMARK_REQUIRED_MESSAGE
  const showReviewValidationNotification =
    !!reviewValidationMessage && !isReviewStatusInvalid && !isReviewRemarkInvalid
  const hasSummaryForm = summaryForm !== null
  const summaryOwnerClientNumber = summaryForm?.ownerClientNumber.trim() ?? ''
  const isSummaryAgentApplicant = isAgentApplicant(summaryForm?.applicantTypeCode ?? '')
  // A saved agent keeps its client; only its location and contact name can change.
  const savedAgentClientNumber =
    summaryBaselineForm && isAgentApplicant(summaryBaselineForm.applicantTypeCode)
      ? summaryBaselineForm.agentClientNumber.trim()
      : ''
  const authoritativeClientNumber = capabilities?.forestClientNumber?.trim() ?? ''
  // INTENTIONAL_LEGACY_DIVERGENCE(SUBMITTER_APPLICATION_AGENT): Provincial Submitters add or
  // remove an agent until the List date. A submitter who is the saved agent keeps it, since
  // removing it would remove their own access.
  const submitterManagesAgent = isProvincialSubmitter && !canChangeApplicantType
  const agentListDateReached =
    !!detail?.listingDate && detail.listingDate.trim() <= formatBusinessIsoDate()
  const submitterIsSavedAgent =
    !!authoritativeClientNumber &&
    !!savedAgentClientNumber &&
    clientLookupNumbersMatch(savedAgentClientNumber, authoritativeClientNumber) &&
    !clientLookupNumbersMatch(
      summaryBaselineForm?.ownerClientNumber.trim() ?? '',
      authoritativeClientNumber,
    )
  const submitterAgentLocked = submitterManagesAgent && agentListDateReached
  // When only the agent can change, a saved agent can be removed but not edited.
  const savedAgentLockedForApprover = canChangeAgentOnly && !!savedAgentClientNumber
  const agentDetailsLocked = submitterAgentLocked || savedAgentLockedForApprover
  // Applicant fields the user can't change show as read-only text, so a value they keep is not
  // validated here.
  const readOnlyApplicantFields = useMemo<ApplicationSummaryField[]>(
    () => [
      ...(canChangeAgentOnly
        ? (['ownerClientNumber', 'ownerClientLocationCode', 'ownerContactName'] as const)
        : []),
      ...(agentDetailsLocked
        ? (['agentClientNumber', 'agentClientLocationCode', 'agentContactName'] as const)
        : []),
    ],
    [agentDetailsLocked, canChangeAgentOnly],
  )
  const resolvesAgentClientLocation =
    canEditSummary || (canChangeAgentOnly && !savedAgentClientNumber)
  const canChooseAgent =
    canChangeApplicantType ||
    (submitterManagesAgent && !agentListDateReached && !submitterIsSavedAgent)
  const agentChoiceHelperText = !submitterManagesAgent
    ? undefined
    : agentListDateReached
      ? "An agent can't be added or removed on or after the list date."
      : submitterIsSavedAgent
        ? "You're the agent on this application, so the agent can't be removed."
        : undefined
  const applicationDetailTabs: ApplicationDetailTabKey[] = [
    'owner',
    'application',
    'items',
    'documents',
    ...(canViewRemarks ? (['remarks'] as const) : []),
    'offers',
    ...(canViewReview ? (['review'] as const) : []),
  ]
  const activeApplicationTab = applicationDetailTabs.includes(selectedApplicationTab)
    ? selectedApplicationTab
    : 'owner'
  const selectedApplicationTabIndex = Math.max(
    0,
    APPLICATION_DETAIL_TAB_SLOTS.indexOf(activeApplicationTab),
  )
  const summaryAgentClientNumber = isSummaryAgentApplicant
    ? (summaryForm?.agentClientNumber.trim() ?? '')
    : ''
  // A scoped owner looks up an agent they are adding beside their own client.
  const agentLookupCounterparty =
    isProvincialSubmitter &&
    !!authoritativeClientNumber &&
    !savedAgentClientNumber &&
    clientLookupNumbersMatch(summaryOwnerClientNumber, authoritativeClientNumber)
      ? authoritativeClientNumber
      : ''
  const debouncedSummaryOwnerClientNumber = useDebouncedValue(summaryOwnerClientNumber)
  const debouncedSummaryAgentClientNumber = useDebouncedValue(summaryAgentClientNumber)
  const baselineSummaryOwnerClientNumber =
    summaryBaselineForm?.ownerClientNumber.trim() ?? summaryOwnerClientNumber
  const baselineSummaryAgentClientNumber =
    summaryBaselineForm?.agentClientNumber.trim() ?? summaryAgentClientNumber
  const summaryOwnerClientNumberForLookup =
    summaryOwnerClientNumber === baselineSummaryOwnerClientNumber
      ? summaryOwnerClientNumber
      : debouncedSummaryOwnerClientNumber
  const summaryAgentClientNumberForLookup =
    summaryAgentClientNumber === baselineSummaryAgentClientNumber
      ? summaryAgentClientNumber
      : debouncedSummaryAgentClientNumber
  const summaryOwnerClientLocationCode = summaryForm?.ownerClientLocationCode.trim() ?? ''
  const summaryAgentClientLocationCode = isSummaryAgentApplicant
    ? (summaryForm?.agentClientLocationCode.trim() ?? '')
    : ''
  const hasSelectableOwnerClientLocations = ownerClientLocations.some(isSelectableClientLocation)
  const hasSelectableAgentClientLocations = agentClientLocations.some(isSelectableClientLocation)
  const isOwnerClientLookupPending = isLoadingOwnerClientLocations || isLoadingOwnerClientData
  // A client lookup counts as loading until it settles for the current client, so a details
  // card does not show its unavailable warning before the first request starts. A client with
  // no location yet waits for its locations, which can supply the default location.
  const ownerClientLookupKey = hasSummaryForm
    ? clientLookupKey(summaryOwnerClientNumberForLookup, summaryOwnerClientLocationCode)
    : ''
  const agentClientLookupKey = hasSummaryForm
    ? clientLookupKey(summaryAgentClientNumberForLookup, summaryAgentClientLocationCode)
    : ''
  const isOwnerClientDataPending =
    isLoadingOwnerClientData ||
    (!!ownerClientLookupKey && settledOwnerClientLookupKey !== ownerClientLookupKey) ||
    (hasSummaryForm &&
      !!summaryOwnerClientNumberForLookup &&
      !summaryOwnerClientLocationCode &&
      settledOwnerLocationsNumber !== summaryOwnerClientNumberForLookup)
  const isAgentClientDataPending =
    isLoadingAgentClientData ||
    (!!agentClientLookupKey && settledAgentClientLookupKey !== agentClientLookupKey) ||
    (hasSummaryForm &&
      !!summaryAgentClientNumberForLookup &&
      !summaryAgentClientLocationCode &&
      settledAgentLocationsNumber !== summaryAgentClientNumberForLookup)
  const isAgentClientLookupPending = isLoadingAgentClientLocations || isLoadingAgentClientData
  const isSummaryClientLookupPendingForSource = useCallback(
    (source: SummarySaveSource): boolean => {
      if (source === 'owner') return isOwnerClientLookupPending
      if (source === 'agent') {
        return isAgentClientLookupPending || isOwnerClientLookupPending
      }
      return false
    },
    [isAgentClientLookupPending, isOwnerClientLookupPending],
  )
  const ownerClientLocationPlaceholder = !summaryOwnerClientNumber
    ? 'Select location'
    : isLoadingOwnerClientLocations
      ? 'Loading locations'
      : hasSelectableOwnerClientLocations
        ? 'Select location'
        : 'No locations on file'
  const agentClientLocationPlaceholder = !summaryAgentClientNumber
    ? 'Select location'
    : isLoadingAgentClientLocations
      ? 'Loading locations'
      : hasSelectableAgentClientLocations
        ? 'Select location'
        : 'No locations on file'
  const exemptionReasonOptions = optionsWithCurrentValue(
    summaryExemptionReasonOptions,
    summaryForm?.exemptionReasonCode ?? '',
  )
  const productTypeOptions = optionsWithCurrentValue(
    summaryProductTypeOptions,
    summaryForm?.productTypeCode ?? '',
  )
  const growthTypeOptions = optionsWithCurrentValue(
    summaryGrowthTypeOptions,
    summaryForm?.growthTypeCode ?? '',
  )
  const regionOptions = optionsWithCurrentValue(
    summaryRegionOptions,
    summaryForm?.orgUnitNumber ?? '',
    summaryForm?.orgUnitNumber === summaryBaselineForm?.orgUnitNumber
      ? detail?.orgUnitName
      : undefined,
  )
  // Keep the saved list date selectable while editing, as legacy checkListDate() did.
  const scheduleOptions = optionsWithCurrentValue(
    summaryScheduleOptions,
    summaryBaselineForm?.exportScheduleId ?? '',
    detail?.listingDate,
  )
  const summaryFieldsChangedFor = useCallback(
    (fields: ApplicationSummaryField[]): boolean =>
      !!summaryForm &&
      !!summaryBaselineForm &&
      fields.some((field) => !formValuesEqual(summaryForm[field], summaryBaselineForm[field])),
    [summaryForm, summaryBaselineForm],
  )
  const summaryScaleFieldsChanged = summaryFieldsChangedFor(SUMMARY_SAVE_FIELDS.items)
  // A product-only change keeps the Scale save rules, so a submitter's list date does not block it.
  const applicationSummarySaveSource: SummarySaveSource = !summaryScaleFieldsChanged
    ? 'summary'
    : summaryFieldsChangedFor(SUMMARY_SAVE_FIELDS.summary)
      ? 'summary-items'
      : 'items'
  const missingSummaryOptionLabelsForSource = useCallback(
    (source: SummarySaveSource): string[] => {
      return [
        ...(source === 'summary' || source === 'summary-items'
          ? [
              summaryRegionOptions.length === 0 ? 'region' : null,
              summaryExemptionReasonOptions.length === 0 ? 'exemption reason' : null,
            ]
          : []),
        ...(source === 'items' || source === 'summary-items'
          ? [
              summaryProductTypeOptions.length === 0 ? 'product type' : null,
              summaryGrowthTypeOptions.length === 0 ? 'age class' : null,
            ]
          : []),
      ].filter((label): label is string => label !== null)
    },
    [
      summaryExemptionReasonOptions.length,
      summaryGrowthTypeOptions.length,
      summaryProductTypeOptions.length,
      summaryRegionOptions.length,
    ],
  )
  const summaryOptionsUnavailableForSource = useCallback(
    (source: SummarySaveSource): boolean =>
      (source === 'summary' || source === 'summary-items' || source === 'items') &&
      (summaryOptionsAvailability !== 'available' ||
        missingSummaryOptionLabelsForSource(source).length > 0),
    [missingSummaryOptionLabelsForSource, summaryOptionsAvailability],
  )
  const packageReferenceOptionsAvailability =
    summaryOptionsAvailability === 'idle'
      ? 'loading'
      : summaryOptionsAvailability !== 'available'
        ? summaryOptionsAvailability
        : summaryProductTypeOptions.length === 0 || summaryGrowthTypeOptions.length === 0
          ? 'unavailable'
          : 'available'
  const requiredReviewOptionsMissing =
    reviewOptionsAvailability === 'available' && reviewStatusOptions.length === 0
  const resolveApplicationStatusDescription = useCallback(
    (statusCode: string) => {
      const normalizedStatusCode = normalizeReviewStatus(statusCode)
      if (!normalizedStatusCode) {
        return null
      }

      const statusOption = [...summaryApplicationStatusOptions, ...reviewStatusOptions].find(
        (option) => normalizeReviewStatus(option.value) === normalizedStatusCode,
      )
      return (
        statusOption?.label ??
        APPLICATION_STATUS_LABELS[normalizedStatusCode] ??
        normalizedStatusCode
      )
    },
    [reviewStatusOptions, summaryApplicationStatusOptions],
  )
  const applyReviewStatusResult = useCallback(
    (result: ApplicationReviewStatusUpdateResult, fallbackRemark = '') => {
      const statusCode = result.statusCode ? normalizeReviewStatus(result.statusCode) : ''
      if (!statusCode) {
        return
      }

      const statusDescription = resolveApplicationStatusDescription(statusCode)
      const remark = result.remark ?? fallbackRemark
      const insertedRemark =
        remark.trim() && result.remarkId
          ? {
              remarkId: result.remarkId,
              title: remark,
              remark,
              user: result.remarkUser ?? null,
              date: result.remarkDate ? result.remarkDate.slice(0, 10) : null,
              timestamp: result.remarkDate ?? null,
            }
          : null

      setDetail((current) => {
        if (!current) {
          return current
        }

        const remarks = insertedRemark
          ? [
              insertedRemark,
              ...current.remarks.filter((item) => item.remarkId !== insertedRemark.remarkId),
            ]
          : current.remarks

        return {
          ...current,
          applicationStatusCode: statusCode,
          statusDescription,
          remarks,
        }
      })
      setSummaryForm((current) =>
        current ? { ...current, applicationStatusCode: statusCode } : current,
      )
      setSummaryBaselineForm((current) =>
        current ? { ...current, applicationStatusCode: statusCode } : current,
      )
      setReviewStatusCode(statusCode)
      setReviewStatusRemark(remark)
      setReviewStatusBaselineCode(statusCode)
      setReviewStatusRemarkBaseline(remark)
    },
    [resolveApplicationStatusDescription],
  )
  const summarySpeciesCodes = useMemo(
    () => summaryForm?.speciesCodes ?? [],
    [summaryForm?.speciesCodes],
  )
  const summarySpeciesKey = summarySpeciesCodes.join(',')
  const savedSummarySpeciesKey = summaryBaselineForm?.speciesCodes.join(',') ?? ''
  const savedSummaryOrgUnitNumber = summaryBaselineForm?.orgUnitNumber
  const savedSummaryEndUseCode = summaryBaselineForm?.endUseCode
  const summaryFieldErrors = useMemo<FieldErrors<ApplicationSummaryField>>(() => {
    if (!summaryForm) {
      return {}
    }
    // A saved application that already names its owner as the agent can still be saved.
    const keepsSavedOwnerAsAgent =
      !!summaryBaselineForm &&
      isAgentApplicant(summaryBaselineForm.applicantTypeCode) &&
      clientLookupNumbersMatch(
        summaryForm.agentClientNumber,
        summaryBaselineForm.agentClientNumber,
      ) &&
      clientLookupNumbersMatch(summaryForm.ownerClientNumber, summaryBaselineForm.ownerClientNumber)

    return {
      ownerClientNumber: applicationClientNumberFieldError(summaryForm.ownerClientNumber, 'Client'),
      ownerClientLocationCode:
        requiredMaxLengthFieldError(summaryForm.ownerClientLocationCode, 2, 'Client location') ??
        undefined,
      ownerContactName: applicationTextStorageFieldError(
        summaryForm.ownerContactName,
        APPLICATION_CONTACT_NAME_MAX_LENGTH,
        'Contact name',
        true,
        summaryBaselineForm?.ownerContactName,
      ),
      agentClientNumber: isAgentApplicant(summaryForm.applicantTypeCode)
        ? applicationClientNumberFieldError(summaryForm.agentClientNumber, 'Agent client') ||
          (!keepsSavedOwnerAsAgent &&
          clientLookupNumbersMatch(summaryForm.agentClientNumber, summaryForm.ownerClientNumber)
            ? 'The agent must be a different client from the owner.'
            : undefined)
        : undefined,
      agentClientLocationCode: isAgentApplicant(summaryForm.applicantTypeCode)
        ? (requiredMaxLengthFieldError(summaryForm.agentClientLocationCode, 2, 'Agent location') ??
          undefined)
        : undefined,
      agentContactName: isAgentApplicant(summaryForm.applicantTypeCode)
        ? applicationTextStorageFieldError(
            summaryForm.agentContactName,
            APPLICATION_CONTACT_NAME_MAX_LENGTH,
            'Contact name',
            true,
            summaryBaselineForm?.agentContactName,
          )
        : undefined,
      applicantTypeCode: firstValidationError(
        () => requiredFieldError(summaryForm.applicantTypeCode, 'Applicant type'),
        () =>
          ['O', 'M', 'A'].includes(summaryForm.applicantTypeCode)
            ? null
            : 'Applicant type must be Owner, Ministerial, or Agent.',
      ),
      productTypeCode: firstValidationError(
        () => requiredFieldError(summaryForm.productTypeCode, 'Product type'),
        () =>
          summaryProductTypeOptions.some((option) => option.value === summaryForm.productTypeCode)
            ? null
            : 'Select a valid product type.',
      ),
      growthTypeCode: firstValidationError(
        () => requiredFieldError(summaryForm.growthTypeCode, 'Age class'),
        () =>
          summaryGrowthTypeOptions.some((option) => option.value === summaryForm.growthTypeCode)
            ? null
            : 'Select a valid age class.',
      ),
      speciesCodes:
        summaryForm.speciesCodes.length === 0 ? 'At least one species is required.' : undefined,
      endUseCode:
        summaryForm.speciesCodes.length === 0
          ? undefined
          : (requiredFieldError(summaryForm.endUseCode, 'End use') ?? undefined),
      exemptionReasonCode: firstValidationError(
        () =>
          requiredMaxLengthFieldError(
            summaryForm.exemptionReasonCode,
            1,
            'Exemption reason code',
            'Exemption reason',
          ),
        () =>
          summaryExemptionReasonOptions.some(
            (option) => option.value === summaryForm.exemptionReasonCode,
          )
            ? null
            : 'Select a valid exemption reason.',
      ),
      orgUnitNumber: firstValidationError(
        () => requiredFieldError(summaryForm.orgUnitNumber, 'Region'),
        () =>
          isActiveOrUnchangedOption(
            summaryRegionOptions,
            summaryForm.orgUnitNumber,
            summaryBaselineForm?.orgUnitNumber,
          )
            ? null
            : 'Select a valid region.',
      ),
      applicationDate: firstValidationError(
        () => requiredFieldError(summaryForm.applicationDate, 'Application date'),
        () => isoDateFieldError(summaryForm.applicationDate),
      ),
      termDays: firstValidationError(
        () => requiredFieldError(summaryForm.termDays, 'Exemption term'),
        () => nonNegativeWholeNumberFieldError(summaryForm.termDays, 'Exemption term'),
        () => greaterThanFieldError(summaryForm.termDays, 'Exemption term', 0),
        () =>
          maxNumericValueFieldError(
            summaryForm.termDays,
            MAX_APPLICATION_TERM_DAYS,
            'Exemption term',
          ),
      ),
      // Without an open list date to pick, the application saves with none.
      exportScheduleId:
        (!summaryForm.exportScheduleId &&
          (canReviewApplication ||
            (summaryOptionsAvailability === 'available' && summaryScheduleOptions.length === 0))) ||
        (Boolean(summaryForm.exportScheduleId) &&
          isActiveOrUnchangedOption(
            summaryScheduleOptions,
            summaryForm.exportScheduleId,
            summaryBaselineForm?.exportScheduleId,
          ))
          ? undefined
          : 'Select a valid list date.',
      productLocation: applicationTextStorageFieldError(
        summaryForm.productLocation,
        APPLICATION_PRODUCT_LOCATION_MAX_LENGTH,
        'Location of logs',
        productTypeRequiresLogDetails(summaryForm.productTypeCode),
        summaryBaselineForm?.productLocation,
      ),
      applicationVolume: firstValidationError(
        () => requiredFieldError(summaryForm.applicationVolume, 'Application volume'),
        () => greaterThanFieldError(summaryForm.applicationVolume, 'Application volume', 0),
        () => positiveNumericFieldError(summaryForm.applicationVolume),
        () =>
          maxNumericValueFieldError(
            summaryForm.applicationVolume,
            9999999.99,
            'Application volume',
          ),
        () => atMostTwoDecimalFieldError(summaryForm.applicationVolume, 'Application volume'),
      ),
      // Any entered value must fit the stored column; only Harvested Timber requires one.
      averageLogVolume:
        productTypeRequiresLogDetails(summaryForm.productTypeCode) ||
        summaryForm.averageLogVolume.trim()
          ? averageLogVolumeFieldError(summaryForm.averageLogVolume)
          : undefined,
    }
  }, [
    canReviewApplication,
    summaryExemptionReasonOptions,
    summaryForm,
    summaryGrowthTypeOptions,
    summaryProductTypeOptions,
    summaryOptionsAvailability,
    summaryRegionOptions,
    summaryScheduleOptions,
    summaryBaselineForm,
  ])
  /**
   * Checks a save from the card being edited. Field errors show on their fields and focus the
   * first; anything that stops the save without a field to fix shows at the top of the card.
   */
  const validateSummarySave = useCallback(
    (source: SummarySaveSource, validateFields = true): boolean => {
      const section = editingSection ?? 'summary'
      const missingOptionLabels =
        summaryOptionsAvailability === 'available'
          ? missingSummaryOptionLabelsForSource(source)
          : []
      const blockedMessage = !(
        canEditSummary ||
        (canChangeAgentOnly && (source === 'owner' || source === 'agent'))
      )
        ? 'Application details can only be edited while the application is New or Approved.'
        : summaryOptionsUnavailableForSource(source)
          ? missingOptionLabels.length > 0
            ? `Missing required options: ${missingOptionLabels.join(', ')}. Summary changes cannot be saved.`
            : 'Authoritative application options must load before summary changes can be saved.'
          : isSummaryClientLookupPendingForSource(source)
            ? 'Client details must finish loading before summary changes can be saved.'
            : (source === 'items' || source === 'summary-items') &&
                (applicationItemsEditing || applicationItemsDirty || applicationItemsBusy)
              ? 'Save or reset the package, species, or scale draft before saving application item details.'
              : ''
      if (blockedMessage) {
        setActionResult({ kind: 'error', message: blockedMessage, source: section })
        return false
      }

      if (!validateFields) {
        setSummarySaveErrors(null)
        return true
      }

      const fieldsWithErrors = summarySaveFields(source).filter(
        (field) =>
          summaryFieldErrors[field] &&
          !(
            readOnlyApplicantFields.includes(field) &&
            summaryForm &&
            summaryBaselineForm &&
            formValuesEqual(summaryForm[field], summaryBaselineForm[field])
          ),
      )
      if (!summaryForm || fieldsWithErrors.length === 0) {
        setSummarySaveErrors(null)
        return true
      }
      setSummarySaveErrors({
        errors: Object.fromEntries(
          fieldsWithErrors.map((field) => [field, summaryFieldErrors[field]]),
        ),
        values: summaryForm,
      })
      const errorWithoutField = fieldsWithErrors
        .filter(
          (field) =>
            SUMMARY_FIELDS_WITHOUT_ERROR_DISPLAY[section]?.includes(field) ||
            readOnlyApplicantFields.includes(field),
        )
        .map((field) => summaryFieldErrors[field])[0]
      setActionResult(
        errorWithoutField
          ? {
              kind: 'error',
              message:
                section === 'scale'
                  ? `${errorWithoutField} Update Product type on the Application tab.`
                  : errorWithoutField,
              source: section,
            }
          : withoutActionError,
      )
      focusFirstInvalidFieldAfterRender(() =>
        document.getElementById(APPLICATION_EDIT_SECTION_CARD_IDS[section]),
      )
      return false
    },
    [
      applicationItemsBusy,
      applicationItemsDirty,
      applicationItemsEditing,
      canChangeAgentOnly,
      canEditSummary,
      editingSection,
      isSummaryClientLookupPendingForSource,
      missingSummaryOptionLabelsForSource,
      readOnlyApplicantFields,
      summaryBaselineForm,
      summaryFieldErrors,
      summaryForm,
      summaryOptionsAvailability,
      summaryOptionsUnavailableForSource,
    ],
  )
  // Errors from the last save attempt stay on their fields until the user changes them. A
  // product-only change saves as items, so summary field errors no longer apply.
  const visibleSummaryFieldError = (field: ApplicationSummaryField): string | undefined =>
    summarySaveErrors &&
    summaryForm &&
    formValuesEqual(summaryForm[field], summarySaveErrors.values[field]) &&
    !(applicationSummarySaveSource === 'items' && SUMMARY_SAVE_FIELDS.summary.includes(field))
      ? fieldErrorText(summarySaveErrors.errors[field])
      : undefined
  const summarySpeciesCodesError = visibleSummaryFieldError('speciesCodes')
  const onSummarySpeciesChange = (speciesCodes: string[]) => {
    setSummaryForm((current) => (current ? { ...current, speciesCodes } : current))
  }
  const applicationSpeciesMultiSelectOptions = useMemo(() => {
    const options = applicationSpeciesOptions.map((option) => ({
      id: option.code,
      text: `${option.code} - ${option.description}`,
    }))
    for (const code of summarySpeciesCodes) {
      if (!options.some((option) => option.id === code)) {
        options.push({ id: code, text: code })
      }
    }
    return options
  }, [applicationSpeciesOptions, summarySpeciesCodes])
  const selectedApplicationSpeciesOptions = applicationSpeciesMultiSelectOptions.filter((option) =>
    summarySpeciesCodes.includes(option.id),
  )
  // End uses are chosen by name, as the saved scale details show them.
  const applicationEndUseSelectOptions = applicationEndUseOptions.map((option) => ({
    value: option.code,
    label: option.description || option.code,
  }))
  const endUsePlaceholder =
    summarySpeciesCodes.length === 0
      ? 'Add species first'
      : applicationEndUseSelectOptions.length > 0
        ? 'Select end use'
        : 'No end uses on file'

  useEffect(() => {
    if (!hasSummaryForm || !summaryOwnerClientNumberForLookup || !summaryOwnerClientLocationCode) {
      let isActive = true
      void Promise.resolve().then(() => {
        if (!isActive) {
          return
        }
        setOwnerClientData(null)
        setIsLoadingOwnerClientData(false)
        updateClientLookupFailure('owner-data', false)
      })
      return () => {
        isActive = false
      }
    }

    let isActive = true
    void Promise.resolve().then(() => {
      if (isActive) {
        setIsLoadingOwnerClientData(true)
      }
    })

    void fetchApplicationClientData(
      summaryOwnerClientNumberForLookup,
      summaryOwnerClientLocationCode,
      { applicationNumber: applicationNumber ?? '' },
    )
      .then((clientData) => {
        const currentForm = currentSummaryFormRef.current
        if (
          !isActive ||
          !clientLookupNumbersMatch(
            currentForm?.ownerClientNumber ?? '',
            summaryOwnerClientNumberForLookup,
          ) ||
          (currentForm?.ownerClientLocationCode ?? '').trim() !== summaryOwnerClientLocationCode
        ) {
          return
        }

        setSettledOwnerClientLookupKey(
          clientLookupKey(summaryOwnerClientNumberForLookup, summaryOwnerClientLocationCode),
        )
        setOwnerClientData(clientData)
        updateClientLookupFailure('owner-data', false)
        if (!clientData || (!isEditingOwnerDetails && !isEditingSummary)) {
          return
        }

        setSummaryForm((current) => {
          if (
            !current ||
            !clientLookupNumbersMatch(
              current.ownerClientNumber,
              summaryOwnerClientNumberForLookup,
            ) ||
            current.ownerClientLocationCode.trim() !== summaryOwnerClientLocationCode
          ) {
            return current
          }

          const confirmedOwnerClientNumber = clientData.clientNumber.trim()
          return confirmedOwnerClientNumber &&
            current.ownerClientNumber !== confirmedOwnerClientNumber
            ? { ...current, ownerClientNumber: confirmedOwnerClientNumber }
            : current
        })
      })
      .catch(() => {
        const currentForm = currentSummaryFormRef.current
        if (
          isActive &&
          clientLookupNumbersMatch(
            currentForm?.ownerClientNumber ?? '',
            summaryOwnerClientNumberForLookup,
          ) &&
          (currentForm?.ownerClientLocationCode ?? '').trim() === summaryOwnerClientLocationCode
        ) {
          setSettledOwnerClientLookupKey(
            clientLookupKey(summaryOwnerClientNumberForLookup, summaryOwnerClientLocationCode),
          )
          setOwnerClientData(null)
          updateClientLookupFailure('owner-data', true)
        }
      })
      .finally(() => {
        if (isActive) {
          setIsLoadingOwnerClientData(false)
        }
      })

    return () => {
      isActive = false
    }
  }, [
    applicationNumber,
    hasSummaryForm,
    isEditingOwnerDetails,
    isEditingSummary,
    summaryOwnerClientLocationCode,
    summaryOwnerClientNumberForLookup,
    updateClientLookupFailure,
  ])

  useEffect(() => {
    if (!hasSummaryForm || !summaryAgentClientNumberForLookup || !summaryAgentClientLocationCode) {
      let isActive = true
      void Promise.resolve().then(() => {
        if (!isActive) {
          return
        }
        setAgentClientData(null)
        setIsLoadingAgentClientData(false)
        updateClientLookupFailure('agent-data', false)
      })
      return () => {
        isActive = false
      }
    }

    let isActive = true
    void Promise.resolve().then(() => {
      if (isActive) {
        setIsLoadingAgentClientData(true)
      }
    })

    void fetchApplicationClientData(
      summaryAgentClientNumberForLookup,
      summaryAgentClientLocationCode,
      clientLookupContext(applicationNumber ?? '', agentLookupCounterparty),
    )
      .then((clientData) => {
        const currentForm = currentSummaryFormRef.current
        if (
          !isActive ||
          !clientLookupNumbersMatch(
            currentForm?.agentClientNumber ?? '',
            summaryAgentClientNumberForLookup,
          ) ||
          (currentForm?.agentClientLocationCode ?? '').trim() !== summaryAgentClientLocationCode
        ) {
          return
        }

        setSettledAgentClientLookupKey(
          clientLookupKey(summaryAgentClientNumberForLookup, summaryAgentClientLocationCode),
        )
        setAgentClientData(clientData)
        updateClientLookupFailure('agent-data', false)
        if (!clientData || (!isEditingOwnerDetails && !isEditingSummary)) {
          return
        }

        setSummaryForm((current) => {
          if (
            !current ||
            !clientLookupNumbersMatch(
              current.agentClientNumber,
              summaryAgentClientNumberForLookup,
            ) ||
            current.agentClientLocationCode.trim() !== summaryAgentClientLocationCode
          ) {
            return current
          }

          const confirmedAgentClientNumber = clientData.clientNumber.trim()
          return confirmedAgentClientNumber &&
            current.agentClientNumber !== confirmedAgentClientNumber
            ? { ...current, agentClientNumber: confirmedAgentClientNumber }
            : current
        })
      })
      .catch(() => {
        const currentForm = currentSummaryFormRef.current
        if (
          isActive &&
          clientLookupNumbersMatch(
            currentForm?.agentClientNumber ?? '',
            summaryAgentClientNumberForLookup,
          ) &&
          (currentForm?.agentClientLocationCode ?? '').trim() === summaryAgentClientLocationCode
        ) {
          setSettledAgentClientLookupKey(
            clientLookupKey(summaryAgentClientNumberForLookup, summaryAgentClientLocationCode),
          )
          setAgentClientData(null)
          updateClientLookupFailure('agent-data', true)
        }
      })
      .finally(() => {
        if (isActive) {
          setIsLoadingAgentClientData(false)
        }
      })

    return () => {
      isActive = false
    }
  }, [
    agentLookupCounterparty,
    applicationNumber,
    hasSummaryForm,
    isEditingOwnerDetails,
    isEditingSummary,
    summaryAgentClientLocationCode,
    summaryAgentClientNumberForLookup,
    updateClientLookupFailure,
  ])

  // Best effort, only in the Applicant editor: a failed lookup leaves the name as it is.
  useEffect(() => {
    const lookupKey = clientLocationKey(
      summaryOwnerClientNumberForLookup,
      summaryOwnerClientLocationCode,
    )
    const nameTypedForLocation = () => contactNameTypedForRef.current.owner === lookupKey
    if (!isEditingOwnerDetails) {
      contactNameTypedForRef.current.owner = currentSummaryFormRef.current?.ownerContactName.trim()
        ? lookupKey
        : ''
      return
    }
    if (canChangeAgentOnly || !lookupKey || nameTypedForLocation()) {
      return
    }

    let isActive = true
    void fetchApplicationClientContactName(
      summaryOwnerClientNumberForLookup,
      summaryOwnerClientLocationCode,
      'owner',
      { applicationNumber: applicationNumber ?? '' },
    )
      .then((locationContactName) => {
        if (!isActive || nameTypedForLocation()) {
          return
        }

        contactNameTypedForRef.current.owner = ''
        setSummaryForm((current) =>
          current &&
          clientLookupNumbersMatch(current.ownerClientNumber, summaryOwnerClientNumberForLookup) &&
          current.ownerClientLocationCode.trim() === summaryOwnerClientLocationCode &&
          current.ownerContactName !== locationContactName
            ? { ...current, ownerContactName: locationContactName }
            : current,
        )
      })
      .catch(() => undefined)

    return () => {
      isActive = false
    }
  }, [
    applicationNumber,
    canChangeAgentOnly,
    isEditingOwnerDetails,
    summaryOwnerClientLocationCode,
    summaryOwnerClientNumberForLookup,
  ])

  useEffect(() => {
    const lookupKey = clientLocationKey(
      summaryAgentClientNumberForLookup,
      summaryAgentClientLocationCode,
    )
    const nameTypedForLocation = () => contactNameTypedForRef.current.agent === lookupKey
    if (!isEditingOwnerDetails) {
      contactNameTypedForRef.current.agent = currentSummaryFormRef.current?.agentContactName.trim()
        ? lookupKey
        : ''
      return
    }
    if (!lookupKey || nameTypedForLocation()) {
      return
    }

    let isActive = true
    void fetchApplicationClientContactName(
      summaryAgentClientNumberForLookup,
      summaryAgentClientLocationCode,
      'agent',
      clientLookupContext(applicationNumber ?? '', agentLookupCounterparty),
    )
      .then((locationContactName) => {
        if (!isActive || nameTypedForLocation()) {
          return
        }

        contactNameTypedForRef.current.agent = ''
        setSummaryForm((current) =>
          current &&
          clientLookupNumbersMatch(current.agentClientNumber, summaryAgentClientNumberForLookup) &&
          current.agentClientLocationCode.trim() === summaryAgentClientLocationCode &&
          current.agentContactName !== locationContactName
            ? { ...current, agentContactName: locationContactName }
            : current,
        )
      })
      .catch(() => undefined)

    return () => {
      isActive = false
    }
  }, [
    agentLookupCounterparty,
    applicationNumber,
    isEditingOwnerDetails,
    summaryAgentClientLocationCode,
    summaryAgentClientNumberForLookup,
  ])

  useEffect(() => {
    if (!hasSummaryForm) {
      let isActive = true
      void Promise.resolve().then(() => {
        if (!isActive) {
          return
        }
        setOwnerClientLocations([])
        setIsLoadingOwnerClientLocations(false)
        updateClientLookupFailure('owner-locations', false)
      })
      return () => {
        isActive = false
      }
    }

    if (!summaryOwnerClientNumberForLookup) {
      let isActive = true
      void Promise.resolve().then(() => {
        if (!isActive) {
          return
        }
        setOwnerClientLocations([])
        setIsLoadingOwnerClientLocations(false)
        updateClientLookupFailure('owner-locations', false)
        setSummaryForm((current) =>
          current?.ownerClientLocationCode ? { ...current, ownerClientLocationCode: '' } : current,
        )
      })
      return () => {
        isActive = false
      }
    }

    let isActive = true
    void Promise.resolve().then(() => {
      if (isActive) {
        setIsLoadingOwnerClientLocations(true)
      }
    })

    void fetchApplicationClientLocations(
      summaryOwnerClientNumberForLookup,
      'owner',
      applicationNumber ?? '',
    )
      .then((locations) => {
        if (
          !isActive ||
          !clientLookupNumbersMatch(
            currentSummaryFormRef.current?.ownerClientNumber ?? '',
            summaryOwnerClientNumberForLookup,
          )
        ) {
          return
        }

        setSettledOwnerLocationsNumber(summaryOwnerClientNumberForLookup)
        setOwnerClientLocations(locations)
        updateClientLookupFailure('owner-locations', false)
        if (!canEditSummary) {
          return
        }
        setSummaryForm((current) => {
          if (
            !current ||
            !clientLookupNumbersMatch(current.ownerClientNumber, summaryOwnerClientNumberForLookup)
          ) {
            return current
          }

          const nextOwnerClientLocationCode = resolveClientLocationCode(
            locations,
            current.ownerClientLocationCode,
          )
          return current.ownerClientLocationCode === nextOwnerClientLocationCode
            ? current
            : { ...current, ownerClientLocationCode: nextOwnerClientLocationCode }
        })
      })
      .catch(() => {
        if (
          isActive &&
          clientLookupNumbersMatch(
            currentSummaryFormRef.current?.ownerClientNumber ?? '',
            summaryOwnerClientNumberForLookup,
          )
        ) {
          setSettledOwnerLocationsNumber(summaryOwnerClientNumberForLookup)
          setOwnerClientLocations([])
          updateClientLookupFailure('owner-locations', true)
        }
      })
      .finally(() => {
        if (isActive) {
          setIsLoadingOwnerClientLocations(false)
        }
      })

    return () => {
      isActive = false
    }
  }, [
    applicationNumber,
    canEditSummary,
    hasSummaryForm,
    summaryOwnerClientNumberForLookup,
    updateClientLookupFailure,
  ])

  useEffect(() => {
    if (!hasSummaryForm) {
      let isActive = true
      void Promise.resolve().then(() => {
        if (!isActive) {
          return
        }
        setAgentClientLocations([])
        setIsLoadingAgentClientLocations(false)
        updateClientLookupFailure('agent-locations', false)
      })
      return () => {
        isActive = false
      }
    }

    if (!summaryAgentClientNumberForLookup) {
      let isActive = true
      void Promise.resolve().then(() => {
        if (!isActive) {
          return
        }
        setAgentClientLocations([])
        setIsLoadingAgentClientLocations(false)
        updateClientLookupFailure('agent-locations', false)
        setSummaryForm((current) =>
          current?.agentClientLocationCode ? { ...current, agentClientLocationCode: '' } : current,
        )
      })
      return () => {
        isActive = false
      }
    }

    let isActive = true
    void Promise.resolve().then(() => {
      if (isActive) {
        setIsLoadingAgentClientLocations(true)
      }
    })

    void (
      agentLookupCounterparty
        ? fetchApplicationClientLocations(
            summaryAgentClientNumberForLookup,
            'agent',
            applicationNumber ?? '',
            agentLookupCounterparty,
          )
        : fetchApplicationClientLocations(
            summaryAgentClientNumberForLookup,
            'agent',
            applicationNumber ?? '',
          )
    )
      .then((locations) => {
        if (
          !isActive ||
          !clientLookupNumbersMatch(
            currentSummaryFormRef.current?.agentClientNumber ?? '',
            summaryAgentClientNumberForLookup,
          )
        ) {
          return
        }

        setSettledAgentLocationsNumber(summaryAgentClientNumberForLookup)
        setAgentClientLocations(locations)
        updateClientLookupFailure('agent-locations', false)
        if (!resolvesAgentClientLocation) {
          return
        }
        setSummaryForm((current) => {
          if (
            !current ||
            !clientLookupNumbersMatch(current.agentClientNumber, summaryAgentClientNumberForLookup)
          ) {
            return current
          }

          const nextAgentClientLocationCode = resolveClientLocationCode(
            locations,
            current.agentClientLocationCode,
          )
          return current.agentClientLocationCode === nextAgentClientLocationCode
            ? current
            : { ...current, agentClientLocationCode: nextAgentClientLocationCode }
        })
      })
      .catch(() => {
        if (
          isActive &&
          clientLookupNumbersMatch(
            currentSummaryFormRef.current?.agentClientNumber ?? '',
            summaryAgentClientNumberForLookup,
          )
        ) {
          setSettledAgentLocationsNumber(summaryAgentClientNumberForLookup)
          setAgentClientLocations([])
          updateClientLookupFailure('agent-locations', true)
        }
      })
      .finally(() => {
        if (isActive) {
          setIsLoadingAgentClientLocations(false)
        }
      })

    return () => {
      isActive = false
    }
  }, [
    agentLookupCounterparty,
    applicationNumber,
    hasSummaryForm,
    resolvesAgentClientLocation,
    summaryAgentClientNumberForLookup,
    updateClientLookupFailure,
  ])

  useEffect(() => {
    if (!needsApplicationOptions || !hasSummaryForm) {
      let isActive = true
      void Promise.resolve().then(() => {
        if (!isActive) {
          return
        }
        setSummaryOptionsAvailability('idle')
      })
      return () => {
        isActive = false
      }
    }

    let isActive = true
    void Promise.resolve().then(() => {
      if (isActive) {
        setSummaryOptionsAvailability('loading')
      }
    })

    void fetchProvincialApplicationOptions()
      .then((options) => {
        if (!isActive) {
          return
        }

        setSummaryExemptionReasonOptions(options.exemptionReasons)
        setSummaryApplicationStatusOptions(options.applicationStatuses)
        setSummaryProductTypeOptions(options.productTypes)
        setSummaryGrowthTypeOptions(options.growthTypes)
        setAllSummaryRegionOptions(options.regions)
        setSummaryScheduleOptions(
          applicationListDateOptions(
            options.nextSchedules ?? options.currentSchedules,
            options.currentSchedules,
            canReviewApplication,
            formatBusinessIsoDate(),
          ),
        )
        setSummaryOptionsAvailability('available')
      })
      .catch(() => {
        if (!isActive) {
          return
        }

        setSummaryExemptionReasonOptions([])
        setSummaryApplicationStatusOptions([])
        setSummaryProductTypeOptions([])
        setSummaryGrowthTypeOptions([])
        setAllSummaryRegionOptions([])
        setSummaryScheduleOptions([])
        setSummaryOptionsAvailability('unavailable')
      })

    return () => {
      isActive = false
    }
  }, [canReviewApplication, hasSummaryForm, needsApplicationOptions])

  useEffect(() => {
    if (!canEditSummary || !summaryForm?.orgUnitNumber || !summaryForm.productTypeCode) {
      let isActive = true
      void Promise.resolve().then(() => {
        if (!isActive) {
          return
        }
        setApplicationSpeciesOptions([])
      })
      return () => {
        isActive = false
      }
    }

    let isActive = true
    void fetchApplicationRemainingSpecies(
      summaryForm.orgUnitNumber,
      summaryForm.productTypeCode,
      summarySpeciesCodes,
    )
      .then((options) => {
        if (!isActive) {
          return
        }
        setApplicationSpeciesOptions((current) => [
          ...options,
          ...current.filter(
            (option) =>
              summarySpeciesCodes.includes(option.code) &&
              !options.some((remaining) => remaining.code === option.code),
          ),
        ])
      })
      .catch(() => {
        if (!isActive) {
          return
        }
        setApplicationSpeciesOptions([])
      })

    return () => {
      isActive = false
    }
  }, [
    canEditSummary,
    summaryForm?.orgUnitNumber,
    summaryForm?.productTypeCode,
    summarySpeciesCodes,
  ])

  useEffect(() => {
    if (!hasSummaryForm || !summaryForm?.orgUnitNumber || summarySpeciesCodes.length === 0) {
      let isActive = true
      void Promise.resolve().then(() => {
        if (!isActive) {
          return
        }
        setApplicationEndUseOptions([])
      })
      return () => {
        isActive = false
      }
    }

    let isActive = true
    void fetchApplicationEndUsesForSpeciesRegion(summaryForm.orgUnitNumber, summarySpeciesCodes)
      .then((options) => {
        if (!isActive) {
          return
        }
        setApplicationEndUseOptions(options)
        if (!canEditSummary) {
          return
        }
        setSummaryForm((current) => {
          if (!current || current.speciesCodes.join(',') !== summarySpeciesKey) {
            return current
          }
          if (current.endUseCode && options.some((option) => option.code === current.endUseCode)) {
            return current
          }
          // A species change that rules out the end use clears it, as legacy did; the user picks one.
          const keepsSavedEndUse =
            summarySpeciesKey === savedSummarySpeciesKey &&
            current.orgUnitNumber === savedSummaryOrgUnitNumber &&
            current.endUseCode === savedSummaryEndUseCode
          return keepsSavedEndUse ? current : { ...current, endUseCode: '' }
        })
      })
      .catch(() => {
        if (!isActive) {
          return
        }
        setApplicationEndUseOptions([])
      })

    return () => {
      isActive = false
    }
  }, [
    canEditSummary,
    hasSummaryForm,
    savedSummaryEndUseCode,
    savedSummaryOrgUnitNumber,
    savedSummarySpeciesKey,
    summaryForm?.orgUnitNumber,
    summarySpeciesCodes,
    summarySpeciesKey,
  ])

  useEffect(() => {
    if (!canReviewApplication) {
      return
    }

    const loadReviewOptions = async () => {
      try {
        const options = await fetchApplicationReviewOptions()
        setReviewStatusOptions(options.reviewStatuses)
        setReviewOptionsAvailability('available')
      } catch {
        setReviewStatusOptions([])
        setReviewOptionsAvailability('unavailable')
      }
    }

    void loadReviewOptions()
  }, [canReviewApplication])

  const refreshApplicationDocuments = useCallback(async () => {
    if (!applicationNumber) {
      return
    }

    const documentRequestSequence = ++documentRequestSequenceRef.current
    setDocumentLookupAvailability('loading')
    try {
      const documentsResult = await fetchApplicationDocuments(applicationNumber)
      if (documentRequestSequence !== documentRequestSequenceRef.current) {
        return
      }
      setDocumentRows(documentsResult.rows)
      setDocumentLookupAvailability('available')
      setDocumentsErrorMessage('')
    } catch (error) {
      if (documentRequestSequence !== documentRequestSequenceRef.current) {
        return
      }
      setDocumentRows([])
      setDocumentLookupAvailability('unavailable')
      setDocumentsErrorMessage('Unable to retrieve application documents.')
      throw error
    }
  }, [applicationNumber])

  const fetchApplicationDocument = useCallback(
    (row: ProvincialApplicationDocumentRow) =>
      openApplicationDocument(row.id, row.name, applicationNumber ?? ''),
    [applicationNumber],
  )
  const clearActionResult = useCallback(() => setActionResult(null), [])
  const showDocumentOpenError = useCallback(
    (message: string) => setActionResult({ kind: 'error', message, source: 'documents' }),
    [],
  )
  const onOpenDocument = useDocumentOpener({
    recordKey: applicationNumber,
    fetchDocument: fetchApplicationDocument,
    onStart: clearActionResult,
    onError: showDocumentOpenError,
  })

  const onRemoveDocument = useCallback(
    async (row: ProvincialApplicationDocumentRow) => {
      if (!applicationNumber) {
        throw new Error('Application number is unavailable.')
      }

      const documentRequestSequence = ++documentRequestSequenceRef.current
      const isCurrentApplication = () => currentApplicationNumberRef.current === applicationNumber
      const isCurrentDocumentRequest = () =>
        isCurrentApplication() && documentRequestSequence === documentRequestSequenceRef.current
      setIsRemovingDocumentId(row.id)
      setActionResult(null)

      try {
        const removeResult = await removeApplicationDocument(row.id, applicationNumber)
        if (!isCurrentDocumentRequest()) {
          return
        }
        if (!removeResult.success) {
          throw new Error('Document removal failed. Refresh and try again.')
        }

        try {
          const documentsResult = await fetchApplicationDocuments(applicationNumber)
          if (isCurrentDocumentRequest()) {
            setDocumentRows(documentsResult.rows)
            setDocumentLookupAvailability('available')
            setDocumentsErrorMessage('')
            setActionResult({ ...DOCUMENT_DELETED_RESULT, source: 'documents' })
          }
        } catch (refreshError) {
          if (isCurrentDocumentRequest()) {
            console.error(refreshError)
            setDocumentLookupAvailability('unavailable')
            setDocumentsErrorMessage(
              'The document was deleted, but application documents could not be refreshed. Reload the page.',
            )
            setActionResult({
              kind: 'warning',
              message: `${row.name || 'Document'} was deleted. Reload before changing documents again.`,
            })
          }
        }
      } catch (error) {
        if (isCurrentApplication()) {
          console.error(error)
        }
        throw error instanceof Error ? error : new Error('Unable to remove the selected document.')
      } finally {
        if (isCurrentApplication()) {
          setIsRemovingDocumentId(null)
        }
      }
    },
    [applicationNumber],
  )

  const onCancelDocumentEditing = useCallback(() => {
    setDocumentUploadDirty(false)
    setDocumentUploadBusy(false)
    setDocumentUploadResetKey((current) => current + 1)
    setIsEditingDocuments(false)
  }, [])

  const onSaveRemark = useCallback(
    async (refreshAfterSave = true): Promise<boolean> => {
      if (!applicationNumber || !detail || isSavingRemark) {
        return false
      }

      if (editingRemarkId === null ? !canManageRemarks : !canEditSavedRemarks) return false
      if (editingRemarkId !== null && !remarkDirty) {
        setRemarkValidationMessage('')
        setActionResult(null)
        setIsEditingRemarks(false)
        setRemarkBody('')
        setEditingRemarkId(null)
        return true
      }

      const normalizedRemark = remarkBody.trim()
      const remarkError = normalizedRemark
        ? storedRemarkLengthError(normalizedRemark)
        : 'Remark is required.'
      if (remarkError) {
        setRemarkValidationMessage(fieldErrorText(remarkError))
        focusFirstInvalidFieldAfterRender(() =>
          remarkBodyRef.current?.closest('.detail-side-panel'),
        )
        return false
      }

      setRemarkValidationMessage('')
      setActionResult(null)
      setIsSavingRemark(true)
      try {
        const result = await saveApplicationRemark({
          applicationNumber: String(detail.applicationNumber),
          remarkBody: normalizedRemark,
          remarkId: editingRemarkId ?? undefined,
        })
        if (!result.success) {
          setActionResult({
            kind: 'error',
            message: result.message || 'Unable to save application remark.',
          })
          return false
        }

        const parsedRemarkId = Number(result.remarkId)
        const savedRemarkId = Number.isFinite(parsedRemarkId) ? parsedRemarkId : null
        setDetail((current) => {
          if (!current) {
            return current
          }
          const existingRemark = savedRemarkId
            ? current.remarks.find((remark) => remark.remarkId === savedRemarkId)
            : undefined
          const savedRemark = {
            remarkId: savedRemarkId,
            title: result.title || normalizedRemark,
            remark: result.remark || normalizedRemark,
            user: result.user || null,
            // Edits keep their stored entry time; a new remark gets one from the detail reload.
            date: existingRemark?.date ?? null,
            timestamp: existingRemark?.timestamp ?? null,
          }
          return {
            ...current,
            remarks: [
              savedRemark,
              ...current.remarks.filter(
                (remark) => !savedRemarkId || remark.remarkId !== savedRemarkId,
              ),
            ],
          }
        })
        if (refreshAfterSave) {
          const preservedSummaryForm = summaryForm
          const preservedSummaryBaselineForm = summaryBaselineForm
          const preservedReviewStatusCode = reviewStatusCode
          const preservedReviewStatusRemark = reviewStatusRemark
          const preservedReviewStatusBaselineCode = reviewStatusBaselineCode
          const preservedReviewStatusRemarkBaseline = reviewStatusRemarkBaseline
          // Keep the saving dialog's text and edit heading until the refresh finishes.
          await loadApplicationDetail({ preserveRemarkDraft: true })
          setSummaryForm(preservedSummaryForm)
          setSummaryBaselineForm(preservedSummaryBaselineForm)
          setReviewStatusCode(preservedReviewStatusCode)
          setReviewStatusRemark(preservedReviewStatusRemark)
          setReviewStatusBaselineCode(preservedReviewStatusBaselineCode)
          setReviewStatusRemarkBaseline(preservedReviewStatusRemarkBaseline)
        }
        // The refresh makes the page inert; return focus only after it finishes.
        setIsEditingRemarks(false)
        setRemarkBody('')
        setEditingRemarkId(null)
        setActionResult({ kind: 'success', title: 'Remark saved.', message: '', source: 'remarks' })
        return true
      } catch (error) {
        setActionResult({
          kind: 'error',
          message: saveFailureMessage(error, 'Unable to save application remark.'),
        })
        return false
      } finally {
        setIsSavingRemark(false)
      }
    },
    [
      canEditSavedRemarks,
      canManageRemarks,
      remarkDirty,
      applicationNumber,
      detail,
      editingRemarkId,
      isSavingRemark,
      loadApplicationDetail,
      remarkBody,
      reviewStatusCode,
      reviewStatusRemark,
      reviewStatusBaselineCode,
      reviewStatusRemarkBaseline,
      summaryBaselineForm,
      summaryForm,
    ],
  )

  const onSummaryFormChange = useCallback(
    (key: keyof ApplicationSummaryFormState, value: string) => {
      if (key === 'ownerClientNumber') {
        setOwnerClientLocations([])
        setOwnerClientData(null)
      } else if (key === 'ownerClientLocationCode') {
        setOwnerClientData(null)
      } else if (key === 'agentClientNumber') {
        setAgentClientLocations([])
        setAgentClientData(null)
      } else if (key === 'agentClientLocationCode') {
        setAgentClientData(null)
      }

      setSummaryForm((current) => {
        if (!current) {
          return current
        }

        if (key === 'ownerClientNumber') {
          return {
            ...current,
            ownerClientNumber: value,
            ownerClientLocationCode: '',
          }
        }
        if (key === 'agentClientNumber') {
          return {
            ...current,
            agentClientNumber: value,
            agentClientLocationCode: '',
          }
        }
        const next = { ...current, [key]: value }
        return key === 'applicantTypeCode' ? normalizeSummaryAgentFields(next) : next
      })
    },
    [],
  )

  const onOwnerApplicantTypeChange = useCallback(
    (applicantTypeCode: string) => {
      setSummaryForm((current) => {
        if (!current) {
          return current
        }

        // Checking the box again brings back the saved agent with its saved details.
        const restoresSavedAgent =
          applicantTypeCode === 'A' && !current.agentClientNumber && !!savedAgentClientNumber
        const next = {
          ...current,
          applicantTypeCode,
          // A new agent is chosen with the client search; the owner is never prefilled as one.
          agentClientNumber:
            applicantTypeCode === 'A'
              ? current.agentClientNumber || savedAgentClientNumber
              : current.agentClientNumber,
          ...(restoresSavedAgent &&
            summaryBaselineForm && {
              agentClientLocationCode: summaryBaselineForm.agentClientLocationCode,
              agentContactName: summaryBaselineForm.agentContactName,
            }),
        }
        return normalizeSummaryAgentFields(next)
      })
    },
    [savedAgentClientNumber, summaryBaselineForm],
  )

  const discardOwnerDetailsDraft = useCallback(() => {
    setSummaryForm((current) => {
      if (!current || !summaryBaselineForm) {
        return current
      }

      return {
        ...current,
        ownerClientNumber: summaryBaselineForm.ownerClientNumber,
        ownerClientLocationCode: summaryBaselineForm.ownerClientLocationCode,
        ownerContactName: summaryBaselineForm.ownerContactName,
        applicantTypeCode: summaryBaselineForm.applicantTypeCode,
        agentClientNumber: summaryBaselineForm.agentClientNumber,
        agentClientLocationCode: summaryBaselineForm.agentClientLocationCode,
        agentContactName: summaryBaselineForm.agentContactName,
      }
    })
    setSummarySaveErrors(null)
    setActionResult(withoutDraftResult)
    setSummaryAccuracyConfirmationOpen(false)
    setSummaryAccuracyConfirmed(false)
    setSummaryAccuracyApplicationNumber(null)
    setPendingSummarySaveSource('summary')
  }, [summaryBaselineForm])

  const discardSummaryDraft = useCallback(() => {
    setSummaryForm((current) => {
      if (!current || !summaryBaselineForm) {
        return current
      }

      return {
        ...current,
        applicationDate: summaryBaselineForm.applicationDate,
        receivedDate: summaryBaselineForm.receivedDate,
        termDays: summaryBaselineForm.termDays,
        exemptionReasonCode: summaryBaselineForm.exemptionReasonCode,
        exportScheduleId: summaryBaselineForm.exportScheduleId,
        applicationStatusCode: summaryBaselineForm.applicationStatusCode,
        orgUnitNumber: summaryBaselineForm.orgUnitNumber,
        jurisdictionCode: summaryBaselineForm.jurisdictionCode,
        productTypeCode: summaryBaselineForm.productTypeCode,
        ...(SUMMARY_SAVE_FIELDS.items.some(
          (field) => !formValuesEqual(current[field], summaryBaselineForm[field]),
        ) && {
          productLocation: summaryBaselineForm.productLocation,
          growthTypeCode: summaryBaselineForm.growthTypeCode,
          averageLogVolume: summaryBaselineForm.averageLogVolume,
          applicationVolume: summaryBaselineForm.applicationVolume,
          speciesCodes: summaryBaselineForm.speciesCodes,
          endUseCode: summaryBaselineForm.endUseCode,
        }),
      }
    })
    setSummarySaveErrors(null)
    setActionResult(withoutDraftResult)
    setSummaryAccuracyConfirmationOpen(false)
    setSummaryAccuracyConfirmed(false)
    setSummaryAccuracyApplicationNumber(null)
    setPendingSummarySaveSource('summary')
  }, [summaryBaselineForm])

  const discardScaleDraft = useCallback(() => {
    setSummaryForm((current) => {
      if (!current || !summaryBaselineForm) {
        return current
      }

      return {
        ...current,
        applicationVolume: summaryBaselineForm.applicationVolume,
        averageLogVolume: summaryBaselineForm.averageLogVolume,
        productLocation: summaryBaselineForm.productLocation,
        productTypeCode: summaryBaselineForm.productTypeCode,
        growthTypeCode: summaryBaselineForm.growthTypeCode,
        endUseCode: summaryBaselineForm.endUseCode,
        speciesCodes: summaryBaselineForm.speciesCodes,
      }
    })
    setSummarySaveErrors(null)
    setActionResult(withoutDraftResult)
    setSummaryAccuracyConfirmationOpen(false)
    setSummaryAccuracyConfirmed(false)
    setSummaryAccuracyApplicationNumber(null)
    setPendingSummarySaveSource('summary')
  }, [summaryBaselineForm])

  const discardRemarkEditing = useCallback(() => {
    setRemarkBody('')
    setEditingRemarkId(null)
    setRemarkValidationMessage('')
    setIsEditingRemarks(false)
    // The editor showed its save failure; closing it shouldn't repeat it on the page.
    setActionResult((current) =>
      current && !current.source && current.kind === 'error' ? null : current,
    )
  }, [])
  const { confirmDiscard: confirmRemarkDiscard, discardModal: remarkDiscardModal } =
    useDiscardPrompt(remarkDirty)
  const onCancelRemarkEditing = useCallback(() => {
    if (isSavingRemark) return
    confirmRemarkDiscard(discardRemarkEditing)
  }, [confirmRemarkDiscard, discardRemarkEditing, isSavingRemark])

  const onSaveSummary = useCallback(
    async (
      source: SummarySaveSource,
      refreshAfterSave = true,
      accuracyAcknowledged = false,
    ): Promise<boolean> => {
      if (requiresApplicationAccuracyAcknowledgement && !accuracyAcknowledged) {
        return false
      }
      if (
        !applicationNumber ||
        !detail ||
        !summaryForm ||
        isSavingSummary ||
        !validateSummarySave(source)
      ) {
        return false
      }

      setActionResult(null)
      setIsSavingSummary(true)
      try {
        let summaryRequestForm = normalizeSummaryAgentFields(summaryForm)
        const confirmClientNumber = async (
          clientNumber: string,
          clientLocationCode: string,
          counterpartyClientNumber = '',
        ): Promise<string> => {
          const normalizedClientNumber = clientNumber.trim()
          if (!/^\d{1,7}$/.test(normalizedClientNumber) || !clientLocationCode.trim()) {
            return normalizedClientNumber
          }

          const clientData = await fetchApplicationClientData(
            normalizedClientNumber,
            clientLocationCode,
            clientLookupContext(applicationNumber, counterpartyClientNumber),
          )
          return clientData?.clientNumber.trim() || normalizedClientNumber
        }
        const originalOwnerClientNumber = summaryRequestForm.ownerClientNumber
        const originalOwnerClientLocationCode = summaryRequestForm.ownerClientLocationCode
        const originalAgentClientNumber = summaryRequestForm.agentClientNumber
        const originalAgentClientLocationCode = summaryRequestForm.agentClientLocationCode
        const confirmOwnerClientNumber = source === 'owner' || source === 'agent'
        const confirmAgentClientNumber =
          source === 'agent' && isAgentApplicant(summaryRequestForm.applicantTypeCode)
        const [ownerClientNumber, agentClientNumber] = await Promise.all([
          confirmOwnerClientNumber
            ? confirmClientNumber(originalOwnerClientNumber, originalOwnerClientLocationCode)
            : Promise.resolve(originalOwnerClientNumber),
          confirmAgentClientNumber
            ? confirmClientNumber(
                originalAgentClientNumber,
                originalAgentClientLocationCode,
                agentLookupCounterparty,
              )
            : Promise.resolve(originalAgentClientNumber),
        ])
        summaryRequestForm = { ...summaryRequestForm, ownerClientNumber, agentClientNumber }
        setSummaryForm((current) => {
          if (
            !current ||
            current.ownerClientNumber !== originalOwnerClientNumber ||
            current.ownerClientLocationCode !== originalOwnerClientLocationCode ||
            current.agentClientNumber !== originalAgentClientNumber ||
            current.agentClientLocationCode !== originalAgentClientLocationCode
          ) {
            return current
          }

          return { ...current, ownerClientNumber, agentClientNumber }
        })

        // INTENTIONAL_LEGACY_DIVERGENCE(BCEID_APPLICATION_EDIT_CONTRACT):
        // Save only the application fields rendered for every authorized editor; do not make
        // BCeID edits depend on staff-only review status or remark controls.
        const result = await updateApplicationSummary({
          applicationNumber: String(detail.applicationNumber),
          saveSource: source === 'agent' ? 'owner-agent' : source,
          ...(confirmOwnerClientNumber && {
            ownerClientNumber: summaryRequestForm.ownerClientNumber,
            ownerClientLocationCode: summaryRequestForm.ownerClientLocationCode,
            ownerContactName: summaryRequestForm.ownerContactName,
            applicantTypeCode:
              canChangeApplicantType ||
              (submitterManagesAgent &&
                summaryRequestForm.applicantTypeCode !== summaryBaselineForm?.applicantTypeCode)
                ? summaryRequestForm.applicantTypeCode
                : undefined,
          }),
          ...(source === 'agent' && {
            agentClientNumber: summaryRequestForm.agentClientNumber,
            agentClientLocationCode: summaryRequestForm.agentClientLocationCode,
            agentContactName: summaryRequestForm.agentContactName,
          }),
          ...((source === 'summary' || source === 'summary-items') && {
            applicationDate: summaryRequestForm.applicationDate,
            termDays: summaryRequestForm.termDays.trim(),
            exemptionReasonCode: summaryRequestForm.exemptionReasonCode,
            exportScheduleId: summaryRequestForm.exportScheduleId,
            orgUnitNumber: summaryRequestForm.orgUnitNumber,
          }),
          ...((source === 'items' || source === 'summary-items') && {
            applicationVolume: summaryRequestForm.applicationVolume,
            averageLogVolume: summaryRequestForm.averageLogVolume,
            productLocation: summaryRequestForm.productLocation,
            productTypeCode: summaryRequestForm.productTypeCode,
            growthTypeCode: summaryRequestForm.growthTypeCode,
            endUseCode: summaryRequestForm.endUseCode,
            speciesCodes: summaryRequestForm.speciesCodes,
          }),
        })
        if (!result.valid) {
          // A save that sends Region shows the region message on it; other saves keep the notice.
          const section = editingSection ?? 'summary'
          const regionError =
            (source === 'summary' || source === 'summary-items') &&
            !SUMMARY_FIELDS_WITHOUT_ERROR_DISPLAY[section]?.includes('orgUnitNumber')
              ? result.errors.find((error) => error.trim() === FIRST_SCALE_REGION_ERROR)
              : undefined
          const otherErrors = result.errors.filter((error) => error !== regionError)
          if (regionError) {
            setSummarySaveErrors({
              errors: { orgUnitNumber: regionError },
              values: summaryRequestForm,
            })
            focusFirstInvalidFieldAfterRender(() =>
              document.getElementById(APPLICATION_EDIT_SECTION_CARD_IDS[section]),
            )
          }
          if (!regionError || otherErrors.length > 0) {
            setActionResult({
              kind: 'error',
              message:
                otherErrors.length > 0
                  ? otherErrors.join(' ')
                  : result.message || 'Unable to save application summary.',
            })
          }
          return false
        }

        setSummaryForm(summaryRequestForm)
        setSummaryBaselineForm(summaryRequestForm)
        if (refreshAfterSave) {
          const preservedRemarkBody = remarkBody
          const preservedEditingRemarkId = editingRemarkId
          const preservedReviewStatusCode = reviewStatusCode
          const preservedReviewStatusRemark = reviewStatusRemark
          const preservedReviewStatusBaselineCode = reviewStatusBaselineCode
          const preservedReviewStatusRemarkBaseline = reviewStatusRemarkBaseline
          await loadApplicationDetail()
          setRemarkBody(preservedRemarkBody)
          setEditingRemarkId(preservedEditingRemarkId)
          setReviewStatusCode(preservedReviewStatusCode)
          setReviewStatusRemark(preservedReviewStatusRemark)
          setReviewStatusBaselineCode(preservedReviewStatusBaselineCode)
          setReviewStatusRemarkBaseline(preservedReviewStatusRemarkBaseline)
        }
        setSummarySaveErrors(null)
        setActionResult({
          kind: 'success',
          title: APPLICATION_SAVED_TITLE,
          message: '',
          // The review card keeps its save notice at page level.
          ...(editingSection && editingSection !== 'review' && { source: editingSection }),
        })
        return true
      } catch (error) {
        setActionResult({
          kind: 'error',
          message: saveFailureMessage(error, 'Unable to save application summary.'),
        })
        return false
      } finally {
        setIsSavingSummary(false)
      }
    },
    [
      agentLookupCounterparty,
      applicationNumber,
      canChangeApplicantType,
      detail,
      editingRemarkId,
      editingSection,
      isSavingSummary,
      loadApplicationDetail,
      remarkBody,
      requiresApplicationAccuracyAcknowledgement,
      reviewStatusCode,
      reviewStatusRemark,
      reviewStatusBaselineCode,
      reviewStatusRemarkBaseline,
      submitterManagesAgent,
      summaryBaselineForm?.applicantTypeCode,
      summaryForm,
      validateSummarySave,
    ],
  )

  const closeSummaryAccuracyConfirmation = useCallback(() => {
    setSummaryAccuracyConfirmationOpen(false)
    setSummaryAccuracyConfirmed(false)
    setSummaryAccuracyApplicationNumber(null)
    setPendingSummarySaveSource('summary')
  }, [])

  const completeSummarySave = useCallback(
    async (source: SummarySaveSource, accuracyAcknowledged = false): Promise<boolean> => {
      const saved = await onSaveSummary(source, true, accuracyAcknowledged)
      if (saved) {
        setEditingSection(null)
      }
      return saved
    },
    [onSaveSummary],
  )

  const discardReviewDraft = useCallback(() => {
    setReviewStatusCode(reviewStatusBaselineCode)
    setReviewStatusRemark(reviewStatusRemarkBaseline)
    setReviewValidationMessage('')
    setIsRetryingApprovalRemark(false)
  }, [reviewStatusBaselineCode, reviewStatusRemarkBaseline])

  const onRequestSaveSummary = useCallback(
    (source: SummarySaveSource) => {
      if (isSavingSummary) return
      const unchanged =
        Boolean(summaryBaselineForm) && !summaryFieldsChangedFor(summarySaveFields(source))
      if (!validateSummarySave(source, !unchanged)) {
        return
      }
      if (unchanged) {
        setActionResult(null)
        setEditingSection(null)
        return
      }
      // Legacy warns when the packages hold less than the application volume.
      const volumeShortfall =
        (source === 'items' || source === 'summary-items') &&
        !isApplicationExpired &&
        !!detail &&
        !!summaryForm &&
        !isApplicationVolumeUsed(summaryForm.applicationVolume, detail.packages)
      if (!requiresApplicationAccuracyAcknowledgement && !volumeShortfall) {
        void completeSummarySave(source)
        return
      }
      setActionResult(null)
      setPendingSummarySaveSource(source)
      setSummaryVolumeShortfall(volumeShortfall)
      setSummaryAccuracyConfirmed(false)
      setSummaryAccuracyApplicationNumber(applicationNumber ?? null)
      setSummaryAccuracyConfirmationOpen(true)
    },
    [
      isSavingSummary,
      summaryBaselineForm,
      summaryFieldsChangedFor,
      applicationNumber,
      completeSummarySave,
      detail,
      isApplicationExpired,
      requiresApplicationAccuracyAcknowledgement,
      summaryForm,
      validateSummarySave,
    ],
  )

  const onConfirmSummaryAccuracy = useCallback(async () => {
    if (
      (requiresApplicationAccuracyAcknowledgement && !summaryAccuracyConfirmed) ||
      isSavingSummary
    )
      return
    const saved = await completeSummarySave(pendingSummarySaveSource, true)
    if (!saved) {
      throw new Error('Application changes were not saved.')
    }
  }, [
    completeSummarySave,
    isSavingSummary,
    pendingSummarySaveSource,
    requiresApplicationAccuracyAcknowledgement,
    summaryAccuracyConfirmed,
  ])

  const onApproveApplication = useCallback(async (): Promise<'saved' | 'partial' | 'failed'> => {
    if (
      !detail ||
      isSubmittingReviewAction ||
      (isRetryingApprovalRemark ? !canManageRemarks : !canApproveApplicationReview)
    ) {
      return 'failed'
    }

    setActionResult(null)
    const approvalRemark = reviewStatusRemark.trim()
    if (isRetryingApprovalRemark && !approvalRemark) {
      setReviewValidationMessage(APPROVAL_REMARK_REQUIRED_MESSAGE)
      focusFirstInvalidFieldAfterRender(() =>
        document.getElementById(APPLICATION_EDIT_SECTION_CARD_IDS.review),
      )
      return 'failed'
    }
    setReviewValidationMessage('')
    setIsSubmittingReviewAction(true)
    try {
      if (!isRetryingApprovalRemark) {
        const result = await approveApplicationReview(String(detail.applicationNumber))
        if (!result.valid || !result.updated) {
          setActionResult({
            kind: 'error',
            message: result.message || 'Unable to approve application.',
          })
          return 'failed'
        }
        applyReviewStatusResult(result, '')
      }

      if (approvalRemark && canManageRemarks) {
        const retainFailedRemark = (reason?: string) => {
          // Review owns this draft; the separate Remarks editor may already have unsaved work.
          setReviewStatusRemark(approvalRemark)
          setIsRetryingApprovalRemark(true)
          setEditingSection('review')
          selectApplicationTab('review')
          setReviewValidationMessage(
            `Application approved, but the remark was not saved. Retry saving the remark.${reason ? ` ${reason}` : ''}`,
          )
        }
        try {
          const remarkResult = await saveApplicationRemark({
            applicationNumber: String(detail.applicationNumber),
            remarkBody: approvalRemark,
          })
          if (!remarkResult.success) {
            retainFailedRemark(remarkResult.message)
            return 'partial'
          }
        } catch {
          retainFailedRemark()
          return 'partial'
        }
        setIsRetryingApprovalRemark(false)
        try {
          // Approval updates the status in both summary states; keep unrelated edits and
          // their saved baseline while refreshing the newly persisted review remark.
          await loadApplicationDetail({ preserveRemarkDraft: true, preserveSummaryDraft: true })
        } catch {
          setActionResult({
            kind: 'error',
            message: 'Application approved and remark saved, but the page could not refresh.',
          })
          return 'saved'
        }
      }
      setIsRetryingApprovalRemark(false)
      setActionResult({
        kind: 'success',
        title: isRetryingApprovalRemark ? 'Remark saved.' : 'Application approved.',
        message: '',
        source: 'review',
      })
      return 'saved'
    } catch (error) {
      setActionResult({
        kind: 'error',
        message: saveFailureMessage(error, 'Unable to approve application.'),
      })
      return 'failed'
    } finally {
      setIsSubmittingReviewAction(false)
    }
  }, [
    applyReviewStatusResult,
    canApproveApplicationReview,
    canManageRemarks,
    detail,
    isRetryingApprovalRemark,
    isSubmittingReviewAction,
    loadApplicationDetail,
    reviewStatusRemark,
    selectApplicationTab,
  ])

  const onApproveApplicationFromEdit = useCallback(async () => {
    if ((await onApproveApplication()) === 'saved') {
      setEditingSection(null)
    }
  }, [onApproveApplication])

  const refreshApplicationDetailPreservingDrafts = useCallback(async (): Promise<void> => {
    const targetApplicationNumber = applicationNumber
    if (
      !targetApplicationNumber ||
      currentApplicationNumberRef.current !== targetApplicationNumber
    ) {
      return
    }

    const preservedSummaryForm = summaryForm
    const preservedSummaryBaselineForm = summaryBaselineForm
    const preservedSummarySaveErrors = summarySaveErrors
    const preservedRemarkBody = remarkBody
    const preservedEditingRemarkId = editingRemarkId
    const preservedRemarkValidationMessage = remarkValidationMessage
    const preservedReviewStatusCode = reviewStatusCode
    const preservedReviewStatusRemark = reviewStatusRemark
    const preservedReviewStatusBaselineCode = reviewStatusBaselineCode
    const preservedReviewStatusRemarkBaseline = reviewStatusRemarkBaseline
    const preservedReviewValidationMessage = reviewValidationMessage

    await loadApplicationDetail()
    if (currentApplicationNumberRef.current !== targetApplicationNumber) return

    setSummaryForm(preservedSummaryForm)
    setSummaryBaselineForm(preservedSummaryBaselineForm)
    setSummarySaveErrors(preservedSummarySaveErrors)
    setRemarkBody(preservedRemarkBody)
    setEditingRemarkId(preservedEditingRemarkId)
    setRemarkValidationMessage(preservedRemarkValidationMessage)
    setReviewStatusCode(preservedReviewStatusCode)
    setReviewStatusRemark(preservedReviewStatusRemark)
    setReviewStatusBaselineCode(preservedReviewStatusBaselineCode)
    setReviewStatusRemarkBaseline(preservedReviewStatusRemarkBaseline)
    setReviewValidationMessage(preservedReviewValidationMessage)
  }, [
    applicationNumber,
    editingRemarkId,
    loadApplicationDetail,
    remarkBody,
    remarkValidationMessage,
    reviewStatusBaselineCode,
    reviewStatusCode,
    reviewStatusRemark,
    reviewStatusRemarkBaseline,
    reviewValidationMessage,
    summaryBaselineForm,
    summaryForm,
    summarySaveErrors,
  ])

  const summaryDirty =
    ((canEditSummary && (isEditingSummary || isEditingOwnerDetails || isEditingApplicationItems)) ||
      (canChangeAgentOnly && isEditingOwnerDetails)) &&
    !!summaryForm &&
    !!summaryBaselineForm &&
    !formValuesEqual(summaryForm, summaryBaselineForm)
  const activeSummarySaveSource: SummarySaveSource = isEditingApplicationItems
    ? 'items'
    : isEditingOwnerDetails
      ? isSummaryAgentApplicant
        ? 'agent'
        : 'owner'
      : applicationSummarySaveSource
  const activeMissingSummaryOptionLabels =
    missingSummaryOptionLabelsForSource(activeSummarySaveSource)
  const activeRequiredSummaryOptionsMissing =
    summaryOptionsAvailability === 'available' && activeMissingSummaryOptionLabels.length > 0
  const reviewDirty =
    isRetryingApprovalRemark ||
    (canEditApplicationReview &&
      isEditingReview &&
      // The review form opens on its default status; only a different choice is a change.
      (normalizedReviewStatusCode !== reviewFormDefaultStatusCode ||
        reviewStatusRemark !== reviewStatusRemarkBaseline))
  const isApplicationDirty =
    summaryDirty || remarkDirty || reviewDirty || applicationItemsDirty || documentUploadDirty
  const isApplicationBusy =
    isSavingSummary ||
    isSavingRemark ||
    isSubmittingReviewAction ||
    applicationItemsBusy ||
    isRemovingDocumentId !== null ||
    documentUploadBusy

  const discardEditSectionDraft = useCallback(
    (section: ApplicationEditSection) => {
      if (section === 'owner') discardOwnerDetailsDraft()
      else if (section === 'summary') discardSummaryDraft()
      else if (section === 'scale') discardScaleDraft()
      else discardReviewDraft()
    },
    [discardOwnerDetailsDraft, discardReviewDraft, discardScaleDraft, discardSummaryDraft],
  )
  const onDiscardApplicationChanges = useCallback(() => {
    setSummaryForm(
      summaryBaselineForm ??
        (detail ? normalizeSummaryAgentFields(toSummaryFormState(detail)) : null),
    )
    setEditingSection(null)
    setApplicationItemsEditing(false)
    setIsEditingDocuments(false)
    setIsEditingRemarks(false)
    setIsRetryingApprovalRemark(false)
    closeSummaryAccuracyConfirmation()
    setSummarySaveErrors(null)
    setRemarkBody('')
    setEditingRemarkId(null)
    setRemarkValidationMessage('')
    setReviewStatusCode(reviewStatusBaselineCode)
    setReviewStatusRemark(reviewStatusRemarkBaseline)
    setReviewValidationMessage('')
    setActionResult(withoutDraftResult)
    setDocumentUploadDirty(false)
    setDocumentUploadBusy(false)
    setDocumentUploadResetKey((current) => current + 1)
    setApplicationItemsDirty(false)
    setApplicationItemsBusy(false)
    setApplicationItemsResetKey((current) => current + 1)
  }, [
    closeSummaryAccuracyConfirmation,
    detail,
    reviewStatusBaselineCode,
    reviewStatusRemarkBaseline,
    summaryBaselineForm,
  ])

  const sections = useEditSections<ApplicationEditSection>({
    isDirty: isEditingReview ? reviewDirty : summaryDirty,
    onDiscard: discardEditSectionDraft,
    state: [editingSection, setEditingSection],
    leaveGuard: {
      isDirty: isApplicationDirty,
      isBusy: isApplicationBusy,
      onDiscard: () => {
        if (
          applicationItemsEditing ||
          applicationItemsDirty ||
          isEditingDocuments ||
          documentUploadDirty ||
          isEditingRemarks ||
          remarkDirty ||
          isRetryingApprovalRemark
        )
          onDiscardApplicationChanges()
      },
    },
  })

  const ownerApplicantTypeCode = summaryForm?.applicantTypeCode ?? ''
  const ownerApplicantTypeLabel = applicantTypeLabel(ownerApplicantTypeCode)
  // Without an applicant type control, clearing "I'm an agent" keeps a saved Ministerial type.
  const ownerNonAgentApplicantTypeCode =
    summaryBaselineForm?.applicantTypeCode.trim().toUpperCase() === 'M' ? 'M' : 'O'
  // Figma heads the owner's details "Owner". A Ministerial applicant keeps its type visible
  // there, and an agent applicant's agent gets its own section below.
  const ownerSectionTitle =
    ownerApplicantTypeCode.trim().toUpperCase() === 'M' ? ownerApplicantTypeLabel : 'Owner'
  const ownerClientLocationCode = summaryForm?.ownerClientLocationCode?.trim() ?? ''
  const ownerClientLocationName = ownerClientLocations.find(
    (location) => location.locationCode === ownerClientLocationCode,
  )?.locationName
  const ownerClientLocationDisplay = clientLocationLabel(
    ownerClientLocationCode,
    ownerClientLocationName ?? '',
    ownerClientData?.locationName ?? '',
  )
  const agentClientLocationCode = summaryForm?.agentClientLocationCode?.trim() ?? ''
  const agentClientLocationName = agentClientLocations.find(
    (location) => location.locationCode === agentClientLocationCode,
  )?.locationName
  const agentClientLocationDisplay = clientLocationLabel(
    agentClientLocationCode,
    agentClientLocationName ?? '',
    agentClientData?.locationName ?? '',
  )
  const summaryExemptionReasonDescription = optionDescription(
    exemptionReasonOptions,
    summaryForm?.exemptionReasonCode,
  )
  const summaryProductTypeDescription = optionDescription(
    productTypeOptions,
    summaryForm?.productTypeCode ?? detail?.productTypeCode,
  )
  const summaryProductTypeCode = summaryForm?.productTypeCode ?? detail?.productTypeCode ?? ''
  const summaryLogDetailsRequired = productTypeRequiresLogDetails(summaryProductTypeCode)
  const summaryRegionDescription =
    optionDescription(regionOptions, summaryForm?.orgUnitNumber) ||
    detail?.orgUnitName ||
    String(detail?.orgUnitNumber ?? '')
  // Read-only Advertising details show saved values while the Application editor holds a product change.
  const savedScaleForm = summaryBaselineForm ?? summaryForm
  const savedGrowthTypeDescription = optionDescription(
    optionsWithCurrentValue(summaryGrowthTypeOptions, savedScaleForm?.growthTypeCode ?? ''),
    savedScaleForm?.growthTypeCode,
  )
  const savedEndUseCode = savedScaleForm?.endUseCode.trim() ?? ''
  const savedEndUseDescription =
    applicationEndUseOptions.find((option) => option.code === savedEndUseCode)?.description ??
    savedEndUseCode
  const ownerClientDetailFields: Array<[string, ReactNode]> = [
    ['Contact name', displayValue(summaryForm?.ownerContactName)],
    [
      'Client',
      displayValue(
        clientDisplayName(
          ownerClientData,
          summaryForm?.ownerClientNumber ?? String(detail?.ownerClientNumber ?? ''),
        ),
      ),
    ],
    ['Client location', displayValue(ownerClientLocationDisplay)],
  ]
  const ownerClientSummaryContent = (
    <ClientDataSummary
      title="Applicant client details"
      showTitle={false}
      clientData={ownerClientData}
      isLoading={isOwnerClientDataPending}
      detailFields={ownerClientDetailFields}
    />
  )
  const agentClientDetailFields: Array<[string, ReactNode]> = [
    ['Contact name', displayValue(summaryForm?.agentContactName)],
    [
      'Agent client',
      displayValue(
        clientDisplayName(
          agentClientData,
          summaryForm?.agentClientNumber ?? String(detail?.agentClientNumber ?? ''),
        ),
      ),
    ],
    ['Agent location', displayValue(agentClientLocationDisplay)],
  ]
  const agentClientSummaryContent = summaryAgentClientNumber ? (
    <ClientDataSummary
      title="Agent details"
      showTitle={false}
      clientData={agentClientData}
      isLoading={isAgentClientDataPending}
      detailFields={agentClientDetailFields}
    />
  ) : (
    <EmptyState
      title="No agent assigned"
      description="No agent is assigned to this application."
      headingLevel={3}
    />
  )

  const applicationOffersContent = detail ? (
    <section
      id="application-offers"
      className="application-detail-section detail-offers-section"
      aria-label="Offers"
    >
      {detail.offers.length > 0 ? (
        <TableFrame ariaLabel="Application offers">
          <Table size="md" useZebraStyles>
            <TableHead>
              <TableRow>
                <TableHeader>Company name</TableHeader>
                <TableHeader>Date and time received</TableHeader>
              </TableRow>
            </TableHead>
            <TableBody>
              {detail.offers.map((item) => (
                <TableRow key={item.offerNumber}>
                  <TableCell>{displayTableValue(item.companyName)}</TableCell>
                  <TableCell>
                    {item.receivedTimestamp
                      ? formatBusinessDateTimeLabel(item.receivedTimestamp)
                      : displayValue(item.receivedDate)}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableFrame>
      ) : (
        <EmptyState
          title="No offers found"
          description="No offers are linked to this application."
          headingLevel={2}
          variant="tab"
        />
      )}
    </section>
  ) : null

  // Figma places each tab's add action in its empty state, and above the list once rows exist.
  const showsEmptyApplicationDocuments =
    documentLookupAvailability === 'available' && !hasApplicationDocuments
  const applicationScaleForm = summaryForm && (
    <RecordFieldGrid editing>
      <RecordFieldRow>
        <RecordFieldCell span="full">
          <TextArea
            className="application-scale-form__location"
            id="applicationSummaryProductLocation"
            labelText={requiredLabel('Location of logs', summaryLogDetailsRequired)}
            aria-required={summaryLogDetailsRequired}
            enableCounter
            maxCount={APPLICATION_PRODUCT_LOCATION_MAX_LENGTH}
            maxLength={APPLICATION_PRODUCT_LOCATION_MAX_LENGTH}
            value={summaryForm.productLocation}
            invalid={Boolean(visibleSummaryFieldError('productLocation'))}
            invalidText={visibleSummaryFieldError('productLocation')}
            onChange={(event) => onSummaryFormChange('productLocation', event.target.value)}
          />
        </RecordFieldCell>
      </RecordFieldRow>
      <RecordFieldRow>
        <RecordFieldCell>
          <SearchableSelect
            id="applicationSummaryGrowthType"
            labelText={requiredLabel('Age class')}
            required
            value={summaryForm.growthTypeCode}
            invalid={Boolean(visibleSummaryFieldError('growthTypeCode'))}
            invalidText={visibleSummaryFieldError('growthTypeCode')}
            disabled={
              summaryOptionsAvailability !== 'available' || summaryGrowthTypeOptions.length === 0
            }
            placeholder="Select age class"
            options={optionsWithCurrentValue(growthTypeOptions, summaryForm.growthTypeCode)}
            onChange={(value) => onSummaryFormChange('growthTypeCode', value.toUpperCase())}
          />
        </RecordFieldCell>
      </RecordFieldRow>
      <RecordFieldRow>
        <RecordFieldCell>
          <TextInput
            id="applicationSummaryAverageLogVolume"
            labelText={requiredLabel('Average log volume (m³)', summaryLogDetailsRequired)}
            aria-required={summaryLogDetailsRequired}
            inputMode="decimal"
            value={summaryForm.averageLogVolume}
            invalid={Boolean(visibleSummaryFieldError('averageLogVolume'))}
            invalidText={visibleSummaryFieldError('averageLogVolume')}
            onChange={(event) => onSummaryFormChange('averageLogVolume', event.target.value)}
          />
        </RecordFieldCell>
        <RecordFieldCell>
          <TextInput
            id="applicationSummaryVolume"
            labelText={requiredLabel('Application volume (m³)')}
            aria-required="true"
            helperText="Must be greater than 0"
            inputMode="decimal"
            value={summaryForm.applicationVolume}
            invalid={Boolean(visibleSummaryFieldError('applicationVolume'))}
            invalidText={visibleSummaryFieldError('applicationVolume')}
            onChange={(event) => onSummaryFormChange('applicationVolume', event.target.value)}
          />
        </RecordFieldCell>
      </RecordFieldRow>
      <RecordFieldRow>
        <RecordFieldCell>
          <FilterableMultiSelect
            id="applicationSummarySpecies"
            titleText={requiredLabel('Species list')}
            items={applicationSpeciesMultiSelectOptions}
            itemToString={(item) => item?.text ?? ''}
            selectedItems={selectedApplicationSpeciesOptions}
            placeholder="Select species"
            inputProps={{
              'aria-required': true,
              // Carbon shows the error under the list without linking it.
              ...(summarySpeciesCodesError &&
                applicationSpeciesMultiSelectOptions.length > 0 && {
                  'aria-invalid': true,
                  'aria-describedby': 'applicationSummarySpecies-error',
                }),
            }}
            disabled={applicationSpeciesMultiSelectOptions.length === 0}
            invalid={Boolean(summarySpeciesCodesError)}
            invalidText={
              <span id="applicationSummarySpecies-error">{summarySpeciesCodesError}</span>
            }
            onChange={({ selectedItems }) =>
              onSummarySpeciesChange(selectedItems.map((item) => item.id))
            }
          />
          <SelectedItemTags
            items={summarySpeciesCodes}
            itemKey={(code) => code}
            itemText={(code) => code}
            disabled={applicationSpeciesMultiSelectOptions.length === 0}
            onRemove={(code) =>
              onSummarySpeciesChange(summarySpeciesCodes.filter((selected) => selected !== code))
            }
          />
          {summarySpeciesCodesError && applicationSpeciesMultiSelectOptions.length === 0 && (
            <p className="legacy-search-error" role="alert">
              {summarySpeciesCodesError}
            </p>
          )}
        </RecordFieldCell>
        <RecordFieldCell>
          <SearchableSelect
            id="applicationSummaryEndUse"
            labelText={requiredLabel('End use')}
            required
            value={summaryForm.endUseCode}
            invalid={Boolean(visibleSummaryFieldError('endUseCode'))}
            invalidText={visibleSummaryFieldError('endUseCode')}
            disabled={
              summaryForm.speciesCodes.length === 0 || applicationEndUseSelectOptions.length === 0
            }
            placeholder={endUsePlaceholder}
            options={applicationEndUseSelectOptions}
            onChange={(value) => onSummaryFormChange('endUseCode', value)}
          />
        </RecordFieldCell>
      </RecordFieldRow>
      <RecordFieldRow>
        <RecordFieldCell>
          <dl className="detail-field-item">
            <dt className="detail-field-label">Total pieces</dt>
            <dd className="detail-field-value">{applicationTotalPieces.toLocaleString()}</dd>
          </dl>
        </RecordFieldCell>
      </RecordFieldRow>
    </RecordFieldGrid>
  )

  const hasApplicationRemarks = (detail?.remarks?.length ?? 0) > 0
  const startRemarkEditing = (
    launcher: HTMLButtonElement,
    remark?: { remarkId?: string | number | null; remark: string },
  ): void => {
    if (
      (remark ? !canEditSavedRemarks : !canManageRemarks) ||
      isSavingRemark ||
      (remark && !remark.remarkId)
    )
      return
    confirmRemarkDiscard(() => {
      remarkLauncherRef.current = launcher
      setEditingRemarkId(remark?.remarkId ? String(remark.remarkId) : null)
      setRemarkBody(remark?.remark ?? '')
      setRemarkValidationMessage('')
      setIsEditingRemarks(true)
      if (isEditingRemarks) requestAnimationFrame(() => remarkBodyRef.current?.focus())
    })
  }
  const addApplicationRemarkButton = canManageRemarks ? (
    <Button
      kind="tertiary"
      size="md"
      className="detail-remarks-add-button"
      renderIcon={Add}
      disabled={isSavingRemark}
      onClick={(event) => startRemarkEditing(event.currentTarget)}
    >
      Add remark
    </Button>
  ) : null

  const openReviewEditor = () =>
    sections.startEditing('review', () => {
      setActionResult(withoutSavedSectionResult)
      setReviewValidationMessage('')
      setReviewStatusCode(reviewFormDefaultStatusCode)
      setReviewStatusRemark('')
    })
  const onSaveReview = () => {
    const reviewOptionsMessage = isRetryingApprovalRemark
      ? ''
      : reviewOptionsAvailability !== 'available'
        ? 'Authoritative review options must load before review changes can be saved.'
        : normalizedReviewStatusCode !== 'APP' && reviewStatusOptions.length === 0
          ? 'No authoritative review statuses are configured. Review status updates are disabled.'
          : ''
    if (reviewOptionsMessage) {
      setActionResult({ kind: 'error', message: reviewOptionsMessage, source: 'review' })
    } else if (normalizedReviewStatusCode === 'APP') {
      void onApproveApplicationFromEdit()
    } else if (
      detail &&
      disapproveStatusOptions.some((option) => option.value === normalizedReviewStatusCode)
    ) {
      // Rejected and Withdrawn continue in the disapproval dialog, which saves the status.
      setReviewValidationMessage('')
      setReviewDisapproveTarget({
        applicationNumber: String(detail.applicationNumber),
        statusCode: normalizedReviewStatusCode,
        remark: reviewStatusRemark,
      })
    } else {
      setReviewValidationMessage(REVIEW_STATUS_REQUIRED_MESSAGE)
      focusFirstInvalidFieldAfterRender(() =>
        document.getElementById(APPLICATION_EDIT_SECTION_CARD_IDS.review),
      )
    }
  }
  const isReviewNotStarted =
    normalizeReviewStatus(detail?.applicationStatusCode ?? '') === 'NEW' &&
    !reviewStatusRemarkBaseline
  const updateReviewStatusButton = (
    <Button
      kind="tertiary"
      size="md"
      className="detail-review-update-button"
      renderIcon={Edit}
      ref={sections.editButtonRef('review')}
      onClick={openReviewEditor}
    >
      Update status
    </Button>
  )

  const applicationReviewContent = detail ? (
    canReviewApplication ? (
      <Tile
        id="application-review"
        ref={sections.sectionRef('review')}
        className={`application-detail-section application-detail-review${
          isReviewNotStarted && !isEditingReview ? ' application-detail-review--empty' : ''
        }`}
        role="region"
        aria-label="Application review"
      >
        {(!isReviewNotStarted || isEditingReview) && (
          <div className="detail-section-card__header">
            <DetailCardTitle icon={Stamp}>Application review</DetailCardTitle>
            {canEditApplicationReview &&
              !isEditingReview &&
              !isReviewNotStarted &&
              updateReviewStatusButton}
          </div>
        )}
        {reviewActionResult && (
          <ActionResultNotification
            result={reviewActionResult}
            onClose={() => setActionResult(null)}
            focusOnReveal={!canEditApplicationReview && !isEditingReview}
          />
        )}
        {isEditingReview ? (
          <div className="application-detail-review__form">
            <RequiredFieldsLegend className="application-detail-required" />
            <RecordFieldGrid editing>
              <RecordFieldRow>
                <RecordFieldCell>
                  <RadioButtonGroup
                    legendText={requiredLabel('Application status')}
                    required
                    name="applicationDetailReviewStatus"
                    valueSelected={reviewStatusCode}
                    invalid={isReviewStatusInvalid}
                    invalidText={
                      isReviewStatusInvalid
                        ? fieldErrorText(REVIEW_STATUS_REQUIRED_MESSAGE)
                        : undefined
                    }
                    disabled={
                      isRetryingApprovalRemark ||
                      isSubmittingReviewAction ||
                      reviewOptionsAvailability !== 'available'
                    }
                    onChange={(value) => {
                      const nextStatus = String(value)
                      setReviewStatusCode(nextStatus)
                      if (nextStatus === 'APP' && !canManageRemarks) {
                        setReviewStatusRemark('')
                      }
                      setReviewValidationMessage('')
                    }}
                  >
                    {[
                      ...(canApproveApplicationReview || isRetryingApprovalRemark
                        ? [{ value: 'APP', label: 'Approved' }]
                        : []),
                      ...disapproveStatusOptions,
                    ].map((option) => (
                      <RadioButton
                        key={option.value}
                        id={`applicationDetailReviewStatus-${option.value}`}
                        value={option.value}
                        labelText={option.label}
                      />
                    ))}
                  </RadioButtonGroup>
                  {isReviewStatusInvalid && <p role="alert">{reviewValidationMessage}</p>}
                </RecordFieldCell>
              </RecordFieldRow>
              <RecordFieldRow>
                {(normalizedReviewStatusCode !== 'APP' || canManageRemarks) && (
                  <RecordFieldCell span="full">
                    <TextArea
                      id="applicationDetailReviewRemark"
                      labelText={requiredLabel('Remarks', isRetryingApprovalRemark)}
                      aria-required={isRetryingApprovalRemark || undefined}
                      helperText="Saved to the Remarks tab."
                      rows={5}
                      enableCounter
                      maxCount={APPLICATION_REMARK_MAX_LENGTH}
                      maxLength={APPLICATION_REMARK_MAX_LENGTH}
                      invalid={isReviewRemarkInvalid}
                      invalidText={reviewValidationMessage}
                      value={reviewStatusRemark}
                      disabled={
                        isSubmittingReviewAction ||
                        (!isRetryingApprovalRemark && reviewOptionsAvailability !== 'available')
                      }
                      onChange={(event) => {
                        setReviewStatusRemark(event.target.value)
                        setReviewValidationMessage('')
                      }}
                    />
                  </RecordFieldCell>
                )}
              </RecordFieldRow>
            </RecordFieldGrid>
            {showReviewValidationNotification && (
              <InlineNotification
                className="detail-context-notification"
                kind="error"
                title={isRetryingApprovalRemark ? 'Remark not saved' : 'Review validation'}
                subtitle={reviewValidationMessage}
                lowContrast
                onCloseButtonClick={() => setReviewValidationMessage('')}
              />
            )}
            <div className="legacy-search-actions">
              <Button
                kind="tertiary"
                size="md"
                disabled={isSubmittingReviewAction}
                onClick={sections.cancelEditing}
              >
                Cancel
              </Button>
              <Button
                kind="primary"
                size="md"
                disabled={isSubmittingReviewAction}
                onClick={onSaveReview}
              >
                {isRetryingApprovalRemark
                  ? 'Save remark'
                  : normalizedReviewStatusCode === 'APP'
                    ? 'Approve application'
                    : 'Update status'}
              </Button>
            </div>
          </div>
        ) : isReviewNotStarted ? (
          <EmptyState
            title="Not reviewed yet"
            description="When you've finished checking this application, update its status."
            icon={<AddDocument width={48} height={48} />}
            action={canEditApplicationReview ? updateReviewStatusButton : undefined}
            headingLevel={3}
          />
        ) : (
          <RecordFieldGrid>
            {[
              [
                'Application status',
                displayValue(
                  resolveApplicationStatusDescription(reviewStatusCode) ??
                    detail.statusDescription ??
                    reviewStatusCode,
                ),
              ],
              ...(reviewStatusRemarkBaseline.trim()
                ? [['Remarks', reviewStatusRemarkBaseline]]
                : []),
            ].map(([label, value]) => (
              <RecordFieldRow key={String(label)}>
                <RecordField
                  label={label}
                  value={value}
                  span={label === 'Remarks' ? 'full' : 'field'}
                />
              </RecordFieldRow>
            ))}
          </RecordFieldGrid>
        )}
      </Tile>
    ) : (
      <Tile
        id="application-review"
        className="application-detail-section application-detail-review"
        role="region"
        aria-label="Application review"
      >
        <DetailCardTitle icon={Stamp}>Application review</DetailCardTitle>
        <EmptyState
          title="Review unavailable"
          description="Review actions are not available for this application."
          headingLevel={3}
        />
      </Tile>
    )
  ) : null

  const detailMatchesRoute =
    !!detail &&
    !!applicationNumber &&
    String(detail.applicationNumber) === applicationNumber &&
    !isFederalApplication
  const isRefreshingDetail = loading && detailMatchesRoute
  if (detailMatchesRoute && !isRefreshingDetail && focusCreatedApplicationTitle) {
    createdTitleFocusLatchedRef.current = true
  }
  // Header links follow the target page's route permissions; other records show as text.
  const canOpenExemptions = canPerform('/exemptionSearch') && canPerform('/exemptionDetails')
  const canOpenPermits = canPerform('/permitSearch') && canPerform('/permitDetails')
  const relatedRecordReturnState = withDetailReturnTo(
    location.state,
    { label: `Application ${applicationNumber ?? ''}`.trim(), to: locationPath(location) },
    detailReturnTo,
  )

  return (
    <Grid
      fullWidth
      className={`default-grid detail-page-grid provincial-application-detail application-record-detail content-loading-region${
        isRefreshingDetail ? ' is-loading' : ''
      }`}
      inert={isRefreshingDetail ? true : undefined}
      aria-busy={isRefreshingDetail}
    >
      <ContentLoadingOverlay
        loading={isRefreshingDetail}
        loadingDescription="Refreshing provincial application detail…"
      />
      {!openedFromApplicationCreate && detailReturnTo && (
        <Column sm={4} md={8} lg={16}>
          <DetailBreadcrumb
            label={detailReturnTo.label}
            to={detailReturnTo.to}
            returnTo={detailReturnTo}
          />
        </Column>
      )}
      <Column sm={4} md={8} lg={16} className="detail-page-header">
        <PageHeader
          title={`Application ${
            detailMatchesRoute ? (detail?.applicationNumber ?? '') : (applicationNumber ?? '')
          }`.trim()}
          focusTitle={createdTitleFocusLatchedRef.current || 'whenFocusLost'}
          subtitle={
            detail && detailMatchesRoute ? (
              <RecordHeaderSubtitle
                relatedRecordGroups={[
                  {
                    label: 'Exemption number',
                    pluralLabel: 'Exemption numbers',
                    records: detail.exemptionNumber
                      ? [
                          {
                            recordNumber: detail.exemptionNumber,
                            to: canOpenExemptions
                              ? `/provincial/exemption/${encodeURIComponent(detail.exemptionNumber)}`
                              : undefined,
                            state: relatedRecordReturnState,
                            status: detail.exemptionStatusCode,
                          },
                        ]
                      : [],
                  },
                  {
                    label: 'Permit number',
                    pluralLabel: 'Permit numbers',
                    records: permitRows.map((permit) => ({
                      recordNumber: permit.permitNumber,
                      to: canOpenPermits
                        ? `/provincial/permit/${encodeURIComponent(permit.permitNumber)}`
                        : undefined,
                      state: relatedRecordReturnState,
                      status: formatPermitStatus(null, permit.permitStatusDescription),
                    })),
                  },
                ]}
                author={displayValueText(detail.author)}
              />
            ) : undefined
          }
          status={
            detail && detailMatchesRoute ? (
              <StatusTag status={detail.statusDescription ?? detail.applicationStatusCode ?? ''} />
            ) : undefined
          }
        />
      </Column>

      {loading && !detailMatchesRoute && (
        <Column
          sm={4}
          md={8}
          lg={16}
          className="detail-page-loading"
          role="status"
          aria-live="polite"
        >
          <Loading description="Loading provincial application detail…" withOverlay={false} />
        </Column>
      )}

      {!loading && !!errorMessage && <DetailLoadError message={errorMessage} />}

      {!!pageActionResult &&
        // The remark editor and accuracy confirmation show their own failures.
        !(summaryAccuracyConfirmationOpen && !!actionErrorMessage) &&
        !(isEditingRemarks && !!actionErrorMessage) && (
          <ActionResultNotification
            result={pageActionResult}
            onClose={() => setActionResult(null)}
          />
        )}

      {!!partialLoadMessage && (
        <AppNotification
          kind="error"
          title="Application data unavailable"
          subtitle={partialLoadMessage}
          lowContrast
          onCloseButtonClick={() => setPartialLoadMessage('')}
        />
      )}

      {detail && detailMatchesRoute && (
        <>
          {summaryOptionsAvailability === 'unavailable' && (
            <AuthoritativeOptionsUnavailableNotification title="Application options unavailable" />
          )}
          {((selectedApplicationTab === 'application' && isEditingSummary) ||
            (selectedApplicationTab === 'owner' && isEditingOwnerDetails) ||
            (selectedApplicationTab === 'items' && isEditingApplicationItems)) &&
            activeRequiredSummaryOptionsMissing && (
              <InlineNotification
                className="detail-context-notification"
                kind="warning"
                title="Application summary options unavailable"
                subtitle={`Missing required options: ${activeMissingSummaryOptionLabels.join(', ')}. Summary changes cannot be saved.`}
                lowContrast
                hideCloseButton
              />
            )}
          {canReviewApplication &&
            isEditingReview &&
            reviewOptionsAvailability === 'unavailable' && (
              <AuthoritativeOptionsUnavailableNotification title="Review options unavailable" />
            )}
          {canReviewApplication && isEditingReview && requiredReviewOptionsMissing && (
            <InlineNotification
              className="detail-context-notification"
              kind="warning"
              title="Review statuses not configured"
              subtitle="No authoritative review statuses are configured. Review status updates are disabled."
              lowContrast
              hideCloseButton
            />
          )}
          {clientLookupFailures.size > 0 && (
            <AppNotification
              kind="error"
              title="Client details unavailable"
              subtitle={CLIENT_LOOKUP_UNAVAILABLE_MESSAGE}
              lowContrast
              onCloseButtonClick={() => setClientLookupFailures(new Set())}
            />
          )}
          {!!detail.locked && !!detail.lockMessage && (
            <InlineNotification
              className="detail-context-notification"
              kind="warning"
              title="Application locked"
              subtitle={detail.lockMessage}
              lowContrast
              hideCloseButton
            />
          )}

          <Column sm={4} md={8} lg={16} className="application-detail-tabs-column">
            <Tabs
              selectedIndex={selectedApplicationTabIndex}
              onChange={({ selectedIndex }) => {
                const selectedTab = APPLICATION_DETAIL_TAB_SLOTS[selectedIndex]
                sections.confirmLeave(() =>
                  selectApplicationTab(
                    selectedTab && applicationDetailTabs.includes(selectedTab)
                      ? selectedTab
                      : 'owner',
                  ),
                )
              }}
            >
              <TabList
                aria-label="Application detail sections"
                contained
                className="application-tabs__list application-detail-tab-list"
              >
                <Tab renderIcon={Enterprise}>Applicant</Tab>
                <Tab renderIcon={Result}>Application</Tab>
                <Tab renderIcon={Box}>Package and scale</Tab>
                <Tab renderIcon={DocumentAttachment}>Documents</Tab>
                {canViewRemarks && <Tab renderIcon={Chat}>Remarks</Tab>}
                <Tab renderIcon={DataDefinition}>Offers</Tab>
                {canViewReview && <Tab renderIcon={Stamp}>Review</Tab>}
              </TabList>
              <TabPanels>
                <TabPanel className="application-detail-tab-panel">
                  <Grid fullWidth className="application-detail-tab-grid">
                    <Column sm={4} md={8} lg={16}>
                      {ownerActionResult && (
                        <ActionResultNotification
                          result={ownerActionResult}
                          onClose={() => setActionResult(null)}
                        />
                      )}
                      <Tile
                        id="application-owner-details"
                        ref={sections.sectionRef('owner')}
                        className="application-detail-section application-detail-clients"
                      >
                        <div className="detail-section-card__header">
                          <DetailCardTitle icon={Enterprise}>Applicant details</DetailCardTitle>
                          {canEditApplicant &&
                            summaryForm &&
                            !isEditingSummary &&
                            !isEditingOwnerDetails &&
                            !isEditingApplicationItems && (
                              <Button
                                kind="tertiary"
                                size="md"
                                renderIcon={Edit}
                                ref={sections.editButtonRef('owner')}
                                onClick={() =>
                                  sections.startEditing('owner', () =>
                                    setActionResult(withoutSavedSectionResult),
                                  )
                                }
                              >
                                Edit applicant details
                              </Button>
                            )}
                        </div>
                        {isEditingOwnerDetails && summaryForm ? (
                          <>
                            <RequiredFieldsLegend className="application-detail-required" />
                            <h3 className="detail-section-subtitle">{ownerSectionTitle}</h3>
                            <RecordFieldGrid editing>
                              <RecordFieldRow>
                                {canChangeAgentOnly ? (
                                  <RecordField
                                    label="Contact name"
                                    value={summaryForm.ownerContactName}
                                  />
                                ) : (
                                  <RecordFieldCell>
                                    <TextInput
                                      id="applicationOwnerContactNameEdit"
                                      labelText={requiredLabel('Contact name')}
                                      aria-required="true"
                                      value={summaryForm.ownerContactName}
                                      invalid={Boolean(
                                        visibleSummaryFieldError('ownerContactName'),
                                      )}
                                      invalidText={visibleSummaryFieldError('ownerContactName')}
                                      disabled={isSavingSummary}
                                      onChange={(event) => {
                                        contactNameTypedForRef.current.owner = clientLocationKey(
                                          summaryForm.ownerClientNumber,
                                          summaryForm.ownerClientLocationCode,
                                        )
                                        onSummaryFormChange('ownerContactName', event.target.value)
                                      }}
                                    />
                                  </RecordFieldCell>
                                )}
                              </RecordFieldRow>
                              <RecordFieldRow>
                                <RecordFieldCell span="wide">
                                  <ReadOnlyClientField
                                    label="Client"
                                    value={clientDisplayName(
                                      ownerClientData,
                                      summaryForm.ownerClientNumber,
                                    )}
                                    error={visibleSummaryFieldError('ownerClientNumber')}
                                    errorId="applicationOwnerClientError"
                                  />
                                </RecordFieldCell>
                                {canChangeAgentOnly ? (
                                  <RecordField
                                    label="Client location"
                                    value={ownerClientLocationDisplay}
                                    span="wide"
                                  />
                                ) : (
                                  <RecordFieldCell span="wide">
                                    <SearchableSelect
                                      id="applicationOwnerClientLocationEdit"
                                      labelText={requiredLabel('Client location')}
                                      required
                                      value={summaryForm.ownerClientLocationCode}
                                      invalid={Boolean(
                                        visibleSummaryFieldError('ownerClientLocationCode'),
                                      )}
                                      invalidText={visibleSummaryFieldError(
                                        'ownerClientLocationCode',
                                      )}
                                      disabled={
                                        isSavingSummary ||
                                        !summaryForm.ownerClientNumber.trim() ||
                                        isLoadingOwnerClientLocations
                                      }
                                      placeholder={ownerClientLocationPlaceholder}
                                      options={ownerClientLocations
                                        .filter(isSelectableClientLocation)
                                        .map((clientLocation) => ({
                                          value: clientLocation.locationCode,
                                          label: clientLocationLabel(
                                            clientLocation.locationCode,
                                            clientLocation.locationName,
                                          ),
                                        }))}
                                      onChange={(value) =>
                                        onSummaryFormChange('ownerClientLocationCode', value)
                                      }
                                    />
                                  </RecordFieldCell>
                                )}
                              </RecordFieldRow>
                            </RecordFieldGrid>
                            <ClientDataSummary
                              title="Applicant client details"
                              showTitle={false}
                              clientData={ownerClientData}
                              isLoading={isOwnerClientDataPending}
                            />
                            <hr className="application-applicant-divider" />
                            <Checkbox
                              id="applicationOwnerAgentUsedEdit"
                              labelText="I'm an agent"
                              helperText={agentChoiceHelperText}
                              invalid={!!visibleSummaryFieldError('applicantTypeCode')}
                              invalidText={visibleSummaryFieldError('applicantTypeCode')}
                              checked={summaryForm.applicantTypeCode === 'A'}
                              disabled={isSavingSummary || !canChooseAgent}
                              onChange={(_, { checked }) =>
                                onOwnerApplicantTypeChange(
                                  checked ? 'A' : ownerNonAgentApplicantTypeCode,
                                )
                              }
                            />
                            {isSummaryAgentApplicant && (
                              <section aria-label="Agent information">
                                <h3 className="detail-section-subtitle">Agent information</h3>
                                <RecordFieldGrid editing>
                                  <RecordFieldRow>
                                    {agentDetailsLocked ? (
                                      <RecordField
                                        label="Contact name"
                                        value={summaryForm.agentContactName}
                                      />
                                    ) : (
                                      <RecordFieldCell>
                                        <TextInput
                                          id="applicationAgentContactNameEdit"
                                          labelText={requiredLabel('Contact name')}
                                          aria-required="true"
                                          value={summaryForm.agentContactName}
                                          invalid={Boolean(
                                            visibleSummaryFieldError('agentContactName'),
                                          )}
                                          invalidText={visibleSummaryFieldError('agentContactName')}
                                          disabled={isSavingSummary}
                                          onChange={(event) => {
                                            contactNameTypedForRef.current.agent =
                                              clientLocationKey(
                                                summaryForm.agentClientNumber,
                                                summaryForm.agentClientLocationCode,
                                              )
                                            onSummaryFormChange(
                                              'agentContactName',
                                              event.target.value,
                                            )
                                          }}
                                        />
                                      </RecordFieldCell>
                                    )}
                                  </RecordFieldRow>
                                  <RecordFieldRow>
                                    <RecordFieldCell span="wide">
                                      {savedAgentClientNumber ? (
                                        <ReadOnlyClientField
                                          label="Agent client"
                                          value={clientDisplayName(
                                            agentClientData,
                                            summaryForm.agentClientNumber,
                                          )}
                                          error={visibleSummaryFieldError('agentClientNumber')}
                                          errorId="applicationAgentClientError"
                                        />
                                      ) : (
                                        <ForestClientComboBox
                                          id="applicationAgentClientNumberEdit"
                                          labelText={requiredLabel('Agent client')}
                                          value={summaryForm.agentClientNumber}
                                          selectedClientName={clientDisplayName(
                                            agentClientData,
                                            '',
                                          )}
                                          counterpartyClientNumber={summaryForm.ownerClientNumber}
                                          required
                                          invalid={Boolean(
                                            visibleSummaryFieldError('agentClientNumber'),
                                          )}
                                          invalidText={visibleSummaryFieldError(
                                            'agentClientNumber',
                                          )}
                                          disabled={isSavingSummary}
                                          onChange={(agentClientNumber) =>
                                            onSummaryFormChange(
                                              'agentClientNumber',
                                              agentClientNumber,
                                            )
                                          }
                                        />
                                      )}
                                    </RecordFieldCell>
                                    {agentDetailsLocked ? (
                                      <RecordField
                                        label="Agent location"
                                        value={agentClientLocationDisplay}
                                        span="wide"
                                      />
                                    ) : (
                                      <RecordFieldCell span="wide">
                                        <SearchableSelect
                                          id="applicationAgentClientLocationEdit"
                                          labelText={requiredLabel('Agent location')}
                                          helperText={
                                            summaryForm.agentClientNumber.trim()
                                              ? undefined
                                              : 'Available once a client is selected.'
                                          }
                                          required
                                          value={summaryForm.agentClientLocationCode}
                                          invalid={Boolean(
                                            visibleSummaryFieldError('agentClientLocationCode'),
                                          )}
                                          invalidText={visibleSummaryFieldError(
                                            'agentClientLocationCode',
                                          )}
                                          disabled={
                                            isSavingSummary ||
                                            !summaryForm.agentClientNumber.trim() ||
                                            isLoadingAgentClientLocations
                                          }
                                          placeholder={agentClientLocationPlaceholder}
                                          options={agentClientLocations
                                            .filter(isSelectableClientLocation)
                                            .map((clientLocation) => ({
                                              value: clientLocation.locationCode,
                                              label: clientLocationLabel(
                                                clientLocation.locationCode,
                                                clientLocation.locationName,
                                              ),
                                            }))}
                                          onChange={(value) =>
                                            onSummaryFormChange('agentClientLocationCode', value)
                                          }
                                        />
                                      </RecordFieldCell>
                                    )}
                                  </RecordFieldRow>
                                </RecordFieldGrid>
                                <ClientDataSummary
                                  title="Agent information"
                                  showTitle={false}
                                  clientData={agentClientData}
                                  isLoading={isAgentClientDataPending}
                                />
                              </section>
                            )}
                            <div className="legacy-search-actions">
                              <Button
                                kind="tertiary"
                                size="md"
                                disabled={isSavingSummary}
                                onClick={sections.cancelEditing}
                              >
                                Cancel
                              </Button>
                              <Button
                                kind="primary"
                                size="md"
                                disabled={isSavingSummary}
                                renderIcon={isSavingSummary ? PendingIcon : undefined}
                                onClick={() =>
                                  onRequestSaveSummary(isSummaryAgentApplicant ? 'agent' : 'owner')
                                }
                              >
                                {isSavingSummary ? 'Saving…' : 'Save changes'}
                              </Button>
                            </div>
                          </>
                        ) : (
                          <>
                            <section aria-label={ownerSectionTitle}>
                              <h3 className="detail-section-subtitle">{ownerSectionTitle}</h3>
                              {ownerClientSummaryContent}
                            </section>
                            {isSummaryAgentApplicant && (
                              <>
                                <hr className="application-applicant-divider" />
                                <section aria-label="Agent information">
                                  <h3 className="detail-section-subtitle">Agent information</h3>
                                  {agentClientSummaryContent}
                                </section>
                              </>
                            )}
                          </>
                        )}
                      </Tile>
                    </Column>
                  </Grid>
                </TabPanel>
                <TabPanel className="application-detail-tab-panel">
                  <Grid fullWidth className="application-detail-tab-grid">
                    <Column sm={4} md={8} lg={16}>
                      {summaryActionResult && (
                        <ActionResultNotification
                          result={summaryActionResult}
                          onClose={() => setActionResult(null)}
                        />
                      )}
                      <Tile
                        id="application-summary"
                        ref={sections.sectionRef('summary')}
                        className="application-detail-section application-detail-summary"
                      >
                        <div className="detail-section-card__header">
                          <DetailCardTitle icon={Result}>Application details</DetailCardTitle>
                          {canEditSummary &&
                            summaryForm &&
                            !isEditingSummary &&
                            !isEditingOwnerDetails &&
                            !isEditingApplicationItems && (
                              <Button
                                kind="tertiary"
                                size="md"
                                renderIcon={Edit}
                                ref={sections.editButtonRef('summary')}
                                onClick={() =>
                                  sections.startEditing('summary', () =>
                                    setActionResult(withoutSavedSectionResult),
                                  )
                                }
                              >
                                Edit application details
                              </Button>
                            )}
                        </div>
                        {isEditingSummary && canEditSummary && summaryForm ? (
                          <>
                            <RequiredFieldsLegend className="application-detail-required" />
                            <RecordFieldGrid editing>
                              <RecordFieldRow>
                                <RecordFieldCell span="wide">
                                  <SearchableSelect
                                    id="applicationSummaryRegion"
                                    labelText={requiredLabel('Region')}
                                    required
                                    value={summaryForm.orgUnitNumber}
                                    invalid={Boolean(visibleSummaryFieldError('orgUnitNumber'))}
                                    invalidText={visibleSummaryFieldError('orgUnitNumber')}
                                    disabled={
                                      summaryOptionsAvailability !== 'available' ||
                                      summaryRegionOptions.length === 0
                                    }
                                    placeholder="Select region"
                                    options={optionsWithCurrentValue(
                                      regionOptions,
                                      summaryForm.orgUnitNumber,
                                    )}
                                    onChange={(value) =>
                                      onSummaryFormChange('orgUnitNumber', value)
                                    }
                                  />
                                </RecordFieldCell>
                                <RecordFieldCell>
                                  <SearchableSelect
                                    id="applicationSummaryProductType"
                                    labelText={requiredLabel('Product type')}
                                    required
                                    value={summaryForm.productTypeCode}
                                    invalid={Boolean(visibleSummaryFieldError('productTypeCode'))}
                                    invalidText={visibleSummaryFieldError('productTypeCode')}
                                    disabled={
                                      summaryOptionsAvailability !== 'available' ||
                                      summaryProductTypeOptions.length === 0
                                    }
                                    placeholder="Select product type"
                                    options={optionsWithCurrentValue(
                                      productTypeOptions,
                                      summaryForm.productTypeCode,
                                    )}
                                    onChange={(value) =>
                                      onSummaryFormChange('productTypeCode', value.toUpperCase())
                                    }
                                  />
                                </RecordFieldCell>
                                <RecordFieldCell>
                                  <SearchableSelect
                                    id="applicationSummaryExemptionReason"
                                    labelText={requiredLabel('Exemption reason')}
                                    required
                                    value={summaryForm.exemptionReasonCode}
                                    invalid={Boolean(
                                      visibleSummaryFieldError('exemptionReasonCode'),
                                    )}
                                    invalidText={visibleSummaryFieldError('exemptionReasonCode')}
                                    disabled={
                                      summaryOptionsAvailability !== 'available' ||
                                      summaryExemptionReasonOptions.length === 0
                                    }
                                    placeholder="Select exemption reason"
                                    options={optionsWithCurrentValue(
                                      exemptionReasonOptions,
                                      summaryForm.exemptionReasonCode,
                                    )}
                                    onChange={(value) =>
                                      onSummaryFormChange(
                                        'exemptionReasonCode',
                                        value.toUpperCase(),
                                      )
                                    }
                                  />
                                </RecordFieldCell>
                              </RecordFieldRow>
                              <RecordFieldRow>
                                <RecordFieldCell>
                                  <IsoDatePicker
                                    id="applicationSummaryApplicationDate"
                                    labelText={requiredLabel('Application date')}
                                    required
                                    readOnly={applicationDateLocked}
                                    value={summaryForm.applicationDate}
                                    invalid={Boolean(visibleSummaryFieldError('applicationDate'))}
                                    invalidText={visibleSummaryFieldError('applicationDate')}
                                    onChange={(value) =>
                                      onSummaryFormChange('applicationDate', value)
                                    }
                                  />
                                </RecordFieldCell>
                              </RecordFieldRow>
                              <RecordFieldRow>
                                <RecordFieldCell>
                                  <div className="application-list-date-field">
                                    <RadioButtonGroup
                                      legendText={requiredLabel('List date')}
                                      name="applicationSummarySchedule"
                                      invalid={!!visibleSummaryFieldError('exportScheduleId')}
                                      invalidText={visibleSummaryFieldError('exportScheduleId')}
                                      valueSelected={
                                        summaryForm.exportScheduleId ||
                                        (canReviewApplication ? NO_LIST_DATE_VALUE : '')
                                      }
                                      required
                                      orientation="vertical"
                                      disabled={
                                        summaryOptionsAvailability !== 'available' ||
                                        summaryScheduleOptions.length === 0
                                      }
                                      readOnly={listDateLocked}
                                      helperText={
                                        listDateLocked
                                          ? 'List date cannot be changed after the application is approved.'
                                          : undefined
                                      }
                                      onChange={(value) =>
                                        onSummaryFormChange(
                                          'exportScheduleId',
                                          value === NO_LIST_DATE_VALUE ? '' : String(value),
                                        )
                                      }
                                    >
                                      {scheduleOptions.map((option) => (
                                        <RadioButton
                                          key={option.value}
                                          id={`applicationSummarySchedule-${option.value}`}
                                          value={option.value}
                                          labelText={formatIsoDateLabel(option.label)}
                                        />
                                      ))}
                                    </RadioButtonGroup>
                                  </div>
                                </RecordFieldCell>
                              </RecordFieldRow>
                              <RecordFieldRow>
                                <RecordFieldCell>
                                  <TextInput
                                    id="applicationSummaryTermDays"
                                    labelText={requiredLabel('Exemption term (days)')}
                                    aria-required="true"
                                    type="number"
                                    min={1}
                                    max={MAX_APPLICATION_TERM_DAYS}
                                    value={summaryForm.termDays}
                                    invalid={Boolean(visibleSummaryFieldError('termDays'))}
                                    invalidText={visibleSummaryFieldError('termDays')}
                                    onChange={(event) =>
                                      onSummaryFormChange('termDays', event.target.value)
                                    }
                                  />
                                </RecordFieldCell>
                              </RecordFieldRow>
                            </RecordFieldGrid>
                            {summaryScaleFieldsChanged && (
                              <section
                                className="application-product-scale-details"
                                aria-label="Advertising details for changed product type"
                              >
                                <h3 className="detail-section-subtitle">Advertising details</h3>
                                <p>
                                  Review the advertising details for the selected product type
                                  before saving.
                                </p>
                                {applicationScaleForm}
                              </section>
                            )}
                            <div className="legacy-search-actions">
                              <Button
                                kind="tertiary"
                                size="md"
                                disabled={isSavingSummary}
                                onClick={sections.cancelEditing}
                              >
                                Cancel
                              </Button>
                              <Button
                                kind="primary"
                                size="md"
                                disabled={isSavingSummary}
                                renderIcon={isSavingSummary ? PendingIcon : undefined}
                                onClick={() => onRequestSaveSummary(applicationSummarySaveSource)}
                              >
                                {isSavingSummary ? 'Saving…' : 'Save changes'}
                              </Button>
                            </div>
                          </>
                        ) : (
                          <RecordFieldGrid>
                            {[
                              [
                                ['Region', displayValue(summaryRegionDescription)],
                                ['Product type', displayValue(summaryProductTypeDescription)],
                                [
                                  'Exemption reason',
                                  displayValue(summaryExemptionReasonDescription),
                                ],
                              ],
                              [['Application date', displayValue(detail.applicationDate)]],
                              [['List date', displayValue(detail.listingDate)]],
                              [['Exemption term (days)', displayValue(detail.termDays)]],
                            ].map((row) => (
                              <RecordFieldRow key={String(row[0][0])}>
                                {row.map(([label, value]) => (
                                  <RecordField
                                    key={String(label)}
                                    label={label}
                                    value={value}
                                    span={label === 'Region' ? 'wide' : 'field'}
                                  />
                                ))}
                              </RecordFieldRow>
                            ))}
                          </RecordFieldGrid>
                        )}
                      </Tile>
                    </Column>
                  </Grid>
                </TabPanel>
                <TabPanel className="application-detail-tab-panel">
                  <Grid fullWidth className="application-detail-tab-grid">
                    <Column sm={4} md={8} lg={16}>
                      {scaleActionResult && (
                        <ActionResultNotification
                          result={scaleActionResult}
                          onClose={() => setActionResult(null)}
                        />
                      )}
                      <Tile
                        id="application-item-details"
                        ref={sections.sectionRef('scale')}
                        className="application-detail-section application-detail-summary"
                      >
                        <div className="detail-section-card__header">
                          <DetailCardTitle icon={Tree}>Advertising details</DetailCardTitle>
                          {canEditSummary &&
                            summaryForm &&
                            !isEditingSummary &&
                            !isEditingOwnerDetails &&
                            !isEditingApplicationItems && (
                              <Button
                                kind="tertiary"
                                size="md"
                                renderIcon={Edit}
                                disabled={isApplicationBusy}
                                ref={sections.editButtonRef('scale')}
                                onClick={() =>
                                  sections.startEditing('scale', () =>
                                    setActionResult(withoutSavedSectionResult),
                                  )
                                }
                              >
                                Edit advertising details
                              </Button>
                            )}
                        </div>
                        {isEditingApplicationItems && canEditSummary && summaryForm ? (
                          <>
                            <RequiredFieldsLegend className="application-detail-required" />
                            {applicationScaleForm}
                            <div className="legacy-search-actions">
                              <Button
                                kind="tertiary"
                                size="md"
                                disabled={isSavingSummary}
                                onClick={sections.cancelEditing}
                              >
                                Cancel
                              </Button>
                              <Button
                                kind="primary"
                                size="md"
                                disabled={isSavingSummary}
                                renderIcon={isSavingSummary ? PendingIcon : undefined}
                                onClick={() => onRequestSaveSummary('items')}
                              >
                                {isSavingSummary ? 'Saving…' : 'Save changes'}
                              </Button>
                            </div>
                          </>
                        ) : (
                          <RecordFieldGrid>
                            {[
                              [['Location of logs', displayValue(savedScaleForm?.productLocation)]],
                              [['Age class', displayValue(savedGrowthTypeDescription)]],
                              [
                                [
                                  'Average log volume (m³)',
                                  displayVolume(savedScaleForm?.averageLogVolume),
                                ],
                                [
                                  'Application volume (m³)',
                                  displayVolume(savedScaleForm?.applicationVolume),
                                ],
                              ],
                              [
                                [
                                  'Species list',
                                  displayValue(savedScaleForm?.speciesCodes.join(', ')),
                                ],
                                ['End use', displayValue(savedEndUseDescription)],
                              ],
                              [['Total pieces', applicationTotalPieces.toLocaleString()]],
                            ].map((row) => (
                              <RecordFieldRow key={String(row[0][0])}>
                                {row.map(([label, value]) => (
                                  <RecordField key={String(label)} label={label} value={value} />
                                ))}
                              </RecordFieldRow>
                            ))}
                          </RecordFieldGrid>
                        )}
                      </Tile>
                    </Column>
                    <Column sm={4} md={8} lg={16}>
                      <ProvincialApplicationItemsPanel
                        key={`${applicationNumber}-${applicationItemsResetKey}`}
                        detail={detail}
                        canEditPackages={canEditPackages}
                        canAddPackages={canAddPackages}
                        canDeletePackages={canDeletePackages}
                        canAddScales={canAddScales}
                        canDeleteScales={canDeleteScales}
                        canUpdatePackageNumber={canUpdatePackageNumber}
                        hideMutationActions={isApplicationExpired}
                        authoritativeOptionsAvailability={packageReferenceOptionsAvailability}
                        applicationGrowthTypeCode={
                          summaryBaselineForm?.oicIndicator === 'N' &&
                          summaryBaselineForm.productTypeCode === detail.productTypeCode
                            ? summaryBaselineForm.growthTypeCode
                            : undefined
                        }
                        applicationEndUseCode={summaryBaselineForm?.endUseCode}
                        applicationSpeciesCodes={summaryBaselineForm?.speciesCodes}
                        editingBlocked={isEditingApplicationItems}
                        onDetailChanged={refreshApplicationDetailPreservingDrafts}
                        actionResult={itemsActionResult}
                        onActionResult={setItemsActionResult}
                        onDirtyChange={setApplicationItemsDirty}
                        onBusyChange={setApplicationItemsBusy}
                        onEditingChange={setApplicationItemsEditing}
                        focusedPackageNumber={focusedPackageNumber}
                        focusedPackageRequestId={focusedPackageRequestId}
                        focusScalesRequestId={shouldFocusScaleSection ? focusedPackageRequestId : 0}
                      />
                    </Column>
                  </Grid>
                </TabPanel>
                <TabPanel
                  className={`application-detail-tab-panel detail-documents-tab-panel${
                    showsEmptyApplicationDocuments ? ' application-detail-tab-panel--empty' : ''
                  }`}
                >
                  <Grid fullWidth className="application-detail-tab-grid">
                    <Column sm={4} md={8} lg={16}>
                      {/* Figma shows the documents table on the page, with no card or title. */}
                      <RecordDocumentsSection
                        id="application-documents"
                        recordType="application"
                        rows={documentRows}
                        loading={documentLookupAvailability === 'loading'}
                        errorMessage={
                          documentLookupAvailability === 'unavailable'
                            ? documentsErrorMessage ||
                              'Document information could not be retrieved for this application.'
                            : ''
                        }
                        result={documentActionResult}
                        onDismissResult={clearActionResult}
                        notices={
                          selectedApplicationTab === 'documents' &&
                          showDocumentUploadUnavailableMessage &&
                          canUploadApplicationDocuments && (
                            <InlineNotification
                              className="detail-context-notification"
                              kind="info"
                              title="Upload unavailable"
                              subtitle={documentUploadUnavailableMessage}
                              lowContrast
                              onCloseButtonClick={() =>
                                setDismissedDocumentUploadUnavailableMessageKey(
                                  documentUploadUnavailableMessageKey,
                                )
                              }
                            />
                          )
                        }
                        upload={{
                          enabled: canAddApplicationDocuments,
                          open: isEditingDocuments,
                          resetKey: documentUploadResetKey,
                          targetNumber: String(detail.applicationNumber ?? ''),
                          inputId: 'applicationDocumentUpload',
                          contentSelector: '.provincial-application-detail',
                          busy: documentUploadBusy,
                          onOpen: () => setIsEditingDocuments(true),
                          onClose: onCancelDocumentEditing,
                          onDirtyChange: setDocumentUploadDirty,
                          onBusyChange: setDocumentUploadBusy,
                          onUploadComplete: refreshApplicationDocuments,
                          onSaved: (savedCount) =>
                            setActionResult({
                              ...documentsSavedResult(savedCount),
                              source: 'documents',
                            }),
                        }}
                        onOpen={(row, preview) => void onOpenDocument(row, preview)}
                        canDelete={canDeleteDocuments}
                        removingId={isRemovingDocumentId}
                        onDeleteStart={clearActionResult}
                        onDelete={onRemoveDocument}
                      />
                    </Column>
                  </Grid>
                </TabPanel>
                {canViewRemarks && (
                  <TabPanel
                    className={`application-detail-tab-panel${
                      !hasApplicationRemarks ? ' application-detail-tab-panel--empty' : ''
                    }`}
                  >
                    <Grid fullWidth className="application-detail-tab-grid">
                      <Column sm={4} md={8} lg={16}>
                        <section
                          id="application-remarks"
                          className="application-detail-section application-detail-remarks detail-remarks-section"
                          aria-label="Remarks"
                          inert={remarkDiscardModal ? true : undefined}
                          onKeyDownCapture={(event) => {
                            if (
                              isEditingRemarks &&
                              event.key === 'Escape' &&
                              !event.defaultPrevented
                            ) {
                              // Do not let the same Escape reach the newly opened discard dialog.
                              event.preventDefault()
                              event.stopPropagation()
                              onCancelRemarkEditing()
                            }
                          }}
                        >
                          {remarkActionResult && (
                            <ActionResultNotification
                              result={remarkActionResult}
                              onClose={() => setActionResult(null)}
                            />
                          )}
                          {hasApplicationRemarks && (
                            <div className="detail-section-card__header detail-section-card__header--actions-only">
                              {addApplicationRemarkButton}
                            </div>
                          )}
                          {!hasApplicationRemarks ? (
                            <EmptyState
                              title="No remarks for this application"
                              description="Only staff can see remarks. Remarks added on the Review tab also appear here."
                              icon={<AddDocument width={48} height={48} />}
                              action={addApplicationRemarkButton}
                              headingLevel={2}
                            />
                          ) : (
                            <>
                              <TableFrame ariaLabel="Application remarks">
                                <Table
                                  size="md"
                                  useZebraStyles
                                  className="application-remarks-table"
                                >
                                  <TableHead>
                                    <TableRow>
                                      <TableHeader className="application-remarks-table__date">
                                        Date and time
                                      </TableHeader>
                                      <TableHeader className="application-remarks-table__user">
                                        User
                                      </TableHeader>
                                      <TableHeader>Remark</TableHeader>
                                      {canEditSavedRemarks && (
                                        <TableHeader className="application-remarks-table__actions">
                                          Actions
                                        </TableHeader>
                                      )}
                                    </TableRow>
                                  </TableHead>
                                  <TableBody>
                                    {newestRemarksFirst(detail.remarks).map((item) => (
                                      <TableRow
                                        key={item.remarkId ?? `${item.title}-${item.remark}`}
                                      >
                                        <TableCell>
                                          {item.timestamp
                                            ? formatBusinessDateTimeLabel(item.timestamp)
                                            : displayValue(item.date)}
                                        </TableCell>
                                        <TableCell>{displayValue(item.user)}</TableCell>
                                        <TableCell>{item.remark}</TableCell>
                                        {canEditSavedRemarks && (
                                          <TableCell>
                                            <Button
                                              kind="ghost"
                                              size="md"
                                              renderIcon={Edit}
                                              disabled={!item.remarkId || isSavingRemark}
                                              aria-label={
                                                item.remarkId
                                                  ? `Edit remark ${item.remarkId}`
                                                  : 'Edit remark'
                                              }
                                              onClick={(event) =>
                                                startRemarkEditing(event.currentTarget, item)
                                              }
                                            >
                                              Edit
                                            </Button>
                                          </TableCell>
                                        )}
                                      </TableRow>
                                    ))}
                                  </TableBody>
                                </Table>
                              </TableFrame>
                            </>
                          )}
                          {canOpenRemarkEditor && (
                            <DetailSidePanel
                              open={isEditingRemarks}
                              title={editingRemarkId ? 'Edit remark' : 'Add remark'}
                              contentSelector=".provincial-application-detail"
                              initialFocusSelector="#applicationRemarkBody"
                              launcherRef={remarkLauncherRef}
                              fallbackFocusSelector="#application-remarks .detail-remarks-add-button"
                              busy={isSavingRemark}
                              onClose={onCancelRemarkEditing}
                              actions={[
                                {
                                  label: 'Cancel',
                                  kind: 'tertiary',
                                  disabled: isSavingRemark,
                                  onClick: onCancelRemarkEditing,
                                },
                                {
                                  label: isSavingRemark
                                    ? 'Saving remark'
                                    : editingRemarkId
                                      ? 'Update remark'
                                      : 'Save remark',
                                  kind: 'primary',
                                  disabled: isSavingRemark,
                                  renderIcon: isSavingRemark ? PendingIcon : undefined,
                                  onClick: () => void onSaveRemark(),
                                },
                              ]}
                            >
                              <RemarkTextArea
                                ref={remarkBodyRef}
                                id="applicationRemarkBody"
                                labelText={requiredLabel('Remark')}
                                aria-required="true"
                                rows={6}
                                maxLength={APPLICATION_REMARK_MAX_LENGTH}
                                value={remarkBody}
                                disabled={isSavingRemark}
                                invalid={!!remarkValidationMessage}
                                invalidText={remarkValidationMessage}
                                onChange={(event) => {
                                  setRemarkBody(event.target.value)
                                  if (remarkValidationMessage) {
                                    setRemarkValidationMessage('')
                                  }
                                }}
                              />
                              {actionErrorMessage && (
                                <AppNotification
                                  kind="error"
                                  title="Action failed"
                                  subtitle={actionErrorMessage}
                                  onCloseButtonClick={() =>
                                    setActionResult({ kind: 'error', message: '' })
                                  }
                                />
                              )}
                            </DetailSidePanel>
                          )}
                        </section>
                      </Column>
                    </Grid>
                  </TabPanel>
                )}
                <TabPanel
                  className={`application-detail-tab-panel${
                    detail.offers.length === 0 ? ' application-detail-tab-panel--empty' : ''
                  }`}
                >
                  <Grid fullWidth className="application-detail-tab-grid">
                    <Column sm={4} md={8} lg={16}>
                      {applicationOffersContent}
                    </Column>
                  </Grid>
                </TabPanel>
                {canViewReview && (
                  <TabPanel
                    className={`application-detail-tab-panel${
                      isReviewNotStarted && !isEditingReview
                        ? ' application-detail-tab-panel--empty'
                        : ''
                    }`}
                  >
                    <Grid fullWidth className="application-detail-tab-grid">
                      <Column sm={4} md={8} lg={16}>
                        {applicationReviewContent}
                      </Column>
                    </Grid>
                  </TabPanel>
                )}
              </TabPanels>
            </Tabs>
          </Column>
        </>
      )}
      {summaryAccuracyConfirmationOpen &&
        summaryAccuracyApplicationNumber === applicationNumber && (
          <ApplicationAccuracyConfirmation
            open
            confirmed={summaryAccuracyConfirmed}
            busy={isSavingSummary}
            confirmLabel="Save changes"
            pendingLabel={'Saving changes…'}
            onConfirmedChange={setSummaryAccuracyConfirmed}
            onConfirm={onConfirmSummaryAccuracy}
            onClose={closeSummaryAccuracyConfirmation}
            errorMessage={actionErrorMessage}
            warningMessage={summaryVolumeShortfall ? PACKAGE_VOLUME_WARNING : undefined}
            accuracyRequired={requiresApplicationAccuracyAcknowledgement}
            onError={() => undefined}
          />
        )}
      {reviewDisapproveTarget && reviewDisapproveTarget.applicationNumber === applicationNumber && (
        <DisapproveApplicationModal
          applicationNumber={reviewDisapproveTarget.applicationNumber}
          statusOptions={disapproveStatusOptions}
          initialStatusCode={reviewDisapproveTarget.statusCode}
          initialRemark={reviewDisapproveTarget.remark}
          checkLoadedRecordVersion
          onStatusSaved={(result, remark) => {
            if (
              String(currentDetailRef.current?.applicationNumber) ===
              reviewDisapproveTarget.applicationNumber
            ) {
              applyReviewStatusResult(result, remark)
            }
          }}
          onComplete={async (outcome) => {
            setReviewDisapproveTarget(null)
            if (
              String(currentDetailRef.current?.applicationNumber) !== outcome.applicationNumber ||
              currentApplicationNumberRef.current !== outcome.applicationNumber
            ) {
              return
            }
            setEditingSection(null)
            // The new status changes which edits the record allows, so the page reloads before it
            // shows the notice; the reload clears any notice already shown.
            await loadApplicationDetail({ preserveRemarkDraft: true })
            if (currentApplicationNumberRef.current !== outcome.applicationNumber) {
              return
            }
            setActionResult({ ...disapprovalResult(outcome), source: 'review' })
          }}
          onClose={() => setReviewDisapproveTarget(null)}
          onBusyChange={setIsSubmittingReviewAction}
        />
      )}
      {remarkDiscardModal}
      {sections.discardModal}
      <UnsavedChangesGuard
        isDirty={isApplicationDirty}
        isBusy={isApplicationBusy}
        onDiscard={onDiscardApplicationChanges}
        subject="this application"
      />
    </Grid>
  )
}

export default ProvincialApplicationDetailsPage
