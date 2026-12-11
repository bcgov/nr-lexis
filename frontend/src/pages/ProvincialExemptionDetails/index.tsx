import {
  RecordField,
  RecordFieldCell,
  RecordFieldGrid,
  RecordFieldRow,
} from '@/pages/shared/RecordFieldGrid'
import {
  isValidElement,
  type ReactNode,
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react'
import {
  Add,
  Certificate,
  CheckmarkOutline,
  Currency,
  DocumentAttachment,
  Edit,
  Enterprise,
  Result,
  Rule,
  TrashCan,
  type CarbonIconType,
} from '@carbon/icons-react'
import { DocumentSecurity_02 } from '@carbon/pictograms-react'
import {
  Button,
  Column,
  Grid,
  InlineNotification,
  Loading,
  RadioButton,
  RadioButtonGroup,
  Tab,
  TabList,
  TabPanel,
  TabPanels,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  Tabs,
  TextArea,
  TextInput,
  Tile,
} from '@carbon/react'
import { Link, useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import ContentLoadingOverlay from '@/components/ContentLoadingOverlay'
import ConfirmationModal from '@/components/ConfirmationModal'
import Modal from '@/components/Modal'
import { useModalCloseDisabled } from '@/components/Modal/useModalCloseDisabled'
import EmptyState from '@/components/EmptyState'
import DetailBreadcrumb from '@/components/DetailBreadcrumb'
import DetailCardTitle from '@/components/DetailCardTitle'
import DetailLoadError from '@/components/DetailLoadError'
import DetailSidePanel from '@/components/DetailSidePanel'
import { useDiscardPrompt } from '@/components/DiscardChangesModal'
import DisabledButtonTooltip from '@/components/DisabledButtonTooltip'
import ExemptionApprovalModal, {
  type ExemptionApprovalOutcome,
} from '@/components/ExemptionApprovalModal'
import { exemptionApprovalResults } from '@/components/exemption-approval-results'
import PageHeader from '@/components/PageHeader'
import { formatPermitStatus } from '@/utils/permit'
import RecordHeaderSubtitle from '@/components/RecordHeaderSubtitle'
import AuthoritativeOptionsUnavailableNotification from '@/components/AuthoritativeOptionsUnavailableNotification'
import StatusTag from '@/components/StatusTag'
import TableFrame from '@/components/TableFrame'
import UnsavedChangesGuard, { formValuesEqual } from '@/components/UnsavedChangesGuard'
import { useAuth } from '@/context/auth/useAuth'
import { allowedRegions, withinRegions } from '@/context/auth/region-utils'
import { useAllowedRegionOptions } from '@/context/auth/useAllowedRegionOptions'
import { hasProvincialSubmitterRole, hasRole } from '@/context/auth/role-utils'
import { ActionResultNotification } from '../../components/ActionResultNotification'
import { AppNotification } from '../../components/AppNotification'
import RecordDocumentsSection, {
  DOCUMENT_DELETED_RESULT,
  documentsSavedResult,
} from '@/components/documents/RecordDocumentsSection'
import { useDocumentOpener } from '@/components/documents/useDocumentOpener'
import type { ProvincialExemptionDetail } from '@/interfaces/LexisDetails'
import type { DetailField } from '../shared/DetailSections'
import { displayValue } from '@/pages/shared/detail-page-utils'
import { appendSearchParamsToPath } from '@/pages/shared/search-query-utils'
import {
  locationPath,
  landingPageReturnTo,
  readDetailReturnTo,
  withDetailReturnTo,
} from '@/pages/shared/detail-navigation'
import { useEditSections } from '@/pages/shared/useEditSections'
import { hasFieldErrors, useFieldErrors, type FieldErrors } from '@/pages/shared/useFieldErrors'
import { useLatestRequestGuard } from '@/pages/shared/useLatestRequestGuard'
import { useReloadPreservedTab } from '@/pages/shared/useReloadPreservedTab'
import {
  fetchProvincialApplicationDetail,
  fetchProvincialExemptionDetail,
} from '@/service/lexis-detail-service'
import {
  fetchApplicationClientData,
  fetchApplicationClientLocations,
  type ApplicationClientData,
  type ApplicationClientLocation,
} from '@/service/application-client-lookup-service'
import {
  fetchExemptionDocuments,
  openExemptionDocument,
  removeExemptionDocument,
  type ProvincialExemptionDocumentRow,
} from '@/service/provincial-exemption-documents-service'
import { createPermitFromExemption } from '@/service/provincial-permit-documents-invoices-service'
import { withoutActionError, type ActionResult } from '@/utils/action-result'
import {
  getResponseStatus,
  isClientErrorResponse,
  isRecordBusyError,
  PERMIT_CREATE_BUSY_MESSAGE,
  RECORD_BUSY_MESSAGE,
  saveFailureMessage,
} from '@/utils/http-error'
import { sanitizeNotificationText } from '@/utils/notification-messages'
import { firstStringField, isRecord } from '@/utils/record'
import { displayValueText, formatPhoneNumber } from '@/utils/text'
import { displayVolume, formatVolumeInput } from '@/utils/volume'
import IsoDatePicker from '../../components/IsoDatePicker'
import SearchableSelect from '../../components/SearchableSelect'
import RegionMultiSelect from '@/components/RegionMultiSelect'
import PendingIcon from '@/components/PendingIcon'
import { clientLocationLabel, isAgentApplicant } from '@/pages/shared/application-form-utils'
import {
  isoDateFieldError,
  normalizeProvincialApplicationNumber,
  provincialApplicationNumberFieldError,
} from '@/pages/shared/create-form-utils'
import {
  mapSelectedOptionsById,
  mapValueLabelOptionsToIdTextOptions,
  toCarbonSortDirection,
  type IdTextOption,
} from '@/pages/shared/search-query-utils'
import {
  fetchProvincialExemptionOptions,
  type SearchOption,
} from '@/service/search-options-service'
import {
  addApplicationToExemption,
  approveExemptions,
  fetchExemptionApplications,
  fetchExemptionEditContext,
  fetchExemptionPermits,
  formatFeeRate,
  removeApplicationFromExemption,
  updateExemption,
  type ExemptionApplicationRow,
  type ExemptionEditContext,
  type ExemptionPermitRow,
} from '@/service/provincial-exemption-detail-service'
import { ReportRequestError, runReport } from '@/service/report-service'
import { requiredLabel } from '@/utils/required-label'
import { fieldErrorText } from '@/utils/field-error'
import './ProvincialExemptionDetails.scss'
import RequiredFieldsLegend from '@/components/RequiredFieldsLegend'

type ExemptionActionResult = ActionResult & {
  source?: 'documents' | 'summary' | 'applications' | 'fees' | 'approval'
  /** Moves focus to the notice, for a change that removes the control focus would return to. */
  focusOnReveal?: boolean
}

type ExemptionDetailTabKey =
  | 'owner'
  | 'agent'
  | 'summary'
  | 'applications'
  | 'permits'
  | 'fees'
  | 'documents'

const EXEMPTION_DETAIL_TAB_SLOTS: readonly ExemptionDetailTabKey[] = [
  'owner',
  'agent',
  'summary',
  'applications',
  'documents',
  'permits',
  'fees',
]

const EXEMPTION_DETAIL_TAB_LABELS: Record<ExemptionDetailTabKey, string> = {
  owner: 'Applicant',
  // Keep the old tab key for saved deep links; agent details now live in Applicant.
  agent: 'Agent',
  summary: 'Exemption details',
  applications: 'Applications',
  documents: 'Documents',
  permits: 'Permits',
  fees: 'Fees',
}

// Figma's Carbon icons for the exemption detail tabs.
const EXEMPTION_DETAIL_TAB_ICONS: Record<ExemptionDetailTabKey, CarbonIconType | undefined> = {
  owner: Enterprise,
  agent: undefined,
  summary: Rule,
  applications: Result,
  documents: DocumentAttachment,
  permits: Certificate,
  fees: Currency,
}

const ContiguousTabPanels = ({
  children,
  order,
}: {
  children: ReactNode
  order: readonly ExemptionDetailTabKey[]
}) => {
  const panels = (Array.isArray(children) ? children.flat() : [children]).filter(isValidElement)
  const panelsByTab = new Map(
    panels.filter((panel) => panel.key !== null).map((panel) => [String(panel.key), panel]),
  )
  return <TabPanels>{order.map((tab) => panelsByTab.get(tab))}</TabPanels>
}

type ExemptionEditForm = {
  exemptionNumber: string
  exemptionTypeCode: string
  exemptionStatusCode: string
  approvalDate: string
  expiryDate: string
  approvedVolume: string
  otherConditions: string
  enableRateOverride: boolean
  feeRate: string
  regionNumbers: string[]
}

type ExemptionEditField = keyof ExemptionEditForm

// Exemption details and Fees are edited one at a time, each with its own Save and Cancel.
type ExemptionEditSection = 'summary' | 'fees'

// The Fees section edits these fields; Exemption details edits the rest.
const sectionEditValues = (form: ExemptionEditForm, section: ExemptionEditSection) => {
  const { enableRateOverride, feeRate, ...summary } = form
  return section === 'fees' ? { enableRateOverride, feeRate } : summary
}

const ASCII_PATTERN = /^[\u0000-\u007f]*$/

const EMPTY_EDIT_CONTEXT: ExemptionEditContext = {
  rateOverrideEnabled: false,
  fixedFeeRate: '',
  regionNumbers: [],
  locked: false,
  lockMessage: '',
}

const toEditForm = (
  detail: ProvincialExemptionDetail,
  context: ExemptionEditContext,
): ExemptionEditForm => ({
  exemptionNumber: detail.exemptionNumber,
  exemptionTypeCode: detail.exemptionTypeCode ?? '',
  exemptionStatusCode: detail.exemptionStatusCode ?? '',
  approvalDate: detail.approvalDate ?? '',
  expiryDate: detail.expiryDate ?? '',
  approvedVolume: formatVolumeInput(detail.approvedVolume),
  otherConditions: detail.otherConditions ?? '',
  enableRateOverride: context.rateOverrideEnabled,
  feeRate: context.fixedFeeRate,
  regionNumbers: context.regionNumbers,
})

const exemptionTypeValue = (detail: ProvincialExemptionDetail) =>
  displayValue(detail.exemptionTypeDescription ?? detail.exemptionTypeCode)

const approvalDateValue = (detail: ProvincialExemptionDetail) =>
  detail.approvalDate ? detail.approvalDate : 'Not approved'

const feeRateFieldError = (value: string): string => {
  const normalized = value.trim()
  if (!normalized) return 'Fee rate is required.'
  const rate = Number(normalized)
  return !Number.isFinite(rate) ||
    rate <= 0 ||
    rate > 999.99 ||
    !/^\d{1,7}(\.\d{1,2})?$/.test(normalized)
    ? 'Fee rate must be greater than 0, at most 999.99, and have at most two decimal places.'
    : ''
}

const DUPLICATE_EXEMPTION_NUMBER_ERROR = '* - this exemption number has already been assigned'
const DUPLICATE_EXEMPTION_NUMBER_FIELD_ERROR = 'This exemption number has already been assigned.'

// The field a server message from an Exemption details save names, and the text shown on it.
const summaryServerFieldError = (
  message: string,
): { field: ExemptionEditField; message: string } | undefined => {
  if (message === DUPLICATE_EXEMPTION_NUMBER_ERROR) {
    return { field: 'exemptionNumber', message: DUPLICATE_EXEMPTION_NUMBER_FIELD_ERROR }
  }
  if (message === 'A valid approval date is required for an active exemption.') {
    return { field: 'approvalDate', message }
  }
  if (
    message === 'A valid expiry date is required for an active exemption.' ||
    message === 'An active exemption cannot have an expiry date before today.'
  ) {
    return { field: 'expiryDate', message }
  }
  return undefined
}

const normalizeServerMessage = (message: string): string =>
  message
    .replace(/<\/?br\s*\/?\s*>/gi, ' ')
    .replace(/\s+/g, ' ')
    .trim()

const APPROVAL_FAILED_MESSAGE = 'The exemption could not be approved.'
const PERMITS_AFTER_APPROVAL_MESSAGE = 'Permits can be requested once the exemption is approved.'

// The create page hands over the number it saved so this page confirms that save once.
type ExemptionCreationNavigationState = Record<string, unknown> & {
  exemptionCreationNotice?: { exemptionNumber: string; applicationNumbers?: unknown }
}

const EXEMPTION_SAVED_RESULT: ActionResult = {
  kind: 'success',
  title: 'The exemption was saved.',
  message: '',
}

const listedNumbers = (numbers: string[]): string =>
  numbers.length > 1 ? `${numbers.slice(0, -1).join(', ')} and ${numbers.at(-1)}` : numbers[0]

/** Figma: an exemption created from applications names them in its confirmation. */
const exemptionCreatedResult = (
  exemptionNumber: string,
  applicationNumbers: string[],
): ActionResult =>
  applicationNumbers.length > 0
    ? {
        kind: 'success',
        title: `Exemption ${exemptionNumber} created.`,
        message: `Details were filled in from ${
          applicationNumbers.length === 1 ? 'application' : 'applications'
        } ${listedNumbers(applicationNumbers)}.`,
      }
    : EXEMPTION_SAVED_RESULT

const responseServerMessage = (error: unknown): string => {
  const data = isRecord(error) && isRecord(error.response) ? error.response.data : undefined
  return isRecord(data) ? firstStringField(data, ['detail', 'message']) : ''
}

const approvalRequestFailureMessage = (error: unknown): string => {
  const status = getResponseStatus(error)
  if (status === 409 || status === 428) {
    return 'This exemption changed after you opened it. Reload the page to see its current status before approving it.'
  }
  return (
    sanitizeNotificationText(
      normalizeServerMessage(responseServerMessage(error)),
      APPROVAL_FAILED_MESSAGE,
    ) || APPROVAL_FAILED_MESSAGE
  )
}

type AddApplicationFailure =
  | 'notFound'
  | 'notApproved'
  | 'differentClient'
  | 'alreadyAssigned'
  | 'alreadyOnThisExemption'
  | 'advertised'
  | 'forbidden'
  | 'unconfirmed'
  | 'other'

// The add-application route is shared with the legacy RPC route, so its messages are mapped here.
const addApplicationFailureKind = (message: string): AddApplicationFailure => {
  if (/does not exist/i.test(message)) return 'notFound'
  if (/status of approved/i.test(message)) return 'notApproved'
  if (/client number not matching the other applications/i.test(message)) return 'differentClient'
  if (/already assigned to (?:an )?exemption/i.test(message)) return 'alreadyAssigned'
  if (/listing date has not passed|valid offers?\b/i.test(message)) return 'advertised'
  return 'other'
}

const addApplicationFailureMessage = (
  kind: AddApplicationFailure,
  applicationNumber: string,
  clientNumber: string,
  assignedExemptionNumber: string,
  serverMessage = '',
): string => {
  switch (kind) {
    case 'notFound':
      return `No application found with number ${applicationNumber}. Check the number and try again.`
    case 'notApproved':
      return `Application ${applicationNumber} is not approved. Only approved applications can be added.`
    case 'differentClient':
      if (!clientNumber) break
      return `Application ${applicationNumber} belongs to a different client. This exemption only includes applications from client ${clientNumber}.`
    case 'alreadyAssigned':
      if (!assignedExemptionNumber) break
      return `Application ${applicationNumber} is already on exemption ${assignedExemptionNumber}.`
    case 'alreadyOnThisExemption':
      return `Application ${applicationNumber} is already on this exemption.`
    case 'advertised':
      return `Application ${applicationNumber} can't be added while it's being advertised or has a valid offer.`
    case 'forbidden':
      // Regional access applies to the application as well as the exemption.
      return `You do not have permission to add application ${applicationNumber} to this exemption.`
    case 'unconfirmed':
      return `Adding application ${applicationNumber} could not be confirmed. Check the Applications list before trying again.`
    case 'other': {
      const reason = sanitizeNotificationText(normalizeServerMessage(serverMessage), '')
      // A server message that already names the application is shown as it is.
      if (/^Application \S+ can't be added\./.test(reason)) return reason
      if (reason) return `Application ${applicationNumber} can't be added. ${reason}`
    }
  }
  return clientNumber
    ? `Application ${applicationNumber} can't be added. Check that it's approved, belongs to client ${clientNumber} and isn't on another exemption.`
    : `Application ${applicationNumber} can't be added. Check that it's approved and isn't on another exemption.`
}

// The link response does not name the exemption an application is already on.
const findAssignedExemptionNumber = async (applicationNumber: string): Promise<string> => {
  try {
    return (
      (await fetchProvincialApplicationDetail(applicationNumber))?.exemptionNumber?.trim() ?? ''
    )
  } catch (error) {
    console.error(error)
    return ''
  }
}

const formatExemptionVolume = displayVolume

const NO_CLIENT_LOOKUP_FAILURES = { owner: false, agent: false }

const applicantTypeLabel = (value: string): string => {
  switch (value.trim().toUpperCase()) {
    case 'A':
      return 'Agent'
    case 'M':
      return 'Ministerial'
    case 'O':
      return 'Owner'
    default:
      return value
  }
}

type ExemptionClient = {
  title: string
  clientNumber: string
  applicantType: string
  locationCode: string
  contactName: string
  companyName: string
  locations: ApplicationClientLocation[]
  clientData: ApplicationClientData | null
  isLoading: boolean
  lookupFailed: boolean
}

const exemptionClientFields = ({
  clientNumber,
  applicantType,
  locationCode,
  contactName,
  companyName,
  locations,
  clientData,
  isLoading,
}: ExemptionClient): DetailField[] => {
  const locationName =
    locations.find((location) => location.locationCode === locationCode)?.locationName ?? ''
  const loadingValue = (value: string | null | undefined) =>
    isLoading ? 'Loading…' : displayValue(value)

  const company = companyName || clientData?.companyName || ''
  const acronym = clientData?.clientAcronym?.trim()
  const identity = [company && `${company}${acronym ? ` (${acronym})` : ''}`, clientNumber]
    .filter(Boolean)
    .join(' · ')
  return [
    { label: 'Contact name', value: loadingValue(contactName) },
    { label: 'Applicant type', value: loadingValue(applicantTypeLabel(applicantType)) },
    { label: 'Client', value: loadingValue(identity), span: 'wide' as const },
    {
      label: 'Client location',
      value: loadingValue(
        clientLocationLabel(locationCode, locationName, clientData?.locationName ?? ''),
      ),
      span: 'wide' as const,
    },
    { label: 'Address', value: loadingValue(clientData?.address), span: 'wide' as const },
    { label: 'City', value: loadingValue(clientData?.city) },
    { label: 'Province', value: loadingValue(clientData?.province) },
    { label: 'Country', value: loadingValue(clientData?.country) },
    { label: 'Postal code', value: loadingValue(clientData?.postalCode) },
    { label: 'Phone number', value: loadingValue(formatPhoneNumber(clientData?.phone)) },
    { label: 'Fax number', value: loadingValue(formatPhoneNumber(clientData?.fax)) },
    { label: 'Email address', value: loadingValue(clientData?.email) },
  ]
}

// The agent is a section of the applicant card, as on the application page, not a second card.
const ExemptionClientFields = (client: ExemptionClient) => {
  const fields = exemptionClientFields(client)
  const rows = [fields.slice(0, 2), fields.slice(2, 4), fields.slice(4, 9), fields.slice(9)]
  return (
    <>
      <RecordFieldGrid>
        {rows.map((row) => (
          <RecordFieldRow key={row[0].label}>
            {row.map((field: DetailField) => (
              <RecordField
                key={field.label}
                label={field.label}
                value={field.value}
                span={field.span}
              />
            ))}
          </RecordFieldRow>
        ))}
      </RecordFieldGrid>
      {client.lookupFailed && !client.isLoading && (
        <InlineNotification
          className="detail-context-notification"
          kind="warning"
          title="Client details unavailable"
          subtitle="The saved application values are shown above. Additional client details could not be loaded."
          lowContrast
          hideCloseButton
        />
      )}
    </>
  )
}

const ExemptionClientTile = ({
  agent,
  ...client
}: ExemptionClient & { agent?: ExemptionClient }) => (
  <Tile className="detail-section-card exemption-client-card">
    <DetailCardTitle icon={Enterprise}>{client.title}</DetailCardTitle>
    <ExemptionClientFields {...client} />
    {agent && (
      <section className="detail-subsection" aria-label={agent.title}>
        <h3 className="detail-section-subtitle">{agent.title}</h3>
        <ExemptionClientFields {...agent} />
      </section>
    )}
  </Tile>
)

// A Blanket OIC hides its applications, so the list isn't read.
const fetchShownExemptionApplications = (
  exemptionNumber: string,
  blanketOic: boolean,
): ReturnType<typeof fetchExemptionApplications> =>
  blanketOic
    ? Promise.resolve({ applications: [], containsUnmanu: false, ownerNumber: '' })
    : fetchExemptionApplications(exemptionNumber)

type TableSortDirection = 'asc' | 'desc'
type ExemptionPermitSortField = 'permitNumber' | 'permitIssueDate'
type ExemptionPermitSort = { field: ExemptionPermitSortField; direction: TableSortDirection }

// Carbon's header cycle: ascending, descending, then the original order.
const nextTableSortDirection = (current: TableSortDirection | null): TableSortDirection | null =>
  current === null ? 'asc' : current === 'asc' ? 'desc' : null

const compareNumberText = (left: string, right: string): number =>
  left.localeCompare(right, undefined, { numeric: true })

const sortExemptionApplications = (
  applications: ExemptionApplicationRow[],
  direction: TableSortDirection | null,
): ExemptionApplicationRow[] => {
  if (!direction) {
    return applications
  }
  const directionFactor = direction === 'asc' ? 1 : -1
  return [...applications].sort(
    (left, right) =>
      compareNumberText(left.applicationNumber, right.applicationNumber) * directionFactor,
  )
}

// Permits without an issued date stay last; same-day permits order by number.
const sortExemptionPermits = (
  permits: ExemptionPermitRow[],
  sort: ExemptionPermitSort | null,
): ExemptionPermitRow[] => {
  if (!sort) {
    return permits
  }
  const directionFactor = sort.direction === 'asc' ? 1 : -1
  return [...permits].sort((left, right) => {
    if (sort.field === 'permitIssueDate') {
      const leftIssueDate = left.permitIssueDate.trim()
      const rightIssueDate = right.permitIssueDate.trim()
      if (!leftIssueDate || !rightIssueDate) {
        if (leftIssueDate !== rightIssueDate) {
          return leftIssueDate ? -1 : 1
        }
      } else if (leftIssueDate !== rightIssueDate) {
        return compareNumberText(leftIssueDate, rightIssueDate) * directionFactor
      }
    }
    return compareNumberText(left.permitNumber, right.permitNumber) * directionFactor
  })
}

const ProvincialExemptionDetailsPage = () => {
  const navigate = useNavigate()
  const location = useLocation()
  const { capabilities, canPerform, defaultRoute } = useAuth()
  const { exemptionNumber } = useParams()
  const [searchParams] = useSearchParams()
  const detailReturnTo = useMemo(() => {
    const contextualReturnTo = readDetailReturnTo(location.state)
    if (contextualReturnTo) {
      return contextualReturnTo
    }

    return canPerform('/exemptionSearch')
      ? { label: 'Exemption search', to: '/provincial/exemption' }
      : landingPageReturnTo(defaultRoute)
  }, [canPerform, defaultRoute, location.state])
  const [detail, setDetail] = useState<ProvincialExemptionDetail | null>(null)
  const detailRef = useRef<ProvincialExemptionDetail | null>(null)
  const [ownerClientData, setOwnerClientData] = useState<ApplicationClientData | null>(null)
  const [agentClientData, setAgentClientData] = useState<ApplicationClientData | null>(null)
  const [ownerClientLocations, setOwnerClientLocations] = useState<ApplicationClientLocation[]>([])
  const [agentClientLocations, setAgentClientLocations] = useState<ApplicationClientLocation[]>([])
  const [clientContextLoading, setClientContextLoading] = useState(false)
  // The client lookup that last finished, so a card counts as loading until its own lookup settles.
  const [settledClientContextKey, setSettledClientContextKey] = useState('')
  // Each party's lookup that failed; the other party's details still show.
  const [clientLookupFailures, setClientLookupFailures] = useState(NO_CLIENT_LOOKUP_FAILURES)
  const [documentRows, setDocumentRows] = useState<ProvincialExemptionDocumentRow[]>([])
  const [applications, setApplications] = useState<ExemptionApplicationRow[]>([])
  const [exemptionHolder, setExemptionHolder] = useState('')
  const [permitRows, setPermitRows] = useState<ExemptionPermitRow[]>([])
  const [permitsLoaded, setPermitsLoaded] = useState(false)
  const [containsUnmanu, setContainsUnmanu] = useState<boolean | null>(null)
  const [editContext, setEditContext] = useState<ExemptionEditContext>(EMPTY_EDIT_CONTEXT)
  const [editContextLoaded, setEditContextLoaded] = useState(false)
  const [editContextRefreshing, setEditContextRefreshing] = useState(false)
  const [editForm, setEditForm] = useState<ExemptionEditForm | null>(null)
  const { fieldErrors, clearFieldError, resetFieldErrors, showFieldErrors } =
    useFieldErrors<ExemptionEditField>()
  const [saveAttempted, setSaveAttempted] = useState(false)
  const previousEditFormRef = useRef(editForm)
  useEffect(() => {
    // A field's error clears once the user changes that field.
    const previous = previousEditFormRef.current
    previousEditFormRef.current = editForm
    if (!previous || !editForm) return
    for (const field of Object.keys(editForm) as ExemptionEditField[]) {
      if (!formValuesEqual(previous[field], editForm[field])) clearFieldError(field)
    }
  }, [clearFieldError, editForm])
  const [allRegionOptions, setAllRegionOptions] = useState<IdTextOption[]>([])
  const regionOptions = useAllowedRegionOptions(
    allRegionOptions,
    ['saveExemption', 'approveExemption'],
    'id',
  )
  const [exemptionTypeOptions, setExemptionTypeOptions] = useState<SearchOption[]>([])
  const [exemptionStatusOptions, setExemptionStatusOptions] = useState<SearchOption[]>([])
  const [optionsAvailability, setOptionsAvailability] = useState<
    'loading' | 'available' | 'unavailable'
  >('loading')
  const [editingSection, setEditingSection] = useState<ExemptionEditSection | null>(null)
  const editing = editingSection !== null
  const [saving, setSaving] = useState(false)
  const [cancelExemptionConfirmationOpen, setCancelExemptionConfirmationOpen] = useState(false)
  const cancelExemptionConfirmedRef = useRef(false)
  const [renamedExemptionNumber, setRenamedExemptionNumber] = useState<string | null>(null)
  const [approving, setApproving] = useState(false)
  const [approvalConfirmationOpen, setApprovalConfirmationOpen] = useState(false)
  const [approvalConfirmationTarget, setApprovalConfirmationTarget] = useState<string | null>(null)
  const approvalTargetRef = useRef<string | null>(null)
  const [approvalDialogBusy, setApprovalDialogBusy] = useState(false)
  const [permitCreationConfirmationOpen, setPermitCreationConfirmationOpen] = useState(false)
  const [creatingPermit, setCreatingPermit] = useState(false)
  const [permitCreationDestination, setPermitCreationDestination] = useState<string | null>(null)
  const [createdMinisterialPermit, setCreatedMinisterialPermit] = useState(false)
  const [permitCreationRequiresReload, setPermitCreationRequiresReload] = useState(false)
  const [generatingReport, setGeneratingReport] = useState(false)
  const [applicationNumberToAdd, setApplicationNumberToAdd] = useState('')
  // The number checked by the last Save click; its error shows until the number changes.
  const [checkedApplicationNumber, setCheckedApplicationNumber] = useState<string | null>(null)
  const [addApplicationError, setAddApplicationError] = useState('')
  const [isAddingApplication, setIsAddingApplication] = useState(false)
  const addApplicationButtonRef = useRef<HTMLButtonElement>(null)
  const applyForPermitButtonRef = useRef<HTMLButtonElement>(null)
  // Returning from a cancelled permit creation focuses Apply for new permit once it renders.
  const focusApplyForPermitRef = useRef(
    (location.state as { permitCreationCancelled?: unknown } | null)?.permitCreationCancelled ===
      true,
  )
  const addApplicationInputRef = useRef<HTMLInputElement>(null)
  const tabsColumnRef = useRef<HTMLDivElement>(null)
  const [applicationMutationNumber, setApplicationMutationNumber] = useState<string | null>(null)
  const [applicationPendingRemoval, setApplicationPendingRemoval] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const [errorMessage, setErrorMessage] = useState('')
  const [documentsErrorMessage, setDocumentsErrorMessage] = useState('')
  const [applicationsErrorMessage, setApplicationsErrorMessage] = useState('')
  const [permitsErrorMessage, setPermitsErrorMessage] = useState('')
  const [actionResult, setActionResult] = useState<ExemptionActionResult | null>(null)
  const documentActionResult = actionResult?.source === 'documents' ? actionResult : null
  const pageActionResult =
    actionResult?.source && actionResult.source !== 'approval' ? null : actionResult
  const approvalResultRef = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (actionResult?.source !== 'approval') return
    const frame = requestAnimationFrame(() => approvalResultRef.current?.focus())
    return () => cancelAnimationFrame(frame)
  }, [actionResult])
  const navigationState = location.state as ExemptionCreationNavigationState | null
  const createdExemptionNumber = navigationState?.exemptionCreationNotice?.exemptionNumber ?? ''
  // Read by the first load, which otherwise clears page results before showing the record.
  const createdExemptionNumberRef = useRef(createdExemptionNumber)
  // The Create exemption button is on the page left behind, so focus starts at the new title.
  const [focusCreatedExemptionTitle] = useState(() => !!createdExemptionNumber)
  const createdFromApplicationNumbersRef = useRef<string[]>(
    (() => {
      const numbers = navigationState?.exemptionCreationNotice?.applicationNumbers
      return Array.isArray(numbers)
        ? numbers.filter((number): number is string => typeof number === 'string' && !!number)
        : []
    })(),
  )
  const actionErrorMessage = actionResult?.kind === 'error' ? actionResult.message : ''
  const [isRemovingDocumentId, setIsRemovingDocumentId] = useState<string | null>(null)
  const [isAddingDocuments, setIsAddingDocuments] = useState(false)
  const [documentUploadDirty, setDocumentUploadDirty] = useState(false)
  const [documentUploadBusy, setDocumentUploadBusy] = useState(false)
  const [documentUploadResetKey, setDocumentUploadResetKey] = useState(0)
  const [selectedExemptionTab, selectExemptionTab] = useReloadPreservedTab({
    tabs: EXEMPTION_DETAIL_TAB_SLOTS,
    defaultTab: 'owner',
  })
  const beginDetailRequest = useLatestRequestGuard()
  const currentDetail = detail && String(detail.exemptionNumber) === exemptionNumber ? detail : null
  // Pages opened from this one name it by its title in their back link or breadcrumb.
  const exemptionPageTitle =
    `Exemption ${currentDetail?.exemptionNumber ?? exemptionNumber ?? ''}`.trim()
  const clientContextApplication = applications[0] ?? null
  const clientContextHasAgent = isAgentApplicant(clientContextApplication?.applicantTypeCode ?? '')
  const linkedApplicationNumber = clientContextApplication?.applicationNumber.trim() ?? ''
  const exemptionOwnerClientNumber = clientContextApplication?.ownerClientNumber.trim() ?? ''
  // Add application checks the owner of the first listed application, as legacy did.
  const exemptionClientNumber =
    exemptionOwnerClientNumber || detail?.ownerClientNumber?.trim() || ''
  const exemptionAgentClientNumber = clientContextApplication?.agentClientNumber.trim() ?? ''
  const ownerClientLocationCode = clientContextApplication?.ownerClientLocationCode.trim() ?? ''
  const agentClientLocationCode = clientContextApplication?.agentClientLocationCode.trim() ?? ''
  const clientContextKey = [
    linkedApplicationNumber,
    exemptionOwnerClientNumber,
    ownerClientLocationCode,
    clientContextHasAgent ? exemptionAgentClientNumber : '',
    clientContextHasAgent ? agentClientLocationCode : '',
  ].join('|')
  // A linked application shows its client details as loading until the lookup for those clients
  // settles, so the Applicant card never shows partial values and then a loading state.
  const clientDetailsLoading =
    clientContextLoading ||
    (!!clientContextApplication && settledClientContextKey !== clientContextKey)
  const isRefreshingDetail = loading && !!currentDetail
  const withCurrentSearch = useCallback(
    (path: string): string => appendSearchParamsToPath(path, searchParams),
    [searchParams],
  )
  const relatedRecordReturnState = withDetailReturnTo(
    location.state,
    { label: exemptionPageTitle, to: locationPath(location) },
    detailReturnTo,
  )
  // Undefined when the user can't open the application.
  const applicationRecordPath = (application: ExemptionApplicationRow): string | undefined => {
    const federal = application.jurisdiction.toUpperCase() === 'F'
    const canOpen = federal
      ? canPerform('/federalApplicationDetails') && canPerform('viewFederalApplication')
      : canPerform('/applicationDetails')
    if (!canOpen) return undefined
    return withCurrentSearch(
      federal
        ? `/federal/application/${application.applicationNumber}`
        : `/provincial/application/${application.applicationNumber}`,
    )
  }
  const permitRecordPath = (permit: ExemptionPermitRow): string | undefined =>
    canPerform('/permitSearch') && canPerform('/permitDetails')
      ? withCurrentSearch(`/provincial/permit/${permit.permitNumber}`)
      : undefined

  useEffect(() => {
    if (creatingPermit || !permitCreationDestination) return

    const destination = withCurrentSearch(permitCreationDestination)
    navigate(destination, {
      state: {
        ...withDetailReturnTo(
          location.state,
          {
            label: exemptionPageTitle,
            to: locationPath(location),
          },
          detailReturnTo,
        ),
        permitCreated: createdMinisterialPermit,
      },
    })
  }, [
    creatingPermit,
    createdMinisterialPermit,
    detailReturnTo,
    exemptionPageTitle,
    location,
    navigate,
    permitCreationDestination,
    withCurrentSearch,
  ])

  useEffect(() => {
    detailRef.current = detail
  }, [detail])

  useEffect(() => {
    if (saving || !renamedExemptionNumber || renamedExemptionNumber === exemptionNumber) return

    navigate(
      withCurrentSearch(`/provincial/exemption/${encodeURIComponent(renamedExemptionNumber)}`),
      {
        replace: true,
        state: location.state,
      },
    )
  }, [exemptionNumber, location.state, navigate, renamedExemptionNumber, saving, withCurrentSearch])

  useEffect(() => {
    if (!createdExemptionNumber) return

    // Drop the one-time notice from history so a reload or Back does not confirm the save again.
    const nextNavigationState = { ...(navigationState ?? {}) }
    delete nextNavigationState.exemptionCreationNotice
    navigate(
      { pathname: location.pathname, search: location.search, hash: location.hash },
      {
        replace: true,
        state: Object.keys(nextNavigationState).length > 0 ? nextNavigationState : null,
      },
    )
  }, [
    createdExemptionNumber,
    location.hash,
    location.pathname,
    location.search,
    navigate,
    navigationState,
  ])

  useEffect(() => {
    let isActive = true

    const clearClientContext = () => {
      setOwnerClientData(null)
      setAgentClientData(null)
      setOwnerClientLocations([])
      setAgentClientLocations([])
      setClientLookupFailures(NO_CLIENT_LOOKUP_FAILURES)
      setClientContextLoading(false)
    }

    if (!clientContextApplication || !linkedApplicationNumber) {
      void Promise.resolve().then(() => {
        if (isActive) {
          clearClientContext()
        }
      })
      return () => {
        isActive = false
      }
    }

    const loadClientContext = async () => {
      setClientContextLoading(true)
      setClientLookupFailures(NO_CLIENT_LOOKUP_FAILURES)

      // The linked application scopes these lookups, so a submitter sees the other party too.
      const lookupContext = { applicationNumber: linkedApplicationNumber }
      const [ownerDataResult, agentDataResult, ownerLocationsResult, agentLocationsResult] =
        await Promise.allSettled([
          exemptionOwnerClientNumber && ownerClientLocationCode
            ? fetchApplicationClientData(
                exemptionOwnerClientNumber,
                ownerClientLocationCode,
                lookupContext,
              )
            : Promise.resolve(null),
          clientContextHasAgent && exemptionAgentClientNumber && agentClientLocationCode
            ? fetchApplicationClientData(
                exemptionAgentClientNumber,
                agentClientLocationCode,
                lookupContext,
              )
            : Promise.resolve(null),
          exemptionOwnerClientNumber
            ? fetchApplicationClientLocations(
                exemptionOwnerClientNumber,
                'owner',
                linkedApplicationNumber,
              )
            : Promise.resolve([]),
          clientContextHasAgent && exemptionAgentClientNumber
            ? fetchApplicationClientLocations(
                exemptionAgentClientNumber,
                'agent',
                linkedApplicationNumber,
              )
            : Promise.resolve([]),
        ])

      if (!isActive) return
      const settledValue = <T,>(result: PromiseSettledResult<T>, fallback: T): T => {
        if (result.status === 'fulfilled') return result.value
        console.error(result.reason)
        return fallback
      }
      setOwnerClientData(settledValue(ownerDataResult, null))
      setAgentClientData(settledValue(agentDataResult, null))
      setOwnerClientLocations(settledValue(ownerLocationsResult, []))
      setAgentClientLocations(settledValue(agentLocationsResult, []))
      setClientLookupFailures({
        owner: ownerDataResult.status === 'rejected' || ownerLocationsResult.status === 'rejected',
        agent: agentDataResult.status === 'rejected' || agentLocationsResult.status === 'rejected',
      })
      setClientContextLoading(false)
      setSettledClientContextKey(clientContextKey)
    }

    void loadClientContext()

    return () => {
      isActive = false
    }
  }, [
    agentClientLocationCode,
    clientContextApplication,
    clientContextHasAgent,
    clientContextKey,
    exemptionAgentClientNumber,
    exemptionOwnerClientNumber,
    linkedApplicationNumber,
    ownerClientLocationCode,
  ])

  useEffect(() => {
    const load = async () => {
      const isLatestRequest = beginDetailRequest()
      setPermitsLoaded(false)
      setRenamedExemptionNumber(null)
      const isRefreshingCurrentExemption =
        detailRef.current !== null && String(detailRef.current.exemptionNumber) === exemptionNumber
      if (!isRefreshingCurrentExemption) {
        approvalTargetRef.current = null
        setApprovalConfirmationOpen(false)
        setApprovalConfirmationTarget(null)
        setCancelExemptionConfirmationOpen(false)
        setPermitCreationConfirmationOpen(false)
        setCreatingPermit(false)
        setPermitCreationDestination(null)
        setCreatedMinisterialPermit(false)
        setPermitCreationRequiresReload(false)
        setApplicationNumberToAdd('')
        setAddApplicationError('')
        setIsAddingApplication(false)
        setApplicationMutationNumber(null)
      }
      if (!exemptionNumber) {
        setErrorMessage('Exemption number is missing from the route.')
        setDetail(null)
        setDocumentRows([])
        setApplications([])
        setExemptionHolder('')
        setPermitRows([])
        setContainsUnmanu(null)
        setEditContext(EMPTY_EDIT_CONTEXT)
        setEditContextLoaded(false)
        setEditContextRefreshing(false)
        setEditForm(null)
        setIsAddingDocuments(false)
        setDocumentsErrorMessage('')
        setApplicationsErrorMessage('')
        setPermitsErrorMessage('')
        setActionResult(null)
        setLoading(false)
        return
      }

      setLoading(true)
      setErrorMessage('')
      setDocumentsErrorMessage('')
      setApplicationsErrorMessage('')
      setPermitsErrorMessage('')
      const showCreationNotice = createdExemptionNumberRef.current === exemptionNumber
      if (!showCreationNotice) createdExemptionNumberRef.current = ''
      setActionResult(
        showCreationNotice
          ? exemptionCreatedResult(exemptionNumber, createdFromApplicationNumbersRef.current)
          : null,
      )
      if (!isRefreshingCurrentExemption) {
        setEditingSection(null)
        setIsAddingDocuments(false)
        setApplications([])
        setExemptionHolder('')
        setPermitRows([])
        setContainsUnmanu(null)
        setEditContext(EMPTY_EDIT_CONTEXT)
        setEditContextLoaded(false)
        setEditContextRefreshing(false)
        setEditForm(null)
      }

      try {
        const response = await fetchProvincialExemptionDetail(exemptionNumber)
        if (!isLatestRequest()) {
          return
        }
        if (!response) {
          setDetail(null)
          setErrorMessage(`No provincial exemption found for ${exemptionNumber}.`)
          setDocumentRows([])
          setApplications([])
          setExemptionHolder('')
          setPermitRows([])
          setContainsUnmanu(null)
          setEditContext(EMPTY_EDIT_CONTEXT)
          setEditContextLoaded(false)
          setEditForm(null)
          setApplicationsErrorMessage('')
          setPermitsErrorMessage('')
          return
        }

        const [documentsResult, applicationsResult, editContextResult, permitsResult] =
          await Promise.allSettled([
            fetchExemptionDocuments(exemptionNumber),
            fetchShownExemptionApplications(exemptionNumber, response.blanketOic),
            fetchExemptionEditContext(exemptionNumber),
            fetchExemptionPermits(exemptionNumber),
          ])
        if (!isLatestRequest()) {
          return
        }

        // The record renders with its related data, so its tabs don't change once shown.
        setDetail(response)
        if (documentsResult.status === 'fulfilled') {
          setDocumentRows(documentsResult.value.rows)
        } else {
          console.error(documentsResult.reason)
          setDocumentRows([])
          setDocumentsErrorMessage('Unable to retrieve exemption documents.')
        }

        if (applicationsResult.status === 'fulfilled') {
          setApplications(applicationsResult.value.applications)
          setExemptionHolder(applicationsResult.value.ownerNumber)
          setContainsUnmanu(applicationsResult.value.containsUnmanu)
          setApplicationsErrorMessage('')
        } else {
          console.error(applicationsResult.reason)
          setApplications([])
          setExemptionHolder('')
          setContainsUnmanu(null)
          setApplicationsErrorMessage(
            'Unable to retrieve applications associated with this exemption.',
          )
        }

        if (editContextResult.status === 'fulfilled') {
          setEditContext(editContextResult.value)
          setEditContextLoaded(true)
          setEditForm(toEditForm(response, editContextResult.value))
        } else {
          console.error(editContextResult.reason)
          setEditContext(EMPTY_EDIT_CONTEXT)
          setEditContextLoaded(false)
          setEditForm(null)
        }

        if (permitsResult.status === 'fulfilled') {
          setPermitRows(permitsResult.value)
          setPermitsLoaded(true)
          setPermitsErrorMessage('')
        } else {
          console.error(permitsResult.reason)
          setPermitRows([])
          setPermitsErrorMessage('Unable to retrieve permits associated with this exemption.')
        }
      } catch (error) {
        if (isLatestRequest()) {
          console.error(error)
          setErrorMessage('Unable to retrieve provincial exemption detail.')
          if (!isRefreshingCurrentExemption) {
            setDocumentRows([])
            setApplications([])
            setExemptionHolder('')
            setPermitRows([])
            setContainsUnmanu(null)
            setEditContext(EMPTY_EDIT_CONTEXT)
            setEditContextLoaded(false)
            setEditForm(null)
            setDocumentsErrorMessage('')
            setApplicationsErrorMessage('')
            setPermitsErrorMessage('')
          }
        }
      } finally {
        if (isLatestRequest()) {
          setLoading(false)
        }
      }
    }

    void load()
  }, [exemptionNumber, beginDetailRequest])

  useEffect(() => {
    const loadOptions = async () => {
      try {
        const options = await fetchProvincialExemptionOptions()
        setExemptionTypeOptions(options.exemptionTypes)
        setExemptionStatusOptions(options.exemptionStatuses)
        setAllRegionOptions(mapValueLabelOptionsToIdTextOptions(options.regions))
        setOptionsAvailability('available')
      } catch {
        setOptionsAvailability('unavailable')
      }
    }

    void loadOptions()
  }, [])

  const visiblePermitRows = useMemo(
    () => permitRows.filter((row) => row.canViewPermit),
    [permitRows],
  )
  const [permitSort, setPermitSort] = useState<ExemptionPermitSort | null>(null)
  const sortedPermitRows = useMemo(
    () => sortExemptionPermits(visiblePermitRows, permitSort),
    [visiblePermitRows, permitSort],
  )
  const sortPermitsBy = (field: ExemptionPermitSortField) =>
    setPermitSort((current) => {
      const direction = nextTableSortDirection(current?.field === field ? current.direction : null)
      return direction ? { field, direction } : null
    })
  const [applicationSortDirection, setApplicationSortDirection] =
    useState<TableSortDirection | null>(null)
  const sortedApplications = useMemo(
    () => sortExemptionApplications(applications, applicationSortDirection),
    [applications, applicationSortDirection],
  )

  const requestedApplicationVolume = useMemo(
    () =>
      applications.reduce((total, application) => {
        const requestedVolume = Number(application.requestedVolume)
        return Number.isFinite(requestedVolume) ? total + requestedVolume : total
      }, 0),
    [applications],
  )

  const currentTypeCode = (
    editForm?.exemptionTypeCode ||
    currentDetail?.exemptionTypeCode ||
    ''
  ).toUpperCase()
  const persistedTypeCode = (currentDetail?.exemptionTypeCode ?? '').toUpperCase()
  const persistedStatusCode = (currentDetail?.exemptionStatusCode ?? '').toUpperCase()
  const roles = capabilities?.roles ?? []
  const isApplicationApprover = hasRole(roles, 'APPLICATION_APPROVER') || hasRole(roles, 'ADMIN')
  const isProvincialSubmitter = hasProvincialSubmitterRole(roles)
  const exemptionEditLocked = editContext.locked
  const exemptionEditLockMessage = exemptionEditLocked
    ? editContext.lockMessage || 'This exemption is currently locked for editing by another user.'
    : ''
  // Regional users change or approve an exemption only when they hold all of its regions, and
  // create permits from it when they hold one of them (the permit's own region is checked too).
  // Its regions include those of its linked applications, which are usually a Ministerial
  // exemption's only ones; the stored regionNumbers stay for the Blanket OIC region field.
  const exemptionOrgUnits = editContext.accessRegionNumbers ?? editContext.regionNumbers
  // Linking applications and deleting documents are Application Approver capabilities, limited to
  // the Approver grants' regions even when another role holds saveExemption province-wide. Among
  // staff roles only Approvers and Administrators hold /createExemption, so its regions are theirs.
  const withinApproverRegions = withinRegions(
    allowedRegions(capabilities, '/createExemption'),
    exemptionOrgUnits,
  )
  const canPerformInAnyExemptionRegion = (action: string) =>
    // A null record region passes only for province-wide users.
    canPerform(action, null) || exemptionOrgUnits.some((orgUnit) => canPerform(action, orgUnit))
  const hasExemptionEditRole = canPerform('saveExemption') && persistedStatusCode !== 'EXP'
  const hasExemptionEditPermission =
    hasExemptionEditRole && canPerform('saveExemption', exemptionOrgUnits)
  const canSaveExemption = hasExemptionEditPermission && editContextLoaded && !exemptionEditLocked
  const isExemptionFormDirty = useMemo(
    () =>
      !!editingSection &&
      !!currentDetail &&
      !!editForm &&
      !formValuesEqual(
        sectionEditValues(editForm, editingSection),
        sectionEditValues(toEditForm(currentDetail, editContext), editingSection),
      ),
    [currentDetail, editContext, editForm, editingSection],
  )
  const applicationRelationshipDraftDirty =
    isApplicationApprover && applicationNumberToAdd.trim().length > 0
  const isExemptionDirty =
    isExemptionFormDirty || applicationRelationshipDraftDirty || documentUploadDirty
  const isExemptionBusy =
    saving ||
    approving ||
    approvalDialogBusy ||
    creatingPermit ||
    applicationMutationNumber !== null ||
    isRemovingDocumentId !== null ||
    documentUploadBusy
  const onDiscardExemptionChanges = useCallback(() => {
    if (detail) {
      setEditForm(toEditForm(detail, editContext))
    }
    setEditingSection(null)
    setIsAddingApplication(false)
    setIsAddingDocuments(false)
    setActionResult(withoutActionError)
    setDocumentUploadDirty(false)
    setDocumentUploadBusy(false)
    setDocumentUploadResetKey((current) => current + 1)
    setApplicationNumberToAdd('')
    setAddApplicationError('')
    resetFieldErrors()
  }, [detail, editContext, resetFieldErrors])

  const sections = useEditSections<ExemptionEditSection>({
    isDirty: isExemptionFormDirty,
    onDiscard: () => {
      setActionResult(withoutActionError)
      if (currentDetail) setEditForm(toEditForm(currentDetail, editContext))
      resetFieldErrors()
    },
    state: [editingSection, setEditingSection],
    leaveGuard: {
      isDirty: isExemptionDirty,
      isBusy: isExemptionBusy,
      onDiscard: () => {
        if (
          isAddingApplication ||
          applicationRelationshipDraftDirty ||
          isAddingDocuments ||
          documentUploadDirty
        )
          onDiscardExemptionChanges()
      },
    },
  })
  const {
    confirmDiscard: confirmApplicationDraftDiscard,
    discardModal: applicationDraftDiscardModal,
  } = useDiscardPrompt(applicationRelationshipDraftDirty)
  const { confirmDiscard: confirmPermitCreationDiscard, discardModal: permitCreationDiscardModal } =
    useDiscardPrompt(isExemptionDirty)
  // The regions come from the edit context, so its failure is reported by role alone.
  const editContextUnavailableMessage =
    hasExemptionEditRole && !editContextLoaded && !editContextRefreshing && !isRefreshingDetail
      ? 'Exemption edit settings could not be loaded. Editing is unavailable until the data can be retrieved.'
      : ''
  // INTENTIONAL_LEGACY_DIVERGENCE(EXEMPTION_APPROVAL_MINISTERIAL_ONLY)
  // Figma's approval flows are for Ministerial exemptions only.
  const canApproveExemption =
    canPerform('approveExemption', exemptionOrgUnits) &&
    persistedTypeCode === 'M' &&
    persistedStatusCode === 'NEW' &&
    !editing &&
    !isExemptionDirty &&
    !isAddingApplication &&
    !isAddingDocuments &&
    !saving &&
    !applicationMutationNumber &&
    !documentUploadBusy &&
    !isRemovingDocumentId &&
    !exemptionEditLocked
  const canStartApplicationBackedPermitCreation =
    canPerformInAnyExemptionRegion('createPermit') &&
    (isApplicationApprover || isProvincialSubmitter) &&
    (persistedTypeCode === 'M' || persistedTypeCode === 'O') &&
    persistedStatusCode === 'ACT' &&
    editContextLoaded &&
    !exemptionEditLocked &&
    !permitCreationRequiresReload
  const canCreateApplicationBackedPermit =
    canStartApplicationBackedPermitCreation && !editing && !isExemptionDirty
  const canStartBlanketOicPermitCreation =
    canPerformInAnyExemptionRegion('createPermit') &&
    canPerformInAnyExemptionRegion('savePermit') &&
    (isApplicationApprover || isProvincialSubmitter) &&
    persistedTypeCode === 'B' &&
    persistedStatusCode === 'ACT' &&
    editContextLoaded &&
    !exemptionEditLocked &&
    !permitCreationRequiresReload
  const showPermitCreationConfirmation =
    permitCreationConfirmationOpen &&
    (canCreateApplicationBackedPermit || canStartBlanketOicPermitCreation)

  const permitCreationActionBusy =
    creatingPermit ||
    saving ||
    applicationMutationNumber !== null ||
    isRemovingDocumentId !== null ||
    documentUploadBusy
  const canManageApplicationLinks =
    isApplicationApprover &&
    withinApproverRegions &&
    hasExemptionEditPermission &&
    persistedTypeCode !== 'B' &&
    persistedStatusCode !== 'CAN'
  const canLinkApplications =
    canManageApplicationLinks &&
    canSaveExemption &&
    !applicationsErrorMessage &&
    !editing &&
    !isExemptionFormDirty &&
    !documentUploadDirty
  // The Actions column appears only while a row has an action to offer.
  const showApplicationRowActions =
    canLinkApplications && applications.some((application) => application.removable)
  // The server compares an added application's owner with the exemption's linked applications for
  // every type except Order in Council, so only those exemptions name the client.
  const addApplicationClientNumber = persistedTypeCode === 'O' ? '' : exemptionClientNumber
  const applicationNumberToAddError =
    checkedApplicationNumber === applicationNumberToAdd
      ? (fieldErrorText(
          provincialApplicationNumberFieldError(applicationNumberToAdd, 'Application number', true),
        ) ?? '')
      : ''
  const cancelledBlanketOic = persistedTypeCode === 'B' && persistedStatusCode === 'CAN'
  const cancelledExemption = persistedStatusCode === 'CAN'
  const savingExemptionAsCancelled =
    !cancelledExemption && editForm?.exemptionStatusCode.trim().toUpperCase() === 'CAN'
  // A cancelled Ministerial exemption can be reopened to New or set back to Active, and a
  // cancelled OIC exemption set back to Active; a cancelled Blanket OIC exemption stays read-only.
  const reactivatesCancelledOic = cancelledExemption && persistedTypeCode === 'O'
  const approvalDateRequired =
    !cancelledExemption && (currentTypeCode === 'O' || currentTypeCode === 'B')
  const expiryDateRequired = !cancelledExemption
  const canEditExemptionFields = canSaveExemption && !cancelledBlanketOic && !cancelledExemption
  const canEditSummaryFields = editingSection === 'summary' && canEditExemptionFields
  const isExemptionNumberChanged =
    canEditSummaryFields &&
    currentTypeCode === 'O' &&
    editForm?.exemptionNumber.trim() !== currentDetail?.exemptionNumber
  const canEditStatus = editingSection === 'summary' && canSaveExemption && !cancelledBlanketOic
  const canEditExemptionType =
    optionsAvailability === 'available' &&
    exemptionTypeOptions.length > 0 &&
    persistedTypeCode !== 'B' &&
    persistedTypeCode !== 'O' &&
    // Saving a cancelled exemption changes only its status.
    !cancelledExemption
  const canEditApprovalDate =
    canEditSummaryFields &&
    (currentTypeCode === 'O' ||
      (currentTypeCode === 'B' && !['ACT', 'CAN', 'EXP'].includes(persistedStatusCode)))
  const canEditExpiryDate =
    canEditSummaryFields &&
    (currentTypeCode === 'B'
      ? ['NEW', 'ACT'].includes(persistedStatusCode)
      : persistedStatusCode === 'NEW')
  const canEditApprovedVolume = canEditSummaryFields
  const showApplications = currentTypeCode !== 'B'
  // Legacy exemption details omit client tabs for OIC and Blanket OIC records.
  const showClientTabs = currentTypeCode !== 'O' && currentTypeCode !== 'B'
  const showOwner = showClientTabs && Boolean(linkedApplicationNumber && exemptionOwnerClientNumber)
  const showAgent =
    showClientTabs &&
    clientContextHasAgent &&
    Boolean(linkedApplicationNumber && exemptionAgentClientNumber)
  const ownerClient: ExemptionClient = {
    title: 'Applicant details',
    clientNumber: exemptionOwnerClientNumber,
    applicantType: clientContextApplication?.applicantTypeCode ?? '',
    locationCode: ownerClientLocationCode,
    contactName: clientContextApplication?.ownerContactName ?? '',
    companyName: clientContextApplication?.ownerCompanyName ?? '',
    locations: ownerClientLocations,
    clientData: ownerClientData,
    isLoading: clientDetailsLoading,
    lookupFailed: clientLookupFailures.owner,
  }
  const agentClient: ExemptionClient | undefined = showAgent
    ? {
        title: 'Agent information',
        clientNumber: exemptionAgentClientNumber,
        applicantType: clientContextApplication?.applicantTypeCode ?? '',
        locationCode: agentClientLocationCode,
        contactName: clientContextApplication?.agentContactName ?? '',
        companyName: clientContextApplication?.agentCompanyName ?? '',
        locations: agentClientLocations,
        clientData: agentClientData,
        isLoading: clientDetailsLoading,
        lookupFailed: clientLookupFailures.agent,
      }
    : undefined
  const feeManagementAvailable =
    currentTypeCode === 'B' || currentTypeCode === 'O' || containsUnmanu === true
  const showFees = feeManagementAvailable || Boolean(applicationsErrorMessage)
  const exemptionDetailTabs: ExemptionDetailTabKey[] = [
    ...(showOwner || showAgent ? (['owner'] as const) : []),
    'summary',
    ...(showApplications ? (['applications'] as const) : []),
    'documents',
    ...(canPerform('/permitDetails') ? (['permits'] as const) : []),
    ...(showFees ? (['fees'] as const) : []),
  ]
  const activeExemptionTab = exemptionDetailTabs.includes(selectedExemptionTab)
    ? selectedExemptionTab
    : selectedExemptionTab === 'agent' && exemptionDetailTabs.includes('owner')
      ? 'owner'
      : 'summary'
  const selectedExemptionTabIndex = Math.max(0, exemptionDetailTabs.indexOf(activeExemptionTab))
  const canManageFeeRate = !applicationsErrorMessage && feeManagementAvailable && editContextLoaded
  const canEditFeeOverride =
    canManageFeeRate &&
    canEditExemptionFields &&
    (currentTypeCode !== 'M' || persistedStatusCode === 'NEW')
  const selectedRegions = useMemo(
    () =>
      mapSelectedOptionsById(editForm?.regionNumbers ?? [], regionOptions, (id) => `Region ${id}`),
    [editForm?.regionNumbers, regionOptions],
  )
  // Only Blanket OIC exemptions have a Region field.
  const exemptionRegionNames = (currentDetail?.blanketOic ? editContext.regionNumbers : [])
    .map(
      (regionNumber) =>
        allRegionOptions.find((region) => region.id === regionNumber)?.text ??
        `Region ${regionNumber}`,
    )
    .join(', ')
  const editableTypeOptions = useMemo(() => {
    if (persistedTypeCode === 'B' || persistedTypeCode === 'O') {
      return exemptionTypeOptions.filter((option) => option.value === persistedTypeCode)
    }
    return exemptionTypeOptions.filter((option) => option.value !== 'B')
  }, [exemptionTypeOptions, persistedTypeCode])
  const editableStatusOptions = useMemo(
    () =>
      exemptionStatusOptions.filter((option) => {
        if (reactivatesCancelledOic) return option.value === 'CAN' || option.value === 'ACT'
        if (persistedStatusCode === 'CAN') {
          return option.value === 'CAN' || option.value === 'NEW' || option.value === 'ACT'
        }
        if (option.value === 'EXP' && persistedStatusCode !== 'EXP') return false
        if (option.value === 'ACT' && persistedStatusCode !== 'ACT') return false
        if ((currentTypeCode === 'B' || currentTypeCode === 'O') && option.value === 'NEW') {
          return persistedStatusCode === 'NEW'
        }
        return true
      }),
    [currentTypeCode, exemptionStatusOptions, persistedStatusCode, reactivatesCancelledOic],
  )
  const requiredExemptionOptionsMissing =
    hasExemptionEditPermission &&
    optionsAvailability === 'available' &&
    (exemptionTypeOptions.length === 0 ||
      exemptionStatusOptions.length === 0 ||
      (currentTypeCode === 'B' && regionOptions.length === 0))
  // OIC exemptions are never New, so a saved New Ministerial exemption switched to OIC is saved
  // Active or Cancelled. Switching it back to Ministerial returns it to New.
  const newMinisterialSwitchedToOic =
    persistedTypeCode === 'M' && persistedStatusCode === 'NEW' && currentTypeCode === 'O'
  const statusSelectOptions = useMemo(
    () =>
      newMinisterialSwitchedToOic
        ? exemptionStatusOptions.filter(
            (option) => option.value === 'ACT' || option.value === 'CAN',
          )
        : editableStatusOptions,
    [editableStatusOptions, exemptionStatusOptions, newMinisterialSwitchedToOic],
  )
  const statusAfterTypeChange = (typeCode: string, statusCode: string) => {
    if (persistedTypeCode !== 'M' || persistedStatusCode !== 'NEW') return statusCode
    const switchedToOic = typeCode.trim().toUpperCase() === 'O'
    const status = statusCode.trim().toUpperCase()
    if (switchedToOic && status === 'NEW') return 'ACT'
    if (!switchedToOic && status === 'ACT') return 'NEW'
    return statusCode
  }

  // Each section saves only its own fields, so only those fields can block its Save.
  const sectionFieldErrors = useMemo((): FieldErrors<ExemptionEditField> => {
    if (!editForm) return {}
    if (editingSection === 'fees') {
      return editForm.enableRateOverride ? { feeRate: feeRateFieldError(editForm.feeRate) } : {}
    }
    const errors: FieldErrors<ExemptionEditField> = {}
    if (!exemptionTypeOptions.some((option) => option.value === editForm.exemptionTypeCode)) {
      errors.exemptionTypeCode = 'Select a valid exemption type.'
    }
    if (!exemptionStatusOptions.some((option) => option.value === editForm.exemptionStatusCode)) {
      errors.exemptionStatusCode = 'Select a valid exemption status.'
    } else if (
      reactivatesCancelledOic &&
      editForm.exemptionStatusCode.trim().toUpperCase() !== 'ACT'
    ) {
      errors.exemptionStatusCode = 'Select Active to reactivate this cancelled exemption.'
    } else if (
      persistedStatusCode === 'CAN' &&
      !reactivatesCancelledOic &&
      !['NEW', 'ACT'].includes(editForm.exemptionStatusCode.trim().toUpperCase())
    ) {
      errors.exemptionStatusCode = 'Select New or Active to reopen this cancelled exemption.'
    }
    // Legacy reopening changes only status; the backend preserves the locked summary fields.
    if (persistedStatusCode === 'CAN') return errors
    if (currentTypeCode === 'O') {
      const number = editForm.exemptionNumber.trim()
      if (!number) {
        errors.exemptionNumber = 'Exemption number is required.'
      } else if (number.length > 8) {
        errors.exemptionNumber = 'Exemption number must be 8 characters or fewer.'
      } else if (!ASCII_PATTERN.test(number)) {
        errors.exemptionNumber =
          'Exemption number contains unsupported characters. Use unaccented letters, numbers, spaces, or standard punctuation.'
      }
    }
    const approvalDateError = isoDateFieldError(editForm.approvalDate)
    const expiryDateError = isoDateFieldError(editForm.expiryDate)
    if ((currentTypeCode === 'O' || currentTypeCode === 'B') && !editForm.approvalDate.trim()) {
      errors.approvalDate = 'Approval date is required.'
    } else if (approvalDateError) {
      errors.approvalDate = approvalDateError
    }
    if (expiryDateError) {
      errors.expiryDate = expiryDateError
    } else if (!editForm.expiryDate.trim()) {
      errors.expiryDate = 'Expiry date is required.'
    } else if (
      !errors.approvalDate &&
      editForm.approvalDate &&
      editForm.expiryDate <= editForm.approvalDate
    ) {
      errors.expiryDate = 'Expiry date must be after the approval date.'
    }
    const approvedVolume = Number(editForm.approvedVolume)
    if (!editForm.approvedVolume.trim()) {
      errors.approvedVolume = 'Approval volume is required.'
    } else if (
      !Number.isFinite(approvedVolume) ||
      approvedVolume <= 0 ||
      approvedVolume > 9_999_999.99 ||
      !/^\d{1,7}(\.\d{1,2})?$/.test(editForm.approvedVolume.trim())
    ) {
      errors.approvedVolume =
        'Approval volume must be greater than 0, at most 9,999,999.99, and have at most two decimal places.'
    }
    // INTENTIONAL_LEGACY_DIVERGENCE(EXEMPTION_CONDITIONS_TYPED_LENGTH)
    if (editForm.otherConditions.length > 250) {
      errors.otherConditions = 'Conditions must contain at most 250 characters.'
    } else if (!ASCII_PATTERN.test(editForm.otherConditions.trim())) {
      errors.otherConditions =
        'Conditions contain unsupported characters. Use unaccented letters, numbers, spaces, or standard punctuation.'
    }
    if (currentTypeCode === 'B' && editForm.regionNumbers.length === 0) {
      errors.regionNumbers = 'Select at least one region for a Blanket Order in Council exemption.'
    } else if (
      currentTypeCode === 'B' &&
      editForm.regionNumbers.some(
        (regionNumber) => !regionOptions.some((option) => option.id === regionNumber),
      )
    ) {
      errors.regionNumbers = 'Select valid regions for a Blanket Order in Council exemption.'
    }
    return errors
  }, [
    currentTypeCode,
    editForm,
    editingSection,
    exemptionStatusOptions,
    exemptionTypeOptions,
    persistedStatusCode,
    reactivatesCancelledOic,
    regionOptions,
  ])
  // Problems no field can fix stop a Save before its fields are checked.
  const saveBlocker = !editForm
    ? 'Exemption values are unavailable.'
    : optionsAvailability !== 'available' || requiredExemptionOptionsMissing
      ? 'Authoritative exemption options must load before these changes can be saved.'
      : !isExemptionNumberChanged
        ? ''
        : documentUploadDirty
          ? 'Submit or reset queued document uploads before changing the exemption number.'
          : applicationRelationshipDraftDirty
            ? 'Add or clear the typed application number before changing the exemption number.'
            : documentUploadBusy ||
                applicationMutationNumber !== null ||
                isRemovingDocumentId !== null
              ? 'Wait for the current document or application change to finish before changing the exemption number.'
              : ''
  const feeRateValidationMessage = fieldErrorText(fieldErrors.feeRate) ?? ''
  const formValidationMessage = saveAttempted ? saveBlocker : ''

  const submitterAttachmentBlocked =
    isProvincialSubmitter &&
    !isApplicationApprover &&
    (persistedStatusCode === 'NEW' || currentDetail?.blanketOic === true)
  const canUploadExemptionDocuments =
    canPerform('/fileExemptionUpload', exemptionOrgUnits) &&
    !exemptionEditLocked &&
    !submitterAttachmentBlocked
  const canDeleteExemptionDocuments =
    isApplicationApprover &&
    withinApproverRegions &&
    persistedStatusCode.length > 0 &&
    persistedStatusCode !== 'EXP' &&
    editContextLoaded &&
    !exemptionEditLocked

  const refreshPermitData = useCallback(async (currentExemptionNumber: string) => {
    setPermitsLoaded(false)
    try {
      setPermitRows(await fetchExemptionPermits(currentExemptionNumber))
      setPermitsLoaded(true)
      setPermitsErrorMessage('')
    } catch (error) {
      console.error(error)
      setPermitRows([])
      setPermitsErrorMessage('Unable to retrieve permits associated with this exemption.')
    }
  }, [])

  const refreshEditableData = useCallback(
    async (preserveCurrentStateOnFailure = false) => {
      if (!exemptionNumber) return
      setEditContextRefreshing(true)
      setEditContextLoaded(false)
      try {
        const nextDetail = await fetchProvincialExemptionDetail(exemptionNumber)
        if (!nextDetail) {
          throw new Error('Exemption detail was not found after mutation.')
        }
        // Read after the detail's record version, so none of them is older than it.
        const [[nextApplications, nextContext]] = await Promise.all([
          Promise.all([
            fetchShownExemptionApplications(exemptionNumber, nextDetail.blanketOic),
            fetchExemptionEditContext(exemptionNumber),
          ]),
          refreshPermitData(nextDetail.exemptionNumber),
        ])
        setDetail(nextDetail)
        setApplications(nextApplications.applications)
        setExemptionHolder(nextApplications.ownerNumber)
        setContainsUnmanu(nextApplications.containsUnmanu)
        setApplicationsErrorMessage('')
        setEditContext(nextContext)
        setEditContextLoaded(true)
        setEditForm(toEditForm(nextDetail, nextContext))
      } catch (error) {
        if (!preserveCurrentStateOnFailure) {
          setApplications([])
          setExemptionHolder('')
          setContainsUnmanu(null)
          setApplicationsErrorMessage(
            'Unable to refresh applications associated with this exemption.',
          )
          setEditContext(EMPTY_EDIT_CONTEXT)
          setEditForm(null)
          setEditingSection(null)
        }
        throw error
      } finally {
        setEditContextRefreshing(false)
      }
    },
    [exemptionNumber, refreshPermitData],
  )

  const onSaveExemption = useCallback(
    async (cancellationConfirmed = false): Promise<boolean> => {
      if (!detail || !editContextLoaded || saving) return false
      setSaveAttempted(true)
      if (saveBlocker || !editForm) {
        resetFieldErrors()
        return false
      }
      if (!canSaveExemption) return false
      if (!isExemptionFormDirty) {
        resetFieldErrors()
        setSaveAttempted(false)
        setActionResult(null)
        sections.finishEditing()
        return true
      }
      if (!showFieldErrors(sectionFieldErrors, () => tabsColumnRef.current)) return false
      if (!cancellationConfirmed && savingExemptionAsCancelled) {
        cancelExemptionConfirmedRef.current = false
        setCancelExemptionConfirmationOpen(true)
        return false
      }
      const resultSource = editingSection === 'fees' ? 'fees' : 'summary'
      const saveErrorTitle =
        resultSource === 'fees' ? 'Fees not saved.' : 'Exemption details not saved.'
      setSaving(true)
      setActionResult(null)
      // A Fees save changes only the fee fields; every other value is sent as loaded.
      const submittedForm: ExemptionEditForm =
        editingSection === 'fees'
          ? {
              ...toEditForm(detail, editContext),
              enableRateOverride: editForm.enableRateOverride,
              feeRate: editForm.feeRate,
            }
          : editForm
      let refreshingAfterSave = false
      try {
        const nextExemptionNumber =
          currentTypeCode === 'O' && canEditSummaryFields
            ? submittedForm.exemptionNumber.trim()
            : detail.exemptionNumber
        const result = await updateExemption({
          exemptionNumber: nextExemptionNumber,
          previousExemptionNumber: detail.exemptionNumber,
          approvedVolume: submittedForm.approvedVolume,
          approvalDate: submittedForm.approvalDate,
          expiryDate: submittedForm.expiryDate,
          otherConditions: submittedForm.otherConditions,
          exemptionTypeCode: submittedForm.exemptionTypeCode,
          exemptionStatusCode: submittedForm.exemptionStatusCode,
          manageFeeRate: canManageFeeRate,
          enableRateOverride: submittedForm.enableRateOverride,
          feeRate: submittedForm.feeRate,
          regionNumbers: submittedForm.regionNumbers,
        })
        if (!result.success) {
          // A message shows on its field when this save could change that field, otherwise in the
          // notice.
          const editableFields: ExemptionEditField[] = [
            ...(currentTypeCode === 'O' && canEditSummaryFields
              ? (['exemptionNumber'] as const)
              : []),
            ...(canEditApprovalDate ? (['approvalDate'] as const) : []),
            ...(canEditExpiryDate ? (['expiryDate'] as const) : []),
          ]
          const serverFieldErrors: FieldErrors<ExemptionEditField> = {}
          const unmappedErrors: string[] = []
          for (const error of result.errors) {
            const fieldError = summaryServerFieldError(error.trim())
            if (!fieldError || !editableFields.includes(fieldError.field)) {
              unmappedErrors.push(error)
              continue
            }
            const existing = serverFieldErrors[fieldError.field]
            serverFieldErrors[fieldError.field] = existing
              ? `${existing} ${fieldError.message}`
              : fieldError.message
          }
          const mapped = hasFieldErrors(serverFieldErrors)
          if (mapped) showFieldErrors(serverFieldErrors, () => tabsColumnRef.current)
          if (!mapped || unmappedErrors.length > 0) {
            setActionResult({
              source: resultSource,
              kind: 'error',
              title: saveErrorTitle,
              message: unmappedErrors.join(' ') || result.message,
              focusOnReveal: !mapped,
            })
          }
          return false
        }
        const committedDetail: ProvincialExemptionDetail = {
          ...detail,
          exemptionNumber: result.exemptionNumber.trim() || nextExemptionNumber,
          exemptionTypeCode: submittedForm.exemptionTypeCode,
          exemptionStatusCode: submittedForm.exemptionStatusCode,
          approvalDate: submittedForm.approvalDate || null,
          expiryDate: submittedForm.expiryDate || null,
          approvedVolume: Number(submittedForm.approvedVolume),
          otherConditions: submittedForm.otherConditions || null,
          blanketOic: submittedForm.exemptionTypeCode.trim().toUpperCase() === 'B',
        }
        const committedContext: ExemptionEditContext = {
          ...editContext,
          rateOverrideEnabled: submittedForm.enableRateOverride,
          fixedFeeRate: submittedForm.enableRateOverride
            ? formatFeeRate(submittedForm.feeRate)
            : '',
          regionNumbers: submittedForm.regionNumbers,
        }
        setEditingSection(null)
        if (committedDetail.exemptionNumber !== detail.exemptionNumber) {
          // The old identifier no longer exists. Let the new route reload all linked data.
          setRenamedExemptionNumber(committedDetail.exemptionNumber)
          setActionResult({
            source: resultSource,
            kind: 'success',
            title: resultSource === 'fees' ? 'Fees saved.' : 'Exemption details saved.',
            message: '',
          })
          return true
        }
        setDetail(committedDetail)
        setEditContext(committedContext)
        setEditForm(toEditForm(committedDetail, committedContext))
        setActionResult({
          source: resultSource,
          kind: 'success',
          title: resultSource === 'fees' ? 'Fees saved.' : 'Exemption details saved.',
          message: '',
        })
        // The page stays busy until the refresh settles; only the notice shows early.
        refreshingAfterSave = true
        void refreshEditableData()
          .catch((refreshError: unknown) => {
            console.error(refreshError)
            setApplicationsErrorMessage(
              'Application links changed, but the current links could not be refreshed. Reload the page.',
            )
            setActionResult({
              source: resultSource,
              kind: 'warning',
              message: `${result.message || 'The exemption was saved.'} Current data could not be refreshed; reload before making another change.`,
            })
          })
          .finally(() => setSaving(false))
        return true
      } catch (error) {
        console.error(error)
        setActionResult({
          source: resultSource,
          kind: 'error',
          title: saveErrorTitle,
          message: saveFailureMessage(error, 'Unable to save the exemption.'),
          focusOnReveal: true,
        })
        return false
      } finally {
        if (!refreshingAfterSave) setSaving(false)
      }
    },
    [
      canSaveExemption,
      isExemptionFormDirty,
      sections,
      detail,
      editContextLoaded,
      editForm,
      saveBlocker,
      savingExemptionAsCancelled,
      sectionFieldErrors,
      resetFieldErrors,
      showFieldErrors,
      refreshEditableData,
      saving,
      canManageFeeRate,
      editContext,
      canEditApprovalDate,
      canEditExpiryDate,
      canEditSummaryFields,
      currentTypeCode,
      editingSection,
    ],
  )

  const startEditingSection = (section: ExemptionEditSection) =>
    sections.startEditing(section, () => {
      if (currentDetail) setEditForm(toEditForm(currentDetail, editContext))
      resetFieldErrors()
      setSaveAttempted(false)
      // A new edit replaces the notice from the last section save.
      setActionResult((current) =>
        current?.source === 'summary' || current?.source === 'fees' ? null : current,
      )
    })

  const closeApprovalConfirmation = useCallback((targetNumber: string) => {
    if (approvalTargetRef.current !== targetNumber) return
    approvalTargetRef.current = null
    setApprovalConfirmationOpen(false)
    setApprovalConfirmationTarget(null)
  }, [])

  const onApproveExemption = useCallback(async (): Promise<ExemptionApprovalOutcome> => {
    if (
      !currentDetail ||
      approvalConfirmationTarget !== currentDetail.exemptionNumber ||
      approvalTargetRef.current !== currentDetail.exemptionNumber ||
      approving
    ) {
      return {
        approvedNumbers: [],
        message: 'This exemption is no longer available for approval. Reload the page.',
        warning: true,
      }
    }
    setApproving(true)
    setActionResult(null)
    try {
      // Without an explicit version the request carries the version of the exemption on screen,
      // so approving a view that another user has since changed is rejected as stale.
      const approval = await approveExemptions([currentDetail.exemptionNumber])
      if (!approval.success || !approval.valid) {
        return {
          approvedNumbers: [],
          message:
            normalizeServerMessage(approval.errorMessage) ||
            approval.errors.join(' ') ||
            APPROVAL_FAILED_MESSAGE,
          warning: true,
        }
      }
      const serverNote = normalizeServerMessage(approval.errorMessage)
      const approvedOutcome = (note = ''): ExemptionApprovalOutcome => {
        const notes = [serverNote, note].filter(Boolean)
        return {
          approvedNumbers: [currentDetail.exemptionNumber],
          message: serverNote || 'Exemption approved.',
          warning: notes.length > 0,
          notes,
        }
      }
      if (approvalTargetRef.current !== currentDetail.exemptionNumber) {
        return approvedOutcome('The page changed; reopen this exemption to see its latest status.')
      }
      try {
        await refreshEditableData(true)
      } catch (refreshError) {
        console.error(refreshError)
        return approvedOutcome('Refresh the page to see the latest status.')
      }
      return approvedOutcome()
    } catch (error) {
      console.error(error)
      if (isClientErrorResponse(error)) {
        return { approvedNumbers: [], message: approvalRequestFailureMessage(error), warning: true }
      }
      if (isRecordBusyError(error)) {
        return { approvedNumbers: [], message: RECORD_BUSY_MESSAGE, warning: true }
      }
      // After a 5xx or lost response the approval may still have been saved, so show the
      // current status.
      if (approvalTargetRef.current === currentDetail.exemptionNumber) {
        try {
          await refreshEditableData(true)
        } catch (refreshError) {
          console.error(refreshError)
        }
      }
      return {
        approvedNumbers: [],
        message:
          'The approval status could not be confirmed. Check the exemption’s current status before retrying.',
        warning: true,
        unconfirmed: true,
      }
    } finally {
      setApproving(false)
    }
  }, [approvalConfirmationTarget, approving, currentDetail, refreshEditableData])

  const closePermitCreationConfirmation = useCallback(() => {
    if (creatingPermit) return
    setPermitCreationConfirmationOpen(false)
    window.setTimeout(() => applyForPermitButtonRef.current?.focus())
  }, [creatingPermit])
  const permitCreationModalRef = useRef<HTMLDivElement>(null)
  useModalCloseDisabled(permitCreationModalRef, creatingPermit)

  const continuePermitCreation = useCallback(
    (permitDetail: ProvincialExemptionDetail | null = currentDetail) => {
      if (!permitDetail) return
      const permitTypeCode = (permitDetail.exemptionTypeCode ?? '').trim().toUpperCase()
      const permitStatusCode = (permitDetail.exemptionStatusCode ?? '').trim().toUpperCase()

      if (
        canStartBlanketOicPermitCreation &&
        permitTypeCode === 'B' &&
        permitStatusCode === 'ACT'
      ) {
        setActionResult(null)
        setPermitCreationConfirmationOpen(true)
        return
      }
      if (
        canStartApplicationBackedPermitCreation &&
        (permitTypeCode === 'M' || permitTypeCode === 'O') &&
        permitStatusCode === 'ACT'
      ) {
        setActionResult(null)
        setPermitCreationConfirmationOpen(true)
      }
    },
    [canStartApplicationBackedPermitCreation, canStartBlanketOicPermitCreation, currentDetail],
  )

  const onRequestPermitCreation = useCallback(() => {
    if (
      permitCreationActionBusy ||
      (!canStartApplicationBackedPermitCreation && !canStartBlanketOicPermitCreation)
    ) {
      return
    }
    setActionResult(null)
    if (isExemptionDirty) {
      confirmPermitCreationDiscard(() => {
        onDiscardExemptionChanges()
        continuePermitCreation()
      })
      return
    }
    setEditingSection(null)
    continuePermitCreation()
  }, [
    canStartApplicationBackedPermitCreation,
    canStartBlanketOicPermitCreation,
    confirmPermitCreationDiscard,
    continuePermitCreation,
    isExemptionDirty,
    onDiscardExemptionChanges,
    permitCreationActionBusy,
  ])

  const onCreatePermitFromExemption = useCallback(async () => {
    if (!detail || !canCreateApplicationBackedPermit || creatingPermit) return

    let newPermitPath: string | null = null
    setCreatingPermit(true)
    setActionResult(null)
    try {
      const result = await createPermitFromExemption(detail.exemptionNumber)
      if (!result.success) {
        setActionResult({
          kind: 'error',
          message: result.errors.join(' ') || result.message || 'Unable to create the permit.',
        })
        return
      }

      const permitNumber = result.permitNumber.trim()
      if (!/^[1-9]\d*$/.test(permitNumber)) {
        setPermitCreationRequiresReload(true)
        setActionResult({
          kind: 'error',
          message:
            'The permit response did not include a valid permit number. Reload before trying again.',
        })
        return
      }

      newPermitPath = `/provincial/permit/${encodeURIComponent(permitNumber)}`
    } catch (error) {
      console.error(error)
      setPermitCreationRequiresReload(true)
      setActionResult({
        kind: 'error',
        message: isRecordBusyError(error)
          ? PERMIT_CREATE_BUSY_MESSAGE
          : 'The permit request outcome could not be confirmed. Reload this exemption and check the Permits tab before trying again.',
      })
    } finally {
      setCreatingPermit(false)
    }

    if (newPermitPath) {
      setPermitCreationConfirmationOpen(false)
      setCreatedMinisterialPermit((detail.exemptionTypeCode ?? '').trim().toUpperCase() === 'M')
      setPermitCreationDestination(newPermitPath)
    }
  }, [canCreateApplicationBackedPermit, creatingPermit, detail])

  const onGenerateApprovedReport = useCallback(async () => {
    if (!detail || generatingReport) return
    setGeneratingReport(true)
    setActionResult(null)
    try {
      await runReport({
        reportId: 'approvedExemptionReport',
        values: { exemptionNumber: detail.exemptionNumber },
      })
    } catch (error) {
      console.error(error)
      setActionResult({
        kind: 'error',
        message:
          error instanceof ReportRequestError
            ? error.message
            : 'Unable to generate the approved exemption report.',
      })
    } finally {
      setGeneratingReport(false)
    }
  }, [detail, generatingReport])

  const onAddApplication = useCallback(async () => {
    if (!detail || applicationMutationNumber) return
    setCheckedApplicationNumber(applicationNumberToAdd)
    if (provincialApplicationNumberFieldError(applicationNumberToAdd, 'Application number', true)) {
      addApplicationInputRef.current?.focus()
      return
    }
    const enteredNumber = applicationNumberToAdd.trim()
    const number = normalizeProvincialApplicationNumber(enteredNumber)
    const showFailure = async (kind: AddApplicationFailure, serverMessage = '') => {
      let assignedExemptionNumber = ''
      // The server checks the approved status first, and an application on an exemption is
      // Exempted rather than approved, so a "not approved" answer may mean it is already used.
      if (kind === 'alreadyAssigned' || kind === 'notApproved') {
        assignedExemptionNumber = applications.some(
          (row) => row.applicationNumber.trim() === number,
        )
          ? detail.exemptionNumber
          : await findAssignedExemptionNumber(number)
        if (assignedExemptionNumber.toUpperCase() === detail.exemptionNumber.toUpperCase()) {
          kind = 'alreadyOnThisExemption'
        } else if (assignedExemptionNumber) {
          kind = 'alreadyAssigned'
        }
      }
      // These messages are sentences, so each keeps its full stop.
      setAddApplicationError(
        addApplicationFailureMessage(
          kind,
          enteredNumber,
          addApplicationClientNumber,
          assignedExemptionNumber,
          serverMessage,
        ),
      )
    }
    setApplicationMutationNumber(enteredNumber)
    setAddApplicationError('')
    setActionResult(null)
    try {
      const result = await addApplicationToExemption(detail.exemptionNumber, number)
      if (!result.success) {
        const serverMessage = result.errors.join(' ')
        await showFailure(addApplicationFailureKind(serverMessage), serverMessage)
        return
      }
      setApplicationNumberToAdd('')
      setIsAddingApplication(false)
      try {
        await refreshEditableData(true)
        setActionResult({
          source: 'applications',
          kind: 'success',
          title: 'Application added',
          message: '',
          focusOnReveal: true,
        })
      } catch (refreshError) {
        console.error(refreshError)
        setActionResult({
          source: 'applications',
          kind: 'warning',
          title: 'Application added',
          message: `Application ${number} was linked, but the page could not refresh. Reload before changing application links again.`,
          focusOnReveal: true,
        })
      }
    } catch (error) {
      console.error(error)
      if (isRecordBusyError(error)) {
        setAddApplicationError(RECORD_BUSY_MESSAGE)
        return
      }
      if (!isClientErrorResponse(error)) {
        // Without a client error the link may have been saved, so show the current list.
        try {
          await refreshEditableData(true)
        } catch (refreshError) {
          console.error(refreshError)
        }
        await showFailure('unconfirmed')
        return
      }
      const status = getResponseStatus(error)
      await showFailure(
        status === 404 ? 'notFound' : status === 403 ? 'forbidden' : 'other',
        responseServerMessage(error),
      )
    } finally {
      setApplicationMutationNumber(null)
    }
  }, [
    addApplicationClientNumber,
    applicationMutationNumber,
    applicationNumberToAdd,
    applications,
    detail,
    refreshEditableData,
  ])

  const closeAddApplication = () => {
    setApplicationNumberToAdd('')
    setAddApplicationError('')
    setIsAddingApplication(false)
  }

  useEffect(() => {
    // Carbon's invalid text isn't announced, so focus the field it describes.
    if (addApplicationError && !applicationMutationNumber) addApplicationInputRef.current?.focus()
  }, [addApplicationError, applicationMutationNumber])

  const onRemoveApplication = useCallback(
    async (applicationNumber: string) => {
      if (!detail || applicationMutationNumber) {
        throw new Error('Application links are not available for removal right now.')
      }
      setApplicationMutationNumber(applicationNumber)
      setActionResult(null)
      try {
        const result = await removeApplicationFromExemption(
          detail.exemptionNumber,
          applicationNumber,
        )
        if (!result.success) {
          throw new Error(result.errors.join(' ') || 'Unable to unlink the application.')
        }
        try {
          await refreshEditableData(true)
          setActionResult({
            source: 'applications',
            kind: 'success',
            title: 'Application removed',
            message: '',
            focusOnReveal: true,
          })
        } catch (refreshError) {
          console.error(refreshError)
          setApplicationsErrorMessage(
            'Application links changed, but the current links could not be refreshed. Reload the page.',
          )
          setActionResult({
            source: 'applications',
            kind: 'warning',
            title: 'Application removed',
            message: `Application ${applicationNumber} was removed, but the page could not refresh. Reload before changing application links again.`,
            focusOnReveal: true,
          })
        }
      } catch (error) {
        console.error(error)
        throw error instanceof Error
          ? error
          : new Error(`Unable to remove application ${applicationNumber}.`)
      } finally {
        setApplicationMutationNumber(null)
      }
    },
    [applicationMutationNumber, detail, refreshEditableData],
  )

  const refreshExemptionDocuments = useCallback(async () => {
    if (!exemptionNumber) {
      return
    }

    const documentsResult = await fetchExemptionDocuments(exemptionNumber)
    setDocumentRows(documentsResult.rows)
    setDocumentsErrorMessage('')
  }, [exemptionNumber])

  const onCancelDocumentEditing = useCallback(() => {
    setDocumentUploadDirty(false)
    setDocumentUploadBusy(false)
    setDocumentUploadResetKey((current) => current + 1)
    setActionResult(withoutActionError)
    setIsAddingDocuments(false)
  }, [])

  const fetchExemptionDocument = useCallback(
    (row: ProvincialExemptionDocumentRow) =>
      openExemptionDocument(row.id, row.name, exemptionNumber ?? ''),
    [exemptionNumber],
  )
  const clearActionResult = useCallback(() => setActionResult(null), [])
  const showDocumentOpenError = useCallback(
    (message: string) => setActionResult({ kind: 'error', message, source: 'documents' }),
    [],
  )
  const onOpenDocument = useDocumentOpener({
    recordKey: exemptionNumber,
    fetchDocument: fetchExemptionDocument,
    onStart: clearActionResult,
    onError: showDocumentOpenError,
  })

  const onRemoveDocument = useCallback(
    async (row: ProvincialExemptionDocumentRow) => {
      if (!exemptionNumber) {
        throw new Error('Exemption number is unavailable.')
      }

      const isLatestRequest = beginDetailRequest()
      setIsRemovingDocumentId(row.id)
      setActionResult(null)

      try {
        const removeResult = await removeExemptionDocument(row.id, exemptionNumber)
        if (!isLatestRequest()) {
          return
        }
        if (!removeResult.success) {
          throw new Error('Document removal failed. Refresh and try again.')
        }

        try {
          const documentsResult = await fetchExemptionDocuments(exemptionNumber)
          if (isLatestRequest()) {
            setDocumentRows(documentsResult.rows)
            setDocumentsErrorMessage('')
            setActionResult({ ...DOCUMENT_DELETED_RESULT, source: 'documents' })
          }
        } catch (refreshError) {
          if (isLatestRequest()) {
            console.error(refreshError)
            setDocumentsErrorMessage(
              'The document was deleted, but exemption documents could not be refreshed. Reload the page.',
            )
            setActionResult({
              kind: 'warning',
              message: `${row.name || 'Document'} was deleted. Reload before changing documents again.`,
            })
          }
        }
      } catch (error) {
        if (isLatestRequest()) {
          console.error(error)
        }
        throw error instanceof Error ? error : new Error('Unable to remove the selected document.')
      } finally {
        if (isLatestRequest()) {
          setIsRemovingDocumentId(null)
        }
      }
    },
    [beginDetailRequest, exemptionNumber],
  )

  const applyForPermitButton =
    canStartApplicationBackedPermitCreation || canStartBlanketOicPermitCreation ? (
      <Button
        ref={applyForPermitButtonRef}
        kind="tertiary"
        size="md"
        renderIcon={Add}
        disabled={permitCreationActionBusy}
        onClick={onRequestPermitCreation}
      >
        {creatingPermit ? 'Creating permit…' : 'Apply for new permit'}
      </Button>
    ) : undefined
  const emptyBlanketOicPermits =
    currentDetail?.blanketOic && permitsLoaded && permitRows.length === 0
  const PermitsContainer = emptyBlanketOicPermits ? 'section' : Tile

  useEffect(() => {
    if (!focusApplyForPermitRef.current || loading) return
    const frame = requestAnimationFrame(() => {
      if (!applyForPermitButtonRef.current) return
      focusApplyForPermitRef.current = false
      applyForPermitButtonRef.current.focus()
    })
    return () => cancelAnimationFrame(frame)
  })

  const sectionResult = (source: ExemptionActionResult['source']) =>
    actionResult && actionResult.source === source ? (
      <ActionResultNotification
        result={actionResult}
        onClose={() => setActionResult(null)}
        focusOnReveal={actionResult.focusOnReveal}
      />
    ) : null

  // The header's "+N more" opens the tab with the full list and puts focus on that tab.
  const openFullListTab = (tab: ExemptionDetailTabKey) =>
    sections.confirmLeave(() => {
      selectExemptionTab(tab)
      requestAnimationFrame(() =>
        document
          .querySelector<HTMLElement>(
            '[aria-label="Exemption detail sections"] [role="tab"][aria-selected="true"]',
          )
          ?.focus(),
      )
    })

  return (
    <Grid fullWidth className="default-grid detail-page-grid provincial-exemption-detail">
      <Column sm={4} md={8} lg={16}>
        <DetailBreadcrumb
          label="Exemption search"
          to="/provincial/exemption"
          returnTo={detailReturnTo}
        />
      </Column>
      <Column sm={4} md={8} lg={16} className="detail-page-header">
        <PageHeader
          title={
            <>
              Exemption{' '}
              <span className="exemption-page-title-number">
                {currentDetail?.exemptionNumber ?? exemptionNumber}
              </span>
            </>
          }
          focusTitle={focusCreatedExemptionTitle ? !!currentDetail : 'whenFocusLost'}
          subtitle={
            currentDetail ? (
              <RecordHeaderSubtitle
                relatedRecordGroups={[
                  {
                    label: 'Application number',
                    pluralLabel: 'Application numbers',
                    // Same visibility as the Applications and Permits tabs.
                    records: showApplications
                      ? applications.map((application) => ({
                          recordNumber: application.applicationNumber,
                          to: applicationRecordPath(application),
                          state: relatedRecordReturnState,
                          status: application.statusDescription,
                        }))
                      : [],
                    onShowAllRecords: () => openFullListTab('applications'),
                  },
                  {
                    label: 'Permit number',
                    pluralLabel: 'Permit numbers',
                    records: canPerform('/permitDetails')
                      ? visiblePermitRows.map((permit) => ({
                          recordNumber: permit.permitNumber,
                          to: permitRecordPath(permit),
                          state: relatedRecordReturnState,
                          status: formatPermitStatus(null, permit.permitStatus),
                        }))
                      : [],
                    onShowAllRecords: () => openFullListTab('permits'),
                  },
                ]}
                author={displayValueText(currentDetail.author)}
              />
            ) : undefined
          }
          status={
            currentDetail ? (
              <StatusTag
                status={
                  currentDetail.exemptionStatusDescription ??
                  currentDetail.exemptionStatusCode ??
                  ''
                }
                fallbackLabel="Not provided"
              />
            ) : undefined
          }
          actionsLabel="Exemption actions"
          actions={
            !loading &&
            currentDetail &&
            (canApproveExemption ||
              (persistedStatusCode === 'ACT' && canPerform('/approvedExemptionReport'))) ? (
              <>
                {canApproveExemption && (
                  <Button
                    kind="primary"
                    size="md"
                    disabled={approving}
                    renderIcon={CheckmarkOutline}
                    onClick={() => {
                      setActionResult(null)
                      approvalTargetRef.current = currentDetail.exemptionNumber
                      setApprovalConfirmationTarget(currentDetail.exemptionNumber)
                      setApprovalConfirmationOpen(true)
                    }}
                  >
                    {approving ? 'Approving…' : 'Approve exemption'}
                  </Button>
                )}
                {persistedStatusCode === 'ACT' && canPerform('/approvedExemptionReport') && (
                  <Button
                    kind="tertiary"
                    size="md"
                    // While it runs, the button keeps focus and ignores clicks.
                    aria-disabled={generatingReport || undefined}
                    renderIcon={generatingReport ? PendingIcon : undefined}
                    onClick={() => void onGenerateApprovedReport()}
                  >
                    {generatingReport ? 'Generating…' : 'Print approved exemption'}
                  </Button>
                )}
              </>
            ) : undefined
          }
        />
      </Column>

      {loading && !currentDetail && (
        <Column
          sm={4}
          md={8}
          lg={16}
          className="detail-page-loading"
          role="status"
          aria-live="polite"
        >
          <Loading description="Loading provincial exemption detail…" withOverlay={false} />
        </Column>
      )}

      {!loading && !!errorMessage && <DetailLoadError message={errorMessage} />}

      {detail && currentDetail && (
        <>
          {!!exemptionEditLockMessage && (
            <InlineNotification
              className="detail-context-notification"
              kind="warning"
              title="Editing unavailable"
              subtitle={exemptionEditLockMessage}
              lowContrast
              hideCloseButton
            />
          )}
          {!!editContextUnavailableMessage && (
            <InlineNotification
              className="detail-context-notification"
              kind="warning"
              title="Editing unavailable"
              subtitle={editContextUnavailableMessage}
              lowContrast
              hideCloseButton
            />
          )}
          {optionsAvailability === 'unavailable' && <AuthoritativeOptionsUnavailableNotification />}
          {requiredExemptionOptionsMissing && (
            <InlineNotification
              className="detail-context-notification"
              kind="warning"
              title="Required exemption options not configured"
              subtitle="A required exemption type, status, or Blanket OIC region list is empty. Exemption saves are disabled."
              lowContrast
              hideCloseButton
            />
          )}
          {!!pageActionResult &&
            // An open confirmation shows its own failure instead of the page.
            (pageActionResult.kind !== 'error' ||
              (!approvalConfirmationOpen && !showPermitCreationConfirmation)) && (
              <div ref={approvalResultRef} tabIndex={-1} className="exemption-page-result">
                <ActionResultNotification
                  result={pageActionResult}
                  onClose={() => setActionResult(null)}
                />
              </div>
            )}
          {editing && !!formValidationMessage && (
            <InlineNotification
              className="detail-context-notification"
              kind="warning"
              title="Review exemption values"
              subtitle={formValidationMessage}
              lowContrast
              hideCloseButton
            />
          )}

          <Column
            ref={tabsColumnRef}
            sm={4}
            md={8}
            lg={16}
            className={`application-detail-tabs-column content-loading-region${
              isRefreshingDetail ? ' is-loading' : ''
            }`}
            inert={isRefreshingDetail || (saving && isExemptionNumberChanged) ? true : undefined}
            aria-busy={isRefreshingDetail || (saving && isExemptionNumberChanged)}
          >
            <ContentLoadingOverlay
              loading={isRefreshingDetail}
              loadingDescription="Refreshing provincial exemption detail…"
            />
            <Tabs
              selectedIndex={selectedExemptionTabIndex}
              onChange={({ selectedIndex }) => {
                sections.confirmLeave(() =>
                  selectExemptionTab(exemptionDetailTabs[selectedIndex] ?? 'summary'),
                )
              }}
            >
              <TabList
                aria-label="Exemption detail sections"
                contained
                className="application-tabs__list application-detail-tab-list"
              >
                {exemptionDetailTabs.map((tab) => (
                  <Tab key={tab} renderIcon={EXEMPTION_DETAIL_TAB_ICONS[tab]}>
                    {EXEMPTION_DETAIL_TAB_LABELS[tab]}
                  </Tab>
                ))}
              </TabList>
              <ContiguousTabPanels order={exemptionDetailTabs}>
                {(showOwner || showAgent) && (
                  <TabPanel key="owner" className="application-detail-tab-panel">
                    <Grid fullWidth className="application-detail-tab-grid">
                      <Column sm={4} md={8} lg={16}>
                        {showOwner ? (
                          <ExemptionClientTile {...ownerClient} agent={agentClient} />
                        ) : (
                          agentClient && <ExemptionClientTile {...agentClient} />
                        )}
                      </Column>
                    </Grid>
                  </TabPanel>
                )}
                <TabPanel key="summary" className="application-detail-tab-panel">
                  <Grid
                    ref={sections.sectionRef('summary')}
                    fullWidth
                    className="application-detail-tab-grid"
                  >
                    {editingSection === 'summary' && editForm ? (
                      <>
                        <Column sm={4} md={8} lg={16}>
                          {sectionResult('summary')}
                          <Tile>
                            <DetailCardTitle icon={Rule}>Exemption details</DetailCardTitle>
                            <RequiredFieldsLegend className="application-detail-required" />
                            <RecordFieldGrid editing>
                              <RecordFieldRow>
                                <RecordFieldCell>
                                  <SearchableSelect
                                    id="exemptionDetailStatus"
                                    labelText="Status"
                                    clearable={false}
                                    value={editForm.exemptionStatusCode}
                                    options={statusSelectOptions}
                                    disabled={
                                      optionsAvailability !== 'available' ||
                                      exemptionStatusOptions.length === 0 ||
                                      !canEditStatus
                                    }
                                    invalid={!!fieldErrors.exemptionStatusCode}
                                    invalidText={fieldErrorText(fieldErrors.exemptionStatusCode)}
                                    onChange={(value) =>
                                      setEditForm((current) =>
                                        current
                                          ? { ...current, exemptionStatusCode: value }
                                          : current,
                                      )
                                    }
                                  />
                                </RecordFieldCell>
                              </RecordFieldRow>
                              <RecordFieldRow>
                                {canEditExemptionType ? (
                                  <RecordFieldCell>
                                    <SearchableSelect
                                      id="exemptionDetailType"
                                      labelText={requiredLabel('Exemption type')}
                                      required
                                      value={editForm.exemptionTypeCode}
                                      options={editableTypeOptions}
                                      invalid={!!fieldErrors.exemptionTypeCode}
                                      invalidText={fieldErrorText(fieldErrors.exemptionTypeCode)}
                                      onChange={(value) =>
                                        setEditForm((current) =>
                                          current
                                            ? {
                                                ...current,
                                                exemptionTypeCode: value,
                                                exemptionStatusCode: statusAfterTypeChange(
                                                  value,
                                                  current.exemptionStatusCode,
                                                ),
                                              }
                                            : current,
                                        )
                                      }
                                    />
                                  </RecordFieldCell>
                                ) : (
                                  <RecordField
                                    label="Exemption type"
                                    value={exemptionTypeValue(detail)}
                                  />
                                )}
                                <RecordField
                                  label="Exemption holder"
                                  value={
                                    detail.blanketOic
                                      ? 'Blanket OIC'
                                      : exemptionHolder.trim() ||
                                        detail.ownerClientNumber?.trim() ||
                                        exemptionOwnerClientNumber
                                  }
                                />
                                {currentTypeCode === 'O' && (
                                  <RecordFieldCell>
                                    <TextInput
                                      id="exemptionDetailNumber"
                                      labelText={requiredLabel('Exemption number')}
                                      required
                                      maxLength={8}
                                      value={editForm.exemptionNumber}
                                      disabled={!canEditSummaryFields}
                                      invalid={!!fieldErrors.exemptionNumber}
                                      invalidText={fieldErrorText(fieldErrors.exemptionNumber)}
                                      onChange={(event) =>
                                        setEditForm((current) =>
                                          current
                                            ? {
                                                ...current,
                                                exemptionNumber: event.target.value.toUpperCase(),
                                              }
                                            : current,
                                        )
                                      }
                                    />
                                  </RecordFieldCell>
                                )}
                              </RecordFieldRow>
                              <RecordFieldRow>
                                {canEditApprovalDate ? (
                                  <RecordFieldCell>
                                    <IsoDatePicker
                                      id="exemptionDetailApprovalDate"
                                      labelText={requiredLabel(
                                        'Approval date',
                                        approvalDateRequired,
                                      )}
                                      required={approvalDateRequired}
                                      value={editForm.approvalDate}
                                      invalid={!!fieldErrors.approvalDate}
                                      invalidText={fieldErrorText(fieldErrors.approvalDate)}
                                      onChange={(value) =>
                                        setEditForm((current) =>
                                          current ? { ...current, approvalDate: value } : current,
                                        )
                                      }
                                    />
                                  </RecordFieldCell>
                                ) : (
                                  <RecordField
                                    label="Approval date"
                                    value={approvalDateValue(detail)}
                                  />
                                )}
                                <RecordFieldCell>
                                  <IsoDatePicker
                                    id="exemptionDetailExpiryDate"
                                    labelText={requiredLabel(
                                      'Expiry date',
                                      expiryDateRequired && canEditExpiryDate,
                                    )}
                                    required={expiryDateRequired && canEditExpiryDate}
                                    value={editForm.expiryDate}
                                    invalid={!!fieldErrors.expiryDate}
                                    invalidText={fieldErrorText(fieldErrors.expiryDate)}
                                    disabled={!canEditExpiryDate}
                                    onChange={(value) =>
                                      setEditForm((current) =>
                                        current ? { ...current, expiryDate: value } : current,
                                      )
                                    }
                                  />
                                </RecordFieldCell>
                              </RecordFieldRow>
                              <RecordFieldRow>
                                <RecordFieldCell>
                                  <TextInput
                                    id="exemptionDetailApprovedVolume"
                                    labelText={requiredLabel(
                                      'Approval volume (m³)',
                                      canEditApprovedVolume,
                                    )}
                                    aria-required={canEditApprovedVolume ? 'true' : undefined}
                                    value={editForm.approvedVolume}
                                    disabled={!canEditApprovedVolume}
                                    invalid={!!fieldErrors.approvedVolume}
                                    invalidText={fieldErrorText(fieldErrors.approvedVolume)}
                                    onChange={(event) =>
                                      setEditForm((current) =>
                                        current
                                          ? { ...current, approvedVolume: event.target.value }
                                          : current,
                                      )
                                    }
                                  />
                                </RecordFieldCell>
                              </RecordFieldRow>
                              <RecordFieldRow>
                                {currentTypeCode === 'B' && (
                                  <RecordFieldCell span="wide">
                                    <RegionMultiSelect
                                      id="exemptionDetailRegions"
                                      titleText={requiredLabel('Region')}
                                      required
                                      items={regionOptions}
                                      selectedItems={selectedRegions}
                                      disabled={
                                        optionsAvailability !== 'available' ||
                                        !canEditSummaryFields ||
                                        regionOptions.length === 0
                                      }
                                      invalid={!!fieldErrors.regionNumbers}
                                      invalidText={fieldErrorText(fieldErrors.regionNumbers)}
                                      onChange={(selectedItems) =>
                                        setEditForm((current) =>
                                          current
                                            ? {
                                                ...current,
                                                regionNumbers: selectedItems.map((item) => item.id),
                                              }
                                            : current,
                                        )
                                      }
                                    />
                                  </RecordFieldCell>
                                )}
                              </RecordFieldRow>
                              <RecordFieldRow>
                                <RecordFieldCell span="full">
                                  <TextArea
                                    id="exemptionDetailOtherConditions"
                                    labelText="Conditions"
                                    enableCounter
                                    maxCount={250}
                                    maxLength={250}
                                    value={editForm.otherConditions}
                                    disabled={!canEditSummaryFields}
                                    invalid={!!fieldErrors.otherConditions}
                                    invalidText={fieldErrorText(fieldErrors.otherConditions)}
                                    onChange={(event) =>
                                      setEditForm((current) =>
                                        current
                                          ? { ...current, otherConditions: event.target.value }
                                          : current,
                                      )
                                    }
                                  />
                                </RecordFieldCell>
                              </RecordFieldRow>
                            </RecordFieldGrid>
                            <div className="legacy-search-actions">
                              <Button
                                kind="tertiary"
                                size="md"
                                disabled={saving}
                                onClick={sections.cancelEditing}
                              >
                                Cancel
                              </Button>
                              <Button
                                kind="primary"
                                size="md"
                                disabled={saving}
                                renderIcon={saving ? PendingIcon : undefined}
                                onClick={() => void onSaveExemption()}
                              >
                                {saving ? 'Saving…' : 'Save changes'}
                              </Button>
                            </div>
                          </Tile>
                        </Column>
                      </>
                    ) : (
                      <Column sm={4} md={8} lg={16}>
                        {sectionResult('summary')}
                        <Tile className="detail-section-card exemption-summary-card">
                          <div className="detail-section-card__header">
                            <DetailCardTitle icon={Rule}>Exemption details</DetailCardTitle>
                            {canSaveExemption && !editing && !cancelledBlanketOic && (
                              <Button
                                ref={sections.editButtonRef('summary')}
                                kind="tertiary"
                                size="md"
                                renderIcon={Edit}
                                onClick={() => startEditingSection('summary')}
                              >
                                Edit exemption details
                              </Button>
                            )}
                          </div>
                          <RecordFieldGrid>
                            <RecordFieldRow>
                              {[
                                {
                                  label: 'Status',
                                  value: displayValue(
                                    detail.exemptionStatusDescription ?? detail.exemptionStatusCode,
                                  ),
                                },
                              ].map((field: DetailField) => (
                                <RecordField
                                  key={field.label}
                                  label={field.label}
                                  value={field.value}
                                  span={field.span}
                                />
                              ))}
                            </RecordFieldRow>
                            <RecordFieldRow>
                              {[
                                {
                                  label: 'Exemption type',
                                  value: exemptionTypeValue(detail),
                                },
                                {
                                  label: 'Exemption holder',
                                  value: detail.blanketOic
                                    ? 'Blanket OIC'
                                    : displayValue(
                                        exemptionHolder.trim() ||
                                          detail.ownerClientNumber?.trim() ||
                                          exemptionOwnerClientNumber,
                                      ),
                                },
                              ].map((field: DetailField) => (
                                <RecordField
                                  key={field.label}
                                  label={field.label}
                                  value={field.value}
                                  span={field.span}
                                />
                              ))}
                            </RecordFieldRow>
                            <RecordFieldRow>
                              {[
                                {
                                  label: 'Approval date',
                                  value: approvalDateValue(detail),
                                },
                                {
                                  label: 'Expiry date',
                                  value: displayValue(detail.expiryDate),
                                },
                              ].map((field: DetailField) => (
                                <RecordField
                                  key={field.label}
                                  label={field.label}
                                  value={field.value}
                                  span={field.span}
                                />
                              ))}
                            </RecordFieldRow>
                            <RecordFieldRow>
                              {[
                                {
                                  label: 'Approval volume (m³)',
                                  value: formatExemptionVolume(detail.approvedVolume),
                                },
                              ].map((field: DetailField) => (
                                <RecordField
                                  key={field.label}
                                  label={field.label}
                                  value={field.value}
                                  span={field.span}
                                />
                              ))}
                            </RecordFieldRow>
                            {!!exemptionRegionNames && (
                              <RecordFieldRow>
                                {[
                                  {
                                    label: 'Region',
                                    value: exemptionRegionNames,
                                    span: 'wide' as const,
                                  },
                                ].map((field: DetailField) => (
                                  <RecordField
                                    key={field.label}
                                    label={field.label}
                                    value={field.value}
                                    span={field.span}
                                  />
                                ))}
                              </RecordFieldRow>
                            )}
                            {!!detail.otherConditions && (
                              <RecordFieldRow>
                                {[
                                  {
                                    label: 'Conditions',
                                    value: detail.otherConditions,
                                    span: 'full' as const,
                                  },
                                ].map((field: DetailField) => (
                                  <RecordField
                                    key={field.label}
                                    label={field.label}
                                    value={field.value}
                                    span={field.span}
                                  />
                                ))}
                              </RecordFieldRow>
                            )}
                          </RecordFieldGrid>
                        </Tile>
                      </Column>
                    )}
                  </Grid>
                </TabPanel>
                {showApplications && (
                  <TabPanel key="applications" className="application-detail-tab-panel">
                    <Grid fullWidth className="application-detail-tab-grid">
                      <Column sm={4} md={8} lg={16}>
                        {sectionResult('applications')}
                        <Tile>
                          <div className="detail-section-card__header">
                            <DetailCardTitle icon={Result}>Applications</DetailCardTitle>
                            {canLinkApplications && (
                              <Button
                                kind="tertiary"
                                size="md"
                                renderIcon={Add}
                                ref={addApplicationButtonRef}
                                onClick={() => {
                                  setAddApplicationError('')
                                  setCheckedApplicationNumber(null)
                                  setIsAddingApplication(true)
                                }}
                              >
                                Add application
                              </Button>
                            )}
                          </div>
                          {!applicationsErrorMessage && (
                            <RecordFieldGrid className="exemption-table-totals">
                              <RecordFieldRow>
                                <RecordField
                                  label="Total requested volume (m³)"
                                  value={formatExemptionVolume(requestedApplicationVolume)}
                                />
                              </RecordFieldRow>
                            </RecordFieldGrid>
                          )}
                          {canLinkApplications && (
                            <DetailSidePanel
                              open={isAddingApplication}
                              title="Add application"
                              contentSelector=".provincial-exemption-detail"
                              initialFocusSelector="#exemptionApplicationNumberToAdd"
                              launcherRef={addApplicationButtonRef}
                              fallbackFocusSelector=".application-detail-tab-list"
                              busy={Boolean(applicationMutationNumber)}
                              actions={[
                                {
                                  label: 'Cancel',
                                  kind: 'tertiary',
                                  disabled: Boolean(applicationMutationNumber),
                                  onClick: () =>
                                    confirmApplicationDraftDiscard(closeAddApplication),
                                },
                                {
                                  label: applicationMutationNumber
                                    ? 'Saving application'
                                    : 'Save application',
                                  kind: 'primary',
                                  disabled: Boolean(applicationMutationNumber),
                                  renderIcon: applicationMutationNumber ? PendingIcon : undefined,
                                  onClick: () => void onAddApplication(),
                                },
                              ]}
                              onClose={() => confirmApplicationDraftDiscard(closeAddApplication)}
                            >
                              <RequiredFieldsLegend single />
                              <TextInput
                                ref={addApplicationInputRef}
                                id="exemptionApplicationNumberToAdd"
                                labelText={requiredLabel('Application number')}
                                aria-required="true"
                                value={applicationNumberToAdd}
                                helperText={
                                  addApplicationClientNumber
                                    ? `Approved applications for client ${addApplicationClientNumber} only.`
                                    : 'Approved applications only.'
                                }
                                invalid={Boolean(
                                  applicationNumberToAddError || addApplicationError,
                                )}
                                invalidText={applicationNumberToAddError || addApplicationError}
                                // Carbon links its error with aria-errormessage only, which many
                                // screen readers skip, so also describe the field with it.
                                {...(applicationNumberToAddError || addApplicationError
                                  ? {
                                      'aria-describedby':
                                        'exemptionApplicationNumberToAdd-error-msg',
                                    }
                                  : {})}
                                disabled={Boolean(applicationMutationNumber)}
                                onChange={(event) => {
                                  setApplicationNumberToAdd(event.target.value)
                                  setAddApplicationError('')
                                }}
                              />
                            </DetailSidePanel>
                          )}
                          {applicationsErrorMessage ? (
                            <EmptyState
                              title="Applications unavailable"
                              description={applicationsErrorMessage}
                              headingLevel={3}
                              role="alert"
                            />
                          ) : applications.length > 0 ? (
                            <TableFrame
                              ariaLabel="Associated exemption applications"
                              className="exemption-applications-table"
                            >
                              <Table size="md" useZebraStyles>
                                <TableHead>
                                  <TableRow>
                                    <TableHeader
                                      isSortable
                                      isSortHeader={applicationSortDirection !== null}
                                      sortDirection={
                                        applicationSortDirection
                                          ? toCarbonSortDirection(applicationSortDirection)
                                          : 'NONE'
                                      }
                                      onClick={() =>
                                        setApplicationSortDirection(nextTableSortDirection)
                                      }
                                    >
                                      Application
                                    </TableHeader>
                                    <TableHeader>Application volume (m³)</TableHeader>
                                    {showApplicationRowActions && (
                                      <TableHeader>Actions</TableHeader>
                                    )}
                                  </TableRow>
                                </TableHead>
                                <TableBody>
                                  {sortedApplications.map((application) => {
                                    const path = applicationRecordPath(application)
                                    return (
                                      <TableRow key={application.applicationNumber}>
                                        <TableCell>
                                          {path ? (
                                            <Link to={path} state={relatedRecordReturnState}>
                                              {application.applicationNumber}
                                            </Link>
                                          ) : (
                                            application.applicationNumber
                                          )}
                                        </TableCell>
                                        <TableCell>
                                          {formatExemptionVolume(application.requestedVolume)}
                                        </TableCell>
                                        {showApplicationRowActions && (
                                          <TableCell>
                                            <div className="legacy-search-actions">
                                              {application.removable && (
                                                <DisabledButtonTooltip
                                                  disabled={
                                                    application.locked ||
                                                    Boolean(applicationMutationNumber)
                                                  }
                                                  description={
                                                    application.locked
                                                      ? 'This application is locked and cannot be removed.'
                                                      : 'Wait for the current application link update to finish.'
                                                  }
                                                >
                                                  <Button
                                                    kind="danger--ghost"
                                                    size="md"
                                                    aria-label={`${
                                                      applicationMutationNumber ===
                                                      application.applicationNumber
                                                        ? 'Removing'
                                                        : application.locked
                                                          ? 'Locked'
                                                          : 'Remove'
                                                    } application ${application.applicationNumber}`}
                                                    disabled={
                                                      application.locked ||
                                                      Boolean(applicationMutationNumber)
                                                    }
                                                    renderIcon={TrashCan}
                                                    onClick={() => {
                                                      setActionResult(null)
                                                      setApplicationPendingRemoval(
                                                        application.applicationNumber,
                                                      )
                                                    }}
                                                  >
                                                    {applicationMutationNumber ===
                                                    application.applicationNumber
                                                      ? 'Removing…'
                                                      : application.locked
                                                        ? 'Locked'
                                                        : 'Remove'}
                                                  </Button>
                                                </DisabledButtonTooltip>
                                              )}
                                            </div>
                                          </TableCell>
                                        )}
                                      </TableRow>
                                    )
                                  })}
                                </TableBody>
                              </Table>
                            </TableFrame>
                          ) : (
                            <EmptyState
                              title="No applications found"
                              description="No applications are associated with this exemption."
                              headingLevel={3}
                            />
                          )}
                        </Tile>
                      </Column>
                    </Grid>
                  </TabPanel>
                )}
                <TabPanel
                  key="permits"
                  className={`application-detail-tab-panel${emptyBlanketOicPermits ? ' application-detail-tab-panel--empty' : ''}`}
                >
                  <Grid fullWidth className="application-detail-tab-grid">
                    <Column sm={4} md={8} lg={16}>
                      <PermitsContainer>
                        {!emptyBlanketOicPermits && (
                          <div className="detail-section-card__header">
                            <DetailCardTitle icon={Certificate}>Permits</DetailCardTitle>
                            {(visiblePermitRows.length > 0 || Boolean(permitsErrorMessage)) &&
                              applyForPermitButton}
                          </div>
                        )}
                        {editing && !emptyBlanketOicPermits && (
                          <p className="detail-read-only-note">
                            Permit records are read-only. Use the Exemption details or Fees tab to
                            edit exemption values.
                          </p>
                        )}
                        {persistedStatusCode === 'NEW' &&
                          visiblePermitRows.length > 0 &&
                          !permitsErrorMessage && (
                            <p className="detail-read-only-note">
                              {PERMITS_AFTER_APPROVAL_MESSAGE}
                            </p>
                          )}
                        {!detail.blanketOic && (
                          <RecordFieldGrid
                            className="exemption-table-totals"
                            aria-label="Exemption permit volume totals"
                          >
                            <RecordFieldRow>
                              <RecordField
                                label="Requested volume (m³)"
                                value={formatExemptionVolume(
                                  applicationsErrorMessage ? null : requestedApplicationVolume,
                                )}
                              />
                              <RecordField
                                label="Approval volume (m³)"
                                value={formatExemptionVolume(detail.approvedVolume)}
                              />
                              {/* INTENTIONAL_LEGACY_DIVERGENCE(EXEMPTION_PERMIT_TOTALS):
                                  Scales on cancelled permits no longer count. */}
                              <RecordField
                                label="Sum of application scales (m³)"
                                value={formatExemptionVolume(detail.usedVolume)}
                              />
                              <RecordField
                                label="Balance remaining (m³)"
                                value={formatExemptionVolume(detail.remainingVolume)}
                              />
                            </RecordFieldRow>
                          </RecordFieldGrid>
                        )}
                        {permitsErrorMessage ? (
                          <EmptyState
                            title="Permits unavailable"
                            description={permitsErrorMessage}
                            headingLevel={3}
                            role="alert"
                          />
                        ) : visiblePermitRows.length > 0 ? (
                          <TableFrame ariaLabel="Related exemption permits">
                            <Table size="md" useZebraStyles>
                              <TableHead>
                                <TableRow>
                                  <TableHeader
                                    isSortable
                                    isSortHeader={permitSort?.field === 'permitNumber'}
                                    sortDirection={
                                      permitSort?.field === 'permitNumber'
                                        ? toCarbonSortDirection(permitSort.direction)
                                        : 'NONE'
                                    }
                                    onClick={() => sortPermitsBy('permitNumber')}
                                  >
                                    Permit number
                                  </TableHeader>
                                  <TableHeader>Total volume (m³)</TableHeader>
                                  <TableHeader>Status</TableHeader>
                                  <TableHeader
                                    isSortable
                                    isSortHeader={permitSort?.field === 'permitIssueDate'}
                                    sortDirection={
                                      permitSort?.field === 'permitIssueDate'
                                        ? toCarbonSortDirection(permitSort.direction)
                                        : 'NONE'
                                    }
                                    onClick={() => sortPermitsBy('permitIssueDate')}
                                  >
                                    Issued date
                                  </TableHeader>
                                </TableRow>
                              </TableHead>
                              <TableBody>
                                {sortedPermitRows.map((row) => {
                                  const label =
                                    row.permitStatus.trim().toUpperCase() === 'ACTIVE'
                                      ? `${row.permitNumber} (Pending)`
                                      : row.permitNumber
                                  const path = permitRecordPath(row)
                                  return (
                                    <TableRow key={row.permitNumber}>
                                      <TableCell>
                                        {path ? (
                                          <Link
                                            className="cds--link"
                                            to={path}
                                            state={relatedRecordReturnState}
                                          >
                                            {label}
                                          </Link>
                                        ) : (
                                          label
                                        )}
                                      </TableCell>
                                      <TableCell>
                                        {formatExemptionVolume(row.permitVolume)}
                                      </TableCell>
                                      <TableCell>
                                        <StatusTag
                                          status={row.permitStatus}
                                          fallbackLabel="Not provided"
                                        />
                                      </TableCell>
                                      <TableCell>{displayValue(row.permitIssueDate)}</TableCell>
                                    </TableRow>
                                  )
                                })}
                              </TableBody>
                            </Table>
                          </TableFrame>
                        ) : (
                          <EmptyState
                            title={
                              permitRows.length > 0
                                ? 'No permits available'
                                : 'No permits for this exemption'
                            }
                            description={
                              permitRows.length > 0
                                ? 'No associated permits are available to your account.'
                                : persistedStatusCode === 'NEW'
                                  ? PERMITS_AFTER_APPROVAL_MESSAGE
                                  : 'Permits requested against this exemption will appear here.'
                            }
                            icon={<DocumentSecurity_02 width={48} height={48} />}
                            action={applyForPermitButton}
                            headingLevel={3}
                            variant={emptyBlanketOicPermits ? 'tab' : undefined}
                            className={
                              detail.blanketOic
                                ? 'exemption-permits-empty--blanket-oic'
                                : 'exemption-permits-empty--after-totals'
                            }
                          />
                        )}
                      </PermitsContainer>
                    </Column>
                  </Grid>
                </TabPanel>
                {showFees && (
                  <TabPanel key="fees" className="application-detail-tab-panel">
                    <Grid
                      ref={sections.sectionRef('fees')}
                      fullWidth
                      className="application-detail-tab-grid"
                    >
                      <Column sm={4} md={8} lg={16}>
                        {sectionResult('fees')}
                        {applicationsErrorMessage ||
                        (!editContextLoaded && !editContextRefreshing) ? (
                          <Tile>
                            <DetailCardTitle icon={Currency}>Fees</DetailCardTitle>
                            {applicationsErrorMessage ? (
                              <EmptyState
                                title="Fee eligibility unavailable"
                                description="Associated applications could not be loaded, so fee eligibility cannot be determined."
                                headingLevel={3}
                              />
                            ) : (
                              <EmptyState
                                title="Fee rate unavailable"
                                description="Fee rate settings could not be loaded."
                                headingLevel={3}
                              />
                            )}
                          </Tile>
                        ) : editingSection === 'fees' && editForm ? (
                          <Tile>
                            <DetailCardTitle icon={Currency}>Fees</DetailCardTitle>
                            <RequiredFieldsLegend className="application-detail-required" />
                            <RecordFieldGrid editing>
                              <RecordFieldRow>
                                <RecordFieldCell>
                                  <RadioButtonGroup
                                    legendText={requiredLabel('Override fee rate?')}
                                    required
                                    name="exemptionFeeRateOverride"
                                    valueSelected={editForm.enableRateOverride ? 'yes' : 'no'}
                                    orientation="horizontal"
                                    disabled={saving}
                                    onChange={(value) => {
                                      const enabled = String(value) === 'yes'
                                      setEditForm((current) =>
                                        current
                                          ? {
                                              ...current,
                                              enableRateOverride: enabled,
                                              feeRate: enabled ? current.feeRate : '',
                                            }
                                          : current,
                                      )
                                    }}
                                  >
                                    <RadioButton
                                      id="exemptionFeeRateOverride-no"
                                      labelText="No"
                                      value="no"
                                    />
                                    <RadioButton
                                      id="exemptionFeeRateOverride-yes"
                                      labelText="Yes"
                                      value="yes"
                                    />
                                  </RadioButtonGroup>
                                </RecordFieldCell>
                              </RecordFieldRow>
                              <RecordFieldRow>
                                {editForm.enableRateOverride && (
                                  <RecordFieldCell>
                                    <TextInput
                                      id="exemptionFeeRate"
                                      labelText={requiredLabel('Fee rate ($/m³)')}
                                      aria-required="true"
                                      value={editForm.feeRate}
                                      invalid={Boolean(feeRateValidationMessage)}
                                      invalidText={feeRateValidationMessage}
                                      disabled={saving}
                                      onChange={(event) =>
                                        setEditForm((current) =>
                                          current
                                            ? { ...current, feeRate: event.target.value }
                                            : current,
                                        )
                                      }
                                    />
                                  </RecordFieldCell>
                                )}
                              </RecordFieldRow>
                            </RecordFieldGrid>
                            <div className="legacy-search-actions">
                              <Button
                                kind="tertiary"
                                size="md"
                                disabled={saving}
                                onClick={sections.cancelEditing}
                              >
                                Cancel
                              </Button>
                              <Button
                                kind="primary"
                                size="md"
                                disabled={saving}
                                renderIcon={saving ? PendingIcon : undefined}
                                onClick={() => void onSaveExemption()}
                              >
                                {saving ? 'Saving…' : 'Save changes'}
                              </Button>
                            </div>
                          </Tile>
                        ) : (
                          <Tile>
                            <div className="detail-section-card__header">
                              <DetailCardTitle icon={Currency}>Fees</DetailCardTitle>
                              {canEditFeeOverride && !editing && (
                                <Button
                                  ref={sections.editButtonRef('fees')}
                                  kind="tertiary"
                                  size="md"
                                  renderIcon={Edit}
                                  onClick={() => startEditingSection('fees')}
                                >
                                  Edit fee override
                                </Button>
                              )}
                            </div>
                            <RecordFieldGrid>
                              <RecordFieldRow>
                                <RecordField
                                  label="Override fee rate?"
                                  value={editContext.rateOverrideEnabled ? 'Yes' : 'No'}
                                />
                              </RecordFieldRow>
                              <RecordFieldRow hidden={!editContext.rateOverrideEnabled}>
                                <RecordField
                                  label="Fee rate ($/m³)"
                                  value={editContext.fixedFeeRate}
                                />
                              </RecordFieldRow>
                            </RecordFieldGrid>
                          </Tile>
                        )}
                      </Column>
                    </Grid>
                  </TabPanel>
                )}
                <TabPanel
                  key="documents"
                  className={`application-detail-tab-panel detail-documents-tab-panel${
                    !documentsErrorMessage && documentRows.length === 0
                      ? ' application-detail-tab-panel--empty'
                      : ''
                  }`}
                >
                  <Grid fullWidth className="application-detail-tab-grid">
                    <Column sm={4} md={8} lg={16}>
                      {/* Figma shows the documents table on the page, with no card or title. */}
                      <RecordDocumentsSection
                        id="exemption-documents"
                        recordType="exemption"
                        rows={documentRows}
                        errorMessage={documentsErrorMessage}
                        result={documentActionResult}
                        onDismissResult={clearActionResult}
                        upload={{
                          enabled: canUploadExemptionDocuments,
                          open: isAddingDocuments,
                          resetKey: documentUploadResetKey,
                          targetNumber: detail.exemptionNumber,
                          inputId: 'exemptionDocumentUpload',
                          contentSelector: '.provincial-exemption-detail',
                          busy: documentUploadBusy,
                          onOpen: () => setIsAddingDocuments(true),
                          onClose: onCancelDocumentEditing,
                          onDirtyChange: setDocumentUploadDirty,
                          onBusyChange: setDocumentUploadBusy,
                          onUploadComplete: refreshExemptionDocuments,
                          onSaved: (savedCount) =>
                            setActionResult({
                              ...documentsSavedResult(savedCount),
                              source: 'documents',
                            }),
                        }}
                        onOpen={(row, preview) => void onOpenDocument(row, preview)}
                        canDelete={canDeleteExemptionDocuments}
                        removingId={isRemovingDocumentId}
                        onDeleteStart={clearActionResult}
                        onDelete={onRemoveDocument}
                      />
                    </Column>
                  </Grid>
                </TabPanel>
              </ContiguousTabPanels>
            </Tabs>
          </Column>
        </>
      )}
      {applicationPendingRemoval && (
        <ConfirmationModal
          open
          danger
          title="Are you sure you want to remove this application?"
          description={
            <>
              <strong>Application {applicationPendingRemoval}</strong> will be removed from this
              exemption.
            </>
          }
          confirmLabel="Remove"
          pendingLabel="Removing…"
          errorTitle="Failed to remove application"
          onClose={() => setApplicationPendingRemoval(null)}
          onConfirm={() => onRemoveApplication(applicationPendingRemoval)}
        />
      )}
      {cancelExemptionConfirmationOpen && (
        <ConfirmationModal
          open
          danger
          className="lexis-confirmation-modal--form"
          title={`Cancel exemption ${currentDetail?.exemptionNumber ?? exemptionNumber ?? ''}?`}
          description="Make sure Cancelled is the status you want."
          cancelLabel="Keep exemption"
          confirmLabel="Cancel exemption"
          pendingLabel="Saving…"
          onClose={() => {
            setCancelExemptionConfirmationOpen(false)
            // Dismissing without confirming puts Status back to the saved status.
            if (!cancelExemptionConfirmedRef.current && currentDetail) {
              setEditForm((current) =>
                current
                  ? { ...current, exemptionStatusCode: currentDetail.exemptionStatusCode ?? '' }
                  : current,
              )
            }
          }}
          onConfirm={async () => {
            cancelExemptionConfirmedRef.current = true
            await onSaveExemption(true)
          }}
        />
      )}
      {approvalConfirmationOpen &&
        approvalConfirmationTarget === currentDetail?.exemptionNumber && (
          <ExemptionApprovalModal
            exemptionNumbers={[currentDetail.exemptionNumber]}
            onApprove={onApproveExemption}
            onComplete={(report) => {
              if (approvalTargetRef.current === currentDetail.exemptionNumber) {
                // One exemption always produces one result.
                const result = exemptionApprovalResults(report)[0]
                setActionResult(result ? { ...result, source: 'approval' } : null)
              }
            }}
            onClose={() => closeApprovalConfirmation(currentDetail.exemptionNumber)}
            onBusyChange={setApprovalDialogBusy}
          />
        )}
      {showPermitCreationConfirmation && currentDetail && (
        <Modal
          ref={permitCreationModalRef}
          open
          passiveModal
          size="sm"
          modalHeading="Apply for new permit"
          className="permit-creation-confirmation-modal"
          aria-describedby="permit-creation-confirmation-description"
          onRequestClose={closePermitCreationConfirmation}
        >
          <div
            id="permit-creation-confirmation-description"
            className="permit-creation-confirmation-modal__description"
          >
            {currentDetail.blanketOic ? (
              <>
                <p>
                  You're about to start a new permit for{' '}
                  <strong>Blanket OIC Exemption {currentDetail.exemptionNumber}.</strong>
                </p>
                <p>The permit is created when you save it, and cannot be deleted afterwards.</p>
              </>
            ) : (
              <>
                <p>
                  A new permit will be created for{' '}
                  <strong>Exemption {currentDetail.exemptionNumber}.</strong>
                </p>
                <p>Once created, a permit cannot be deleted.</p>
              </>
            )}
          </div>
          {(currentDetail.exemptionTypeCode ?? '').trim().toUpperCase() === 'O' && (
            <p>Eligible application scales from this exemption will be added automatically.</p>
          )}
          {actionErrorMessage && (
            <AppNotification
              kind="error"
              title="Action failed"
              subtitle={actionErrorMessage}
              onCloseButtonClick={() => setActionResult(null)}
            />
          )}
          <div className="permit-creation-confirmation-modal__actions">
            <Button
              kind="tertiary"
              size="md"
              disabled={creatingPermit}
              onClick={closePermitCreationConfirmation}
            >
              Cancel
            </Button>
            <Button
              kind="primary"
              size="md"
              disabled={creatingPermit}
              renderIcon={creatingPermit ? PendingIcon : undefined}
              onClick={() => {
                if (currentDetail.blanketOic) {
                  setPermitCreationConfirmationOpen(false)
                  setPermitCreationDestination(
                    `/provincial/exemption/${encodeURIComponent(currentDetail.exemptionNumber)}/permit/new`,
                  )
                } else {
                  void onCreatePermitFromExemption()
                }
              }}
            >
              {creatingPermit
                ? 'Creating…'
                : currentDetail.blanketOic
                  ? 'Continue'
                  : 'Create permit'}
            </Button>
          </div>
        </Modal>
      )}
      {sections.discardModal}
      {applicationDraftDiscardModal}
      {permitCreationDiscardModal}
      <UnsavedChangesGuard
        isDirty={isExemptionDirty}
        isBusy={isExemptionBusy}
        onDiscard={onDiscardExemptionChanges}
        subject="this exemption"
      />
    </Grid>
  )
}

export default ProvincialExemptionDetailsPage
