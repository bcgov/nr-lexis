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
  Box,
  Certificate,
  Currency,
  DocumentAttachment,
  EarthFilled,
  Edit,
  Enterprise,
  Receipt,
  Save,
  TrashCan,
} from '@carbon/icons-react'
import { Cardboard, Invoice } from '@carbon/pictograms-react'
import {
  Button,
  Checkbox,
  Column,
  Grid,
  InlineLoading,
  InlineNotification,
  Loading,
  RadioButton,
  RadioButtonGroup,
  Select,
  SelectItem,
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
  Tag,
  TextArea,
  TextInput,
  Tile,
} from '@carbon/react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { useAuth } from '@/context/auth/useAuth'
import { allowedRegions, withinRegions } from '@/context/auth/region-utils'
import { useAllowedRegionOptions } from '@/context/auth/useAllowedRegionOptions'
import { hasProvincialSubmitterRole, hasRole, isPureReadOnlyRole } from '@/context/auth/role-utils'
import { AppNotification } from '@/components/AppNotification'
import ConfirmationModal from '@/components/ConfirmationModal'
import ContentLoadingOverlay from '@/components/ContentLoadingOverlay'
import DetailBreadcrumb from '@/components/DetailBreadcrumb'
import DetailCardTitle from '@/components/DetailCardTitle'
import DetailLoadError from '@/components/DetailLoadError'
import DetailSidePanel from '@/components/DetailSidePanel'
import DisabledButtonTooltip from '@/components/DisabledButtonTooltip'
import EmptyState from '@/components/EmptyState'
import ForestClientComboBox from '@/components/ForestClientComboBox'
import IsoDatePicker from '@/components/IsoDatePicker'
import PageHeader from '@/components/PageHeader'
import RecordHeaderSubtitle from '@/components/RecordHeaderSubtitle'
import PendingIcon from '@/components/PendingIcon'
import PermitCountrySelect from '@/components/PermitCountrySelect'
import StatusTag from '@/components/StatusTag'
import TableFrame from '@/components/TableFrame'
import EmptyValue from '@/components/EmptyValue'
import { useDiscardPrompt } from '@/components/DiscardChangesModal'
import UnsavedChangesGuard, { formValuesEqual } from '@/components/UnsavedChangesGuard'
import { ActionResultNotification } from '../../components/ActionResultNotification'
import RecordDocumentsSection, {
  DOCUMENT_DELETED_RESULT,
  documentsSavedResult,
} from '@/components/documents/RecordDocumentsSection'
import { useDocumentOpener } from '@/components/documents/useDocumentOpener'
import SearchableSelect from '../../components/SearchableSelect'
import type { ProvincialPermitDetail } from '@/interfaces/LexisDetails'
import { DetailFieldTile } from '../shared/DetailSections'
import {
  RecordField,
  RecordFieldCell,
  RecordFieldGrid,
  RecordFieldRow,
} from '@/pages/shared/RecordFieldGrid'
import { ClientDetailsRows } from '../shared/ClientDetailsRows'
import PermitPackageSelector from './PermitPackageSelector'
import { displayValue } from '@/pages/shared/detail-page-utils'
import { displayTableValue, displayValueText } from '@/utils/text'
import { displayVolume, formatVolume, formatVolumeInput } from '@/utils/volume'
import {
  locationPath,
  readDetailReturnTo,
  withDetailReturnTo,
} from '@/pages/shared/detail-navigation'
import {
  atMostOneDecimalFieldError,
  firstValidationError,
  formatRoundedNumericFieldValue,
  greaterThanFieldError,
  integerFieldError,
  isoDateFieldError,
  lessThanOrEqualFieldError,
  maxLengthFieldError,
  maxNumericValueFieldError,
  numericFieldError,
  parseNonNegativeDecimalFieldValue,
  positiveNumericFieldError,
  requiredFieldError,
  requiredMaxLengthFieldError,
  requiredNumericFieldError,
  type FieldErrors,
} from '@/pages/shared/create-form-utils'
import BlanketOicPackageCodeFields, {
  type BlanketOicPackageOptionsStatus,
} from './BlanketOicPackageCodeFields'
import { blanketOicProductTypeLabel } from './blanket-oic-package-options'
import { withShippingDefaults } from './shipping-defaults'
import BlanketOicScaleCodeFields, {
  type BlanketOicScaleOptionsStatus,
} from './BlanketOicScaleCodeFields'
import { resolveBlanketOicRegionContext } from '../ProvincialBlanketOicPermitCreate/region-context'
import { useEditSections } from '@/pages/shared/useEditSections'
import { useLatestRequestGuard } from '@/pages/shared/useLatestRequestGuard'
import { useReloadPreservedTab } from '@/pages/shared/useReloadPreservedTab'
import {
  CLIENT_LOOKUP_UNAVAILABLE_MESSAGE,
  clientDisplayName,
  clientLocationLabel,
  clientLookupNumbersMatch,
  isSelectableClientLocation,
  resolveClientLocationCode,
} from '@/pages/shared/application-form-utils'
import {
  focusFirstEditableFieldAfterPanelChange,
  focusFirstInvalidField,
  focusFirstInvalidFieldAfterRender,
} from '@/utils/focus'
import { requiredLabel } from '@/utils/required-label'
import {
  fetchProvincialPermitDetail,
  fetchProvincialPermitExemptionContext,
} from '@/service/lexis-detail-service'
import {
  fetchApplicationClientData,
  fetchApplicationClientLocations,
  type ApplicationClientData,
  type ApplicationClientLocation,
} from '@/service/application-client-lookup-service'
import { fetchExemptionRegionContext } from '@/service/provincial-exemption-detail-service'
import {
  fetchPermitFeeOverrideContext,
  fetchPermitApprovalEmailDefault,
  fetchPermitDocuments,
  fetchPermitReviewRequestEmailDefaults,
  openPermitDocument,
  releasePermitEditLock,
  removePermitApplicationDocument,
  removePermitDocument,
  removePermitInvoiceDocument,
  sendPermitApprovalEmail,
  sendPermitReviewRequestEmail,
  updatePermitDetail,
  updatePermitShipping,
  type PermitDocumentRow,
  type PermitDetailMutationRequest,
  type PermitDetailMutationResult,
  type PermitFeeOverrideContext,
} from '@/service/provincial-permit-documents-invoices-service'
import {
  EMPTY_PROVINCIAL_PERMIT_DETAIL_TABS,
  addApplicationsToPermit,
  addBlanketOicPackage,
  addBlanketOicScale,
  deleteBlanketOicPackage,
  deleteBlanketOicScale,
  fetchBlanketOicPackageEditContext,
  fetchAvailablePermitApplications,
  fetchProvincialPermitGbmsEvents,
  fetchProvincialPermitDetailCoreTabs,
  fetchProvincialPermitFees,
  removeApplicationFromPermit,
  updateBlanketOicPackage,
  updatePermitApplications,
  updatePermitScaleAttachment,
  updatePermitScaleSelection,
  type BlanketOicPackageMutationRequest,
  type PermitAvailableApplicationItem,
  type ProvincialPermitDetailTabsData,
  type ProvincialPermitDetailTabsRequest,
  type ProvincialPermitItemRow,
} from '@/service/provincial-permit-detail-tabs-service'
import { ReportRequestError, runReport } from '@/service/report-service'
import {
  fetchProvincialPermitOptions,
  SEARCH_OPTIONS_UNAVAILABLE_MESSAGE,
  type SearchOption,
} from '@/service/search-options-service'
import {
  fetchShippingReferenceOptions,
  formatShippingReferenceOption,
  shippingReferenceLabel,
  type ShippingReferenceOptions,
} from '@/service/shipping-reference-service'
import { withoutActionError, type ActionResult } from '@/utils/action-result'
import { formatBusinessIsoDate } from '@/utils/date'
import { fieldErrorText, fieldErrorTexts } from '@/utils/field-error'
import { isRecordBusyError, RECORD_BUSY_MESSAGE, saveFailureMessage } from '@/utils/http-error'
import {
  defaultPermitExpiryDate,
  formatPermitNumber,
  formatPermitStatus,
  permitExpiryDateAfterIssueDateChange,
} from '@/utils/permit'
import { formatPackageNumberLabel, isValidEmail, normalizeTrimmedText } from '@/utils/text'

import './ProvincialPermitDetails.scss'
import RequiredFieldsLegend from '@/components/RequiredFieldsLegend'

const formatAmount = (value: number): string => {
  return value.toLocaleString(undefined, {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })
}

/** A scale row's Delete button name: the visible word, then the scale it acts on. */
const scaleDeleteLabel = (
  verb: string,
  { timberMark, species, grade }: Pick<ProvincialPermitItemRow, 'timberMark' | 'species' | 'grade'>,
) =>
  `${verb} scale ${[timberMark, species, grade.trim() ? `grade ${grade}` : '']
    .map((part) => part.trim())
    .filter(Boolean)
    .join(', ')}`

/** A GBMS invoice amount as dollars, as the fee rows show them; blank shows "—". */
const gbmsInvoiceAmountLabel = (amount: string) => {
  const text = amount.trim()
  const parsed = Number(text)
  return text && Number.isFinite(parsed) ? `$${formatAmount(parsed)}` : displayTableValue(text)
}

/**
 * Where a result shows: Documents results in the Documents tab, package results at the top of the
 * Scale tab, scale results in the package's Summary of scale, and a section's save above that
 * section's card. An application added to or removed from a permit other than a
 * Ministerial permit shows in its Associated applications card; a Ministerial permit's
 * applications save with its Permit details. Every other result stays at page level, where an
 * email action's result also takes focus.
 */
type PermitActionResultSource =
  | 'documents'
  | 'scale'
  | 'scale-summary'
  | 'permit'
  | 'applications'
  | 'applicant'
  | 'shipping'
  | 'fees'
  | 'email'
type PermitActionResult = ActionResult & {
  source?: PermitActionResultSource
  /** Moves focus to the notice, for a save that removes the control focus would return to. */
  focusOnReveal?: boolean
  /** The save that completed the permit; its notice says whether the client was emailed. */
  completion?: boolean
}

const COMPLETION_EMAIL_NOT_SENT = 'The confirmation email was not sent to the client.'
const SECTION_SAVE_RESULT_SOURCES = new Set<PermitActionResultSource>([
  'permit',
  'applications',
  'applicant',
  'shipping',
  'fees',
  'scale-summary',
])

/** A package change, or a package change whose refresh failed, with what to do next. */
const packageActionResult = (title: string, followUp = ''): PermitActionResult => ({
  kind: followUp ? 'warning' : 'success',
  title,
  message: followUp,
  source: 'scale',
})

/** Names a scale row in its delete confirmation. */
const scaleDeletionLabel = (row: ProvincialPermitItemRow): string =>
  [
    `Timber mark ${displayValueText(row.timberMark)}`,
    displayValueText(row.species),
    `Grade ${displayValueText(row.grade)}`,
    `${formatVolume(row.volume)} m³`,
  ].join(' · ')

/** A scale change, or a scale change whose refresh failed, with what to do next. */
const scaleActionResult = (title: string, followUp = ''): PermitActionResult => ({
  kind: followUp ? 'warning' : 'success',
  title,
  message: followUp,
  source: 'scale-summary',
})

const isInvoiceDocumentRow = (row: PermitDocumentRow): boolean => {
  if (row.source?.trim().toLowerCase() === 'invoice') {
    return true
  }
  const normalizedTypeCode = row.typeCode.trim().toUpperCase()
  if (normalizedTypeCode === 'INV' || normalizedTypeCode === 'V') {
    return true
  }

  return row.type.trim().toUpperCase().includes('INVOICE')
}

const isApplicationDocumentRow = (row: PermitDocumentRow): boolean => {
  if (row.source?.trim().toLowerCase() === 'application') {
    return true
  }
  return row.typeCode.trim().toUpperCase() === 'INS'
}

type BlanketOicScaleForm = {
  packageNumber: string
  timberMark: string
  speciesCode: string
  gradeCode: string
  scalePieces: string
  scaleVolume: string
}

type BlanketOicPackageForm = {
  packageNumber: string
  volume: string
  averageLength: string
  averageDiameter: string
  status: string
  comments: string
  reprocessed: string
  ageClass: string
  productType: string
  endUseCode: string
  speciesCodes: string
}

type BlanketOicPackageField = keyof BlanketOicPackageForm
type BlanketOicPackageFieldErrors = Partial<Record<BlanketOicPackageField, string>>

type BlanketOicScaleField = keyof BlanketOicScaleForm
type BlanketOicScaleFieldErrors = Partial<Record<BlanketOicScaleField, string>>

type PermitFeeOverrideForm = PermitFeeOverrideContext
type PermitFeeOverrideField = 'overrideFee' | 'overrideComment'
type PermitFeeOverrideFieldErrors = Partial<Record<PermitFeeOverrideField, string>>

/**
 * Package failures stay in the package editor, so a package save only retires a stale page
 * success and leaves an unrelated page failure visible until a new page result replaces it.
 */
const keepActionError = (current: ActionResult | null): ActionResult | null =>
  current?.kind === 'error' ? current : null

const MAX_OIC_REQUEST_PIECES = 9_999_999_999
const MAX_OIC_REQUEST_VOLUME_LENGTH = 9
const MAX_PERMIT_OVERRIDE_FEE = 9_999_999.99
const MAX_PERMIT_OVERRIDE_COMMENT_LENGTH = 254
const MAX_PERMIT_REMARKS_LENGTH = 250
const PACKAGE_COMMENTS_MAX_LENGTH = 180
const ASCII_PATTERN = /^[\u0000-\u007f]*$/
// Text equal to the stored value skips the character check, so stored text saves unchanged.
const isStorableText = (value: string, storedValue: string | null | undefined): boolean =>
  ASCII_PATTERN.test(value.trim()) || value.trim() === (storedValue ?? '').trim()
// Legacy allows an approver to move a permit to EXP; once expired, the record is read-only.
const EDITABLE_PERMIT_STATUS_CODES = new Set(['ACT', 'COM', 'CAN', 'EXP'])
const SERVER_ASSIGNED_PAYMENT_PENDING_STATUS = 'PPD'
const REVIEW_REQUEST_SENT_RESULT: PermitActionResult = {
  kind: 'success',
  title: 'Review request sent',
  message: 'The regional office has been notified.',
}
const REVIEW_REQUEST_FAILED_RESULT: PermitActionResult = {
  kind: 'error',
  title: 'Review request not sent',
  message: "The email couldn't be sent. Try again, or contact your regional export office.",
}

// Volumes are stored with two decimals, so whole hundredths compare exactly. A Blanket OIC permit
// counts every package; a Ministerial or OIC permit only the packages it carries scale from.
const permitScaleFillsPackages = (
  tabs: ProvincialPermitDetailTabsData,
  blanketOic: boolean,
): boolean => {
  const scaleHundredthsByPackage = new Map<string, number>()
  for (const item of tabs.items) {
    if (!blanketOic && !item.includedInPermit) continue
    scaleHundredthsByPackage.set(
      item.packageNumber,
      (scaleHundredthsByPackage.get(item.packageNumber) ?? 0) + Math.round(item.volume * 100),
    )
  }
  const packages = blanketOic
    ? tabs.packages
    : tabs.packages.filter((row) => scaleHundredthsByPackage.has(row.packageNumber))
  return (
    packages.length > 0 &&
    packages.every(
      (row) =>
        scaleHundredthsByPackage.get(row.packageNumber) ===
        Math.round(Number(row.packageVolume) * 100),
    )
  )
}

/**
 * Whether permit details stay editable in a status: expired and cancelled permits are read-only,
 * and Completed permits are read-only for Provincial Submitters.
 */
const permitDetailsEditableInStatus = (
  statusCode: string | null | undefined,
  provincialSubmitter: boolean,
): boolean => {
  const status = statusCode?.trim().toUpperCase()
  return status !== 'EXP' && status !== 'CAN' && !(status === 'COM' && provincialSubmitter)
}

const SHIPPING_PERMIT_FIELDS = new Set<PermitDetailFormField>([
  'destinationCompanyName',
  'destinationCountry',
  'transportType',
  'transportName',
  'estimatedShippingDate',
  'portOfExport',
  'otherPortOfExport',
])
const PERMIT_CLIENT_FIELDS = new Set<PermitDetailFormField>([
  'ownerClientNumber',
  'ownerClientLocation',
  'agentClientNumber',
  'agentClientLocation',
])
const PERMIT_DETAIL_TABS = [
  { id: 'permit', label: 'Permit', icon: Certificate },
  { id: 'owner', label: 'Applicant', icon: Enterprise },
  { id: 'shipping', label: 'Shipping', icon: EarthFilled },
  { id: 'items', label: 'Package and scale', icon: Box },
  { id: 'documents', label: 'Documents', icon: DocumentAttachment },
  { id: 'fees', label: 'Fees', icon: Currency },
  { id: 'gbms', label: 'GBMS', icon: Receipt },
] as const

type PermitDetailTabId = (typeof PERMIT_DETAIL_TABS)[number]['id']
type DeferredPermitTabId = Extract<PermitDetailTabId, 'fees' | 'documents'>
const PERMIT_DETAIL_TAB_IDS: readonly PermitDetailTabId[] = PERMIT_DETAIL_TABS.map(({ id }) => id)

// One section edits at a time. A new Ministerial permit opens with its permit, applicant and
// shipping details in edit mode together, like a create page.
type PermitEditSection =
  | 'permit'
  | 'applicant'
  | 'shipping'
  | 'feeOverride'
  | 'scaleSelection'
  | 'newPermit'

// The tabs a section's edit mode spans. Switching to another tab leaves edit mode.
const PERMIT_EDIT_SECTION_TABS: Record<PermitEditSection, readonly PermitDetailTabId[]> = {
  // The Fees tab holds the permit's receipt number.
  permit: ['permit', 'fees'],
  applicant: ['owner'],
  shipping: ['shipping'],
  feeOverride: ['fees'],
  scaleSelection: ['items'],
  newPermit: PERMIT_DETAIL_TAB_IDS,
}

const ContiguousTabPanels = ({
  children,
  order,
}: {
  children: ReactNode
  order: readonly PermitDetailTabId[]
}) => {
  const panels = (Array.isArray(children) ? children.flat() : [children]).filter(isValidElement)
  const panelsByTab = new Map(
    panels.filter((panel) => panel.key !== null).map((panel) => [String(panel.key), panel]),
  )
  return <TabPanels>{order.map((tab) => panelsByTab.get(tab))}</TabPanels>
}

const EMPTY_DEFERRED_PERMIT_TAB_STATE: Record<DeferredPermitTabId, boolean> = {
  fees: false,
  documents: false,
}

const EMPTY_BLANKET_OIC_SCALE_FORM: BlanketOicScaleForm = {
  packageNumber: '',
  timberMark: '',
  speciesCode: '',
  gradeCode: '',
  scalePieces: '',
  // A new scale's volume starts at 0.0.
  scaleVolume: '0.0',
}

// INTENTIONAL_LEGACY_DIVERGENCE(BOIC_PACKAGE_STATUS_DEFAULTS): hidden fields default only on create; edits preserve saved values.
const EMPTY_BLANKET_OIC_PACKAGE_FORM: BlanketOicPackageForm = {
  packageNumber: '',
  volume: '0.0',
  averageLength: '0.0',
  averageDiameter: '0.0',
  status: 'ACT',
  comments: '',
  reprocessed: 'N',
  ageClass: 'O',
  productType: 'H',
  endUseCode: '',
  speciesCodes: '',
}

const parseBlanketOicSpeciesCodes = (value: string): string[] =>
  Array.from(
    new Set(
      value
        .split(/[,\s]+/)
        .map((code) => code.trim().toUpperCase())
        .filter(Boolean),
    ),
  )

// Read ".1" and "0,1" as 0.1.
const normalizeDecimalInput = (value: string): string =>
  value.trim().replace(',', '.').replace(/^\./, '0.')

const normalizeBlanketOicPackageMeasurements = (
  form: BlanketOicPackageForm,
): BlanketOicPackageForm => ({
  ...form,
  volume: normalizeDecimalInput(form.volume),
  averageLength: normalizeDecimalInput(form.averageLength),
  averageDiameter: normalizeDecimalInput(form.averageDiameter),
})

// Server errors that belong to a field show on that field.
const blanketOicPackageServerFieldErrors = (message: string): BlanketOicPackageFieldErrors => {
  const error = fieldErrorText(message)
  if (/^Package .+ already exists\.$/.test(message)) return { packageNumber: error }
  if (message.startsWith('The total package volume must not exceed')) return { volume: error }
  return {}
}

// Greater than 0 and no more than the permit request volume. The server checks the total of all
// the permit's packages.
const blanketOicPackageVolumeError = (
  value: string,
  maxVolume: number | null,
): string | undefined => {
  const outOfRange = firstValidationError(
    () => requiredNumericFieldError(value, 'Package volume'),
    () => greaterThanFieldError(value, 'Package volume', 0),
    () =>
      maxVolume === null ? null : lessThanOrEqualFieldError(value, 'Package volume', maxVolume),
  )
  if (outOfRange) {
    return maxVolume === null
      ? 'Enter a volume greater than 0.'
      : `Enter a volume greater than 0 and no more than ${maxVolume.toFixed(1)}.`
  }
  return atMostOneDecimalFieldError(value, 'Package volume') ?? undefined
}

const validateBlanketOicPackage = (
  form: BlanketOicPackageForm,
  maxVolume: number | null,
): BlanketOicPackageFieldErrors => {
  const speciesCodes = parseBlanketOicSpeciesCodes(form.speciesCodes)
  const outOfRange = (value: string, label: string, max: number) =>
    !!firstValidationError(
      () => requiredNumericFieldError(value, label),
      () => greaterThanFieldError(value, label, 0),
      () => lessThanOrEqualFieldError(value, label, max),
    )

  return fieldErrorTexts({
    packageNumber: form.packageNumber.trim() ? undefined : 'Enter a package number.',
    volume: blanketOicPackageVolumeError(form.volume, maxVolume),
    averageLength: outOfRange(form.averageLength, 'Average length', 99)
      ? 'Enter a length greater than 0 and no more than 99.'
      : undefined,
    averageDiameter: outOfRange(form.averageDiameter, 'Average top diameter', 99.99)
      ? 'Enter a diameter greater than 0 and no more than 99.99.'
      : undefined,
    ageClass: form.ageClass.trim() ? undefined : 'Select an age class.',
    productType: requiredFieldError(form.productType, 'Product type') ?? undefined,
    // End use only becomes available, and required, once species are chosen.
    endUseCode:
      speciesCodes.length > 0 && !form.endUseCode.trim() ? 'Select an end use.' : undefined,
    speciesCodes: speciesCodes.length > 0 ? undefined : 'Select at least one species.',
    comments: firstValidationError(
      () =>
        ASCII_PATTERN.test(form.comments)
          ? null
          : 'Package comments contain unsupported characters. Use unaccented letters, numbers, spaces, or standard punctuation.',
      () =>
        form.comments.length <= PACKAGE_COMMENTS_MAX_LENGTH
          ? null
          : `Package comments must be ${PACKAGE_COMMENTS_MAX_LENGTH} characters or fewer.`,
    ),
  })
}

const volumeNumber = (value: string | undefined): number | null => {
  const text = value?.replaceAll(',', '').trim() ?? ''
  const parsed = Number(text)
  return text && Number.isFinite(parsed) ? parsed : null
}

const blanketOicScaleVolumeLimitText = (remainingVolume: number): string =>
  `Must be less than or equal to remaining package volume (${formatVolume(remainingVolume)} m³)`

const validateBlanketOicScale = (
  form: BlanketOicScaleForm,
  remainingVolume: number | null,
): BlanketOicScaleFieldErrors => {
  const pieces = form.scalePieces.trim()
  const volume = parseNonNegativeDecimalFieldValue(form.scaleVolume)
  return fieldErrorTexts({
    timberMark: form.timberMark.trim() ? undefined : 'Enter a timber mark.',
    scalePieces: /^\d+$/.test(pieces) ? undefined : 'Enter a whole number of pieces.',
    speciesCode: form.speciesCode.trim() ? undefined : 'Select a species.',
    // Grade only becomes available, and required, once a species is chosen.
    gradeCode: form.speciesCode.trim() && !form.gradeCode.trim() ? 'Select a grade.' : undefined,
    scaleVolume:
      volume === null || volume <= 0
        ? 'Enter a volume greater than 0.'
        : remainingVolume !== null && volume > remainingVolume
          ? `${blanketOicScaleVolumeLimitText(remainingVolume)}.`
          : undefined,
  })
}

const BLANKET_OIC_SCALE_SERVER_FIELD_ERRORS: Array<[RegExp, BlanketOicScaleField]> = [
  [/^A valid timber mark is required\.$/, 'timberMark'],
  [/^Timber mark .+ is not valid for exemption .+\.$/, 'timberMark'],
  [/^A valid species code is required\.$/, 'speciesCode'],
  [/^Species code .+ does not exist\.$/, 'speciesCode'],
  [/^A valid grade code is required\.$/, 'gradeCode'],
  [/^Grade code .+ does not exist\.$/, 'gradeCode'],
  [/^A valid pieces count is required\.$/, 'scalePieces'],
  [/^The scale pieces must be less than .+\.$/, 'scalePieces'],
  [/^The total scale pieces exceed the permit request pieces\.$/, 'scalePieces'],
  [/^A valid scale volume is required\.$/, 'scaleVolume'],
  [/^The scale volume must be less than .+\.$/, 'scaleVolume'],
  [/^The total scale volume exceeds the (package|permit request) volume\.$/, 'scaleVolume'],
]

// Server errors that belong to a field show on that field; the rest stay for the panel.
const blanketOicScaleServerErrors = (
  messages: string[],
): { fieldErrors: BlanketOicScaleFieldErrors; otherMessages: string[] } => {
  const fieldErrors: BlanketOicScaleFieldErrors = {}
  const otherMessages: string[] = []
  for (const message of messages) {
    const field = BLANKET_OIC_SCALE_SERVER_FIELD_ERRORS.find(([pattern]) =>
      pattern.test(message),
    )?.[1]
    if (!field) otherMessages.push(message)
    else fieldErrors[field] ??= fieldErrorText(message)
  }
  return { fieldErrors, otherMessages }
}

// Focus the first invalid field, or the panel notification when the error has no field.
const focusFirstPanelError = (panelSelector: string, notificationSelector: string) =>
  requestAnimationFrame(() => {
    const panel = document.querySelector(panelSelector)
    // Carbon marks invalid dropdowns on their list box, so focus the control inside.
    const invalid = panel?.querySelector<HTMLElement>(
      '[aria-invalid="true"], [data-invalid="true"]',
    )
    const invalidControl = invalid?.matches('input, textarea, button')
      ? invalid
      : invalid?.querySelector<HTMLElement>('input, textarea, button')
    const target = invalidControl ?? panel?.querySelector<HTMLElement>(notificationSelector)
    target?.focus()
    target?.scrollIntoView({ block: 'nearest' })
  })

type PermitClientLookupContext = { permitNumber: string; counterpartyClientNumber: string }

// INTENTIONAL_LEGACY_DIVERGENCE(SUBMITTER_BOIC_PERMIT_CLIENTS): a client's lookups name the permit
// and the client in the other slot, which lets a Provincial Submitter look up the owner they act
// for, or the agent they name.
const permitClientLookupContext = (
  kind: PermitClientKind,
  permitNumber: string | number | null | undefined,
  ownerClientNumber: string | null | undefined,
  agentClientNumber: string | null | undefined,
): PermitClientLookupContext => ({
  permitNumber: String(permitNumber ?? '').trim(),
  counterpartyClientNumber: (
    (kind === 'owner' ? agentClientNumber : ownerClientNumber) ?? ''
  ).trim(),
})

/** Loads the saved owner's locations, and the saved agent's when there is one, for editing. */
const loadSavedPermitClientLocations = (
  detail: ProvincialPermitDetail,
  load: (
    kind: PermitClientKind,
    clientNumber: string,
    currentLocationCode: string,
    lookupContext: PermitClientLookupContext,
  ) => Promise<void>,
): void => {
  const lookupContext = (kind: PermitClientKind) =>
    permitClientLookupContext(
      kind,
      detail.permitNumber,
      detail.ownerClientNumber,
      detail.applicantClientNumber,
    )
  void load(
    'owner',
    detail.ownerClientNumber ?? '',
    detail.ownerClientLocationCode ?? '',
    lookupContext('owner'),
  )
  if (detail.applicantClientNumber?.trim()) {
    void load(
      'agent',
      detail.applicantClientNumber,
      detail.agentClientLocationCode ?? '',
      lookupContext('agent'),
    )
  }
}

const fetchPermitClientData = (
  clientNumber: string | null,
  clientLocationCode: string | null,
  permitNumber: string,
): Promise<ApplicationClientData | null> => {
  if (!clientNumber || !clientLocationCode) {
    return Promise.resolve(null)
  }

  return fetchApplicationClientData(clientNumber, clientLocationCode, { permitNumber })
}

type PermitClientTileProps = {
  title: string
  kind: PermitClientKind
  clientNumber: string | null
  locationCode: string | null
  locationName?: string
  clientData: ApplicationClientData | null
  isLoading: boolean
  errorMessage: string
  icon?: ReactNode
  headerAction?: ReactNode
  reviewedLayout?: boolean
}

type PermitClientKind = 'owner' | 'agent'

const permitClientFields = (kind: PermitClientKind) =>
  kind === 'owner'
    ? {
        clientNumber: 'ownerClientNumber' as const,
        location: 'ownerClientLocation' as const,
      }
    : {
        clientNumber: 'agentClientNumber' as const,
        location: 'agentClientLocation' as const,
      }

const permitClientLabels = (kind: PermitClientKind) =>
  kind === 'owner'
    ? { client: 'Client', location: 'Client location' }
    : { client: 'Agent client', location: 'Agent client location' }

const PermitClientTile = ({
  title,
  kind,
  clientNumber,
  locationCode,
  locationName = '',
  clientData,
  isLoading,
  errorMessage,
  icon,
  headerAction,
  reviewedLayout = false,
}: PermitClientTileProps) => {
  const labels = permitClientLabels(kind)
  const fields = (
    <RecordFieldGrid>
      <ClientDetailsRows
        client={{
          label: labels.client,
          value: isLoading ? 'Loading…' : clientDisplayName(clientData, clientNumber ?? ''),
        }}
        location={{
          label: labels.location,
          value: clientLocationLabel(
            locationCode ?? '',
            locationName,
            clientData?.locationName ?? '',
          ),
        }}
        clientData={clientData}
        isLoading={isLoading}
        showDetails={!!locationCode}
      />
    </RecordFieldGrid>
  )
  return (
    <>
      {reviewedLayout ? (
        <section className="permit-client-tile">
          <h3 className="permit-client-subheading">{title}</h3>
          {fields}
        </section>
      ) : (
        <DetailFieldTile title={title} icon={icon} headerAction={headerAction} fields={[]}>
          {fields}
        </DetailFieldTile>
      )}
      {errorMessage ? (
        <InlineNotification
          className="detail-context-notification"
          kind="warning"
          lowContrast
          hideCloseButton
          title="Client details unavailable"
          subtitle={errorMessage}
        />
      ) : null}
    </>
  )
}

type PermitDetailFormField =
  | 'permitNumber'
  | 'permitStatus'
  | 'permitSubmitDate'
  | 'permitIssueDate'
  | 'permitExpiryDate'
  | 'permitRequestDate'
  | 'exemptionNumber'
  | 'permitReceiptNo'
  | 'permitRemarks'
  | 'permitTotalVolume'
  | 'permitNumberOfPieces'
  | 'oicPermitTotalPieces'
  | 'oicPermitTotalVolume'
  | 'orgUnitNumber'
  | 'ownerClientNumber'
  | 'ownerClientLocation'
  | 'agentClientNumber'
  | 'agentClientLocation'
  | 'destinationCompanyName'
  | 'destinationCountry'
  | 'transportType'
  | 'transportName'
  | 'estimatedShippingDate'
  | 'portOfExport'
  | 'otherPortOfExport'

type PermitDetailForm = Record<PermitDetailFormField, string>

const permitFormSectionChanged = (
  form: PermitDetailForm,
  baseline: PermitDetailForm,
  shippingFields: boolean,
): boolean =>
  (Object.keys(form) as PermitDetailFormField[]).some(
    (field) =>
      SHIPPING_PERMIT_FIELDS.has(field) === shippingFields && form[field] !== baseline[field],
  )

const mergePermitFormSection = (
  current: PermitDetailForm | null,
  saved: PermitDetailForm,
  shippingFields: boolean,
): PermitDetailForm => {
  if (!current) return saved
  return (Object.keys(saved) as PermitDetailFormField[]).reduce(
    (merged, field) => ({
      ...merged,
      [field]: SHIPPING_PERMIT_FIELDS.has(field) === shippingFields ? saved[field] : current[field],
    }),
    { ...current },
  )
}

/**
 * Values read for an open section, except that a field the user has changed since the section
 * opened keeps the user's value.
 */
const keepFieldsChangedSince = <T extends object>(
  refreshed: T,
  current: T | null,
  opened: T | null,
  fields: readonly (keyof T)[],
): T => {
  if (!current || !opened) return refreshed
  const merged = { ...refreshed }
  for (const field of fields) {
    if (current[field] !== opened[field]) merged[field] = current[field]
  }
  return merged
}

const FEE_OVERRIDE_FORM_FIELDS = ['overrideEnabled', 'overrideFee', 'overrideComment'] as const

const detailValue = (value: string | number | null | undefined): string =>
  value === null || value === undefined ? '' : String(value)

const numericDetailValue = (value: number | null | undefined): string =>
  value === null || value === undefined ? '' : String(value)

// OIC_REQUEST_VOLUME is stored as text, so any plain decimal fits, including one without a
// leading digit.
const OIC_REQUEST_VOLUME_PATTERN = /^(?:\d+(?:\.\d+)?|\.\d+)$/

const oicRequestVolumeFormatError = (value: string): string | null =>
  !value.trim() || OIC_REQUEST_VOLUME_PATTERN.test(value.trim())
    ? null
    : 'Permit request volume must be numeric.'

const requiredExactLengthFieldError = (
  value: string,
  requiredLength: number,
  label: string,
): string | null => {
  const normalizedValue = value.trim()
  if (!normalizedValue) {
    return `${label} is required.`
  }
  return normalizedValue.length === requiredLength
    ? null
    : `${label} must be exactly ${requiredLength} ${requiredLength === 1 ? 'character' : 'characters'}.`
}

const optionalNumberValue = (value: string): number | null => {
  const normalizedValue = value.trim()
  if (!normalizedValue) {
    return null
  }

  const parsedValue = Number(normalizedValue)
  return Number.isFinite(parsedValue) ? parsedValue : null
}

const validatePermitFeeOverride = (
  form: PermitFeeOverrideForm,
  storedComment?: string,
): { fieldErrors: PermitFeeOverrideFieldErrors; roundedFee: string | null } => {
  const normalizedFee = form.overrideFee.trim()
  const normalizedComment = form.overrideComment.trim()
  const roundedFee = form.overrideEnabled ? formatRoundedNumericFieldValue(normalizedFee, 2) : null
  const roundedFeeError = (): string | null => {
    if (!form.overrideEnabled || roundedFee === null) return null

    const storedFeeValue = Number(roundedFee)
    if (storedFeeValue <= 0) return 'Override fee must round to at least 0.01.'
    return storedFeeValue <= MAX_PERMIT_OVERRIDE_FEE
      ? null
      : `Override fee must round to ${MAX_PERMIT_OVERRIDE_FEE} or less.`
  }
  const overrideFeeError = firstValidationError(
    () => (form.overrideEnabled ? requiredFieldError(normalizedFee, 'Override fee') : null),
    () => (form.overrideEnabled ? numericFieldError(normalizedFee, 'Override fee') : null),
    () => (form.overrideEnabled ? positiveNumericFieldError(normalizedFee) : null),
    roundedFeeError,
  )
  const overrideCommentError = firstValidationError(
    () =>
      form.overrideEnabled && !isStorableText(normalizedComment, storedComment)
        ? 'Override comment contains unsupported characters. Use unaccented letters, numbers, spaces, or standard punctuation.'
        : null,
    () =>
      form.overrideEnabled
        ? maxLengthFieldError(
            normalizedComment,
            MAX_PERMIT_OVERRIDE_COMMENT_LENGTH,
            'Override comment',
          )
        : null,
  )

  return {
    fieldErrors: {
      ...(overrideFeeError ? { overrideFee: fieldErrorText(overrideFeeError) } : {}),
      ...(overrideCommentError ? { overrideComment: fieldErrorText(overrideCommentError) } : {}),
    },
    roundedFee,
  }
}

const optionalIntegerValue = (value: string): number | null => {
  const normalizedValue = value.trim()
  if (!normalizedValue) {
    return null
  }

  const parsedValue = Number(normalizedValue)
  return Number.isInteger(parsedValue) ? parsedValue : null
}

/** Whether a required Shipping field is blank. */
const shippingFieldsMissing = (form: PermitDetailForm): boolean =>
  (
    [
      'destinationCompanyName',
      'destinationCountry',
      'transportType',
      'transportName',
      'estimatedShippingDate',
      'portOfExport',
      ...(form.portOfExport.trim().toUpperCase() === 'OT' ? (['otherPortOfExport'] as const) : []),
    ] as const
  ).some((field) => !form[field].trim())

const buildPermitDetailForm = (permitDetail: ProvincialPermitDetail): PermitDetailForm => ({
  permitNumber: detailValue(permitDetail.permitNumber),
  permitStatus: detailValue(permitDetail.permitStatusCode),
  permitSubmitDate: detailValue(permitDetail.applicationDate),
  permitIssueDate: detailValue(permitDetail.issueDate),
  permitExpiryDate: detailValue(permitDetail.expiryDate),
  permitRequestDate: detailValue(
    permitDetail.blanketOic ? permitDetail.receivedDate : permitDetail.applicationDate,
  ),
  exemptionNumber: detailValue(permitDetail.exemptionNumber),
  permitReceiptNo: detailValue(permitDetail.receiptNumber),
  permitRemarks: detailValue(permitDetail.remarks),
  permitTotalVolume: formatVolumeInput(permitDetail.permitVolume),
  permitNumberOfPieces: numericDetailValue(permitDetail.numberOfPieces),
  oicPermitTotalPieces: numericDetailValue(permitDetail.oicRequestPieces),
  // OIC_REQUEST_VOLUME is stored as text (VARCHAR2(9)), so the editor keeps the saved text.
  oicPermitTotalVolume: numericDetailValue(permitDetail.oicRequestVolume),
  orgUnitNumber: detailValue(permitDetail.orgUnitNumber),
  ownerClientNumber: detailValue(permitDetail.ownerClientNumber),
  ownerClientLocation: detailValue(permitDetail.ownerClientLocationCode),
  agentClientNumber: detailValue(permitDetail.applicantClientNumber),
  agentClientLocation: detailValue(permitDetail.agentClientLocationCode),
  destinationCompanyName: detailValue(permitDetail.destinationCompanyName),
  destinationCountry: detailValue(permitDetail.destinationCountryCode),
  transportType: detailValue(permitDetail.transportTypeCode),
  transportName: detailValue(permitDetail.transportName),
  estimatedShippingDate: detailValue(permitDetail.estimatedShippingDate),
  portOfExport: detailValue(permitDetail.portOfExportCode),
  otherPortOfExport: detailValue(permitDetail.otherPortOfExport),
})

const permitMutationRequest = (
  form: PermitDetailMutationRequest,
  blanketOic: boolean,
): PermitDetailMutationRequest =>
  blanketOic
    ? form
    : {
        ...form,
        // Legacy only exposes and accepts these request limits for Blanket OIC permits.
        oicPermitTotalPieces: '',
        oicPermitTotalVolume: '',
      }

const hasPermitExemptionContext = (permitDetail: ProvincialPermitDetail): boolean =>
  permitDetail.approvedExemptionVolume !== null &&
  permitDetail.exemptionVolumeRemaining !== null &&
  permitDetail.exemptionTypeDescription !== null

const isMinisterialPermit = (permitDetail: ProvincialPermitDetail | null): boolean =>
  permitDetail?.exemptionTypeDescription?.trim().toUpperCase().startsWith('MINISTERIAL') ?? false

const isNewlyCreatedPermitNavigation = (state: unknown): state is Record<string, unknown> => {
  if (typeof state !== 'object' || state === null || Array.isArray(state)) {
    return false
  }
  return (state as Record<string, unknown>).permitCreated === true
}

const withoutNewlyCreatedPermitNavigation = (state: Record<string, unknown>) => {
  const remainingState = { ...state }
  delete remainingState.permitCreated
  return remainingState
}

const isNewlyCreatedBlanketOicPermitNavigation = (
  state: unknown,
): state is Record<string, unknown> & { blanketOicPermitCreated: string } =>
  typeof state === 'object' &&
  state !== null &&
  !Array.isArray(state) &&
  typeof (state as Record<string, unknown>).blanketOicPermitCreated === 'string'

const withUpdatedPermitDetail = (
  currentDetail: ProvincialPermitDetail,
  form: PermitDetailForm,
  statusOptions: SearchOption[],
  regionOptions: SearchOption[],
): ProvincialPermitDetail => {
  const permitHasEditableClientLocations =
    currentDetail.blanketOic || isMinisterialPermit(currentDetail)
  const permitStatusCode = form.permitStatus.trim()
  const selectedStatusLabel = statusOptions.find(
    (option) => option.value.toUpperCase() === permitStatusCode.toUpperCase(),
  )?.label
  const orgUnitNumber = optionalIntegerValue(form.orgUnitNumber)
  const regionChanged = orgUnitNumber !== currentDetail.orgUnitNumber
  const selectedRegionLabel = regionOptions.find(
    (option) => option.value === form.orgUnitNumber.trim(),
  )?.label
  const allowActiveDraftDateClear =
    detailValue(currentDetail.permitStatusCode).trim().toUpperCase() === 'ACT' &&
    permitStatusCode.toUpperCase() === 'ACT'
  const updatedSubmitDate = form.permitSubmitDate.trim() || currentDetail.applicationDate
  const updatedPermitDate = (submittedValue: string, currentValue: string | null): string | null =>
    submittedValue.trim() || (allowActiveDraftDateClear ? null : currentValue)

  return {
    ...currentDetail,
    permitNumber: optionalIntegerValue(form.permitNumber),
    permitStatusCode: permitStatusCode || null,
    permitStatusDescription:
      permitStatusCode === detailValue(currentDetail.permitStatusCode)
        ? currentDetail.permitStatusDescription
        : selectedStatusLabel || permitStatusCode || null,
    applicationDate: updatedSubmitDate,
    exemptionNumber: form.exemptionNumber.trim() || null,
    issueDate: updatedPermitDate(form.permitIssueDate, currentDetail.issueDate),
    expiryDate: updatedPermitDate(form.permitExpiryDate, currentDetail.expiryDate),
    receivedDate: currentDetail.blanketOic ? currentDetail.receivedDate : updatedSubmitDate,
    permitVolume: optionalNumberValue(form.permitTotalVolume),
    numberOfPieces: optionalIntegerValue(form.permitNumberOfPieces),
    oicRequestPieces: optionalIntegerValue(form.oicPermitTotalPieces),
    oicRequestVolume: optionalNumberValue(form.oicPermitTotalVolume),
    receiptNumber: form.permitReceiptNo.trim() || null,
    remarks: form.permitRemarks.trim() || null,
    orgUnitNumber,
    region: regionChanged ? selectedRegionLabel || currentDetail.region : currentDetail.region,
    ownerClientNumber: currentDetail.blanketOic
      ? form.ownerClientNumber.trim() || null
      : currentDetail.ownerClientNumber,
    ownerClientLocationCode: currentDetail.blanketOic
      ? form.ownerClientLocation.trim() || null
      : permitHasEditableClientLocations
        ? form.ownerClientLocation.trim() || null
        : currentDetail.ownerClientLocationCode,
    applicantClientNumber: currentDetail.blanketOic
      ? form.agentClientNumber.trim() || null
      : currentDetail.applicantClientNumber,
    agentClientLocationCode: currentDetail.blanketOic
      ? form.agentClientLocation.trim() || null
      : permitHasEditableClientLocations
        ? form.agentClientLocation.trim() || null
        : currentDetail.agentClientLocationCode,
  }
}

type PermitExemptionTotals = Pick<
  ProvincialPermitDetail,
  'approvedExemptionVolume' | 'exemptionVolumeRemaining'
>

/**
 * The saved permit's values that the server sets: its client details, the dates a status change
 * can clear, and the exemption totals the save changed.
 */
const withPersistedPermitValues = (
  currentDetail: ProvincialPermitDetail,
  persistedDetail: ProvincialPermitDetail,
  exemptionTotals: PermitExemptionTotals | null,
): ProvincialPermitDetail => ({
  ...currentDetail,
  ownerClientNumber: persistedDetail.ownerClientNumber,
  ownerClientLocationCode: persistedDetail.ownerClientLocationCode,
  applicantClientNumber: persistedDetail.applicantClientNumber,
  agentClientLocationCode: persistedDetail.agentClientLocationCode,
  issueDate: persistedDetail.issueDate,
  expiryDate: persistedDetail.expiryDate,
  approvedExemptionVolume:
    exemptionTotals?.approvedExemptionVolume ?? currentDetail.approvedExemptionVolume,
  exemptionVolumeRemaining:
    exemptionTotals?.exemptionVolumeRemaining ?? currentDetail.exemptionVolumeRemaining,
})

const withoutPermitClientValues = (
  currentDetail: ProvincialPermitDetail,
): ProvincialPermitDetail => ({
  ...currentDetail,
  ownerClientNumber: null,
  ownerClientLocationCode: null,
  applicantClientNumber: null,
  agentClientLocationCode: null,
})

const withUpdatedPermitShipping = (
  currentDetail: ProvincialPermitDetail,
  form: PermitDetailForm,
): ProvincialPermitDetail => ({
  ...currentDetail,
  destinationCompanyName: form.destinationCompanyName.trim() || null,
  destinationCountryCode: form.destinationCountry.trim() || null,
  transportTypeCode: form.transportType.trim() || null,
  transportName: form.transportName.trim() || null,
  portOfExportCode: form.portOfExport.trim() || null,
  otherPortOfExport:
    form.portOfExport.trim().toUpperCase() === 'OT' ? form.otherPortOfExport.trim() || null : null,
  estimatedShippingDate: form.estimatedShippingDate.trim() || null,
})

const withPermitMutationResult = (
  currentDetail: ProvincialPermitDetail,
  result: PermitDetailMutationResult,
): ProvincialPermitDetail => {
  const permitStatus = result.permitStatus?.trim()
  const hasReceiptNumber = result.permitReceiptNo !== undefined
  const hasPermitVolume = result.permitVolume !== undefined
  const hasPermitNumberOfPieces = result.permitNumberOfPieces !== undefined
  if (!permitStatus && !hasReceiptNumber && !hasPermitVolume && !hasPermitNumberOfPieces) {
    return currentDetail
  }

  return {
    ...currentDetail,
    permitStatusCode: permitStatus || currentDetail.permitStatusCode,
    permitStatusDescription:
      !permitStatus || permitStatus === detailValue(currentDetail.permitStatusCode)
        ? currentDetail.permitStatusDescription
        : permitStatus,
    receiptNumber: hasReceiptNumber
      ? result.permitReceiptNo?.trim() || null
      : currentDetail.receiptNumber,
    permitVolume: hasPermitVolume ? (result.permitVolume ?? null) : currentDetail.permitVolume,
    numberOfPieces: hasPermitNumberOfPieces
      ? (result.permitNumberOfPieces ?? null)
      : currentDetail.numberOfPieces,
  }
}

/** The tab a section's save reports in: the one it was saved from. */
const permitSaveResultSource = (tab: PermitDetailTabId): PermitActionResultSource =>
  tab === 'owner' ? 'applicant' : tab === 'shipping' || tab === 'fees' ? tab : 'permit'

/** A section's save, named for what it saved. Warnings or a follow-up make it a warning. */
const sectionSaveResult = (
  subject: string,
  source: PermitActionResultSource,
  followUp = '',
): PermitActionResult => ({
  kind: followUp ? 'warning' : 'success',
  title: `${subject} saved.`,
  message: followUp,
  source,
})

/** A section's save that failed, named for what it didn't save. The form stays open. */
const sectionSaveError = (
  subject: string,
  source: PermitActionResultSource,
  message: string,
): PermitActionResult => ({
  kind: 'error',
  title: `${subject} not saved.`,
  message,
  source,
  focusOnReveal: true,
})

/** A refused save: one error reads as the message, several list one per line. */
const serverSaveError = (
  subject: string,
  source: PermitActionResultSource,
  errors: string[],
  message: string | undefined,
  fallback: string,
): PermitActionResult => {
  const distinct = [...new Set(errors.map((error) => error.trim()).filter(Boolean))]
  return distinct.length > 1
    ? {
        ...sectionSaveError(subject, source, ''),
        items: distinct.map((error) => ({ id: error, text: '' })),
      }
    : sectionSaveError(subject, source, distinct[0] || message || fallback)
}

/** The tab that holds a permit form field. */
const permitFieldTab = (field: PermitDetailFormField): PermitDetailTabId =>
  SHIPPING_PERMIT_FIELDS.has(field)
    ? 'shipping'
    : PERMIT_CLIENT_FIELDS.has(field)
      ? 'owner'
      : 'permit'

/** The tabs a blocked save needs completed, as on the create pages. */
const tabsToCompleteResult = (tabIds: readonly PermitDetailTabId[]): PermitActionResult => {
  const labels = PERMIT_DETAIL_TABS.filter(({ id }) => tabIds.includes(id)).map(
    ({ label }) => label,
  )
  return {
    kind: 'error',
    title: 'Cannot save yet.',
    message:
      labels.length > 1
        ? `Complete the required fields in ${labels.slice(0, -1).join(', ')} and ${labels.at(-1)} tabs.`
        : `Complete the required fields in the ${labels[0]} tab.`,
    focusOnReveal: true,
  }
}

/** Every error a save returned, in one message. */
const serverErrorText = (errors: string[], message: string | undefined, fallback: string): string =>
  [...new Set(errors.map((error) => error.trim()).filter(Boolean))].join(' ') || message || fallback

const onlyReceiptNumberChanged = (form: PermitDetailForm, baseline: PermitDetailForm): boolean =>
  (Object.keys(form) as PermitDetailFormField[]).every(
    (field) => field === 'permitReceiptNo' || form[field] === baseline[field],
  )

/**
 * One row of a Ministerial permit's Application number(s) table: an application on the permit,
 * with its pieces and volume on the permit, or one that can be added, with the unassigned pieces
 * and volume adding it attaches. A row's values stay the same whether it is ticked or not.
 */
type MinisterialApplicationRow = {
  applicationNumber: string
  /** Whether the application is on the saved permit. */
  included: boolean
  /** Whether the row is ticked in the table. */
  checked: boolean
  pieces: number | null
  volume: number | null
  disabled: boolean
  disabledReason: string
}

const compareApplicationNumbers = (first: string, second: string): number =>
  first.localeCompare(second, undefined, { numeric: true })

/** The ticks that differ from the saved permit, keeping only rows that are still listed. */
const withListedApplicationDraft = (
  draft: Record<string, boolean>,
  listedApplicationNumbers: ReadonlySet<string>,
): Record<string, boolean> => {
  const entries = Object.entries(draft).filter(([applicationNumber]) =>
    listedApplicationNumbers.has(applicationNumber),
  )
  return entries.length === Object.keys(draft).length ? draft : Object.fromEntries(entries)
}

type PermitClientFormFields = Pick<
  PermitDetailForm,
  'ownerClientNumber' | 'ownerClientLocation' | 'agentClientNumber' | 'agentClientLocation'
>

/**
 * The owner and agent after the permit's applications change: the server takes them from the
 * permit's first application, and a client that stays the same keeps the location in the form.
 */
const refreshedPermitClientFields = (
  form: PermitClientFormFields,
  refreshedDetail: ProvincialPermitDetail,
): PermitClientFormFields => {
  const saved = buildPermitDetailForm(refreshedDetail)
  const sameOwner = clientLookupNumbersMatch(form.ownerClientNumber, saved.ownerClientNumber)
  const sameAgent = clientLookupNumbersMatch(form.agentClientNumber, saved.agentClientNumber)
  return {
    ownerClientNumber: saved.ownerClientNumber,
    ownerClientLocation: sameOwner ? form.ownerClientLocation : saved.ownerClientLocation,
    agentClientNumber: saved.agentClientNumber,
    agentClientLocation: sameAgent ? form.agentClientLocation : saved.agentClientLocation,
  }
}

const ProvincialPermitDetailsPage = () => {
  const { capabilities, canPerform, defaultRoute } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const { permitNumber } = useParams()
  // A new object each time the route shows a permit, even the same permit again, so work started
  // for one visit doesn't write its results into the next.
  const permitRouteRef = useRef({ permitNumber })
  if (permitRouteRef.current.permitNumber !== permitNumber) {
    permitRouteRef.current = { permitNumber }
  }
  /** Returns whether the page still shows the permit visit this work started on. */
  const beginPermitRouteWork = useCallback(() => {
    const route = permitRouteRef.current
    return () => permitRouteRef.current === route
  }, [])
  const detailReturnTo = readDetailReturnTo(location.state) ?? {
    label: canPerform('/permitSearch') ? 'Permit search' : 'Your landing page',
    to: canPerform('/permitSearch') ? '/provincial/permit' : defaultRoute,
  }
  const [selectedPermitTabId, selectPermitTab] = useReloadPreservedTab({
    tabs: PERMIT_DETAIL_TAB_IDS,
    defaultTab: 'permit',
  })
  const [detail, setDetail] = useState<ProvincialPermitDetail | null>(null)
  const [tabsData, setTabsData] = useState<ProvincialPermitDetailTabsData | null>(null)
  const [ownerClientData, setOwnerClientData] = useState<ApplicationClientData | null>(null)
  const [agentClientData, setAgentClientData] = useState<ApplicationClientData | null>(null)
  const [ownerEditClientData, setOwnerEditClientData] = useState<ApplicationClientData | null>(null)
  const [agentEditClientData, setAgentEditClientData] = useState<ApplicationClientData | null>(null)
  const [ownerClientLocations, setOwnerClientLocations] = useState<ApplicationClientLocation[]>([])
  const [agentClientLocations, setAgentClientLocations] = useState<ApplicationClientLocation[]>([])
  const [isOwnerClientLookupLoading, setIsOwnerClientLookupLoading] = useState(false)
  const [isAgentClientLookupLoading, setIsAgentClientLookupLoading] = useState(false)
  const [ownerClientLookupError, setOwnerClientLookupError] = useState('')
  const [agentClientLookupError, setAgentClientLookupError] = useState('')
  const [agentUsed, setAgentUsed] = useState(false)
  const [isClientDataLoading, setIsClientDataLoading] = useState(false)
  const [clientDataErrorMessage, setClientDataErrorMessage] = useState('')
  const [clientDataRequested, setClientDataRequested] = useState(false)
  const [documentRows, setDocumentRows] = useState<PermitDocumentRow[]>([])
  const [permitForm, setPermitForm] = useState<PermitDetailForm | null>(null)
  const [feeOverrideContext, setFeeOverrideContext] = useState<PermitFeeOverrideContext | null>(
    null,
  )
  const [editContextLoaded, setEditContextLoaded] = useState(false)
  const [editContextLoadFailed, setEditContextLoadFailed] = useState(false)
  const [permitDetailRefreshRequired, setPermitDetailRefreshRequired] = useState<
    false | 'saved' | 'unconfirmed'
  >(false)
  const [feeOverrideForm, setFeeOverrideForm] = useState<PermitFeeOverrideForm | null>(null)
  const [feeOverrideFieldErrors, setFeeOverrideFieldErrors] =
    useState<PermitFeeOverrideFieldErrors>({})
  const [permitEditSection, setPermitEditSection] = useState<PermitEditSection | null>(null)
  // The Permit tab's fields and the receipt number.
  const isEditingPermit = permitEditSection === 'permit' || permitEditSection === 'newPermit'
  // The fields Save permit sends: the Permit tab's or the applicant's.
  const isEditingPermitForm = isEditingPermit || permitEditSection === 'applicant'
  const isEditingPermitClients =
    permitEditSection === 'applicant' || permitEditSection === 'newPermit'
  const isEditingShipping = permitEditSection === 'shipping' || permitEditSection === 'newPermit'
  const isEditingFeeOverride = permitEditSection === 'feeOverride'
  const [isEditingPermitDocuments, setIsEditingPermitDocuments] = useState(false)
  const [isSavingPermit, setIsSavingPermit] = useState(false)
  const [isSavingShipping, setIsSavingShipping] = useState(false)
  const [isSavingFeeOverride, setIsSavingFeeOverride] = useState(false)
  const [isRefreshingPermitForEdit, setIsRefreshingPermitForEdit] = useState(false)
  const [isOpeningPermitReport, setIsOpeningPermitReport] = useState(false)
  const [isSendingPermitEmail, setIsSendingPermitEmail] = useState(false)
  const [permitApprovalEmailOpen, setPermitApprovalEmailOpen] = useState(false)
  const [permitApprovalEmailAddress, setPermitApprovalEmailAddress] = useState('')
  const [loading, setLoading] = useState(true)
  const [errorMessage, setErrorMessage] = useState('')
  const [permitExemptionContextReady, setPermitExemptionContextReady] = useState(false)
  const [isPermitTablesLoading, setIsPermitTablesLoading] = useState(false)
  const [permitTablesErrorMessage, setPermitTablesErrorMessage] = useState('')
  const [gbmsErrorMessage, setGbmsErrorMessage] = useState('')
  const [permitFeesErrorMessage, setPermitFeesErrorMessage] = useState('')
  const [documentsErrorMessage, setDocumentsErrorMessage] = useState('')
  const [deferredPermitTabLoaded, setDeferredPermitTabLoaded] = useState(
    EMPTY_DEFERRED_PERMIT_TAB_STATE,
  )
  const [deferredPermitTabLoading, setDeferredPermitTabLoading] = useState(
    EMPTY_DEFERRED_PERMIT_TAB_STATE,
  )
  const [actionResult, setActionResult] = useState<PermitActionResult | null>(null)
  const [focusCreatedPermitTitle, setFocusCreatedPermitTitle] = useState(false)
  const documentActionResult = actionResult?.source === 'documents' ? actionResult : null
  const pageActionResult =
    actionResult?.source && actionResult.source !== 'email' ? null : actionResult
  const emailResultRef = useRef<HTMLDivElement>(null)
  // The email buttons are disabled while sending, so their result takes focus once the dialog
  // closes.
  useEffect(() => {
    if (actionResult?.source !== 'email' || permitApprovalEmailOpen) return
    const frame = requestAnimationFrame(() => emailResultRef.current?.focus())
    return () => cancelAnimationFrame(frame)
  }, [actionResult, permitApprovalEmailOpen])
  const [permitApprovalEmailErrorMessage, setPermitApprovalEmailErrorMessage] = useState('')
  const [showPermitApprovalEmailError, setShowPermitApprovalEmailError] = useState(false)
  // The review request's outcome has its own slot, so the save result it follows stays visible.
  const [reviewRequestOutcome, setReviewRequestOutcome] = useState<PermitActionResult | null>(null)
  const reviewRequestOutcomeRef = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (!reviewRequestOutcome) return
    const frame = requestAnimationFrame(() => reviewRequestOutcomeRef.current?.focus())
    return () => cancelAnimationFrame(frame)
  }, [reviewRequestOutcome])
  // The review request's outcome stays until it is dismissed, replaced or the permit changes.
  const clearActionNotifications = useCallback(() => {
    setActionResult(null)
    setPermitApprovalEmailErrorMessage('')
  }, [])
  const [isRemovingDocumentId, setIsRemovingDocumentId] = useState<string | null>(null)
  const [permitReceiptWarningOpen, setPermitReceiptWarningOpen] = useState(false)
  const paymentPendingSaveSucceededRef = useRef(false)
  const [cancelPermitConfirmationOpen, setCancelPermitConfirmationOpen] = useState(false)
  const cancelPermitConfirmedRef = useRef(false)
  const [permitReviewRequestOpen, setPermitReviewRequestOpen] = useState(false)
  const [permitReviewRequestSendTo, setPermitReviewRequestSendTo] = useState('')
  const [permitReviewRequestCopyTo, setPermitReviewRequestCopyTo] = useState('')
  const [showPermitReviewRequestCopyToError, setShowPermitReviewRequestCopyToError] =
    useState(false)
  // Set by a successful submitter save; the dialog opens if that save made the scale fill every
  // package.
  const [permitReviewCheck, setPermitReviewCheck] = useState<{
    scaleFilledBeforeSave: boolean
  } | null>(null)
  // Sends aren't recorded, so this lasts only until the page leaves the permit.
  const [permitReviewRequestSent, setPermitReviewRequestSent] = useState(false)
  // The review request's outcome shows on the page once its dialog has closed.
  const permitReviewRequestResultRef = useRef<PermitActionResult | null>(null)
  // INTENTIONAL_LEGACY_DIVERGENCE(MINISTERIAL_SCALE_SELECTION_EDIT): selection stays local until Save changes.
  const [ministerialScaleSelectionDraft, setMinisterialScaleSelectionDraft] = useState<Record<
    string,
    boolean
  > | null>(null)
  const [isSavingScaleSelection, setIsSavingScaleSelection] = useState(false)
  const [isUpdatingScaleId, setIsUpdatingScaleId] = useState<string | null>(null)
  const [isDeletingBoicScaleId, setIsDeletingBoicScaleId] = useState<string | null>(null)
  const [boicScalePendingRemoval, setBoicScalePendingRemoval] =
    useState<ProvincialPermitItemRow | null>(null)
  const [isSavingBoicScale, setIsSavingBoicScale] = useState(false)
  const [isAddingBoicScale, setIsAddingBoicScale] = useState(false)
  const [boicScaleErrorMessage, setBoicScaleErrorMessage] = useState('')
  const [boicScaleFieldErrors, setBoicScaleFieldErrors] = useState<BlanketOicScaleFieldErrors>({})
  const scalePanelLauncherRef = useRef<HTMLButtonElement | null>(null)
  const scaleSaveInFlightRef = useRef(false)
  const [boicPackageForm, setBoicPackageForm] = useState<BlanketOicPackageForm>(
    EMPTY_BLANKET_OIC_PACKAGE_FORM,
  )
  const [boicPackageBaselineForm, setBoicPackageBaselineForm] = useState<BlanketOicPackageForm>(
    EMPTY_BLANKET_OIC_PACKAGE_FORM,
  )
  const [boicPackageFieldErrors, setBoicPackageFieldErrors] =
    useState<BlanketOicPackageFieldErrors>({})
  const [boicPackageErrorMessage, setBoicPackageErrorMessage] = useState('')
  const [editingBoicPackageNumber, setEditingBoicPackageNumber] = useState<string | null>(null)
  const [isCreatingBoicPackage, setIsCreatingBoicPackage] = useState(false)
  // After a package create, focus goes to the new package's Edit package until a panel opens again.
  const [boicPackageJustCreated, setBoicPackageJustCreated] = useState(false)
  const [boicCodeOptionsStatus, setBoicCodeOptionsStatus] =
    useState<BlanketOicPackageOptionsStatus>('loading')
  const [boicScaleCodeOptionsStatus, setBoicScaleCodeOptionsStatus] =
    useState<BlanketOicScaleOptionsStatus>('loading')
  const [isLoadingBoicPackage, setIsLoadingBoicPackage] = useState(false)
  const [isSavingBoicPackage, setIsSavingBoicPackage] = useState(false)
  const [isDeletingBoicPackageNumber, setIsDeletingBoicPackageNumber] = useState<string | null>(
    null,
  )
  const [boicPackageNumberPendingDeletion, setBoicPackageNumberPendingDeletion] = useState<
    string | null
  >(null)
  const [availablePermitApplications, setAvailablePermitApplications] = useState<string[]>([])
  const [availablePermitApplicationItems, setAvailablePermitApplicationItems] = useState<
    PermitAvailableApplicationItem[] | null
  >(null)
  const [permitApplicationToAdd, setPermitApplicationToAdd] = useState('')
  // A Ministerial permit's ticks that differ from the saved permit, by application number. They
  // stay local until Save.
  const [ministerialApplicationDraft, setMinisterialApplicationDraft] = useState<
    Record<string, boolean>
  >({})
  const [hasLoadedAvailablePermitApplications, setHasLoadedAvailablePermitApplications] =
    useState(false)
  const [isLoadingAvailableApplications, setIsLoadingAvailableApplications] = useState(false)
  const [availablePermitApplicationsError, setAvailablePermitApplicationsError] = useState('')
  const [isSavingPermitApplication, setIsSavingPermitApplication] = useState(false)
  const [isRemovingPermitApplication, setIsRemovingPermitApplication] = useState<string | null>(
    null,
  )
  const [permitApplicationPendingRemoval, setPermitApplicationPendingRemoval] = useState<
    string | null
  >(null)
  const [boicScaleForm, setBoicScaleForm] = useState<BlanketOicScaleForm>(
    EMPTY_BLANKET_OIC_SCALE_FORM,
  )
  const [boicScaleBaselineForm, setBoicScaleBaselineForm] = useState<BlanketOicScaleForm>(
    EMPTY_BLANKET_OIC_SCALE_FORM,
  )
  const [selectedBlanketOicPackageNumberState, setSelectedBlanketOicPackageNumberState] =
    useState('')
  const [selectedNormalPermitPackageNumberState, setSelectedNormalPermitPackageNumberState] =
    useState('')
  const [permitDocumentUploadDirty, setPermitDocumentUploadDirty] = useState(false)
  const [permitDocumentUploadBusy, setPermitDocumentUploadBusy] = useState(false)
  const [permitDocumentUploadResetKey, setPermitDocumentUploadResetKey] = useState(0)
  const [showPermitValidationErrors, setShowPermitValidationErrors] = useState(false)
  const [shippingReferences, setShippingReferences] = useState<ShippingReferenceOptions | null>(
    null,
  )
  const [isShippingReferencesLoading, setIsShippingReferencesLoading] = useState(true)
  const [shippingReferencesErrorMessage, setShippingReferencesErrorMessage] = useState('')
  const [permitStatusOptions, setPermitStatusOptions] = useState<SearchOption[]>([])
  const [allPermitRegionOptions, setAllPermitRegionOptions] = useState<SearchOption[]>([])
  const permitRegionOptions = useAllowedRegionOptions(
    allPermitRegionOptions,
    ['savePermit', 'createPermit'],
    'value',
  )
  const [blanketOicRegionLookup, setBlanketOicRegionLookup] = useState<{
    key: string
    regionNumbers: string[]
    errorMessage: string
  } | null>(null)
  const blanketOicRegionLookupKey =
    detail?.blanketOic && detail.exemptionNumber
      ? JSON.stringify([permitNumber, detail.exemptionNumber])
      : null
  const [isPermitOptionsLoading, setIsPermitOptionsLoading] = useState(true)
  const [permitOptionsUnavailable, setPermitOptionsUnavailable] = useState(false)
  const [permitOptionsErrorMessage, setPermitOptionsErrorMessage] = useState('')
  const beginDetailRequest = useLatestRequestGuard()
  const beginDocumentRefreshRequest = useLatestRequestGuard()
  const beginPermitFeesRequest = useLatestRequestGuard()
  const beginPermitDocumentsRequest = useLatestRequestGuard()
  const beginPermitGbmsRequest = useLatestRequestGuard()
  const beginPermitMutationRequest = useLatestRequestGuard()
  const beginBoicPackageEditRequest = useLatestRequestGuard()
  const beginAvailablePermitApplicationsRequest = useLatestRequestGuard()
  const ownerClientLookupRequestRef = useRef(0)
  const agentClientLookupRequestRef = useRef(0)
  const newlyCreatedPermitRouteRef = useRef<string | null>(null)
  const deferredPermitTabLoadsRef = useRef(new Set<DeferredPermitTabId>())
  const loadedDeferredPermitTabsRef = useRef(new Set<DeferredPermitTabId>())
  const permitMutationInFlightRef = useRef<(() => boolean) | null>(null)
  const permitEditRefreshRef = useRef<(() => boolean) | null>(null)
  const packagePanelLauncherRef = useRef<HTMLButtonElement | null>(null)
  // A permit change writes its results only while it is the latest change and the page still
  // shows its permit; the server write itself still completes.
  const tryBeginPermitMutation = useCallback(() => {
    if (permitMutationInFlightRef.current) return null
    const isLatestMutation = beginPermitMutationRequest()
    const onSamePermit = beginPermitRouteWork()
    const isCurrentMutation = () => isLatestMutation() && onSamePermit()
    permitMutationInFlightRef.current = isCurrentMutation
    return isCurrentMutation
  }, [beginPermitMutationRequest, beginPermitRouteWork])
  // A change left behind on another permit doesn't end the one now in progress.
  const endPermitMutation = useCallback((mutation: () => boolean) => {
    if (permitMutationInFlightRef.current === mutation) permitMutationInFlightRef.current = null
  }, [])

  const resetPermitRouteDrafts = useCallback(() => {
    beginPermitFeesRequest()
    beginPermitDocumentsRequest()
    beginPermitGbmsRequest()
    beginDocumentRefreshRequest()
    // Changes still running for the previous permit no longer keep this page busy.
    permitMutationInFlightRef.current = null
    scaleSaveInFlightRef.current = false
    setIsSavingPermit(false)
    setIsSavingShipping(false)
    setIsSavingFeeOverride(false)
    setIsRefreshingPermitForEdit(false)
    setIsSendingPermitEmail(false)
    setIsRemovingDocumentId(null)
    setIsUpdatingScaleId(null)
    setIsSavingPermitApplication(false)
    setIsRemovingPermitApplication(null)
    setPermitApplicationPendingRemoval(null)
    setPermitReceiptWarningOpen(false)
    setCancelPermitConfirmationOpen(false)
    setBoicScalePendingRemoval(null)
    deferredPermitTabLoadsRef.current.clear()
    loadedDeferredPermitTabsRef.current.clear()
    setDeferredPermitTabLoaded(EMPTY_DEFERRED_PERMIT_TAB_STATE)
    setDeferredPermitTabLoading(EMPTY_DEFERRED_PERMIT_TAB_STATE)
    setIsPermitTablesLoading(false)
    setGbmsErrorMessage('')
    void beginBoicPackageEditRequest()
    setIsCreatingBoicPackage(false)
    setBoicCodeOptionsStatus('loading')
    setBoicScaleCodeOptionsStatus('loading')
    setIsAddingBoicScale(false)
    setBoicScaleErrorMessage('')
    setBoicScaleFieldErrors({})
    setSelectedBlanketOicPackageNumberState('')
    setSelectedNormalPermitPackageNumberState('')
    setMinisterialScaleSelectionDraft(null)
    setPermitEditSection(null)
    setIsSavingScaleSelection(false)
    // A result belongs to the permit that produced it.
    setActionResult(null)
    setPermitApprovalEmailErrorMessage('')
    void beginAvailablePermitApplicationsRequest()
    setBoicPackageForm(EMPTY_BLANKET_OIC_PACKAGE_FORM)
    setBoicPackageBaselineForm(EMPTY_BLANKET_OIC_PACKAGE_FORM)
    setBoicPackageFieldErrors({})
    setBoicPackageErrorMessage('')
    setEditingBoicPackageNumber(null)
    setIsLoadingBoicPackage(false)
    setIsSavingBoicPackage(false)
    setIsDeletingBoicPackageNumber(null)
    setBoicPackageNumberPendingDeletion(null)
    setBoicScaleForm(EMPTY_BLANKET_OIC_SCALE_FORM)
    setBoicScaleBaselineForm(EMPTY_BLANKET_OIC_SCALE_FORM)
    setIsSavingBoicScale(false)
    setIsDeletingBoicScaleId(null)
    setFeeOverrideFieldErrors({})
    setPermitDocumentUploadDirty(false)
    setPermitDocumentUploadBusy(false)
    setPermitDocumentUploadResetKey((current) => current + 1)
    setIsEditingPermitDocuments(false)
    setDocumentRows([])
    setClientDataRequested(false)
    setClientDataErrorMessage('')
    ownerClientLookupRequestRef.current += 1
    agentClientLookupRequestRef.current += 1
    setOwnerEditClientData(null)
    setAgentEditClientData(null)
    setPermitReviewCheck(null)
    setPermitReviewRequestSent(false)
    setReviewRequestOutcome(null)
    setPermitReviewRequestOpen(false)
    setPermitReviewRequestCopyTo('')
    permitReviewRequestResultRef.current = null
    setOwnerClientLocations([])
    setAgentClientLocations([])
    setIsOwnerClientLookupLoading(false)
    setIsAgentClientLookupLoading(false)
    setOwnerClientLookupError('')
    setAgentClientLookupError('')
    setAgentUsed(false)
    setPermitDetailRefreshRequired(false)
    setAvailablePermitApplications([])
    setAvailablePermitApplicationItems(null)
    setPermitApplicationToAdd('')
    setMinisterialApplicationDraft({})
    setHasLoadedAvailablePermitApplications(false)
    setIsLoadingAvailableApplications(false)
    setAvailablePermitApplicationsError('')
    setBlanketOicRegionLookup(null)
    setPermitApprovalEmailOpen(false)
    setPermitApprovalEmailAddress('')
  }, [
    beginAvailablePermitApplicationsRequest,
    beginBoicPackageEditRequest,
    beginDocumentRefreshRequest,
    beginPermitDocumentsRequest,
    beginPermitFeesRequest,
    beginPermitGbmsRequest,
  ])

  const loadPermitGbmsEvents = useCallback(
    (request: ProvincialPermitDetailTabsRequest) => {
      const isLatestRequest = beginPermitGbmsRequest()
      void fetchProvincialPermitGbmsEvents(request)
        .then((gbmsEvents) => {
          if (!isLatestRequest()) {
            return
          }
          setTabsData((current) => (current ? { ...current, gbmsEvents } : current))
          setGbmsErrorMessage('')
        })
        .catch((error: unknown) => {
          if (!isLatestRequest()) {
            return
          }
          console.error(error)
          setTabsData((current) => (current ? { ...current, gbmsEvents: [] } : current))
          setGbmsErrorMessage('GBMS invoice history could not be loaded. Please try again later.')
        })
    },
    [beginPermitGbmsRequest],
  )

  useEffect(() => {
    let active = true
    void fetchShippingReferenceOptions()
      .then((options) => {
        if (active) {
          setShippingReferences(options)
        }
      })
      .catch((error: unknown) => {
        console.error(error)
        if (active) {
          setShippingReferences(null)
          setShippingReferencesErrorMessage(
            'Shipping reference options could not be loaded. Shipping changes are unavailable.',
          )
        }
      })
      .finally(() => {
        if (active) {
          setIsShippingReferencesLoading(false)
        }
      })
    return () => {
      active = false
    }
  }, [])

  useEffect(() => {
    let active = true
    void fetchProvincialPermitOptions()
      .then((options) => {
        if (!active) {
          return
        }
        setPermitStatusOptions(options.permitStatuses)
        setAllPermitRegionOptions(options.regions)
        setPermitOptionsUnavailable(false)
        setPermitOptionsErrorMessage('')
      })
      .catch(() => {
        if (active) {
          setPermitStatusOptions([])
          setAllPermitRegionOptions([])
          setPermitOptionsUnavailable(true)
          setPermitOptionsErrorMessage(SEARCH_OPTIONS_UNAVAILABLE_MESSAGE)
        }
      })
      .finally(() => {
        if (active) {
          setIsPermitOptionsLoading(false)
        }
      })
    return () => {
      active = false
    }
  }, [])

  useEffect(() => {
    if (!blanketOicRegionLookupKey || !detail?.exemptionNumber) {
      return undefined
    }

    let active = true
    void fetchExemptionRegionContext(detail.exemptionNumber)
      .then((context) => {
        if (!active) return
        setBlanketOicRegionLookup({
          key: blanketOicRegionLookupKey,
          regionNumbers: context.regionNumbers,
          errorMessage: '',
        })
      })
      .catch((error: unknown) => {
        if (!active) return
        console.error(error)
        setBlanketOicRegionLookup({
          key: blanketOicRegionLookupKey,
          regionNumbers: [],
          errorMessage:
            'The exemption region settings could not be loaded. Reload before changing this permit region.',
        })
      })

    return () => {
      active = false
    }
  }, [blanketOicRegionLookupKey, detail?.exemptionNumber])

  useEffect(() => {
    const load = async () => {
      const isLatestRequest = beginDetailRequest()
      resetPermitRouteDrafts()
      if (!permitNumber) {
        setErrorMessage('Permit number is missing from the route.')
        setDetail(null)
        setPermitForm(null)
        setFeeOverrideContext(null)
        setFeeOverrideForm(null)
        setFeeOverrideFieldErrors({})
        setEditContextLoaded(false)
        setEditContextLoadFailed(false)
        setPermitExemptionContextReady(false)
        setPermitEditSection(null)
        setTabsData(null)
        setPermitTablesErrorMessage('')
        setDocumentRows([])
        setDocumentsErrorMessage('')
        setLoading(false)
        return
      }

      setLoading(true)
      setErrorMessage('')
      setPermitTablesErrorMessage('')
      setPermitFeesErrorMessage('')
      setIsPermitTablesLoading(false)
      setPermitExemptionContextReady(false)
      setDocumentsErrorMessage('')
      setTabsData(null)
      setFeeOverrideContext(null)
      setFeeOverrideForm(null)
      setFeeOverrideFieldErrors({})
      setEditContextLoaded(false)
      setEditContextLoadFailed(false)
      setPermitEditSection(null)

      try {
        const response = await fetchProvincialPermitDetail(permitNumber)
        if (!isLatestRequest()) {
          return
        }
        setDetail(response)
        setPermitForm(response ? buildPermitDetailForm(response) : null)
        setAgentUsed(Boolean(response?.applicantClientNumber?.trim()))
        setPermitEditSection(null)

        if (!response) {
          setErrorMessage(`No provincial permit found for ${permitNumber}.`)
          setPermitForm(null)
          setFeeOverrideContext(null)
          setFeeOverrideForm(null)
          setFeeOverrideFieldErrors({})
          setEditContextLoaded(false)
          setEditContextLoadFailed(false)
          setTabsData(null)
          setPermitTablesErrorMessage('')
          setDocumentRows([])
          return
        }

        void fetchPermitFeeOverrideContext(permitNumber)
          .then((feeContext) => {
            if (!isLatestRequest()) {
              return
            }
            setFeeOverrideContext(feeContext)
            setFeeOverrideForm(feeContext)
            setFeeOverrideFieldErrors({})
            setEditContextLoaded(true)
            setEditContextLoadFailed(false)
          })
          .catch((error) => {
            if (!isLatestRequest()) {
              return
            }
            console.error(error)
            setFeeOverrideContext(null)
            setFeeOverrideForm(null)
            setFeeOverrideFieldErrors({})
            setEditContextLoaded(false)
            setEditContextLoadFailed(true)
            setPermitEditSection(null)
          })

        const loadPermitTables = (permitDetail: ProvincialPermitDetail) => {
          void fetchProvincialPermitDetailCoreTabs({
            permitNumber,
            receiptNumber: permitDetail.receiptNumber,
            blanketOic: permitDetail.blanketOic,
          })
            .then((tabsResult) => {
              if (!isLatestRequest()) {
                return
              }
              setTabsData(tabsResult)
              setPermitTablesErrorMessage('')
              loadPermitGbmsEvents({
                permitNumber,
                receiptNumber: permitDetail.receiptNumber,
                blanketOic: permitDetail.blanketOic,
              })
            })
            .catch((error) => {
              if (!isLatestRequest()) {
                return
              }
              console.error(error)
              setTabsData(EMPTY_PROVINCIAL_PERMIT_DETAIL_TABS)
              setPermitTablesErrorMessage('Unable to retrieve permit table details.')
            })
            .finally(() => {
              if (isLatestRequest()) {
                setIsPermitTablesLoading(false)
              }
            })
        }

        setIsPermitTablesLoading(true)
        if (!response.exemptionNumber || hasPermitExemptionContext(response)) {
          setPermitExemptionContextReady(true)
          loadPermitTables(response)
          return
        }

        void fetchProvincialPermitExemptionContext(response.exemptionNumber)
          .then((exemptionContext) => {
            if (!isLatestRequest()) {
              return
            }
            const permitDetail = { ...response, ...exemptionContext }
            setDetail(permitDetail)
            setPermitExemptionContextReady(true)
            loadPermitTables(permitDetail)
          })
          .catch((error) => {
            if (!isLatestRequest()) {
              return
            }
            console.error(error)
            setTabsData(EMPTY_PROVINCIAL_PERMIT_DETAIL_TABS)
            setPermitTablesErrorMessage(
              'Unable to retrieve the exemption context required for this permit.',
            )
            setIsPermitTablesLoading(false)
          })
      } catch (error) {
        if (isLatestRequest()) {
          console.error(error)
          setErrorMessage('Unable to retrieve provincial permit detail.')
          setDetail(null)
          setPermitForm(null)
          setFeeOverrideContext(null)
          setFeeOverrideForm(null)
          setFeeOverrideFieldErrors({})
          setEditContextLoaded(false)
          setEditContextLoadFailed(false)
          setIsPermitTablesLoading(false)
          setPermitEditSection(null)
          setTabsData(null)
          setPermitTablesErrorMessage('')
          setDocumentRows([])
          setDocumentsErrorMessage('')
        }
      } finally {
        if (isLatestRequest()) {
          setLoading(false)
        }
      }
    }

    void load()
  }, [permitNumber, beginDetailRequest, loadPermitGbmsEvents, resetPermitRouteDrafts])

  useEffect(() => {
    return () => {
      if (permitNumber) {
        void releasePermitEditLock(permitNumber)
      }
    }
  }, [permitNumber])

  const hasPermitAgent = agentUsed
  const ministerialPermit = isMinisterialPermit(detail)
  const isMinisterialPermitEdit = ministerialPermit && isEditingPermit && !!permitForm
  const blanketOicPermit = detail?.blanketOic === true
  const blanketOicRegionBoundToApplication =
    blanketOicPermit && detail?.oicApplicationNumber != null
  const usesReviewedPermitFlow = blanketOicPermit || ministerialPermit
  const hasGbmsHistory = (tabsData?.gbmsEvents.length ?? 0) > 0 || Boolean(gbmsErrorMessage)
  const permitDetailTabs = PERMIT_DETAIL_TABS.filter(
    ({ id }) => id !== 'gbms' || hasGbmsHistory,
  ).map((tab) => ({
    ...tab,
    label: usesReviewedPermitFlow && tab.id === 'owner' ? 'Applicant' : tab.label,
  }))
  const activePermitTabId = permitDetailTabs.some(({ id }) => id === selectedPermitTabId)
    ? selectedPermitTabId
    : 'permit'
  const shouldLoadClientData = clientDataRequested || activePermitTabId === 'owner'

  useEffect(() => {
    let isCancelled = false

    const loadClientData = async () => {
      setOwnerClientData(null)
      setAgentClientData(null)
      setClientDataErrorMessage('')

      if (!detail || !shouldLoadClientData) {
        setIsClientDataLoading(false)
        return
      }

      const ownerClientNumber = detail.ownerClientNumber
      const ownerClientLocationCode = detail.ownerClientLocationCode
      const agentClientNumber = detail.applicantClientNumber
      const agentClientLocationCode = detail.agentClientLocationCode
      const resolvedPermitNumber = String(detail.permitNumber ?? permitNumber ?? '').trim()
      const hasClientLookup =
        (!!ownerClientNumber && !!ownerClientLocationCode) ||
        (!!agentClientNumber && !!agentClientLocationCode)

      if (!hasClientLookup) {
        setIsClientDataLoading(false)
        return
      }

      setIsClientDataLoading(true)
      try {
        const [ownerResult, agentResult] = await Promise.all([
          fetchPermitClientData(ownerClientNumber, ownerClientLocationCode, resolvedPermitNumber),
          fetchPermitClientData(agentClientNumber, agentClientLocationCode, resolvedPermitNumber),
        ])
        if (!isCancelled) {
          setOwnerClientData(ownerResult)
          setAgentClientData(agentResult)
          setClientDataErrorMessage('')
        }
      } catch (error) {
        if (!isCancelled) {
          console.warn('Unable to load permit client data.', error)
          setClientDataErrorMessage(
            'Client details could not be retrieved. The saved permit values are still shown.',
          )
        }
      } finally {
        if (!isCancelled) {
          setIsClientDataLoading(false)
        }
      }
    }

    void loadClientData()

    return () => {
      isCancelled = true
    }
  }, [detail, permitNumber, shouldLoadClientData])

  const loadDeferredPermitTab = useCallback(
    async (
      tab: DeferredPermitTabId,
      options: { force?: boolean; packageNumbers?: string[] } = {},
    ) => {
      const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
      if (
        !resolvedPermitNumber ||
        deferredPermitTabLoadsRef.current.has(tab) ||
        (!options.force && loadedDeferredPermitTabsRef.current.has(tab)) ||
        (tab === 'fees' && !options.force && (!tabsData || !!permitTablesErrorMessage))
      ) {
        return
      }

      const isLatestRequest =
        tab === 'fees' ? beginPermitFeesRequest() : beginPermitDocumentsRequest()
      deferredPermitTabLoadsRef.current.add(tab)
      setDeferredPermitTabLoading((current) => ({ ...current, [tab]: true }))

      try {
        if (tab === 'fees') {
          const feesResult = await fetchProvincialPermitFees({
            permitNumber: resolvedPermitNumber,
            blanketOic: detail?.blanketOic,
            packageNumbers:
              options.packageNumbers ?? tabsData?.packages.map((row) => row.packageNumber),
          })
          if (!isLatestRequest()) return
          setTabsData((current) => (current ? { ...current, ...feesResult } : current))
          setPermitFeesErrorMessage('')
        } else {
          const documentsResult = await fetchPermitDocuments(resolvedPermitNumber)
          if (!isLatestRequest()) return
          setDocumentRows(documentsResult.rows)
          setDocumentsErrorMessage('')
        }

        loadedDeferredPermitTabsRef.current.add(tab)
        setDeferredPermitTabLoaded((current) => ({ ...current, [tab]: true }))
      } catch (error) {
        if (!isLatestRequest()) return
        console.error(error)
        if (tab === 'fees') {
          setPermitFeesErrorMessage('Unable to retrieve permit fee details.')
        } else {
          setDocumentRows([])
          setDocumentsErrorMessage('Unable to retrieve permit documents.')
        }
      } finally {
        if (isLatestRequest()) {
          deferredPermitTabLoadsRef.current.delete(tab)
          setDeferredPermitTabLoading((current) => ({ ...current, [tab]: false }))
        }
      }
    },
    [
      beginPermitDocumentsRequest,
      beginPermitFeesRequest,
      detail?.blanketOic,
      detail?.permitNumber,
      permitNumber,
      permitTablesErrorMessage,
      tabsData,
    ],
  )

  const refreshLoadedPermitFees = useCallback(() => {
    if (
      !loadedDeferredPermitTabsRef.current.has('fees') &&
      !deferredPermitTabLoadsRef.current.has('fees') &&
      activePermitTabId !== 'fees'
    ) {
      return
    }

    loadedDeferredPermitTabsRef.current.delete('fees')
    deferredPermitTabLoadsRef.current.delete('fees')
    setDeferredPermitTabLoaded((current) => ({ ...current, fees: false }))
    setPermitFeesErrorMessage('')
    void loadDeferredPermitTab('fees', { force: true })
  }, [activePermitTabId, loadDeferredPermitTab])

  useEffect(() => {
    if (activePermitTabId === 'fees' || activePermitTabId === 'documents') {
      void loadDeferredPermitTab(activePermitTabId)
    }
  }, [activePermitTabId, loadDeferredPermitTab])

  const blanketOicPackageOptions = useMemo(
    () =>
      (tabsData?.packages ?? [])
        .map((row) => row.packageNumber)
        .filter(Boolean)
        .map((packageNumber) => ({
          value: packageNumber,
          label: formatPackageNumberLabel(packageNumber),
        })),
    [tabsData],
  )
  const selectedBlanketOicPackageNumber = blanketOicPackageOptions.some(
    (option) => option.value === selectedBlanketOicPackageNumberState,
  )
    ? selectedBlanketOicPackageNumberState
    : (blanketOicPackageOptions[0]?.value ?? '')

  const normalPermitPackageOptions = useMemo(
    () =>
      !blanketOicPermit
        ? (tabsData?.packages ?? [])
            .map((row) => row.packageNumber)
            .filter(Boolean)
            .map((packageNumber) => ({
              value: packageNumber,
              label: formatPackageNumberLabel(packageNumber),
            }))
        : [],
    [blanketOicPermit, tabsData],
  )
  const selectedNormalPermitPackageNumber = normalPermitPackageOptions.some(
    (option) => option.value === selectedNormalPermitPackageNumberState,
  )
    ? selectedNormalPermitPackageNumberState
    : (normalPermitPackageOptions[0]?.value ?? '')
  const selectedNormalPermitPackage = (tabsData?.packages ?? []).find(
    (row) => row.packageNumber === selectedNormalPermitPackageNumber,
  )
  const selectedNormalPermitPackageFeeSummary = (tabsData?.packageFeeSummaries ?? []).find(
    (summary) => summary.packageNumber === selectedNormalPermitPackageNumber,
  )
  const selectedBlanketOicPackage = (tabsData?.packages ?? []).find(
    (row) => row.packageNumber === selectedBlanketOicPackageNumber,
  )
  const selectedBlanketOicPackageFeeSummary = (tabsData?.packageFeeSummaries ?? []).find(
    (summary) => summary.packageNumber === selectedBlanketOicPackageNumber,
  )
  const selectedBlanketOicPackageHasScaleRows = (tabsData?.items ?? []).some(
    (item) => item.packageNumber === selectedBlanketOicPackageNumber,
  )

  const packageScopedItems = useMemo(() => {
    if (!tabsData) {
      return []
    }
    const selectedPackageNumber = detail?.blanketOic
      ? selectedBlanketOicPackageNumber
      : selectedNormalPermitPackageNumber
    return selectedPackageNumber
      ? tabsData.items.filter((row) => row.packageNumber === selectedPackageNumber)
      : tabsData.items
  }, [
    detail?.blanketOic,
    selectedBlanketOicPackageNumber,
    selectedNormalPermitPackageNumber,
    tabsData,
  ])

  const resolvedBlanketOicScaleForm = {
    ...boicScaleForm,
    packageNumber: selectedBlanketOicPackageNumber,
  }
  const resolvedBlanketOicScaleBaselineForm = {
    ...boicScaleBaselineForm,
    packageNumber: selectedBlanketOicPackageNumber,
  }
  const availablePermitApplicationOptions = useMemo(
    () =>
      availablePermitApplications.map((applicationNumber) => ({
        value: applicationNumber,
        label: applicationNumber,
      })),
    [availablePermitApplications],
  )
  const ministerialAvailablePermitApplicationItems = useMemo(
    (): PermitAvailableApplicationItem[] =>
      availablePermitApplicationItems ??
      availablePermitApplications.map((applicationNumber) => ({
        applicationNumber,
        disabled: false,
        disabledReason: '',
        unassignedPieces: null,
        unassignedVolume: null,
      })),
    [availablePermitApplicationItems, availablePermitApplications],
  )
  const selectedPermitApplicationToAdd =
    permitApplicationToAdd || (availablePermitApplicationOptions[0]?.value ?? '')
  const associatedPermitApplications =
    tabsData?.applications ?? EMPTY_PROVINCIAL_PERMIT_DETAIL_TABS.applications
  const permitApplicationNumberSummary =
    associatedPermitApplications.length > 0
      ? associatedPermitApplications.join(', ')
      : detail?.applicationNumber

  const permitFeeRows = tabsData?.fees ?? []
  const showMinistryFeeColumn = permitFeeRows.some((row) => row.ministryUser)
  const selectedPermitScaleTotalsByPackage = useMemo(() => {
    const totals = new Map<string, { pieces: number; volume: number }>()
    for (const row of tabsData?.items ?? []) {
      const included = ministerialScaleSelectionDraft?.[row.id] ?? row.includedInPermit
      if (!included || !row.packageNumber) continue
      const current = totals.get(row.packageNumber) ?? { pieces: 0, volume: 0 }
      totals.set(row.packageNumber, {
        pieces: current.pieces + row.pieces,
        volume: current.volume + row.volume,
      })
    }
    return totals
  }, [ministerialScaleSelectionDraft, tabsData?.items])
  const permitScaleEmpty =
    !!detail &&
    !blanketOicPermit &&
    !isPermitTablesLoading &&
    !permitTablesErrorMessage &&
    (tabsData?.packages.length ?? 0) === 0 &&
    packageScopedItems.length === 0

  const gbmsHistory = tabsData?.gbmsEvents ?? []

  const selectedPermitTabIndex = permitDetailTabs.findIndex(({ id }) => id === activePermitTabId)

  const hasPermitMutationPermission =
    canPerform('/filePermitUpload') ||
    canPerform('/fileInvoiceUpload') ||
    canPerform('savePermit') ||
    hasProvincialSubmitterRole(capabilities.roles) ||
    hasRole(capabilities.roles, 'ADMIN') ||
    hasRole(capabilities.roles, 'APPLICATION_APPROVER')
  const permitEditLocked = editContextLoaded && feeOverrideContext?.locked === true
  const permitEditLockMessage = permitEditLocked
    ? feeOverrideContext.lockMessage ||
      'This permit is currently locked for editing by another user.'
    : ''
  const permitEditContextUnavailableMessage =
    hasPermitMutationPermission && (editContextLoadFailed || permitDetailRefreshRequired)
      ? permitDetailRefreshRequired === 'saved'
        ? 'The permit was saved, but its current details could not be refreshed. Reload before making another change.'
        : permitDetailRefreshRequired === 'unconfirmed'
          ? 'Unable to confirm whether the changes were saved. Reload before making another change.'
          : 'Permit edit settings could not be loaded. Editing is unavailable until the data can be retrieved.'
      : ''
  const permitStatusCode = detail?.permitStatusCode?.trim().toUpperCase()
  const invoiceMaterialLocked = permitStatusCode === 'COM' || permitStatusCode === 'PPD'
  // Only a permit going outside Canada gets a GBMS invoice when it is completed.
  const savedPermitHasGbmsInvoice = detail?.destinationCountryCode?.trim().toUpperCase() !== 'CA'
  const currentBlanketOicRegionLookup =
    blanketOicRegionLookup?.key === blanketOicRegionLookupKey ? blanketOicRegionLookup : null
  const blanketOicExemptionRegionNumbers = currentBlanketOicRegionLookup?.regionNumbers ?? null
  const blanketOicRegionContextError = currentBlanketOicRegionLookup?.errorMessage ?? ''
  const blanketOicRegionContext = useMemo(() => {
    if (!blanketOicPermit || blanketOicExemptionRegionNumbers === null) {
      return null
    }
    return resolveBlanketOicRegionContext(
      permitRegionOptions.map((option) => ({ id: option.value, text: option.label })),
      blanketOicExemptionRegionNumbers,
    )
  }, [blanketOicExemptionRegionNumbers, blanketOicPermit, permitRegionOptions])
  const blanketOicRegionOptionsLoading =
    blanketOicPermit && blanketOicExemptionRegionNumbers === null
  const blanketOicRegionError =
    blanketOicRegionContextError || blanketOicRegionContext?.errorMessage || ''
  const blanketOicRegionSelectionUnavailable =
    blanketOicRegionOptionsLoading || !!blanketOicRegionError
  const requiredPermitOptionsMissing =
    !isPermitOptionsLoading &&
    !permitOptionsUnavailable &&
    (permitStatusOptions.length === 0 ||
      (blanketOicPermit &&
        !blanketOicRegionOptionsLoading &&
        (permitRegionOptions.length === 0 || !!blanketOicRegionError)))
  // Why the permit details can't be saved until their options are ready, or '' when they can.
  const permitOptionsSaveError =
    isPermitOptionsLoading ||
    permitOptionsUnavailable ||
    blanketOicRegionSelectionUnavailable ||
    requiredPermitOptionsMissing
      ? permitOptionsUnavailable
        ? SEARCH_OPTIONS_UNAVAILABLE_MESSAGE
        : blanketOicRegionOptionsLoading
          ? 'Blanket OIC region options are still loading.'
          : 'Required permit status or region options are not configured.'
      : ''
  const editablePermitStatusOptions = useMemo(() => {
    const currentStatusCode = permitStatusCode ?? ''
    const options = permitStatusOptions
      .filter((option) => {
        const statusCode = option.value.trim().toUpperCase()
        return (
          EDITABLE_PERMIT_STATUS_CODES.has(statusCode) ||
          (statusCode === SERVER_ASSIGNED_PAYMENT_PENDING_STATUS &&
            currentStatusCode === SERVER_ASSIGNED_PAYMENT_PENDING_STATUS)
        )
      })
      .map((option) => ({
        ...option,
        label: formatPermitStatus(option.value, option.label),
      }))
    if (
      currentStatusCode &&
      currentStatusCode !== 'EXP' &&
      !options.some((option) => option.value.trim().toUpperCase() === currentStatusCode)
    ) {
      options.push({
        value: currentStatusCode,
        label: formatPermitStatus(currentStatusCode, detail?.permitStatusDescription),
      })
    }
    return options
  }, [detail?.permitStatusDescription, permitStatusCode, permitStatusOptions])
  const editablePermitRegionOptions = useMemo(() => {
    const currentOrgUnitNumber = detailValue(detail?.orgUnitNumber).trim()
    if (blanketOicPermit) {
      if (!blanketOicRegionContext || blanketOicRegionError) {
        return []
      }
      const options = blanketOicRegionContext.options.map((option) => ({
        value: option.id,
        label: option.text,
      }))
      if (blanketOicRegionBoundToApplication) {
        return currentOrgUnitNumber
          ? [
              {
                value: currentOrgUnitNumber,
                label:
                  permitRegionOptions.find((option) => option.value === currentOrgUnitNumber)
                    ?.label ||
                  detail?.region?.trim() ||
                  currentOrgUnitNumber,
              },
            ]
          : []
      }
      if (
        !invoiceMaterialLocked ||
        !currentOrgUnitNumber ||
        options.some((option) => option.value === currentOrgUnitNumber)
      ) {
        return options
      }
      return [
        ...options,
        {
          value: currentOrgUnitNumber,
          label: detail?.region?.trim() || currentOrgUnitNumber,
        },
      ]
    }
    if (
      !currentOrgUnitNumber ||
      permitRegionOptions.some((option) => option.value === currentOrgUnitNumber)
    ) {
      return permitRegionOptions
    }
    return [
      ...permitRegionOptions,
      {
        value: currentOrgUnitNumber,
        label: detail?.region?.trim() || currentOrgUnitNumber,
      },
    ]
  }, [
    blanketOicPermit,
    blanketOicRegionBoundToApplication,
    blanketOicRegionContext,
    blanketOicRegionError,
    detail?.orgUnitNumber,
    detail?.region,
    invoiceMaterialLocked,
    permitRegionOptions,
  ])
  const permitExpired = permitStatusCode === 'EXP'
  // Writes also need the permit's region when the user's grant is regional.
  const permitOrgUnit = detail?.orgUnitNumber ?? null
  const canUploadPermitDocuments =
    permitExemptionContextReady &&
    canPerform('/filePermitUpload', permitOrgUnit) &&
    editContextLoaded &&
    !permitEditLocked
  const canMutatePermit =
    permitExemptionContextReady &&
    canPerform('savePermit', permitOrgUnit) &&
    editContextLoaded &&
    !permitEditLocked &&
    !permitExpired
  const permitCancelled = permitStatusCode === 'CAN'
  const provincialSubmitter = hasProvincialSubmitterRole(capabilities.roles)
  const submitterCompletedPermit = permitStatusCode === 'COM' && provincialSubmitter
  // A cancelled permit is read-only apart from its shipping details and documents.
  const canSavePermit =
    canMutatePermit && permitDetailsEditableInStatus(permitStatusCode, provincialSubmitter)
  // Provincial Submitters can't change the other port name once a permit is Payment pending, or
  // either port once it is Completed.
  const portOfExportLocked = permitCancelled || submitterCompletedPermit
  const otherPortOfExportLocked = invoiceMaterialLocked && provincialSubmitter
  const canReviewPermits = canPerform('/permitsReview', permitOrgUnit)
  // Provincial Submitters can change the status of a Payment pending permit.
  const canEditPermitStatus =
    canReviewPermits ||
    (provincialSubmitter && permitStatusCode === SERVER_ASSIGNED_PAYMENT_PENDING_STATUS)
  const canCorrectPermitSubmitDate = canSavePermit && canReviewPermits && permitStatusCode === 'ACT'
  const permitStatusSelectShown = canEditPermitStatus || !provincialSubmitter
  const canEditShipping = canMutatePermit
  const canEditPermitClients =
    canSavePermit && !invoiceMaterialLocked && (detail?.blanketOic === true || ministerialPermit)
  // A submitter whose client is neither the saved owner nor the saved agent reaches the permit only
  // through a linked application.
  const submitterClientNumber = provincialSubmitter
    ? (capabilities.forestClientNumber?.trim() ?? '')
    : ''
  const submitterClientIsPermitParty =
    submitterClientNumber !== '' &&
    [detail?.ownerClientNumber, detail?.applicantClientNumber].some(
      (clientNumber) =>
        !!clientNumber && clientLookupNumbersMatch(submitterClientNumber, clientNumber),
    )
  // A saved agent's client stays read-only; it can only be removed, and an agent added when there
  // is none. Both stay available while the permit is Payment pending, to the staff who can change
  // an applicant type and to Provincial Submitters whose client is the permit's owner or agent.
  const canChangePermitAgent =
    canSavePermit &&
    blanketOicPermit &&
    (!invoiceMaterialLocked || permitStatusCode === SERVER_ASSIGNED_PAYMENT_PENDING_STATUS) &&
    (provincialSubmitter
      ? submitterClientIsPermitParty
      : canPerform('/changeApplicantType', permitOrgUnit))
  const canEditPermitApplicant = canEditPermitClients || canChangePermitAgent
  const addingPermitAgent = canChangePermitAgent && !detail?.applicantClientNumber?.trim()
  const ownerEditMode = canEditPermitApplicant && isEditingPermitClients
  const hasVerifiedOwnerClientLocation = ownerClientLocations.some(
    (clientLocation) =>
      isSelectableClientLocation(clientLocation) &&
      clientLocation.locationCode === permitForm?.ownerClientLocation.trim(),
  )
  const hasVerifiedAgentClientLocation = agentClientLocations.some(
    (clientLocation) =>
      isSelectableClientLocation(clientLocation) &&
      clientLocation.locationCode === permitForm?.agentClientLocation.trim(),
  )
  const permitClientLookupCanSave =
    !isEditingPermitClients ||
    (!!permitForm?.ownerClientNumber.trim() &&
      hasVerifiedOwnerClientLocation &&
      !isOwnerClientLookupLoading &&
      !ownerClientLookupError &&
      (!agentUsed ||
        (usesReviewedPermitFlow && !canChangePermitAgent && !permitForm.agentClientNumber.trim()) ||
        (!!permitForm.agentClientNumber.trim() &&
          hasVerifiedAgentClientLocation &&
          !isAgentClientLookupLoading &&
          !agentClientLookupError)))
  const canEnterPaymentReceipt =
    canReviewPermits && permitStatusCode === 'PPD' && !detail?.receiptNumber?.trim()
  const canSendPermitApproval = canSavePermit && canReviewPermits && permitStatusCode === 'COM'
  const canRequestPermitReview =
    hasProvincialSubmitterRole(capabilities.roles) &&
    permitStatusCode === 'ACT' &&
    permitExemptionContextReady &&
    editContextLoaded &&
    !permitEditLocked &&
    !permitExpired &&
    !permitCancelled
  const readOnlyUser = isPureReadOnlyRole(capabilities.roles)
  const adminUser = hasRole(capabilities.roles, 'ADMIN')
  const hasDocumentActorRole =
    adminUser ||
    hasRole(capabilities.roles, 'APPLICATION_APPROVER') ||
    hasProvincialSubmitterRole(capabilities.roles)
  // Document deletion stays role-based, limited to the permit's region for regional grants; it
  // does not depend on holding the upload action.
  const canDeletePermitDocuments =
    permitExemptionContextReady &&
    editContextLoaded &&
    !permitEditLocked &&
    !!permitStatusCode &&
    withinRegions(allowedRegions(capabilities, '/filePermitUpload'), permitOrgUnit) &&
    (adminUser ||
      (hasDocumentActorRole &&
        !readOnlyUser &&
        (permitStatusCode === 'ACT' || permitStatusCode === 'EXP')))
  const canDeleteInvoiceDocuments =
    permitExemptionContextReady &&
    editContextLoaded &&
    !permitEditLocked &&
    withinRegions(allowedRegions(capabilities, '/fileInvoiceUpload'), permitOrgUnit) &&
    hasDocumentActorRole &&
    (adminUser || !readOnlyUser) &&
    permitStatusCode === 'ACT'
  // Scale rows and the permit's applications stay changeable while it is Payment pending.
  const scaleAttachmentLockedStatuses = new Set(['COM', 'EXP', 'CAN'])
  const feeOverrideLockedStatuses = new Set(['COM', 'PPD', 'EXP', 'CAN'])
  const canOpenPermitReport = canPerform('/permitReport') && permitStatusCode === 'COM'
  const permitTablesAvailable =
    !isPermitTablesLoading && tabsData !== null && !permitTablesErrorMessage
  const canRemovePermitApplications =
    ministerialScaleSelectionDraft === null &&
    permitTablesAvailable &&
    canSavePermit &&
    !!detail?.permitNumber &&
    !detail?.blanketOic &&
    !scaleAttachmentLockedStatuses.has(permitStatusCode ?? '')
  // Applications are added only while the permit is Active.
  const canAddPermitApplications = canRemovePermitApplications && permitStatusCode !== 'PPD'
  // A Ministerial permit's applications are ticked in Permit details edit mode and saved with it.
  // The table lists the applications on the permit and, while applications can be added, the ones
  // that can be.
  const ministerialApplicationRows = useMemo((): MinisterialApplicationRow[] => {
    if (!ministerialPermit) return []
    const totalsByApplication = new Map(
      (tabsData?.applicationTotals ?? []).map((totals) => [totals.applicationNumber, totals]),
    )
    const includedApplications = new Set(associatedPermitApplications)
    const includedRows = associatedPermitApplications.map((applicationNumber) => ({
      applicationNumber,
      included: true,
      pieces: totalsByApplication.get(applicationNumber)?.pieces ?? null,
      volume: totalsByApplication.get(applicationNumber)?.volume ?? null,
      disabled: false,
      disabledReason: '',
    }))
    const candidateRows =
      isMinisterialPermitEdit && canAddPermitApplications
        ? ministerialAvailablePermitApplicationItems
            .filter((item) => !includedApplications.has(item.applicationNumber))
            .map((item) => ({
              applicationNumber: item.applicationNumber,
              included: false,
              pieces: item.unassignedPieces,
              volume: item.unassignedVolume,
              disabled: item.disabled,
              disabledReason: item.disabledReason,
            }))
        : []
    return [...includedRows, ...candidateRows]
      .sort((first, second) =>
        compareApplicationNumbers(first.applicationNumber, second.applicationNumber),
      )
      .map((row) => ({
        ...row,
        checked: row.disabled
          ? row.included
          : (ministerialApplicationDraft[row.applicationNumber] ?? row.included),
      }))
  }, [
    associatedPermitApplications,
    canAddPermitApplications,
    isMinisterialPermitEdit,
    ministerialApplicationDraft,
    ministerialAvailablePermitApplicationItems,
    ministerialPermit,
    tabsData?.applicationTotals,
  ])
  const ministerialApplicationChanges = useMemo(
    () =>
      isMinisterialPermitEdit
        ? ministerialApplicationRows.filter((row) => row.checked !== row.included)
        : [],
    [isMinisterialPermitEdit, ministerialApplicationRows],
  )
  const ministerialApplicationSelectionDirty = ministerialApplicationChanges.length > 0
  // Current permit pieces and volume follow the ticks from the saved totals until Save. Total
  // volume remaining keeps its saved value until then.
  const ministerialDraftPermitTotals = useMemo(() => {
    if (!detail || ministerialApplicationChanges.length === 0) return null
    let pieces = detail.numberOfPieces ?? 0
    let volume = detail.permitVolume ?? 0
    for (const row of ministerialApplicationChanges) {
      const direction = row.checked ? 1 : -1
      pieces += direction * (row.pieces ?? 0)
      volume += direction * (row.volume ?? 0)
    }
    return { pieces, volume: Math.round(volume * 100) / 100 }
  }, [detail, ministerialApplicationChanges])
  const canEditNormalPermitScaleRows =
    permitTablesAvailable &&
    canSavePermit &&
    !detail?.blanketOic &&
    !scaleAttachmentLockedStatuses.has(permitStatusCode ?? '')
  const canDisplayNormalPermitScaleMembership = !detail?.blanketOic
  const canEditBlanketOicScaleRows =
    permitTablesAvailable &&
    canSavePermit &&
    !!detail?.blanketOic &&
    !scaleAttachmentLockedStatuses.has(permitStatusCode ?? '')
  const canEditBlanketOicPackages =
    permitTablesAvailable &&
    canSavePermit &&
    !!detail?.blanketOic &&
    !scaleAttachmentLockedStatuses.has(permitStatusCode ?? '')
  // INTENTIONAL_LEGACY_DIVERGENCE(PACKAGE_FIRST_ITEMS_WORKFLOW): Blanket OIC Summary of scale
  // entry remains hidden until its prerequisite package exists.
  const blanketOicPackageCreationRequired =
    permitTablesAvailable && !!detail?.blanketOic && (tabsData?.packages ?? []).length === 0
  const canEditFeeOverride =
    permitTablesAvailable &&
    canSavePermit &&
    canReviewPermits &&
    !feeOverrideLockedStatuses.has(permitStatusCode ?? '')
  const showReceiptNumber = !!detail?.receiptNumber?.trim() || feeOverrideContext?.interior === true
  const receiptNumberLocked = invoiceMaterialLocked && !canEnterPaymentReceipt
  const canEditReceiptNumber =
    canSavePermit && canReviewPermits && showReceiptNumber && !receiptNumberLocked
  const permitBaselineForm = useMemo(
    () => (detail ? buildPermitDetailForm(detail) : null),
    [detail],
  )
  const permitAgentToggleDirty =
    isEditingPermitForm &&
    (!usesReviewedPermitFlow || canChangePermitAgent) &&
    !!permitBaselineForm &&
    agentUsed !== Boolean(permitBaselineForm.agentClientNumber.trim())
  const permitDetailDirty =
    isEditingPermitForm &&
    !!permitForm &&
    !!permitBaselineForm &&
    (permitFormSectionChanged(permitForm, permitBaselineForm, false) || permitAgentToggleDirty)
  // Shipping edits start an empty country, transport type and port on the usual defaults. The
  // defaults count as the starting values; saved values are kept.
  const permitShippingBaselineForm = useMemo(
    () =>
      permitBaselineForm && shippingReferences
        ? withShippingDefaults(permitBaselineForm, shippingReferences, {
            portLocked: portOfExportLocked,
          })
        : permitBaselineForm,
    [permitBaselineForm, portOfExportLocked, shippingReferences],
  )
  const permitShippingDirty =
    isEditingShipping &&
    !!permitForm &&
    !!permitShippingBaselineForm &&
    permitFormSectionChanged(permitForm, permitShippingBaselineForm, true)
  // Save compares with the stored values, so defaults shown in an empty field are saved too.
  const permitShippingUnsaved =
    isEditingShipping &&
    !!permitForm &&
    !!permitBaselineForm &&
    permitFormSectionChanged(permitForm, permitBaselineForm, true)
  const permitStatusTransitionDraft =
    !!permitForm &&
    !!permitBaselineForm &&
    !['COM', 'PPD'].includes(permitBaselineForm.permitStatus.trim().toUpperCase()) &&
    ['COM', 'PPD'].includes(permitForm.permitStatus.trim().toUpperCase())
  const permitFormStatus = permitForm?.permitStatus.trim().toUpperCase() ?? ''
  // An Interior permit saved as Completed without a receipt is saved as Payment pending.
  const interiorCompleteWithoutReceipt =
    feeOverrideContext?.interior === true &&
    permitFormStatus === 'COM' &&
    !permitForm?.permitReceiptNo.trim()
  const savingPermitAsCancelled = permitFormStatus === 'CAN' && permitStatusCode !== 'CAN'
  const permitInvoicePolicyDirty =
    isEditingPermitForm &&
    !!permitForm &&
    !!permitBaselineForm &&
    (
      [
        'permitSubmitDate',
        'exemptionNumber',
        'orgUnitNumber',
        'ownerClientNumber',
        'ownerClientLocation',
        'agentClientNumber',
        'agentClientLocation',
      ] as PermitDetailFormField[]
    ).some((field) => permitForm[field] !== permitBaselineForm[field])
  const permitFeeOverrideDirty =
    isEditingFeeOverride &&
    !!feeOverrideForm &&
    !!feeOverrideContext &&
    !formValuesEqual(feeOverrideForm, feeOverrideContext)
  const ministerialScaleSelectionChanges = (tabsData?.items ?? []).filter(
    (row) =>
      ministerialScaleSelectionDraft?.[row.id] !== undefined &&
      ministerialScaleSelectionDraft[row.id] !== row.includedInPermit,
  )
  const ministerialScaleSelectionDirty = ministerialScaleSelectionChanges.length > 0
  const blanketOicPackageDirty =
    canEditBlanketOicPackages && !formValuesEqual(boicPackageForm, boicPackageBaselineForm)
  const blanketOicScaleDirty =
    canEditBlanketOicScaleRows &&
    !formValuesEqual(resolvedBlanketOicScaleForm, resolvedBlanketOicScaleBaselineForm)
  const permitPanelsDirty =
    blanketOicPackageDirty || blanketOicScaleDirty || permitDocumentUploadDirty
  const permitPanelOpen =
    isCreatingBoicPackage ||
    editingBoicPackageNumber !== null ||
    isAddingBoicScale ||
    isEditingPermitDocuments
  const isPermitDirty =
    ministerialScaleSelectionDirty ||
    ministerialApplicationSelectionDirty ||
    permitDetailDirty ||
    permitShippingDirty ||
    permitFeeOverrideDirty ||
    permitPanelsDirty
  const isPermitBusy =
    isSavingPermit ||
    isSavingShipping ||
    isSavingFeeOverride ||
    isRefreshingPermitForEdit ||
    isSavingBoicPackage ||
    isSavingBoicScale ||
    isUpdatingScaleId !== null ||
    isSavingScaleSelection ||
    isDeletingBoicScaleId !== null ||
    isDeletingBoicPackageNumber !== null ||
    isSavingPermitApplication ||
    isRemovingPermitApplication !== null ||
    isRemovingDocumentId !== null ||
    permitDocumentUploadBusy
  // A Ministerial permit's Save first saves its application changes.
  const isSavingPermitDetails = isSavingPermit || isSavingPermitApplication
  const blanketOicPackageEditorOpen = isCreatingBoicPackage || editingBoicPackageNumber !== null
  const blanketOicPackageActionsDisabled =
    isSavingBoicScale ||
    isDeletingBoicScaleId !== null ||
    isSavingBoicPackage ||
    isDeletingBoicPackageNumber !== null
  // A new permit's Shipping tab saves the whole permit, as its other tabs do.
  const editingNewPermit = permitEditSection === 'newPermit'
  // Switching package while a scale change saves would show rows that are about to change.
  const normalPermitPackageSelectionBusy = isUpdatingScaleId !== null || isSavingScaleSelection
  const blanketOicScaleActionsDisabled =
    isSavingBoicScale ||
    isSavingBoicPackage ||
    isDeletingBoicScaleId !== null ||
    isDeletingBoicPackageNumber !== null
  // The page stays usable beside a side panel. Closing or replacing a panel with entered data asks
  // first.
  const { confirmDiscard: confirmPanelDiscard, discardModal: panelDiscardModal } = useDiscardPrompt(
    blanketOicPackageDirty || blanketOicScaleDirty,
    undefined,
    () => {
      const active = document.activeElement
      if (
        active instanceof HTMLElement &&
        active !== document.body &&
        active.isConnected &&
        active.getAttribute('role') !== 'option'
      )
        return active
      return document.querySelector<HTMLElement>(
        isAddingBoicScale ? '#boicScaleTimberMark' : '#boicPackageNumber',
      )
    },
  )
  const permitReviewReady =
    canRequestPermitReview &&
    permitStatusCode === 'ACT' &&
    !isPermitTablesLoading &&
    !!tabsData &&
    // A Blanket OIC permit's application comes with its package.
    (detail?.blanketOic ? !!detail.oicApplicationNumber : tabsData.applications.length > 0) &&
    tabsData.packages.length > 0 &&
    tabsData.items.length > 0 &&
    !!permitBaselineForm &&
    !shippingFieldsMissing(permitBaselineForm)
  const totalFeeVolume = tabsData?.totalFeeVolume
  const calculatedPermitFee = (tabsData?.fees ?? []).reduce((total, row) => total + row.amount, 0)
  // A fee row without an amount means the permit's calculated fee has no amount either.
  const permitFeesMasked = (tabsData?.fees ?? []).some((row) => !row.amountDisplay.trim())
  const feeSummaryStatus =
    permitTablesErrorMessage || permitFeesErrorMessage
      ? 'Unavailable'
      : deferredPermitTabLoading.fees
        ? 'Loading…'
        : deferredPermitTabLoaded.fees
          ? null
          : '—'
  // An ordinary permit keeps its receipt number and fee override controls while the user can edit
  // them; a Ministerial permit shows the empty state regardless.
  const permitFeeControlsAvailable =
    !ministerialPermit && (canEditReceiptNumber || canEditFeeOverride)
  const permitFeeShellEmpty =
    !!detail &&
    !blanketOicPermit &&
    !permitFeeControlsAvailable &&
    !isPermitTablesLoading &&
    feeSummaryStatus === null &&
    !!tabsData &&
    tabsData.applications.length === 0 &&
    tabsData.packages.length === 0 &&
    tabsData.items.length === 0 &&
    tabsData.fees.length === 0 &&
    !detail?.receiptNumber?.trim() &&
    !feeOverrideContext?.overrideEnabled &&
    !feeOverrideContext?.overrideFee.trim() &&
    !feeOverrideContext?.overrideComment.trim()
  const reloadPermitTabs = useCallback(async () => {
    const resolvedPermitNumber = detail?.permitNumber
      ? String(detail.permitNumber)
      : (permitNumber ?? '')
    if (!resolvedPermitNumber || !detail) {
      return
    }

    const reloadFees =
      loadedDeferredPermitTabsRef.current.has('fees') ||
      deferredPermitTabLoadsRef.current.has('fees')
    const onSamePermit = beginPermitRouteWork()
    beginPermitGbmsRequest()
    setIsPermitTablesLoading(true)
    try {
      const tabsResult = await fetchProvincialPermitDetailCoreTabs({
        permitNumber: resolvedPermitNumber,
        receiptNumber: detail.receiptNumber,
        blanketOic: detail.blanketOic,
      })
      if (!onSamePermit()) return
      setTabsData(tabsResult)
      setPermitTablesErrorMessage('')
      loadPermitGbmsEvents({
        permitNumber: resolvedPermitNumber,
        receiptNumber: detail.receiptNumber,
        blanketOic: detail.blanketOic,
      })
      if (
        reloadFees ||
        loadedDeferredPermitTabsRef.current.has('fees') ||
        deferredPermitTabLoadsRef.current.has('fees')
      ) {
        deferredPermitTabLoadsRef.current.delete('fees')
        await loadDeferredPermitTab('fees', {
          force: true,
          packageNumbers: tabsResult.packages.map((row) => row.packageNumber),
        })
      }
    } finally {
      if (onSamePermit()) setIsPermitTablesLoading(false)
    }
  }, [
    beginPermitGbmsRequest,
    beginPermitRouteWork,
    detail,
    loadDeferredPermitTab,
    loadPermitGbmsEvents,
    permitNumber,
  ])

  // Returns the permit as it was read again, or null when the page has moved to another permit.
  const reloadPermitScaleState = useCallback(async (): Promise<ProvincialPermitDetail | null> => {
    const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
    if (!resolvedPermitNumber) {
      return null
    }

    const exemptionNumber = detail?.exemptionNumber
    const onSamePermit = beginPermitRouteWork()
    const [, refreshedDetail, refreshedExemptionContext] = await Promise.all([
      reloadPermitTabs(),
      fetchProvincialPermitDetail(resolvedPermitNumber),
      exemptionNumber
        ? fetchProvincialPermitExemptionContext(exemptionNumber)
        : Promise.resolve(null),
    ])
    if (!onSamePermit()) return null
    if (!refreshedDetail) {
      throw new Error(`No provincial permit found for ${resolvedPermitNumber}.`)
    }

    setDetail((current) =>
      current
        ? {
            ...current,
            permitVolume: refreshedDetail.permitVolume,
            numberOfPieces: refreshedDetail.numberOfPieces,
            approvedExemptionVolume:
              refreshedExemptionContext?.approvedExemptionVolume ?? current.approvedExemptionVolume,
            exemptionVolumeRemaining:
              refreshedExemptionContext?.exemptionVolumeRemaining ??
              current.exemptionVolumeRemaining,
          }
        : refreshedDetail,
    )
    setPermitForm((current) =>
      current
        ? {
            ...current,
            permitTotalVolume: formatVolumeInput(refreshedDetail.permitVolume),
            permitNumberOfPieces: numericDetailValue(refreshedDetail.numberOfPieces),
          }
        : buildPermitDetailForm(refreshedDetail),
    )
    return refreshedDetail
  }, [
    beginPermitRouteWork,
    detail?.exemptionNumber,
    detail?.permitNumber,
    permitNumber,
    reloadPermitTabs,
  ])

  const reloadAvailablePermitApplications = useCallback(async () => {
    const isLatestRequest = beginAvailablePermitApplicationsRequest()
    // A Ministerial draft keeps the ticks of rows that are still listed: the applications on the
    // permit and the candidates that can still be ticked.
    const includedApplications = new Set(associatedPermitApplications)
    if (!canAddPermitApplications || !detail?.exemptionNumber) {
      if (isLatestRequest()) {
        setAvailablePermitApplications([])
        setAvailablePermitApplicationItems(null)
        setPermitApplicationToAdd('')
        setMinisterialApplicationDraft((current) =>
          withListedApplicationDraft(current, includedApplications),
        )
        setHasLoadedAvailablePermitApplications(false)
        setIsLoadingAvailableApplications(false)
        setAvailablePermitApplicationsError('')
      }
      return
    }

    setAvailablePermitApplicationsError('')
    setIsLoadingAvailableApplications(true)
    try {
      const result = await fetchAvailablePermitApplications(
        detail.exemptionNumber,
        associatedPermitApplications,
      )
      if (!isLatestRequest()) return
      setAvailablePermitApplications(result.applicationList)
      setAvailablePermitApplicationItems(result.applicationItems ?? null)
      setPermitApplicationToAdd((current) =>
        result.applicationList.includes(current) ? current : '',
      )
      const listedApplications = new Set([
        ...includedApplications,
        ...(result.applicationItems
          ? result.applicationItems
              .filter((item) => !item.disabled)
              .map((item) => item.applicationNumber)
          : result.applicationList),
      ])
      setMinisterialApplicationDraft((current) =>
        withListedApplicationDraft(current, listedApplications),
      )
      setHasLoadedAvailablePermitApplications(true)
    } catch (error) {
      if (!isLatestRequest()) return
      console.error(error)
      setAvailablePermitApplications([])
      setAvailablePermitApplicationItems(null)
      setMinisterialApplicationDraft((current) =>
        withListedApplicationDraft(current, includedApplications),
      )
      setHasLoadedAvailablePermitApplications(false)
      setAvailablePermitApplicationsError('Applications could not be loaded. Try again.')
    } finally {
      if (isLatestRequest()) {
        setIsLoadingAvailableApplications(false)
      }
    }
  }, [
    associatedPermitApplications,
    beginAvailablePermitApplicationsRequest,
    canAddPermitApplications,
    detail?.exemptionNumber,
  ])

  // Each time a Ministerial permit's details open for editing, its ticks start from the saved
  // permit and its candidates are listed afresh. Outside edit mode the draft and candidates are
  // not shown or saved.
  const resetMinisterialApplicationSelection = () => {
    beginAvailablePermitApplicationsRequest()
    setMinisterialApplicationDraft({})
    setAvailablePermitApplications([])
    setAvailablePermitApplicationItems(null)
    setHasLoadedAvailablePermitApplications(false)
    setIsLoadingAvailableApplications(false)
    setAvailablePermitApplicationsError('')
  }

  const loadAvailablePermitApplicationsOnFocus = useCallback(() => {
    if (hasLoadedAvailablePermitApplications || isLoadingAvailableApplications) {
      return
    }
    void reloadAvailablePermitApplications()
  }, [
    hasLoadedAvailablePermitApplications,
    isLoadingAvailableApplications,
    reloadAvailablePermitApplications,
  ])
  useEffect(() => {
    if (
      isMinisterialPermitEdit &&
      canAddPermitApplications &&
      !hasLoadedAvailablePermitApplications &&
      !isLoadingAvailableApplications &&
      !availablePermitApplicationsError
    ) {
      void reloadAvailablePermitApplications()
    }
  }, [
    availablePermitApplicationsError,
    canAddPermitApplications,
    hasLoadedAvailablePermitApplications,
    isLoadingAvailableApplications,
    isMinisterialPermitEdit,
    reloadAvailablePermitApplications,
  ])
  const completingPermit = permitForm?.permitStatus.trim().toUpperCase() === 'COM'
  // A Payment pending permit saved without a request total may keep that total blank.
  const requiresOicRequestLimit = (savedLimit: number | null | undefined) =>
    blanketOicPermit && (!invoiceMaterialLocked || completingPermit || savedLimit != null)
  const requiresOicRequestPieces = requiresOicRequestLimit(detail?.oicRequestPieces)
  const requiresOicRequestVolume = requiresOicRequestLimit(detail?.oicRequestVolume)
  const requiresPositiveOicRequestLimits = blanketOicPermit && completingPermit
  const requiresPermitCompletionDates = completingPermit
  const requiresCompletionSubmitDate =
    requiresPermitCompletionDates && ['ACT', 'CAN'].includes(permitStatusCode ?? '')
  const permitFieldErrors = useMemo<FieldErrors<PermitDetailFormField>>(() => {
    if (!permitForm) {
      return {}
    }

    return {
      permitNumber: requiredFieldError(permitForm.permitNumber, 'Permit number') ?? undefined,
      permitStatus: requiredFieldError(permitForm.permitStatus, 'Permit status') ?? undefined,
      orgUnitNumber: blanketOicPermit
        ? firstValidationError(
            () => requiredFieldError(permitForm.orgUnitNumber, 'Region'),
            () => integerFieldError(permitForm.orgUnitNumber, 'Region'),
            () => positiveNumericFieldError(permitForm.orgUnitNumber),
            () =>
              !invoiceMaterialLocked &&
              !blanketOicRegionOptionsLoading &&
              !blanketOicRegionError &&
              !editablePermitRegionOptions.some(
                (option) => option.value === permitForm.orgUnitNumber.trim(),
              )
                ? 'Select a region in the exemption area.'
                : null,
          )
        : undefined,
      permitIssueDate:
        firstValidationError(
          () =>
            requiresPermitCompletionDates
              ? requiredFieldError(permitForm.permitIssueDate, 'Issued date')
              : null,
          () => isoDateFieldError(permitForm.permitIssueDate),
        ) ?? undefined,
      permitExpiryDate:
        firstValidationError(
          () =>
            requiresPermitCompletionDates
              ? requiredFieldError(permitForm.permitExpiryDate, 'Expiry date')
              : null,
          () => isoDateFieldError(permitForm.permitExpiryDate),
        ) ?? undefined,
      permitSubmitDate:
        firstValidationError(
          () =>
            requiresCompletionSubmitDate
              ? requiredFieldError(permitForm.permitSubmitDate, 'Submit date')
              : null,
          () => isoDateFieldError(permitForm.permitSubmitDate),
        ) ?? undefined,
      permitRequestDate: undefined,
      permitReceiptNo:
        firstValidationError(
          () =>
            isStorableText(permitForm.permitReceiptNo, detail?.receiptNumber)
              ? null
              : 'Receipt number contains unsupported characters. Use unaccented letters, numbers, spaces, or standard punctuation.',
          () => maxLengthFieldError(permitForm.permitReceiptNo, 50, 'Receipt number'),
        ) ?? undefined,
      permitRemarks:
        firstValidationError(
          () =>
            isStorableText(permitForm.permitRemarks, detail?.remarks)
              ? null
              : 'Permit remarks contain unsupported characters. Use unaccented letters, numbers, spaces, or standard punctuation.',
          () =>
            maxLengthFieldError(
              permitForm.permitRemarks,
              MAX_PERMIT_REMARKS_LENGTH,
              'Permit remarks',
            ),
        ) ?? undefined,
      estimatedShippingDate: firstValidationError(
        () => requiredFieldError(permitForm.estimatedShippingDate, 'Estimated shipping date'),
        () => isoDateFieldError(permitForm.estimatedShippingDate),
      ),
      destinationCompanyName: permitForm.destinationCompanyName.trim()
        ? (requiredMaxLengthFieldError(permitForm.destinationCompanyName, 52, 'Purchaser') ??
          undefined)
        : 'Purchaser is required. Enter company name.',
      destinationCountry:
        requiredExactLengthFieldError(
          permitForm.destinationCountry,
          2,
          'Final destination country',
        ) ?? undefined,
      transportType:
        requiredExactLengthFieldError(permitForm.transportType, 1, 'Transport type') ?? undefined,
      transportName:
        requiredMaxLengthFieldError(permitForm.transportName, 26, 'Transport name') ?? undefined,
      portOfExport:
        requiredExactLengthFieldError(permitForm.portOfExport, 2, 'Customs port of export') ??
        undefined,
      otherPortOfExport:
        permitForm.portOfExport.trim().toUpperCase() === 'OT'
          ? (requiredMaxLengthFieldError(
              permitForm.otherPortOfExport,
              34,
              'Other port of export name',
            ) ?? undefined)
          : undefined,
      permitTotalVolume:
        numericFieldError(permitForm.permitTotalVolume, 'Current permit volume') ?? undefined,
      permitNumberOfPieces: permitForm.permitNumberOfPieces.trim()
        ? (integerFieldError(permitForm.permitNumberOfPieces, 'Current permit pieces') ?? undefined)
        : undefined,
      oicPermitTotalPieces: blanketOicPermit
        ? firstValidationError(
            () =>
              requiresOicRequestPieces
                ? requiredFieldError(permitForm.oicPermitTotalPieces, 'Permit request pieces')
                : null,
            () =>
              permitForm.oicPermitTotalPieces.trim()
                ? integerFieldError(permitForm.oicPermitTotalPieces, 'Permit request pieces')
                : null,
            () =>
              requiresPositiveOicRequestLimits
                ? positiveNumericFieldError(permitForm.oicPermitTotalPieces)
                : null,
            () =>
              maxNumericValueFieldError(
                permitForm.oicPermitTotalPieces,
                MAX_OIC_REQUEST_PIECES,
                'Permit request pieces',
              ),
          )
        : undefined,
      oicPermitTotalVolume: blanketOicPermit
        ? firstValidationError(
            () =>
              requiresOicRequestVolume
                ? requiredFieldError(permitForm.oicPermitTotalVolume, 'Permit request volume')
                : null,
            () => oicRequestVolumeFormatError(permitForm.oicPermitTotalVolume),
            () =>
              requiresPositiveOicRequestLimits
                ? positiveNumericFieldError(permitForm.oicPermitTotalVolume)
                : null,
            () =>
              maxLengthFieldError(
                permitForm.oicPermitTotalVolume,
                MAX_OIC_REQUEST_VOLUME_LENGTH,
                'Permit request volume',
              ),
          )
        : undefined,
    }
  }, [
    blanketOicPermit,
    blanketOicRegionError,
    blanketOicRegionOptionsLoading,
    detail?.receiptNumber,
    detail?.remarks,
    editablePermitRegionOptions,
    invoiceMaterialLocked,
    requiresPositiveOicRequestLimits,
    permitForm,
    requiresCompletionSubmitDate,
    requiresPermitCompletionDates,
    requiresOicRequestPieces,
    requiresOicRequestVolume,
  ])
  const hasPermitValidationError = Object.entries(permitFieldErrors).some(
    ([field, error]) => !!error && !SHIPPING_PERMIT_FIELDS.has(field as PermitDetailFormField),
  )
  const hasShippingValidationError = Object.entries(permitFieldErrors).some(
    ([field, error]) => !!error && SHIPPING_PERMIT_FIELDS.has(field as PermitDetailFormField),
  )
  const permitTabErrorCounts = useMemo(() => {
    const counts: Partial<Record<PermitDetailTabId, number>> = {}
    for (const [field, error] of Object.entries(permitFieldErrors)) {
      if (!error) continue
      const tab = permitFieldTab(field as PermitDetailFormField)
      counts[tab] = (counts[tab] ?? 0) + 1
    }
    return counts
  }, [permitFieldErrors])
  // Every permit save needs these Shipping fields, including a save from another tab.
  const shippingRequiredFieldsMissing = !!permitForm && shippingFieldsMissing(permitForm)
  const permitFieldError = (field: PermitDetailFormField): string | undefined => {
    if (!showPermitValidationErrors) return undefined
    if (
      isEditingPermitClients &&
      field === 'ownerClientLocation' &&
      !hasVerifiedOwnerClientLocation
    )
      return 'Select a client location'
    if (
      isEditingPermitClients &&
      field === 'agentClientNumber' &&
      agentUsed &&
      !permitForm?.agentClientNumber.trim()
    )
      return 'Select a client'
    if (
      isEditingPermitClients &&
      field === 'agentClientLocation' &&
      agentUsed &&
      !hasVerifiedAgentClientLocation
    )
      return 'Select a client location'
    return fieldErrorText(permitFieldErrors[field])
  }

  const withPermitIssueDate = (current: PermitDetailForm, issueDate: string): PermitDetailForm => {
    const savedExpiryDate = detailValue(detail?.expiryDate)
    const keepsSavedExpiry = !!savedExpiryDate && current.permitExpiryDate === savedExpiryDate
    return {
      ...current,
      permitIssueDate: issueDate,
      permitExpiryDate: keepsSavedExpiry
        ? current.permitExpiryDate
        : permitExpiryDateAfterIssueDateChange({
            previousIssueDate: current.permitIssueDate,
            issueDate,
            submitDate: current.permitSubmitDate,
            expiryDate: current.permitExpiryDate,
          }),
    }
  }

  const setPermitFormField = (field: PermitDetailFormField, value: string): void => {
    setPermitForm((current) => {
      if (!current) return current
      if (field === 'permitSubmitDate' && !detail?.blanketOic) {
        return { ...current, permitSubmitDate: value, permitRequestDate: value }
      }
      return { ...current, [field]: value }
    })
  }

  // Leaving Receipt number with a new receipt issues a permit that has applications today, as
  // legacy's change event did.
  const fillIssueDateFromReceipt = (): void => {
    if (
      invoiceMaterialLocked ||
      !permitTablesAvailable ||
      associatedPermitApplications.length === 0
    ) {
      return
    }
    const savedReceipt = detailValue(detail?.receiptNumber).trim()
    setPermitForm((current) => {
      const receipt = current?.permitReceiptNo.trim() ?? ''
      if (!current || !receipt || receipt === savedReceipt || current.permitIssueDate.trim()) {
        return current
      }
      return withPermitIssueDate(current, formatBusinessIsoDate())
    })
  }

  // Legacy capped at the exemption expiry only when creating; a saved permit gets the full 180 days.
  const fillBlankPermitExpiryDate = (): void => {
    setPermitForm((current) => {
      if (!current) return current
      const permitExpiryDate = defaultPermitExpiryDate({
        issueDate: current.permitIssueDate,
        submitDate: current.permitSubmitDate,
        expiryDate: current.permitExpiryDate,
      })
      return permitExpiryDate ? { ...current, permitExpiryDate } : current
    })
  }

  const setPermitIssueDate = (issueDate: string): void => {
    setPermitForm((current) => (current ? withPermitIssueDate(current, issueDate) : current))
  }

  const resetPermitClientLookup = (kind: PermitClientKind): void => {
    const requestRef = kind === 'owner' ? ownerClientLookupRequestRef : agentClientLookupRequestRef
    requestRef.current += 1
    if (kind === 'owner') {
      setOwnerEditClientData(null)
      setOwnerClientLocations([])
      setIsOwnerClientLookupLoading(false)
      setOwnerClientLookupError('')
      return
    }
    setAgentEditClientData(null)
    setAgentClientLocations([])
    setIsAgentClientLookupLoading(false)
    setAgentClientLookupError('')
  }

  const loadPermitClientData = async (
    kind: PermitClientKind,
    clientNumber: string,
    locationCode: string,
    lookupContext: PermitClientLookupContext,
  ): Promise<void> => {
    const normalizedClientNumber = clientNumber.trim()
    const normalizedLocationCode = locationCode.trim()
    const requestRef = kind === 'owner' ? ownerClientLookupRequestRef : agentClientLookupRequestRef
    const requestId = ++requestRef.current
    const { clientNumber: clientNumberField, location: locationField } = permitClientFields(kind)
    const setClientData = kind === 'owner' ? setOwnerEditClientData : setAgentEditClientData
    const setLoading =
      kind === 'owner' ? setIsOwnerClientLookupLoading : setIsAgentClientLookupLoading
    const setError = kind === 'owner' ? setOwnerClientLookupError : setAgentClientLookupError

    setError('')
    setClientData(null)
    if (!/^\d{1,8}$/.test(normalizedClientNumber) || !normalizedLocationCode) {
      setLoading(false)
      return
    }

    setLoading(true)
    try {
      const clientData = await fetchApplicationClientData(
        normalizedClientNumber,
        normalizedLocationCode,
        lookupContext,
      )
      if (requestRef.current !== requestId) return
      setClientData(clientData)
      const confirmedClientNumber = clientData?.clientNumber.trim() || normalizedClientNumber
      setPermitForm((current) => {
        if (
          !current ||
          !clientLookupNumbersMatch(current[clientNumberField], normalizedClientNumber) ||
          current[locationField].trim() !== normalizedLocationCode
        ) {
          return current
        }
        return current[clientNumberField] === confirmedClientNumber
          ? current
          : { ...current, [clientNumberField]: confirmedClientNumber }
      })
    } catch (error) {
      if (requestRef.current !== requestId) return
      console.error(error)
      setError(CLIENT_LOOKUP_UNAVAILABLE_MESSAGE)
    } finally {
      if (requestRef.current === requestId) {
        setLoading(false)
      }
    }
  }

  const loadPermitClientLocations = useCallback(
    async (
      kind: PermitClientKind,
      clientNumber: string,
      currentLocationCode: string,
      lookupContext: PermitClientLookupContext,
    ): Promise<void> => {
      const normalizedClientNumber = clientNumber.trim()
      const requestRef =
        kind === 'owner' ? ownerClientLookupRequestRef : agentClientLookupRequestRef
      const requestId = ++requestRef.current
      const { clientNumber: clientNumberField, location: locationField } = permitClientFields(kind)
      const setLocations = kind === 'owner' ? setOwnerClientLocations : setAgentClientLocations
      const setClientData = kind === 'owner' ? setOwnerEditClientData : setAgentEditClientData
      const setLoading =
        kind === 'owner' ? setIsOwnerClientLookupLoading : setIsAgentClientLookupLoading
      const setError = kind === 'owner' ? setOwnerClientLookupError : setAgentClientLookupError

      setError('')
      setClientData(null)
      setLocations([])
      if (!/^\d{1,8}$/.test(normalizedClientNumber)) {
        setLoading(false)
        setError('Enter a client number containing 1 to 8 digits.')
        setPermitForm((current) =>
          current && clientLookupNumbersMatch(current[clientNumberField], normalizedClientNumber)
            ? { ...current, [locationField]: '' }
            : current,
        )
        return
      }

      setLoading(true)
      try {
        const locations = await fetchApplicationClientLocations(
          normalizedClientNumber,
          kind,
          '',
          lookupContext.counterpartyClientNumber,
        )
        if (requestRef.current !== requestId) return
        const selectedLocationCode = resolveClientLocationCode(locations, currentLocationCode)
        setLocations(locations)
        setPermitForm((current) => {
          if (
            !current ||
            !clientLookupNumbersMatch(current[clientNumberField], normalizedClientNumber)
          ) {
            return current
          }
          return current[locationField] === selectedLocationCode
            ? current
            : { ...current, [locationField]: selectedLocationCode }
        })
        if (!locations.some(isSelectableClientLocation)) {
          setError('No verified locations were found for this client.')
          return
        }
        if (selectedLocationCode) {
          const clientData = await fetchApplicationClientData(
            normalizedClientNumber,
            selectedLocationCode,
            lookupContext,
          )
          if (requestRef.current !== requestId) return
          setClientData(clientData)
          const confirmedClientNumber = clientData?.clientNumber.trim() || normalizedClientNumber
          setPermitForm((current) => {
            if (
              !current ||
              !clientLookupNumbersMatch(current[clientNumberField], normalizedClientNumber) ||
              current[locationField] !== selectedLocationCode
            ) {
              return current
            }
            return current[clientNumberField] === confirmedClientNumber
              ? current
              : { ...current, [clientNumberField]: confirmedClientNumber }
          })
        }
      } catch (error) {
        if (requestRef.current !== requestId) return
        console.error(error)
        setError(CLIENT_LOOKUP_UNAVAILABLE_MESSAGE)
      } finally {
        if (requestRef.current === requestId) {
          setLoading(false)
        }
      }
    },
    [],
  )

  const setPermitClientNumber = (kind: PermitClientKind, value: string): void => {
    const { clientNumber, location } = permitClientFields(kind)
    resetPermitClientLookup(kind)
    setPermitForm((current) =>
      current ? { ...current, [clientNumber]: value, [location]: '' } : current,
    )
  }

  const setPermitClientLocation = (kind: PermitClientKind, value: string): void => {
    const { clientNumber, location } = permitClientFields(kind)
    const clientNumberValue = permitForm?.[clientNumber] ?? ''
    setPermitForm((current) => (current ? { ...current, [location]: value } : current))
    void loadPermitClientData(
      kind,
      clientNumberValue,
      value,
      permitClientLookupContext(
        kind,
        detail?.permitNumber ?? permitNumber,
        permitForm?.ownerClientNumber,
        permitForm?.agentClientNumber,
      ),
    )
  }

  const setPermitAgentUsed = (checked: boolean): void => {
    setAgentUsed(checked)
    if (!checked) {
      resetPermitClientLookup('agent')
      setPermitForm((current) =>
        current ? { ...current, agentClientNumber: '', agentClientLocation: '' } : current,
      )
      return
    }
    // Ticking the box again brings back a saved Blanket OIC agent.
    if (usesReviewedPermitFlow && detail?.applicantClientNumber?.trim()) {
      const agentClientNumber = detail.applicantClientNumber
      const agentClientLocation = detailValue(detail.agentClientLocationCode)
      setPermitForm((current) =>
        current ? { ...current, agentClientNumber, agentClientLocation } : current,
      )
      void loadPermitClientLocations(
        'agent',
        agentClientNumber,
        agentClientLocation,
        permitClientLookupContext(
          'agent',
          detail.permitNumber,
          permitForm?.ownerClientNumber ?? detail.ownerClientNumber,
          agentClientNumber,
        ),
      )
    }
  }

  const resetPermitFormSection = useCallback(
    (shippingFields: boolean): void => {
      const savedForm = shippingFields ? permitShippingBaselineForm : permitBaselineForm
      if (savedForm) {
        setPermitForm((current) => mergePermitFormSection(current, savedForm, shippingFields))
      }

      setShowPermitValidationErrors(false)
    },
    [permitBaselineForm, permitShippingBaselineForm],
  )

  const preparePermitClientEdit = (): void => {
    if (!detail) return
    resetPermitFormSection(false)
    setAgentUsed(Boolean(detail.applicantClientNumber?.trim()))
    loadSavedPermitClientLocations(detail, loadPermitClientLocations)
  }

  useEffect(() => {
    if (
      !isNewlyCreatedBlanketOicPermitNavigation(location.state) ||
      !detail ||
      String(detail.permitNumber) !== permitNumber
    ) {
      return
    }
    // The permit loads before its exemption context, and only that context says whether it is
    // Blanket OIC; keep the one-time signal until the context has been merged in.
    if (detail.exemptionNumber && !hasPermitExemptionContext(detail)) {
      return
    }

    if (detail.blanketOic && location.state.blanketOicPermitCreated === permitNumber) {
      // Keep the one-time notice visible after consuming its navigation signal.
      // eslint-disable-next-line @eslint-react/set-state-in-effect
      setActionResult({
        kind: 'success',
        title: 'The permit was saved.',
        message: '',
      })
      // The create page's Save button is gone, so focus starts again at the new permit's title.
      // eslint-disable-next-line @eslint-react/set-state-in-effect
      setFocusCreatedPermitTitle(true)
    }
    const remainingState: Record<string, unknown> = { ...location.state }
    delete remainingState.blanketOicPermitCreated
    navigate(locationPath(location), { replace: true, state: remainingState })
  }, [detail, location, navigate, permitNumber])

  useEffect(() => {
    const openNewlyCreatedMinisterialPermit = async (): Promise<void> => {
      const routeKey = `${location.key}:${permitNumber ?? ''}`
      if (
        !isNewlyCreatedPermitNavigation(location.state) ||
        !ministerialPermit ||
        !canSavePermit ||
        !detail ||
        // Shipping opens with its defaults, so it waits for the shipping options.
        isShippingReferencesLoading ||
        newlyCreatedPermitRouteRef.current === routeKey
      ) {
        return
      }

      newlyCreatedPermitRouteRef.current = routeKey
      resetPermitFormSection(true)
      setAgentUsed(Boolean(detail.applicantClientNumber?.trim()))
      setPermitEditSection('newPermit')
      loadSavedPermitClientLocations(detail, loadPermitClientLocations)
      navigate(locationPath(location), {
        replace: true,
        state: withoutNewlyCreatedPermitNavigation(location.state),
      })
    }

    void openNewlyCreatedMinisterialPermit()
  }, [
    canSavePermit,
    detail,
    isShippingReferencesLoading,
    location,
    ministerialPermit,
    navigate,
    permitNumber,
    loadPermitClientLocations,
    resetPermitFormSection,
  ])

  const discardPermitClientEdit = (): void => {
    resetPermitClientLookup('owner')
    resetPermitClientLookup('agent')
    resetPermitFormSection(false)
    setAgentUsed(Boolean(detail?.applicantClientNumber?.trim()))
  }

  const discardPermitEditSection = (section: PermitEditSection): void => {
    setActionResult(withoutActionError)
    if (section === 'feeOverride') {
      setFeeOverrideForm(feeOverrideContext)
      setFeeOverrideFieldErrors({})
      return
    }
    if (section === 'scaleSelection') {
      setMinisterialScaleSelectionDraft(null)
      return
    }
    if (section === 'permit' || section === 'newPermit') setMinisterialApplicationDraft({})
    if (section === 'shipping' || section === 'newPermit') resetPermitFormSection(true)
    if (section !== 'shipping') discardPermitClientEdit()
  }

  const resetBlanketOicPackageForm = useCallback(() => {
    beginBoicPackageEditRequest()
    setBoicPackageErrorMessage('')
    setIsLoadingBoicPackage(false)
    setBoicCodeOptionsStatus('loading')
    setIsCreatingBoicPackage(false)
    setBoicPackageJustCreated(false)
    setEditingBoicPackageNumber(null)
    setBoicPackageForm(EMPTY_BLANKET_OIC_PACKAGE_FORM)
    setBoicPackageBaselineForm(EMPTY_BLANKET_OIC_PACKAGE_FORM)
    setBoicPackageFieldErrors({})
  }, [beginBoicPackageEditRequest])

  // A reviewer's save that leaves the permit Completed offers the approval email.
  const onOpenPermitApprovalEmail = useCallback(
    async (resolvedPermitNumber: string, onSamePermit: () => boolean) => {
      if (!onSamePermit()) return
      setIsSendingPermitEmail(true)
      try {
        const defaultEmail = await fetchPermitApprovalEmailDefault(resolvedPermitNumber)
        if (!onSamePermit()) return
        setPermitApprovalEmailAddress(defaultEmail.trim())
        setShowPermitApprovalEmailError(false)
        setPermitApprovalEmailOpen(true)
      } catch (error) {
        console.error(error)
        if (!onSamePermit()) return
        setActionResult((current) =>
          current?.completion
            ? {
                ...current,
                kind: 'warning',
                message: `${current.message} Unable to resolve the permit applicant notification email.`,
              }
            : {
                kind: 'error',
                title: 'Approval email unavailable.',
                message: 'Unable to resolve the permit applicant notification email.',
                source: 'email',
              },
        )
      } finally {
        if (onSamePermit()) setIsSendingPermitEmail(false)
      }
    },
    [],
  )

  const onDiscardPermitChanges = useCallback(() => {
    if (detail) {
      setPermitForm(buildPermitDetailForm(detail))
      setAgentUsed(Boolean(detail.applicantClientNumber?.trim()))
    }
    setPermitEditSection(null)
    setMinisterialScaleSelectionDraft(null)

    setShowPermitValidationErrors(false)
    setFeeOverrideForm(feeOverrideContext)
    setFeeOverrideFieldErrors({})
    resetBlanketOicPackageForm()
    setBoicScaleForm(boicScaleBaselineForm)
    setIsAddingBoicScale(false)
    setBoicScaleErrorMessage('')
    setBoicScaleFieldErrors({})
    setPermitDocumentUploadDirty(false)
    setPermitDocumentUploadBusy(false)
    setPermitDocumentUploadResetKey((current) => current + 1)
    setIsEditingPermitDocuments(false)
    setActionResult(withoutActionError)
  }, [boicScaleBaselineForm, detail, feeOverrideContext, resetBlanketOicPackageForm])

  const permitEditSections = useEditSections<PermitEditSection>({
    isDirty:
      permitDetailDirty ||
      permitShippingDirty ||
      permitFeeOverrideDirty ||
      ministerialScaleSelectionDirty ||
      ministerialApplicationSelectionDirty,
    onDiscard: discardPermitEditSection,
    state: [permitEditSection, setPermitEditSection],
    leaveGuard: {
      isDirty: isPermitDirty,
      isBusy: isPermitBusy,
      onDiscard: () => {
        if (permitPanelOpen || permitPanelsDirty) onDiscardPermitChanges()
      },
    },
  })
  // A new section edit replaces the notice from the last section save.
  const clearSectionSaveResult = () =>
    setActionResult((current) =>
      current?.source && SECTION_SAVE_RESULT_SOURCES.has(current.source) ? null : current,
    )

  // Opening a section rereads the permit's edit context, which carries the record version its save
  // is checked against, and then the permit itself past the detail cache. The form is rebuilt from
  // that read, so it is never older than the version, and a field the user changed while the read
  // ran keeps the user's value. Save stays unavailable until the read finishes, a section opened
  // during the read replaces it with its own, and a failed read closes the section.
  const refreshPermitForEdit = async (section: PermitEditSection): Promise<void> => {
    const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
    if (!detail || !resolvedPermitNumber) return
    if (
      permitEditRefreshRef.current &&
      permitMutationInFlightRef.current === permitEditRefreshRef.current
    ) {
      permitMutationInFlightRef.current = null
    }
    const isLatestRequest = tryBeginPermitMutation()
    if (!isLatestRequest) return
    permitEditRefreshRef.current = isLatestRequest
    // The form as the section opens it; the fee override section leaves the permit form as it is.
    const openedSectionBaseline =
      section === 'feeOverride'
        ? null
        : section === 'shipping'
          ? permitShippingBaselineForm
          : permitBaselineForm
    const openedForm = openedSectionBaseline
      ? mergePermitFormSection(permitForm, openedSectionBaseline, section === 'shipping')
      : permitForm
    const openedFeeOverrideForm = feeOverrideForm
    const openedAgentUsed = Boolean(detail.applicantClientNumber?.trim())
    setIsRefreshingPermitForEdit(true)
    try {
      const editContext = await fetchPermitFeeOverrideContext(resolvedPermitNumber)
      const freshDetail = await fetchProvincialPermitDetail(resolvedPermitNumber, { fresh: true })
      if (!isLatestRequest()) return
      if (!freshDetail) throw new Error(`No provincial permit found for ${resolvedPermitNumber}.`)
      // The exemption's figures come from the exemption, not from this read.
      const refreshedDetail: ProvincialPermitDetail = {
        ...freshDetail,
        approvedExemptionVolume:
          freshDetail.approvedExemptionVolume ?? detail.approvedExemptionVolume,
        exemptionVolumeRemaining:
          freshDetail.exemptionVolumeRemaining ?? detail.exemptionVolumeRemaining,
        exemptionTypeDescription:
          freshDetail.exemptionTypeDescription ?? detail.exemptionTypeDescription,
        blanketOic: detail.blanketOic,
      }
      const refreshedForm = buildPermitDetailForm(refreshedDetail)
      const nextForm =
        section === 'shipping' && shippingReferences
          ? mergePermitFormSection(
              refreshedForm,
              withShippingDefaults(refreshedForm, shippingReferences, {
                portLocked: portOfExportLocked,
              }),
              true,
            )
          : refreshedForm
      const refreshedAgentUsed = Boolean(refreshedDetail.applicantClientNumber?.trim())
      setDetail(refreshedDetail)
      setFeeOverrideContext(editContext)
      setFeeOverrideForm((current) =>
        keepFieldsChangedSince(
          editContext,
          current,
          openedFeeOverrideForm,
          FEE_OVERRIDE_FORM_FIELDS,
        ),
      )
      setFeeOverrideFieldErrors({})
      setAgentUsed((current) => (current === openedAgentUsed ? refreshedAgentUsed : current))
      setPermitForm((current) =>
        keepFieldsChangedSince(
          nextForm,
          current,
          openedForm,
          Object.keys(nextForm) as PermitDetailFormField[],
        ),
      )
      if (
        section === 'applicant' &&
        (refreshedDetail.ownerClientNumber !== detail.ownerClientNumber ||
          refreshedDetail.ownerClientLocationCode !== detail.ownerClientLocationCode ||
          refreshedDetail.applicantClientNumber !== detail.applicantClientNumber ||
          refreshedDetail.agentClientLocationCode !== detail.agentClientLocationCode)
      ) {
        loadSavedPermitClientLocations(refreshedDetail, loadPermitClientLocations)
      }
      if (editContext.locked) setPermitEditSection(null)
    } catch (error) {
      if (!isLatestRequest()) return
      console.error(error)
      setPermitEditSection(null)
      setActionResult({
        kind: 'error',
        title: 'Permit not refreshed.',
        message: 'Unable to load the latest permit details. Reload the page before editing.',
        source: permitSaveResultSource(activePermitTabId),
      })
    } finally {
      endPermitMutation(isLatestRequest)
      if (permitEditRefreshRef.current === isLatestRequest) permitEditRefreshRef.current = null
      if (isLatestRequest()) setIsRefreshingPermitForEdit(false)
    }
  }
  const startPermitEdit = () =>
    permitEditSections.startEditing('permit', () => {
      clearSectionSaveResult()
      resetPermitFormSection(false)
      if (ministerialPermit) resetMinisterialApplicationSelection()
      void refreshPermitForEdit('permit')
    })
  const startPermitClientEdit = () =>
    permitEditSections.startEditing('applicant', () => {
      clearSectionSaveResult()
      preparePermitClientEdit()
      void refreshPermitForEdit('applicant')
    })
  const startShippingEdit = () =>
    permitEditSections.startEditing('shipping', () => {
      clearSectionSaveResult()
      resetPermitFormSection(true)
      void refreshPermitForEdit('shipping')
    })
  const startFeeOverrideEdit = () =>
    permitEditSections.startEditing('feeOverride', () => {
      clearSectionSaveResult()
      setFeeOverrideFieldErrors({})
      void refreshPermitForEdit('feeOverride')
    })
  const startScaleSelectionEdit = () =>
    permitEditSections.startEditing('scaleSelection', () => {
      clearSectionSaveResult()
      setMinisterialScaleSelectionDraft({})
    })

  // A link to the Permit tab leaves with its tab panel, so focus moves to the Permit tab.
  const showPermitTabFromLink = () => {
    selectPermitTab('permit')
    requestAnimationFrame(() =>
      document
        .querySelector<HTMLElement>(
          '[aria-label="Permit detail sections"] [role="tab"][aria-selected="true"]',
        )
        ?.focus(),
    )
  }
  const openPermitTab = (tabId: PermitDetailTabId): void => {
    selectPermitTab(tabId)
    if (tabId === 'owner') {
      setClientDataRequested(true)
    }
    if (tabId === 'fees' || tabId === 'documents') {
      void loadDeferredPermitTab(tabId)
    }
  }
  const changePermitTab = (tabId: PermitDetailTabId): void => {
    if (tabId === activePermitTabId) return
    if (
      (permitEditSection && !PERMIT_EDIT_SECTION_TABS[permitEditSection].includes(tabId)) ||
      permitPanelOpen ||
      permitPanelsDirty
    ) {
      permitEditSections.confirmLeave(() => openPermitTab(tabId))
      return
    }
    openPermitTab(tabId)
  }

  // Field errors show on their fields. A tab passed here opens first, so its field can take focus.
  // An error on a field the open tab doesn't show stays in the page notification.
  const showPermitFieldErrors = useCallback(
    (message: string, tabId?: PermitDetailTabId): void => {
      setShowPermitValidationErrors(true)
      if (tabId) selectPermitTab(tabId)
      requestAnimationFrame(() => {
        if (!focusFirstInvalidField(document.getElementById('permit-detail-content'))) {
          setActionResult({ kind: 'error', message })
        }
      })
    },
    [selectPermitTab],
  )

  // What Save permit saves, to name its result.
  const permitSaveSubject = useCallback(
    (includeShipping: boolean): string =>
      permitEditSection === 'applicant'
        ? 'Applicant details'
        : includeShipping
          ? 'Permit and shipping details'
          : permitEditSection === 'permit' &&
              !!permitForm &&
              !!permitBaselineForm &&
              onlyReceiptNumberChanged(permitForm, permitBaselineForm)
            ? 'Receipt number'
            : 'Permit details',
    [permitBaselineForm, permitEditSection, permitForm],
  )

  // Values the server set since Save was chosen, such as the owner and totals that follow a
  // Ministerial permit's applications, replace the form's values in the request.
  const savePermitMutation = useCallback(
    async (
      includeShipping = false,
      deferStatusTransition = false,
      serverValues: Partial<PermitDetailForm> = {},
    ): Promise<boolean> => {
      setActionResult(null)
      const targetPermitStatus = permitForm?.permitStatus ?? ''
      const formRequest: PermitDetailMutationRequest | null =
        detail && permitForm
          ? includeShipping
            ? permitForm
            : mergePermitFormSection(buildPermitDetailForm(detail), permitForm, false)
          : null
      const baseRequest = formRequest ? { ...formRequest, ...serverValues } : null
      const request =
        baseRequest && deferStatusTransition
          ? { ...baseRequest, permitStatus: detailValue(detail?.permitStatusCode) }
          : baseRequest
      if (
        !detail ||
        !request ||
        !canSavePermit ||
        isSavingPermit ||
        isPermitOptionsLoading ||
        permitOptionsUnavailable ||
        blanketOicRegionSelectionUnavailable ||
        requiredPermitOptionsMissing
      ) {
        return false
      }
      if (
        isEditingPermitClients &&
        (isOwnerClientLookupLoading || (agentUsed && isAgentClientLookupLoading))
      )
        return false
      if (isPermitBusy) return false
      if (
        (permitEditSections.isEditing('permit') || permitEditSections.isEditing('applicant')) &&
        !permitDetailDirty &&
        !includeShipping
      ) {
        // Saving a Completed permit's details again, even unchanged, offers its approval email.
        const offerApprovalEmail = canSendPermitApproval && permitEditSections.isEditing('permit')
        setActionResult(null)
        permitEditSections.finishEditing()
        if (offerApprovalEmail) {
          void onOpenPermitApprovalEmail(
            String(detail.permitNumber ?? permitNumber ?? ''),
            beginPermitRouteWork(),
          )
        }
        return true
      }
      if (isEditingPermitClients && !permitClientLookupCanSave) {
        setShowPermitValidationErrors(true)
        setActionResult(null)
        focusFirstInvalidFieldAfterRender(() => document.getElementById('permit-detail-content'))
        return false
      }
      let confirmedRequest: PermitDetailMutationRequest = request
      const resultSubject = permitSaveSubject(includeShipping)
      const resultSource = permitSaveResultSource(activePermitTabId)

      const isLatestRequest = tryBeginPermitMutation()
      if (!isLatestRequest) {
        setActionResult(
          sectionSaveError(
            resultSubject,
            resultSource,
            'Wait for the current permit change to finish before saving again.',
          ),
        )
        return false
      }
      setPermitDetailRefreshRequired(false)
      setActionResult(null)
      setIsSavingPermit(true)
      try {
        const resolvedPermitNumber = String(detail.permitNumber ?? permitNumber ?? '').trim()
        const confirmClientNumber = async (
          clientNumber: string,
          clientLocationCode: string,
        ): Promise<string> => {
          const normalizedClientNumber = clientNumber.trim()
          if (
            !/^\d{1,7}$/.test(normalizedClientNumber) ||
            !clientLocationCode.trim() ||
            !resolvedPermitNumber
          ) {
            return normalizedClientNumber
          }

          const clientData = await fetchApplicationClientData(
            normalizedClientNumber,
            clientLocationCode,
            { permitNumber: resolvedPermitNumber },
          )
          return clientData?.clientNumber.trim() || normalizedClientNumber
        }
        const originalOwnerClientNumber = confirmedRequest.ownerClientNumber
        const originalOwnerClientLocation = confirmedRequest.ownerClientLocation
        const originalAgentClientNumber = confirmedRequest.agentClientNumber
        const originalAgentClientLocation = confirmedRequest.agentClientLocation
        const [ownerClientNumber, agentClientNumber] = await Promise.all([
          confirmClientNumber(originalOwnerClientNumber, originalOwnerClientLocation),
          confirmClientNumber(originalAgentClientNumber, originalAgentClientLocation),
        ])
        if (!isLatestRequest()) {
          return false
        }
        confirmedRequest = { ...confirmedRequest, ownerClientNumber, agentClientNumber }
        setPermitForm((current) => {
          if (
            !current ||
            current.ownerClientNumber !== originalOwnerClientNumber ||
            current.ownerClientLocation !== originalOwnerClientLocation ||
            current.agentClientNumber !== originalAgentClientNumber ||
            current.agentClientLocation !== originalAgentClientLocation
          ) {
            return current
          }

          return current.ownerClientNumber === ownerClientNumber &&
            current.agentClientNumber === agentClientNumber
            ? current
            : { ...current, ownerClientNumber, agentClientNumber }
        })
        if (hasPermitValidationError || (includeShipping && hasShippingValidationError)) {
          showPermitFieldErrors(
            Object.values(permitFieldErrors).find((error): error is string => !!error) ??
              'Please fix validation errors before saving the permit.',
          )
          return false
        }

        const result = await updatePermitDetail(
          permitMutationRequest(confirmedRequest, detail.blanketOic),
        )
        if (!isLatestRequest()) {
          return false
        }
        if (!result.success) {
          setActionResult(
            serverSaveError(
              resultSubject,
              resultSource,
              result.errors,
              result.message,
              'Unable to save permit.',
            ),
          )
          return false
        }

        let persistedDetail: ProvincialPermitDetail | null = null
        let exemptionTotals: PermitExemptionTotals | null = null
        let exemptionTotalsRefreshFailed = false
        if (resolvedPermitNumber) {
          const savedExemptionNumber = confirmedRequest.exemptionNumber.trim()
          const [persistedResult, exemptionResult] = await Promise.allSettled([
            fetchProvincialPermitDetail(resolvedPermitNumber),
            savedExemptionNumber
              ? fetchProvincialPermitExemptionContext(savedExemptionNumber)
              : Promise.resolve(null),
          ])
          if (persistedResult.status === 'fulfilled') {
            persistedDetail = persistedResult.value
          } else {
            console.warn('Unable to refresh persisted permit details.', persistedResult.reason)
          }
          if (exemptionResult.status === 'fulfilled') {
            exemptionTotals = exemptionResult.value
          } else {
            console.warn('Unable to refresh exemption totals.', exemptionResult.reason)
            exemptionTotalsRefreshFailed = true
          }
          if (!isLatestRequest()) {
            return false
          }
        }
        // Stale exemption totals need the same reload as stale permit details.
        const permitDetailRefreshFailed = persistedDetail == null || exemptionTotalsRefreshFailed

        const detailWithPermitChanges = withUpdatedPermitDetail(
          detail,
          confirmedRequest,
          editablePermitStatusOptions,
          editablePermitRegionOptions,
        )
        const updatedDetail = withPermitMutationResult(
          includeShipping
            ? withUpdatedPermitShipping(detailWithPermitChanges, confirmedRequest)
            : detailWithPermitChanges,
          result,
        )
        const persistedUpdatedDetail =
          persistedDetail == null
            ? withoutPermitClientValues(updatedDetail)
            : withPersistedPermitValues(updatedDetail, persistedDetail, exemptionTotals)
        setAgentUsed(Boolean(persistedUpdatedDetail.applicantClientNumber?.trim()))
        setDetail((current) => {
          if (!current) return current
          const currentWithPermitChanges = withUpdatedPermitDetail(
            current,
            confirmedRequest,
            editablePermitStatusOptions,
            editablePermitRegionOptions,
          )
          const currentUpdatedDetail = withPermitMutationResult(
            includeShipping
              ? withUpdatedPermitShipping(currentWithPermitChanges, confirmedRequest)
              : currentWithPermitChanges,
            result,
          )
          return persistedDetail == null
            ? withoutPermitClientValues(currentUpdatedDetail)
            : withPersistedPermitValues(currentUpdatedDetail, persistedDetail, exemptionTotals)
        })
        setPermitForm((current) => {
          const savedForm = includeShipping
            ? buildPermitDetailForm(persistedUpdatedDetail)
            : mergePermitFormSection(current, buildPermitDetailForm(persistedUpdatedDetail), false)
          return deferStatusTransition
            ? { ...savedForm, permitStatus: targetPermitStatus }
            : savedForm
        })
        if (permitDetailRefreshFailed) {
          setOwnerClientData(null)
          setAgentClientData(null)
          setIsClientDataLoading(false)
          setClientDataErrorMessage('')
          setPermitDetailRefreshRequired('saved')
          setEditContextLoaded(false)
          setPermitEditSection(null)
        } else if (!deferStatusTransition) {
          setPermitEditSection((current) =>
            current === 'shipping' || current === 'feeOverride' || current === 'scaleSelection'
              ? current
              : null,
          )
        }

        setShowPermitValidationErrors(false)
        const savedResult = sectionSaveResult(
          resultSubject,
          resultSource,
          [
            ...result.warnings,
            permitDetailRefreshFailed
              ? 'Current permit details could not be refreshed; reload before making another change.'
              : '',
          ]
            .filter(Boolean)
            .join(' '),
        )
        const savedPermitStatus = persistedUpdatedDetail.permitStatusCode?.trim().toUpperCase()
        // A status that leaves the permit read-only removes its Edit button, and so does a receipt
        // saved on a Payment pending or complete permit, so the notice takes focus.
        const editButtonRemoved =
          !permitDetailsEditableInStatus(savedPermitStatus, provincialSubmitter) ||
          (resultSource === 'fees' && (savedPermitStatus === 'PPD' || savedPermitStatus === 'COM'))
        const offersApprovalEmail =
          canReviewPermits && !permitDetailRefreshFailed && savedPermitStatus === 'COM'
        // A save that completes the permit says so at page level, with the email's outcome.
        const completedNow =
          savedPermitStatus === 'COM' &&
          detailValue(detail.permitStatusCode).trim().toUpperCase() !== 'COM'
        setActionResult(
          completedNow
            ? {
                kind: savedResult.kind,
                title: `Permit ${confirmedRequest.permitNumber} completed.`,
                message: [COMPLETION_EMAIL_NOT_SENT, savedResult.message].filter(Boolean).join(' '),
                source: 'email',
                completion: true,
              }
            : editButtonRemoved
              ? { ...savedResult, focusOnReveal: true }
              : savedResult,
        )
        refreshLoadedPermitFees()
        // A status change can cancel or create GBMS invoices, so their history is read again.
        loadPermitGbmsEvents({
          permitNumber: String(confirmedRequest.permitNumber),
          receiptNumber: persistedUpdatedDetail.receiptNumber,
          blanketOic: persistedUpdatedDetail.blanketOic,
        })
        if (offersApprovalEmail) {
          void onOpenPermitApprovalEmail(
            String(confirmedRequest.permitNumber),
            beginPermitRouteWork(),
          )
        }
        // The mutation committed, but callers must stop until canonical permit details reload.
        return !permitDetailRefreshFailed
      } catch (error) {
        if (isLatestRequest()) {
          console.error(error)
          setActionResult(
            sectionSaveError(
              resultSubject,
              resultSource,
              saveFailureMessage(error, 'Unable to save permit.'),
            ),
          )
        }
        return false
      } finally {
        endPermitMutation(isLatestRequest)
        if (isLatestRequest()) setIsSavingPermit(false)
      }
    },
    [
      agentUsed,
      isOwnerClientLookupLoading,
      isAgentClientLookupLoading,
      isPermitBusy,
      permitDetailDirty,
      permitEditSections,
      showPermitFieldErrors,
      beginPermitRouteWork,
      blanketOicRegionSelectionUnavailable,
      canReviewPermits,
      canSavePermit,
      canSendPermitApproval,
      detail,
      endPermitMutation,
      editablePermitRegionOptions,
      editablePermitStatusOptions,
      hasPermitValidationError,
      hasShippingValidationError,
      isEditingPermitClients,
      isSavingPermit,
      isPermitOptionsLoading,
      onOpenPermitApprovalEmail,
      permitOptionsUnavailable,
      requiredPermitOptionsMissing,
      permitFieldErrors,
      permitClientLookupCanSave,
      permitForm,
      permitNumber,
      permitSaveSubject,
      provincialSubmitter,
      refreshLoadedPermitFees,
      loadPermitGbmsEvents,
      activePermitTabId,
      tryBeginPermitMutation,
    ],
  )

  const onSaveShipping = useCallback(
    async (receiptWarningConfirmed = false): Promise<boolean> => {
      setActionResult(null)
      const resultSource = permitSaveResultSource(activePermitTabId)
      const request: PermitDetailMutationRequest | null =
        detail && permitForm
          ? mergePermitFormSection(buildPermitDetailForm(detail), permitForm, true)
          : null
      if (!detail || !request || !canEditShipping || !shippingReferences || isSavingShipping) {
        if (canEditShipping && !shippingReferences) {
          setActionResult(
            sectionSaveError(
              'Shipping details',
              resultSource,
              isShippingReferencesLoading
                ? 'Shipping reference options are still loading. Try saving again when they are ready.'
                : 'Shipping reference options are unavailable. Reload the page before saving shipping.',
            ),
          )
        }
        return false
      }

      if (isPermitBusy) return false
      if (isEditingShipping && !permitShippingUnsaved) {
        setActionResult(null)
        permitEditSections.finishEditing()
        return true
      }

      if (hasShippingValidationError) {
        showPermitFieldErrors(
          Object.values(permitFieldErrors).find((error): error is string => !!error) ??
            'Please fix validation errors before saving shipping.',
        )
        return false
      }

      // A completed Interior permit with no receipt is saved as Payment pending, so the user
      // confirms first and the shipping change is saved with the permit details.
      if (permitEditSection === 'shipping' && canSavePermit && interiorCompleteWithoutReceipt) {
        if (permitOptionsSaveError) {
          setActionResult(
            sectionSaveError(permitSaveSubject(true), resultSource, permitOptionsSaveError),
          )
          return false
        }
        if (hasPermitValidationError) {
          showPermitFieldErrors(
            Object.values(permitFieldErrors).find((error): error is string => !!error) ??
              'Please fix validation errors before saving the permit.',
          )
          return false
        }
        if (!receiptWarningConfirmed) {
          setPermitReceiptWarningOpen(true)
          return false
        }
        const saved = await savePermitMutation(true)
        if (saved) setPermitEditSection((current) => (current === 'shipping' ? null : current))
        return saved
      }

      const isLatestRequest = tryBeginPermitMutation()
      if (!isLatestRequest) {
        setActionResult(
          sectionSaveError(
            'Shipping details',
            resultSource,
            'Wait for the current permit change to finish before saving again.',
          ),
        )
        return false
      }
      setActionResult(null)
      setIsSavingShipping(true)
      try {
        const result = await updatePermitShipping(request)
        if (!isLatestRequest()) {
          return false
        }
        if (!result.success) {
          setActionResult(
            serverSaveError(
              'Shipping details',
              resultSource,
              result.errors,
              result.message,
              'Unable to save shipping.',
            ),
          )
          return false
        }

        const updatedDetail = withPermitMutationResult(
          withUpdatedPermitShipping(detail, request),
          result,
        )
        setDetail((current) =>
          current
            ? withPermitMutationResult(withUpdatedPermitShipping(current, request), result)
            : current,
        )
        setPermitForm((current) =>
          mergePermitFormSection(current, buildPermitDetailForm(updatedDetail), true),
        )
        // A new permit's Save permit saves shipping first and stays in edit mode for the rest.
        setPermitEditSection((current) => (current === 'shipping' ? null : current))

        setShowPermitValidationErrors(false)
        setActionResult(
          sectionSaveResult('Shipping details', resultSource, result.warnings.join(' ')),
        )
        refreshLoadedPermitFees()
        return true
      } catch (error) {
        if (isLatestRequest()) {
          console.error(error)
          setActionResult(
            sectionSaveError(
              'Shipping details',
              resultSource,
              saveFailureMessage(error, 'Unable to save shipping.'),
            ),
          )
        }
        return false
      } finally {
        endPermitMutation(isLatestRequest)
        if (isLatestRequest()) setIsSavingShipping(false)
      }
    },
    [
      activePermitTabId,
      canSavePermit,
      hasPermitValidationError,
      interiorCompleteWithoutReceipt,
      isEditingShipping,
      isPermitBusy,
      permitEditSection,
      permitOptionsSaveError,
      permitSaveSubject,
      permitShippingUnsaved,
      permitEditSections,
      savePermitMutation,
      showPermitFieldErrors,
      isShippingReferencesLoading,
      canEditShipping,
      detail,
      endPermitMutation,
      hasShippingValidationError,
      isSavingShipping,
      permitFieldErrors,
      permitForm,
      refreshLoadedPermitFees,
      shippingReferences,
      tryBeginPermitMutation,
    ],
  )

  const onSaveScaleSelection = useCallback(async (): Promise<boolean> => {
    if (isSavingScaleSelection) return false
    if (!ministerialScaleSelectionDirty) {
      setMinisterialScaleSelectionDraft(null)
      setPermitEditSection((current) => (current === 'scaleSelection' ? null : current))
      return true
    }
    const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
    if (!canEditNormalPermitScaleRows || !resolvedPermitNumber) return false
    const isLatestRequest = tryBeginPermitMutation()
    if (!isLatestRequest) {
      setActionResult({
        kind: 'error',
        message: 'Wait for the current permit change to finish before saving again.',
        source: 'scale-summary',
        focusOnReveal: true,
      })
      return false
    }
    setIsSavingScaleSelection(true)
    setActionResult(null)
    let saved = false
    try {
      const result = await updatePermitScaleSelection({
        permitNumber: resolvedPermitNumber,
        includedScaleIds: ministerialScaleSelectionChanges
          .filter((row) => ministerialScaleSelectionDraft?.[row.id])
          .map((row) => row.id),
        excludedScaleIds: ministerialScaleSelectionChanges
          .filter((row) => !ministerialScaleSelectionDraft?.[row.id])
          .map((row) => row.id),
      })
      if (!isLatestRequest()) return false
      if (!result.success) {
        setActionResult({
          kind: 'error',
          message: serverErrorText(
            result.errors,
            result.message,
            'Unable to save scale selection.',
          ),
          source: 'scale-summary',
          focusOnReveal: true,
        })
        return false
      }
      saved = true
      setAvailablePermitApplications([])
      setAvailablePermitApplicationItems(null)
      setHasLoadedAvailablePermitApplications(false)
      setAvailablePermitApplicationsError('')
      await reloadPermitScaleState()
      if (!isLatestRequest()) return false
      setMinisterialScaleSelectionDraft(null)
      setPermitEditSection((current) => (current === 'scaleSelection' ? null : current))
      setActionResult(scaleActionResult('Summary of scale saved.'))
      return true
    } catch (error) {
      if (isLatestRequest()) {
        console.error(error)
        if (!saved && isRecordBusyError(error)) {
          setActionResult({
            kind: 'error',
            message: RECORD_BUSY_MESSAGE,
            source: 'scale-summary',
            focusOnReveal: true,
          })
          return false
        }
        setPermitDetailRefreshRequired(saved ? 'saved' : 'unconfirmed')
        setEditContextLoaded(false)
        setActionResult({
          kind: 'error',
          message: saved
            ? 'Scale selection was saved, but the current totals could not be refreshed. Reload before making another change.'
            : 'Unable to confirm whether scale selection was saved. Reload before making another change.',
          source: 'scale-summary',
          focusOnReveal: true,
        })
      }
      return false
    } finally {
      endPermitMutation(isLatestRequest)
      if (isLatestRequest()) setIsSavingScaleSelection(false)
    }
  }, [
    canEditNormalPermitScaleRows,
    detail?.permitNumber,
    endPermitMutation,
    isSavingScaleSelection,
    ministerialScaleSelectionChanges,
    ministerialScaleSelectionDirty,
    ministerialScaleSelectionDraft,
    permitNumber,
    reloadPermitScaleState,
    tryBeginPermitMutation,
  ])

  // Saves a Ministerial permit's ticked and unticked applications in one request, then reads the
  // permit again: its totals, owner and agent follow its applications. Returns the warnings the
  // save gave and the permit as read again, or null when the changes weren't saved or confirmed.
  const onSaveMinisterialApplications = useCallback(async (): Promise<{
    warnings: string[]
    refreshedDetail: ProvincialPermitDetail
  } | null> => {
    const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
    const resultSource = permitSaveResultSource(activePermitTabId)
    if (!canRemovePermitApplications || !resolvedPermitNumber) return null
    const isLatestRequest = tryBeginPermitMutation()
    if (!isLatestRequest) {
      setActionResult(
        sectionSaveError(
          'Permit details',
          resultSource,
          'Wait for the current permit change to finish before saving again.',
        ),
      )
      return null
    }
    setPermitDetailRefreshRequired(false)
    setActionResult(null)
    setIsSavingPermitApplication(true)
    // The rest of the permit is saved after the applications, so it is unsaved if they fail.
    const otherChangesUnsaved =
      permitDetailDirty || permitShippingUnsaved || ministerialScaleSelectionDirty
    let saved = false
    let savedWarnings: string[] = []
    try {
      const result = await updatePermitApplications({
        permitNumber: resolvedPermitNumber,
        addedApplications: ministerialApplicationChanges
          .filter((row) => row.checked)
          .map((row) => row.applicationNumber),
        removedApplications: ministerialApplicationChanges
          .filter((row) => !row.checked)
          .map((row) => row.applicationNumber),
      })
      if (!isLatestRequest()) return null
      if (!result.success) {
        setActionResult(
          sectionSaveError(
            'Permit details',
            resultSource,
            serverErrorText(
              result.errors,
              result.message,
              'Unable to save the application changes.',
            ),
          ),
        )
        return null
      }
      saved = true
      savedWarnings = result.warnings
      const refreshedDetail = await reloadPermitScaleState()
      if (!isLatestRequest() || !refreshedDetail) return null
      setMinisterialApplicationDraft({})
      // The candidates are listed again for the applications now on the permit.
      beginAvailablePermitApplicationsRequest()
      setAvailablePermitApplications([])
      setAvailablePermitApplicationItems(null)
      setHasLoadedAvailablePermitApplications(false)
      setAvailablePermitApplicationsError('')
      // The server takes the owner and agent from the permit's first application.
      const clientsChanged =
        !clientLookupNumbersMatch(
          detail?.ownerClientNumber ?? '',
          refreshedDetail.ownerClientNumber ?? '',
        ) ||
        !clientLookupNumbersMatch(
          detail?.applicantClientNumber ?? '',
          refreshedDetail.applicantClientNumber ?? '',
        )
      setDetail((current) =>
        current
          ? {
              ...current,
              ownerClientNumber: refreshedDetail.ownerClientNumber,
              ownerClientLocationCode: refreshedDetail.ownerClientLocationCode,
              applicantClientNumber: refreshedDetail.applicantClientNumber,
              agentClientLocationCode: refreshedDetail.agentClientLocationCode,
            }
          : current,
      )
      setPermitForm((current) =>
        current
          ? { ...current, ...refreshedPermitClientFields(current, refreshedDetail) }
          : current,
      )
      if (clientsChanged) {
        setAgentUsed(Boolean(refreshedDetail.applicantClientNumber?.trim()))
        if (isEditingPermitClients) {
          loadSavedPermitClientLocations(refreshedDetail, loadPermitClientLocations)
        }
      }
      return { warnings: result.warnings, refreshedDetail }
    } catch (error) {
      if (isLatestRequest()) {
        console.error(error)
        if (!saved && isRecordBusyError(error)) {
          setActionResult(sectionSaveError('Permit details', resultSource, RECORD_BUSY_MESSAGE))
          return null
        }
        setPermitDetailRefreshRequired(saved ? 'saved' : 'unconfirmed')
        setEditContextLoaded(false)
        if (saved) {
          // The changes are saved, so the ticks are no longer unsaved. Save and Cancel are gone
          // until the permit is reloaded, so the section closes.
          setMinisterialApplicationDraft({})
          setPermitEditSection(null)
          setActionResult({
            ...sectionSaveResult(
              'Application changes',
              resultSource,
              [
                ...savedWarnings,
                'The current totals could not be refreshed.',
                otherChangesUnsaved ? 'Other changes were not saved.' : '',
                'Reload before making another change.',
              ]
                .filter(Boolean)
                .join(' '),
            ),
            focusOnReveal: true,
          })
        } else {
          setActionResult(
            sectionSaveError(
              'Permit details',
              resultSource,
              'Unable to confirm whether the application changes were saved. Reload before making another change.',
            ),
          )
        }
      }
      return null
    } finally {
      endPermitMutation(isLatestRequest)
      if (isLatestRequest()) setIsSavingPermitApplication(false)
    }
  }, [
    activePermitTabId,
    beginAvailablePermitApplicationsRequest,
    canRemovePermitApplications,
    detail?.applicantClientNumber,
    detail?.ownerClientNumber,
    detail?.permitNumber,
    endPermitMutation,
    isEditingPermitClients,
    loadPermitClientLocations,
    ministerialApplicationChanges,
    ministerialScaleSelectionDirty,
    permitDetailDirty,
    permitNumber,
    permitShippingUnsaved,
    reloadPermitScaleState,
    tryBeginPermitMutation,
  ])

  const onSavePermit = useCallback(
    async (receiptWarningConfirmed = false, cancellationConfirmed = false): Promise<boolean> => {
      setActionResult(null)
      const resultSubject = permitSaveSubject(permitShippingUnsaved)
      const resultSource = permitSaveResultSource(activePermitTabId)
      if (permitOptionsSaveError) {
        setActionResult(sectionSaveError(resultSubject, resultSource, permitOptionsSaveError))
        return false
      }
      // A new permit's first save also checks Shipping fields nobody has touched yet. It names the
      // tabs to complete and opens the first of them, unless the open tab is one.
      if (
        permitEditSection === 'newPermit' &&
        (hasPermitValidationError || hasShippingValidationError)
      ) {
        const tabsToComplete = PERMIT_DETAIL_TAB_IDS.filter((id) => permitTabErrorCounts[id])
        setShowPermitValidationErrors(true)
        if (!tabsToComplete.includes(activePermitTabId)) selectPermitTab(tabsToComplete[0])
        setActionResult(tabsToCompleteResult(tabsToComplete))
        return false
      }
      // The server refuses any permit save while required Shipping fields are blank, so a save
      // from another tab says so before the Payment pending warning and before anything is sent.
      if (
        permitEditSection !== 'newPermit' &&
        !permitShippingUnsaved &&
        !hasPermitValidationError &&
        shippingRequiredFieldsMissing
      ) {
        setActionResult(tabsToCompleteResult(['shipping']))
        return false
      }
      if (completingPermit && !hasPermitValidationError && detail) {
        if (!permitTablesAvailable) {
          const message = permitTablesErrorMessage
            ? `${permitTablesErrorMessage} Reload the permit before completing it.`
            : 'Permit applications and scales are still loading. Try saving again when they are ready.'
          setActionResult(sectionSaveError(resultSubject, resultSource, message))
          return false
        }
        // A ticked application with no unassigned scale rows isn't added, so it doesn't count.
        const hasApplication = detail.blanketOic
          ? detail.oicApplicationNumber != null
          : ministerialApplicationSelectionDirty
            ? ministerialApplicationRows.some(
                (row) => row.checked && (row.included || row.pieces != null || row.volume != null),
              )
            : tabsData.applications.length > 0
        // Changing the applications also changes their packages and scales on the server.
        // Removing the last application leaves neither, regardless of the previously loaded rows.
        const hasPackage = ministerialApplicationSelectionDirty
          ? hasApplication
          : tabsData.packages.length > 0
        const hasScale = ministerialApplicationSelectionDirty
          ? hasApplication
          : tabsData.items.some(
              (row) => ministerialScaleSelectionDraft?.[row.id] ?? row.includedInPermit,
            )
        const missing = [
          hasApplication
            ? ''
            : 'At least one application is required before a permit can be completed.',
          hasPackage ? '' : 'At least one package is required before a permit can be completed.',
          hasScale ? '' : 'At least one scale detail is required before a permit can be completed.',
        ]
        if (missing.some(Boolean)) {
          setActionResult(serverSaveError(resultSubject, resultSource, missing, undefined, ''))
          return false
        }
      }
      // The server saves a completed Interior permit with no receipt as Payment pending, so the
      // user confirms before anything is sent.
      if (
        !receiptWarningConfirmed &&
        interiorCompleteWithoutReceipt &&
        (permitDetailDirty || permitShippingUnsaved) &&
        !hasPermitValidationError &&
        !(permitShippingUnsaved && hasShippingValidationError)
      ) {
        setPermitReceiptWarningOpen(true)
        return false
      }
      // Cancelling can't be undone, so the user confirms once the fields are valid.
      if (
        !cancellationConfirmed &&
        savingPermitAsCancelled &&
        !hasPermitValidationError &&
        !(permitShippingUnsaved && hasShippingValidationError) &&
        permitClientLookupCanSave
      ) {
        cancelPermitConfirmedRef.current = false
        setCancelPermitConfirmationOpen(true)
        return false
      }

      // A Ministerial permit's application changes save first, as their own request, so the
      // permit's other fields are checked before anything is sent.
      let savedApplications: Awaited<ReturnType<typeof onSaveMinisterialApplications>> = null
      if (ministerialApplicationSelectionDirty) {
        if (permitDetailDirty && hasPermitValidationError) {
          showPermitFieldErrors(
            Object.values(permitFieldErrors).find((error): error is string => !!error) ??
              'Please fix validation errors before saving the permit.',
          )
          return false
        }
        if (
          isEditingPermitClients &&
          (isOwnerClientLookupLoading || (agentUsed && isAgentClientLookupLoading))
        )
          return false
        if (isEditingPermitClients && !permitClientLookupCanSave) {
          setShowPermitValidationErrors(true)
          focusFirstInvalidFieldAfterRender(() => document.getElementById('permit-detail-content'))
          return false
        }
        savedApplications = await onSaveMinisterialApplications()
        if (!savedApplications) return false
        if (permitEditSection === 'permit' && !permitDetailDirty && !permitShippingUnsaved) {
          permitEditSections.finishEditing()
          setActionResult(
            sectionSaveResult('Permit details', resultSource, savedApplications.warnings.join(' ')),
          )
          return true
        }
      }
      const applicationWarnings = savedApplications?.warnings ?? []
      // The rest of the permit saves with the owner, agent and totals its applications now give it.
      const serverValues: Partial<PermitDetailForm> =
        savedApplications && permitForm
          ? {
              ...refreshedPermitClientFields(permitForm, savedApplications.refreshedDetail),
              permitTotalVolume: formatVolumeInput(savedApplications.refreshedDetail.permitVolume),
              permitNumberOfPieces: numericDetailValue(
                savedApplications.refreshedDetail.numberOfPieces,
              ),
            }
          : {}
      const saveRest = async (): Promise<boolean> => {
        if (ministerialScaleSelectionDirty && !(await onSaveScaleSelection())) return false
        const shippingSaved = permitShippingUnsaved ? await onSaveShipping() : true
        if (!shippingSaved) return false

        const includeShipping = permitShippingUnsaved
        if (permitStatusTransitionDraft && permitInvoicePolicyDirty) {
          if (!(await savePermitMutation(includeShipping, true, serverValues))) return false
        }
        return savePermitMutation(includeShipping, false, serverValues)
      }
      const saved = await saveRest()
      if (savedApplications) {
        // The application changes stay saved whatever happens to the rest of the permit.
        setActionResult((current) =>
          !current
            ? current
            : current.kind === 'error'
              ? {
                  ...current,
                  message: ['Application changes were saved.', current.message]
                    .filter(Boolean)
                    .join(' '),
                }
              : applicationWarnings.length > 0
                ? {
                    ...current,
                    kind: 'warning',
                    message: [current.message, ...applicationWarnings].filter(Boolean).join(' '),
                  }
                : current,
        )
      }
      return saved
    },
    [
      activePermitTabId,
      agentUsed,
      isAgentClientLookupLoading,
      isEditingPermitClients,
      isOwnerClientLookupLoading,
      permitSaveSubject,
      onSaveMinisterialApplications,
      onSaveShipping,
      onSaveScaleSelection,
      ministerialApplicationSelectionDirty,
      ministerialScaleSelectionDirty,
      permitClientLookupCanSave,
      permitEditSections,
      permitForm,
      permitOptionsSaveError,
      interiorCompleteWithoutReceipt,
      savingPermitAsCancelled,
      permitDetailDirty,
      permitEditSection,
      hasPermitValidationError,
      hasShippingValidationError,
      permitFieldErrors,
      showPermitFieldErrors,
      permitInvoicePolicyDirty,
      permitShippingUnsaved,
      permitStatusTransitionDraft,
      savePermitMutation,
      completingPermit,
      detail,
      ministerialApplicationRows,
      ministerialScaleSelectionDraft,
      permitTablesAvailable,
      permitTablesErrorMessage,
      selectPermitTab,
      shippingRequiredFieldsMissing,
      permitTabErrorCounts,
      tabsData,
    ],
  )

  const onSaveFeeOverride = useCallback(async (): Promise<boolean> => {
    if (!canEditFeeOverride || !detail || !feeOverrideForm || isSavingFeeOverride) {
      return false
    }

    if (isPermitBusy) return false
    if (feeOverrideContext && !permitFeeOverrideDirty) {
      setActionResult(null)
      setFeeOverrideFieldErrors({})
      permitEditSections.finishEditing()
      return true
    }
    setActionResult(null)
    const normalizedFee = feeOverrideForm.overrideFee.trim()
    const normalizedComment = feeOverrideForm.overrideComment.trim()
    const { fieldErrors, roundedFee } = validatePermitFeeOverride(
      feeOverrideForm,
      feeOverrideContext?.overrideComment,
    )
    if (fieldErrors.overrideFee || fieldErrors.overrideComment) {
      setFeeOverrideFieldErrors(fieldErrors)
      setActionResult(null)
      focusFirstInvalidFieldAfterRender(() => document.getElementById('permit-detail-content'))
      return false
    }

    const storedFee = feeOverrideForm.overrideEnabled ? (roundedFee ?? normalizedFee) : ''

    const request: PermitDetailMutationRequest = {
      ...buildPermitDetailForm(detail),
      overrideInd: String(feeOverrideForm.overrideEnabled),
      overrideFee: storedFee,
      overrideComment: feeOverrideForm.overrideEnabled ? normalizedComment : '',
    }
    const isLatestRequest = tryBeginPermitMutation()
    if (!isLatestRequest) {
      setActionResult(
        sectionSaveError(
          'Fee override',
          'fees',
          'Wait for the current permit change to finish before saving again.',
        ),
      )
      return false
    }
    setActionResult(null)
    setIsSavingFeeOverride(true)
    try {
      const result = await updatePermitDetail(permitMutationRequest(request, detail.blanketOic))
      if (!isLatestRequest()) {
        return false
      }
      if (!result.success) {
        setActionResult(
          sectionSaveError(
            'Fee override',
            'fees',
            serverErrorText(
              result.errors,
              result.message,
              'Unable to save the permit fee override.',
            ),
          ),
        )
        return false
      }

      const savedContext: PermitFeeOverrideContext = {
        overrideEnabled: feeOverrideForm.overrideEnabled,
        overrideFee: storedFee,
        overrideComment: feeOverrideForm.overrideEnabled ? normalizedComment : '',
        locked: false,
        lockMessage: '',
        interior: feeOverrideContext?.interior === true,
      }
      setFeeOverrideContext(savedContext)
      setFeeOverrideForm(savedContext)
      setFeeOverrideFieldErrors({})
      setPermitEditSection((current) => (current === 'feeOverride' ? null : current))
      setActionResult(sectionSaveResult('Fee override', 'fees'))
      refreshLoadedPermitFees()
      return true
    } catch (error) {
      if (isLatestRequest()) {
        console.error(error)
        setActionResult(
          sectionSaveError(
            'Fee override',
            'fees',
            saveFailureMessage(error, 'Unable to save the permit fee override.'),
          ),
        )
      }
      return false
    } finally {
      endPermitMutation(isLatestRequest)
      if (isLatestRequest()) setIsSavingFeeOverride(false)
    }
  }, [
    isPermitBusy,
    feeOverrideContext,
    permitFeeOverrideDirty,
    permitEditSections,
    canEditFeeOverride,
    detail,
    endPermitMutation,
    feeOverrideForm,
    isSavingFeeOverride,
    refreshLoadedPermitFees,
    tryBeginPermitMutation,
  ])

  const onToggleScaleAttachment = useCallback(
    async (scaleId: string, attachInd: boolean) => {
      const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
      if (!canEditNormalPermitScaleRows || !resolvedPermitNumber || !scaleId) {
        return
      }

      const isLatestRequest = tryBeginPermitMutation()
      if (!isLatestRequest) {
        setActionResult({
          kind: 'error',
          message: 'Wait for the current permit change to finish before saving again.',
        })
        return
      }

      setActionResult(null)
      setIsUpdatingScaleId(scaleId)
      try {
        const result = await updatePermitScaleAttachment({
          scaleId,
          permitNumber: resolvedPermitNumber,
          attachInd,
        })
        if (!isLatestRequest()) {
          return
        }
        if (!result.success) {
          setActionResult({
            kind: 'error',
            message: result.errors[0] || result.message || 'Unable to update permit item rows.',
          })
          return
        }

        setAvailablePermitApplications([])
        setAvailablePermitApplicationItems(null)
        setHasLoadedAvailablePermitApplications(false)
        setAvailablePermitApplicationsError('')
        await reloadPermitScaleState()
        if (!isLatestRequest()) return
        setActionResult({
          kind: 'success',
          message: result.message || 'Permit item rows were updated.',
        })
      } catch (error) {
        if (isLatestRequest()) {
          console.error(error)
          setActionResult({
            kind: 'error',
            message: saveFailureMessage(error, 'Unable to update permit item rows.'),
          })
        }
      } finally {
        endPermitMutation(isLatestRequest)
        if (isLatestRequest()) setIsUpdatingScaleId(null)
      }
    },
    [
      canEditNormalPermitScaleRows,
      detail?.permitNumber,
      endPermitMutation,
      permitNumber,
      reloadPermitScaleState,
      tryBeginPermitMutation,
    ],
  )

  // A permit other than a Ministerial or Blanket OIC permit adds and removes its applications one
  // at a time, from its Associated applications card.
  const onAddPermitApplication = useCallback(async (): Promise<boolean> => {
    const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
    const resultSource: PermitActionResultSource = 'applications'
    const selectedApplications = selectedPermitApplicationToAdd
      ? [selectedPermitApplicationToAdd]
      : []
    if (!canAddPermitApplications || !resolvedPermitNumber || selectedApplications.length === 0) {
      return false
    }

    const isLatestRequest = tryBeginPermitMutation()
    if (!isLatestRequest) {
      setActionResult({
        kind: 'error',
        title: 'Application not added.',
        message: 'Wait for the current permit change to finish before saving again.',
        source: resultSource,
      })
      return false
    }

    const addedTitle =
      selectedApplications.length > 1 ? 'Applications added.' : 'Application added.'
    setActionResult(null)
    setIsSavingPermitApplication(true)
    try {
      const result = await addApplicationsToPermit({
        permitNumber: resolvedPermitNumber,
        selectedApplications,
      })
      if (!isLatestRequest()) {
        return false
      }
      if (!result.success) {
        setActionResult({
          kind: 'error',
          title: 'Application not added.',
          message: result.errors[0] || result.message || 'Unable to add application to the permit.',
          source: resultSource,
        })
        return false
      }

      setPermitApplicationToAdd('')
      setAvailablePermitApplications([])
      setAvailablePermitApplicationItems(null)
      setHasLoadedAvailablePermitApplications(false)
      setAvailablePermitApplicationsError('')
      setTabsData((current) =>
        current
          ? {
              ...current,
              applications: Array.from(new Set([...current.applications, ...selectedApplications])),
            }
          : current,
      )
      try {
        await reloadPermitScaleState()
        if (!isLatestRequest()) return false
        setActionResult({
          kind: 'success',
          title: addedTitle,
          message: result.message || 'Application was added to the permit.',
          source: resultSource,
          focusOnReveal: true,
        })
        return true
      } catch (refreshError) {
        if (!isLatestRequest()) return false
        console.error(refreshError)
        setPermitTablesErrorMessage(
          'The application was added, but permit tables could not be refreshed. Reload the page.',
        )
        setActionResult({
          kind: 'warning',
          title: addedTitle,
          message: `${result.message || 'Application was added to the permit.'} Reload before changing application links again.`,
          source: resultSource,
          focusOnReveal: true,
        })
      }
    } catch (error) {
      if (isLatestRequest()) {
        console.error(error)
        setActionResult({
          kind: 'error',
          title: 'Application not added.',
          message: saveFailureMessage(error, 'Unable to add application to the permit.'),
          source: resultSource,
        })
      }
    } finally {
      endPermitMutation(isLatestRequest)
      if (isLatestRequest()) setIsSavingPermitApplication(false)
    }
    return false
  }, [
    canAddPermitApplications,
    detail?.permitNumber,
    endPermitMutation,
    permitNumber,
    reloadPermitScaleState,
    selectedPermitApplicationToAdd,
    tryBeginPermitMutation,
  ])

  const onRemovePermitApplication = useCallback(
    async (applicationNumber: string) => {
      const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
      const resultSource: PermitActionResultSource = 'applications'
      if (!canRemovePermitApplications || !resolvedPermitNumber || !applicationNumber) {
        throw new Error('This application cannot be removed from the current permit.')
      }

      const isLatestRequest = tryBeginPermitMutation()
      if (!isLatestRequest) {
        const message = 'Wait for the current permit change to finish before saving again.'
        setActionResult({
          kind: 'error',
          title: 'Application not removed.',
          message,
          source: resultSource,
        })
        throw new Error(message)
      }

      setActionResult(null)
      setIsRemovingPermitApplication(applicationNumber)
      try {
        const result = await removeApplicationFromPermit({
          permitNumber: resolvedPermitNumber,
          applicationNumber,
        })
        if (!isLatestRequest()) {
          return
        }
        if (!result.success) {
          throw new Error(
            result.errors[0] || result.message || 'Unable to remove application from the permit.',
          )
        }

        setTabsData((current) =>
          current
            ? {
                ...current,
                applications: current.applications.filter(
                  (currentApplicationNumber) => currentApplicationNumber !== applicationNumber,
                ),
              }
            : current,
        )
        setAvailablePermitApplicationItems(null)
        setHasLoadedAvailablePermitApplications(false)
        setAvailablePermitApplicationsError('')
        try {
          await reloadPermitScaleState()
          if (!isLatestRequest()) return
          setActionResult({
            kind: 'success',
            title: 'Application removed.',
            message: result.message || 'Application was removed from the permit.',
            source: resultSource,
            focusOnReveal: true,
          })
        } catch (refreshError) {
          if (!isLatestRequest()) return
          console.error(refreshError)
          setPermitTablesErrorMessage(
            'The application was removed, but permit tables could not be refreshed. Reload the page.',
          )
          setActionResult({
            kind: 'warning',
            title: 'Application removed.',
            message: `${result.message || 'Application was removed from the permit.'} Reload before changing application links again.`,
            source: resultSource,
            focusOnReveal: true,
          })
        }
      } catch (error) {
        if (isLatestRequest()) {
          console.error(error)
        }
        throw error instanceof Error
          ? error
          : new Error('Unable to remove application from the permit.')
      } finally {
        endPermitMutation(isLatestRequest)
        if (isLatestRequest()) setIsRemovingPermitApplication(null)
      }
    },
    [
      canRemovePermitApplications,
      detail?.permitNumber,
      endPermitMutation,
      permitNumber,
      reloadPermitScaleState,
      tryBeginPermitMutation,
    ],
  )

  const setBlanketOicPackageFormField = (
    field: keyof BlanketOicPackageForm,
    value: string,
  ): void => {
    setBoicPackageForm((current) => ({ ...current, [field]: value }))
    setBoicPackageFieldErrors((current) => ({ ...current, [field]: undefined }))
  }

  const discardBlanketOicScale = useCallback(() => {
    if (scaleSaveInFlightRef.current) return
    setBoicScaleForm(boicScaleBaselineForm)
    setBoicScaleErrorMessage('')
    setBoicScaleFieldErrors({})
    setIsAddingBoicScale(false)
  }, [boicScaleBaselineForm])

  const closeBlanketOicPackage = () => confirmPanelDiscard(resetBlanketOicPackageForm)

  const startBlanketOicPackageCreate = useCallback(() => {
    if (blanketOicPackageActionsDisabled) return
    confirmPanelDiscard(() => {
      discardBlanketOicScale()
      resetBlanketOicPackageForm()
      setIsCreatingBoicPackage(true)
      focusFirstEditableFieldAfterPanelChange(() => document.querySelector('.permit-package-panel'))
    })
  }, [
    blanketOicPackageActionsDisabled,
    confirmPanelDiscard,
    discardBlanketOicScale,
    resetBlanketOicPackageForm,
  ])

  const selectBlanketOicPackage = (packageNumber: string) =>
    confirmPanelDiscard(() => {
      discardBlanketOicScale()
      resetBlanketOicPackageForm()
      setSelectedBlanketOicPackageNumberState(packageNumber)
    })

  const loadBlanketOicPackageForEdit = useCallback(
    async (packageNumberToEdit: string) => {
      if (!canEditBlanketOicPackages || !packageNumberToEdit || blanketOicPackageActionsDisabled) {
        return
      }
      resetBlanketOicPackageForm()
      setEditingBoicPackageNumber(packageNumberToEdit)
      const isLatestRequest = beginBoicPackageEditRequest()
      setIsLoadingBoicPackage(true)
      try {
        const context = await fetchBlanketOicPackageEditContext(packageNumberToEdit)
        if (!isLatestRequest()) return
        setIsCreatingBoicPackage(false)
        setEditingBoicPackageNumber(packageNumberToEdit)
        const loadedPackageForm: BlanketOicPackageForm = {
          packageNumber: context.packageNumber,
          volume: formatVolumeInput(context.volume),
          averageLength: context.averageLength,
          averageDiameter: context.averageDiameter,
          status: context.status,
          comments: context.comments,
          reprocessed: context.reprocessed,
          ageClass: context.ageClass || 'O',
          productType: context.productType || 'H',
          endUseCode: context.endUseCode,
          // Sorted, as the package card lists them.
          speciesCodes: [...context.speciesCodes].sort().join(', '),
        }
        setBoicPackageForm(loadedPackageForm)
        setBoicPackageBaselineForm(loadedPackageForm)
        focusFirstEditableFieldAfterPanelChange(() =>
          document.querySelector('.permit-package-panel'),
        )
      } catch (error) {
        if (!isLatestRequest()) return
        console.error(error)
        resetBlanketOicPackageForm()
        setBoicPackageErrorMessage('Unable to load the Blanket OIC package for editing.')
      } finally {
        if (isLatestRequest()) {
          setIsLoadingBoicPackage(false)
        }
      }
    },
    [
      beginBoicPackageEditRequest,
      blanketOicPackageActionsDisabled,
      canEditBlanketOicPackages,
      resetBlanketOicPackageForm,
    ],
  )
  const onEditBlanketOicPackage = (packageNumberToEdit: string) =>
    confirmPanelDiscard(() => {
      discardBlanketOicScale()
      void loadBlanketOicPackageForEdit(packageNumberToEdit)
    })

  // The server's exact remaining volume, since the save check sums unrounded scale volumes.
  const boicScaleRemainingVolume = volumeNumber(selectedBlanketOicPackage?.remainingVolume)

  const boicPackageVolumeLimit =
    detail?.oicRequestVolume === null || detail?.oicRequestVolume === undefined
      ? null
      : Number(detail.oicRequestVolume)

  const onSaveBlanketOicPackage = useCallback(async (): Promise<boolean> => {
    const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
    if (
      !canEditBlanketOicPackages ||
      !resolvedPermitNumber ||
      isSavingBoicPackage ||
      isLoadingBoicPackage ||
      blanketOicScaleDirty
    ) {
      return false
    }
    setActionResult(keepActionError)
    if (
      permitForm &&
      permitForm.orgUnitNumber.trim() !== detailValue(detail?.orgUnitNumber).trim()
    ) {
      setBoicPackageErrorMessage('Save or discard the Region change before saving a package.')
      return false
    }
    if (editingBoicPackageNumber !== null && !blanketOicPackageDirty) {
      resetBlanketOicPackageForm()
      return true
    }
    const packageForm = normalizeBlanketOicPackageMeasurements(boicPackageForm)
    setBoicPackageForm(packageForm)
    const fieldErrors = validateBlanketOicPackage(packageForm, boicPackageVolumeLimit)
    if (Object.values(fieldErrors).some(Boolean)) {
      setBoicPackageFieldErrors(fieldErrors)
      // The errors show on their fields, so there is no panel notification to go stale.
      setBoicPackageErrorMessage('')
      return false
    }
    const speciesCodes = parseBlanketOicSpeciesCodes(boicPackageForm.speciesCodes)
    const packageNumber =
      editingBoicPackageNumber ?? boicPackageForm.packageNumber.trim().toUpperCase()
    const newPackageNumber =
      editingBoicPackageNumber === null
        ? undefined
        : boicPackageForm.packageNumber === editingBoicPackageNumber
          ? editingBoicPackageNumber
          : boicPackageForm.packageNumber.trim().toUpperCase()

    const request: BlanketOicPackageMutationRequest = {
      permitNumber: resolvedPermitNumber,
      packageNumber,
      newPackageNumber,
      volume: packageForm.volume,
      averageLength: packageForm.averageLength,
      averageDiameter: packageForm.averageDiameter,
      status: editingBoicPackageNumber ? boicPackageForm.status.trim().toUpperCase() : 'ACT',
      comments: boicPackageForm.comments,
      reprocessed: editingBoicPackageNumber
        ? boicPackageForm.reprocessed.trim().toUpperCase()
        : 'N',
      ageClass: boicPackageForm.ageClass.trim().toUpperCase(),
      productType: boicPackageForm.productType.trim().toUpperCase(),
      endUseCode: boicPackageForm.endUseCode.trim().toUpperCase(),
      speciesCodes,
    }

    setBoicPackageErrorMessage('')
    setActionResult(keepActionError)
    setIsSavingBoicPackage(true)
    const onSamePermit = beginPermitRouteWork()
    try {
      const result = editingBoicPackageNumber
        ? await updateBlanketOicPackage(request)
        : await addBlanketOicPackage(request)
      if (!onSamePermit()) return false
      if (!result.success) {
        const message =
          result.errors[0] || result.message || 'Unable to save the Blanket OIC package.'
        const serverFieldErrors = blanketOicPackageServerFieldErrors(message)
        setBoicPackageFieldErrors(serverFieldErrors)
        setBoicPackageErrorMessage(Object.keys(serverFieldErrors).length > 0 ? '' : message)
        return false
      }
      if (result.applicationNumber) {
        setDetail((current) =>
          current
            ? { ...current, oicApplicationNumber: Number(result.applicationNumber) }
            : current,
        )
      }
      const savedPackageNumber =
        result.packageNumber || request.newPackageNumber || request.packageNumber
      if (savedPackageNumber) {
        setSelectedBlanketOicPackageNumberState(savedPackageNumber)
      }
      const createdPackage = editingBoicPackageNumber === null
      resetBlanketOicPackageForm()
      if (createdPackage) {
        // The Create package button that opened the panel is not where the new package is.
        packagePanelLauncherRef.current = null
        setBoicPackageJustCreated(true)
      }
      try {
        await reloadPermitTabs()
        if (!onSamePermit()) return true
        setActionResult(packageActionResult('Package saved.'))
      } catch (refreshError) {
        if (!onSamePermit()) return true
        console.error(refreshError)
        setPermitTablesErrorMessage(
          'The Blanket OIC package was saved, but permit tables could not be refreshed.',
        )
        setActionResult(
          packageActionResult('Package saved.', 'Reload before making another package change.'),
        )
      }
      return true
    } catch (error) {
      console.error(error)
      if (onSamePermit()) {
        setBoicPackageErrorMessage(
          saveFailureMessage(error, 'Unable to save the Blanket OIC package.'),
        )
      }
      return false
    } finally {
      if (onSamePermit()) setIsSavingBoicPackage(false)
    }
  }, [
    beginPermitRouteWork,
    blanketOicPackageDirty,
    boicPackageForm,
    boicPackageVolumeLimit,
    blanketOicScaleDirty,
    isLoadingBoicPackage,
    canEditBlanketOicPackages,
    detail?.orgUnitNumber,
    detail?.permitNumber,
    editingBoicPackageNumber,
    isSavingBoicPackage,
    permitForm,
    permitNumber,
    reloadPermitTabs,
    resetBlanketOicPackageForm,
  ])

  const onDeleteBlanketOicPackage = useCallback(
    async (packageNumberToDelete: string) => {
      const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
      if (
        !canEditBlanketOicPackages ||
        !resolvedPermitNumber ||
        !packageNumberToDelete ||
        blanketOicPackageActionsDisabled
      ) {
        return
      }
      setActionResult(null)
      setBoicPackageErrorMessage('')
      setIsDeletingBoicPackageNumber(packageNumberToDelete)
      const onSamePermit = beginPermitRouteWork()
      let failureMessage = ''
      try {
        const result = await deleteBlanketOicPackage(resolvedPermitNumber, packageNumberToDelete)
        if (!onSamePermit()) return
        if (!result.success) {
          failureMessage =
            result.errors[0] || result.message || 'Unable to delete the Blanket OIC package.'
          throw new Error(failureMessage)
        }
        if (editingBoicPackageNumber === packageNumberToDelete) {
          resetBlanketOicPackageForm()
        }
        await reloadPermitTabs()
        if (!onSamePermit()) return
        setActionResult(packageActionResult('Package deleted.'))
      } catch (error) {
        if (!failureMessage) {
          console.error(error)
          failureMessage = saveFailureMessage(error, 'Unable to delete the Blanket OIC package.')
        }
        throw new Error(failureMessage)
      } finally {
        if (onSamePermit()) setIsDeletingBoicPackageNumber(null)
      }
    },
    [
      beginPermitRouteWork,
      canEditBlanketOicPackages,
      blanketOicPackageActionsDisabled,
      detail?.permitNumber,
      editingBoicPackageNumber,
      permitNumber,
      reloadPermitTabs,
      resetBlanketOicPackageForm,
    ],
  )

  const setBlanketOicScaleFormField = (field: keyof BlanketOicScaleForm, value: string): void => {
    setBoicScaleForm((current) => ({ ...current, [field]: value }))
    setBoicScaleFieldErrors((current) => ({ ...current, [field]: undefined }))
  }

  const closeBlanketOicScale = () => {
    if (scaleSaveInFlightRef.current) return
    confirmPanelDiscard(discardBlanketOicScale)
  }
  const startBlanketOicScale = (launcher: HTMLButtonElement) => {
    if (!canEditBlanketOicScaleRows || blanketOicScaleActionsDisabled || !selectedBlanketOicPackage)
      return
    confirmPanelDiscard(() => {
      resetBlanketOicPackageForm()
      const baseline = {
        ...EMPTY_BLANKET_OIC_SCALE_FORM,
        packageNumber: selectedBlanketOicPackageNumber,
      }
      setBoicScaleForm(baseline)
      setBoicScaleBaselineForm(baseline)
      setBoicScaleErrorMessage('')
      setBoicScaleFieldErrors({})
      setBoicScaleCodeOptionsStatus('loading')
      scalePanelLauncherRef.current = launcher
      setIsAddingBoicScale(true)
      focusFirstEditableFieldAfterPanelChange(() => document.querySelector('.permit-scale-panel'))
    })
  }

  const onAddBlanketOicScale = useCallback(async (): Promise<boolean> => {
    const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
    if (
      scaleSaveInFlightRef.current ||
      !canEditBlanketOicScaleRows ||
      !resolvedPermitNumber ||
      blanketOicScaleActionsDisabled
    ) {
      return false
    }
    setActionResult(null)
    setBoicScaleErrorMessage('')

    const scaleForm = {
      ...boicScaleForm,
      scaleVolume: normalizeDecimalInput(boicScaleForm.scaleVolume),
    }
    setBoicScaleForm(scaleForm)
    const fieldErrors = validateBlanketOicScale(scaleForm, boicScaleRemainingVolume)
    setBoicScaleFieldErrors(fieldErrors)
    if (Object.values(fieldErrors).some(Boolean)) return false

    if (!detail?.oicApplicationNumber) {
      setBoicScaleErrorMessage('The permit does not have an OIC application number.')
      return false
    }

    const request = {
      permitNumber: resolvedPermitNumber,
      packageNumber: scaleForm.packageNumber,
      timberMark: scaleForm.timberMark.trim().toUpperCase(),
      scaleVolume: scaleForm.scaleVolume,
      scalePieces: scaleForm.scalePieces.trim(),
      speciesCode: scaleForm.speciesCode.trim(),
      gradeCode: scaleForm.gradeCode.trim(),
    }

    setBoicScaleErrorMessage('')
    scaleSaveInFlightRef.current = true
    setIsSavingBoicScale(true)
    const onSamePermit = beginPermitRouteWork()
    try {
      const result = await addBlanketOicScale(request)
      if (!onSamePermit()) return false
      if (!result.success) {
        const { fieldErrors: serverFieldErrors, otherMessages } = blanketOicScaleServerErrors(
          result.errors.length > 0
            ? result.errors
            : [result.message || 'Unable to add Blanket OIC scale detail.'],
        )
        setBoicScaleFieldErrors(serverFieldErrors)
        setBoicScaleErrorMessage(otherMessages[0] ?? '')
        return false
      }

      const savedScaleBaseline = {
        ...EMPTY_BLANKET_OIC_SCALE_FORM,
        packageNumber: boicScaleForm.packageNumber || selectedBlanketOicPackageNumber,
      }
      setBoicScaleForm(savedScaleBaseline)
      setBoicScaleBaselineForm(savedScaleBaseline)
      setIsAddingBoicScale(false)
      try {
        await reloadPermitScaleState()
        if (!onSamePermit()) return true
        setActionResult(scaleActionResult('Scale saved.'))
      } catch (refreshError) {
        if (!onSamePermit()) return true
        console.error(refreshError)
        setPermitTablesErrorMessage(
          'The Blanket OIC scale detail was added, but permit tables could not be refreshed.',
        )
        setActionResult(
          scaleActionResult('Scale saved.', 'Reload before adding another scale row.'),
        )
      }
      return true
    } catch (error) {
      console.error(error)
      if (onSamePermit()) {
        setBoicScaleErrorMessage(
          saveFailureMessage(error, 'Unable to add Blanket OIC scale detail.'),
        )
      }
      return false
    } finally {
      if (onSamePermit()) {
        scaleSaveInFlightRef.current = false
        setIsSavingBoicScale(false)
      }
    }
  }, [
    beginPermitRouteWork,
    boicScaleForm,
    boicScaleRemainingVolume,
    canEditBlanketOicScaleRows,
    detail?.oicApplicationNumber,
    detail?.permitNumber,
    blanketOicScaleActionsDisabled,
    permitNumber,
    reloadPermitScaleState,
    selectedBlanketOicPackageNumber,
  ])

  const onDeleteBlanketOicScale = useCallback(
    async (row: ProvincialPermitItemRow) => {
      const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
      if (!canEditBlanketOicScaleRows || !resolvedPermitNumber || !row.id) {
        throw new Error('This Blanket OIC scale is no longer available for removal.')
      }

      setActionResult(null)
      setIsDeletingBoicScaleId(row.id)
      const onSamePermit = beginPermitRouteWork()
      try {
        const result = await deleteBlanketOicScale({
          scaleId: row.id,
          permitNumber: resolvedPermitNumber,
        })
        if (!onSamePermit()) return
        if (!result.success) {
          throw new Error(
            result.errors[0] || result.message || 'Unable to remove Blanket OIC scale detail.',
          )
        }

        try {
          await reloadPermitScaleState()
          if (!onSamePermit()) return
          setActionResult(scaleActionResult('Scale deleted.'))
        } catch (refreshError) {
          if (!onSamePermit()) return
          console.error(refreshError)
          setPermitTablesErrorMessage(
            'The Blanket OIC scale was removed, but permit tables could not be refreshed. Reload the page.',
          )
          setActionResult(
            scaleActionResult('Scale deleted.', 'Reload before changing scale rows again.'),
          )
        }
      } catch (error) {
        console.error(error)
        throw error instanceof Error
          ? error
          : new Error('Unable to remove Blanket OIC scale detail.')
      } finally {
        if (onSamePermit()) setIsDeletingBoicScaleId(null)
      }
    },
    [
      beginPermitRouteWork,
      canEditBlanketOicScaleRows,
      detail?.permitNumber,
      permitNumber,
      reloadPermitScaleState,
    ],
  )

  const refreshPermitDocuments = useCallback(async () => {
    const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
    if (!resolvedPermitNumber) {
      return
    }

    const isCurrentDocumentsRequest = beginPermitDocumentsRequest()
    deferredPermitTabLoadsRef.current.delete('documents')
    setDeferredPermitTabLoading((current) => ({ ...current, documents: false }))
    try {
      const documentsResult = await fetchPermitDocuments(resolvedPermitNumber)
      if (isCurrentDocumentsRequest()) {
        setDocumentRows(documentsResult.rows)
        loadedDeferredPermitTabsRef.current.add('documents')
        setDeferredPermitTabLoaded((current) => ({ ...current, documents: true }))
        setDocumentsErrorMessage('')
      }
    } catch (error) {
      if (isCurrentDocumentsRequest()) {
        setDocumentsErrorMessage('Unable to retrieve permit documents.')
        throw error
      }
    }
  }, [beginPermitDocumentsRequest, detail?.permitNumber, permitNumber])

  // An upload can finish after the page moves to another permit, so its results apply only to the
  // permit it started on.
  const onUploadPermitVisit = beginPermitRouteWork()

  const onCancelPermitDocumentEditing = useCallback(() => {
    setPermitDocumentUploadDirty(false)
    setPermitDocumentUploadBusy(false)
    setPermitDocumentUploadResetKey((current) => current + 1)
    setActionResult(withoutActionError)
    setIsEditingPermitDocuments(false)
  }, [])

  const fetchPermitDocument = useCallback(
    (row: PermitDocumentRow) =>
      openPermitDocument(
        row.id,
        row.name,
        String(detail?.permitNumber ?? permitNumber ?? '').trim(),
      ),
    [detail?.permitNumber, permitNumber],
  )
  const showDocumentOpenError = useCallback(
    (message: string) => setActionResult({ kind: 'error', message, source: 'documents' }),
    [],
  )
  const onOpenDocument = useDocumentOpener({
    recordKey: permitNumber,
    fetchDocument: fetchPermitDocument,
    onStart: clearActionNotifications,
    onError: showDocumentOpenError,
  })

  const onOpenPermitReport = useCallback(async () => {
    const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
    if (!resolvedPermitNumber || !canOpenPermitReport) {
      return
    }

    setActionResult(null)
    setIsOpeningPermitReport(true)
    try {
      await runReport({
        reportId: 'permitReport',
        actionMapping: 'generate',
        values: { permitNumber: resolvedPermitNumber },
      })
    } catch (error) {
      console.error(error)
      setActionResult({
        kind: 'error',
        message:
          error instanceof ReportRequestError ? error.message : 'Unable to generate permit report.',
      })
    } finally {
      setIsOpeningPermitReport(false)
    }
  }, [canOpenPermitReport, detail?.permitNumber, permitNumber])

  const onSendPermitApprovalEmail = useCallback(
    async (approvalEmailAddress: string): Promise<boolean> => {
      const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
      if (!resolvedPermitNumber || !canSendPermitApproval) {
        return false
      }
      // A failure shows in the dialog, which stays open to retry.
      setActionResult((current) => (current?.completion ? current : null))
      setPermitApprovalEmailErrorMessage('')
      const clientEmail = normalizeTrimmedText(approvalEmailAddress)
      if (!isValidEmail(clientEmail)) {
        setPermitApprovalEmailErrorMessage('Enter one valid applicant email address.')
        return false
      }
      setIsSendingPermitEmail(true)
      const onSamePermit = beginPermitRouteWork()
      try {
        const result = await sendPermitApprovalEmail(resolvedPermitNumber, clientEmail)
        if (!onSamePermit()) return false
        if (result.success) {
          setActionResult((current) =>
            current?.completion
              ? {
                  ...current,
                  message: current.message.replace(
                    COMPLETION_EMAIL_NOT_SENT,
                    `The confirmation email was sent to the client (${clientEmail}).`,
                  ),
                }
              : {
                  kind: 'success',
                  title: 'Permit approval email sent.',
                  message: `Sent to the applicant (${clientEmail}).`,
                  source: 'email',
                },
          )
          return true
        }
        setPermitApprovalEmailErrorMessage(result.message || 'Permit email could not be sent.')
        return false
      } catch (error) {
        console.error(error)
        if (onSamePermit()) {
          setPermitApprovalEmailErrorMessage(
            saveFailureMessage(error, 'Unable to send permit email.'),
          )
        }
        return false
      } finally {
        if (onSamePermit()) setIsSendingPermitEmail(false)
      }
    },
    [beginPermitRouteWork, canSendPermitApproval, detail?.permitNumber, permitNumber],
  )

  // A save that succeeds checks whether it made the permit's scale fill its packages.
  const saveThenCheckReview = useCallback(
    async (save: () => Promise<boolean>): Promise<boolean> => {
      const onSamePermit = beginPermitRouteWork()
      const scaleFilledBeforeSave =
        !!tabsData && permitScaleFillsPackages(tabsData, !!detail?.blanketOic)
      const saved = await save()
      if (saved && onSamePermit()) setPermitReviewCheck({ scaleFilledBeforeSave })
      return saved
    },
    [beginPermitRouteWork, detail?.blanketOic, tabsData],
  )

  const onOpenPermitReviewRequest = useCallback(async () => {
    const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
    if (!resolvedPermitNumber || isSendingPermitEmail) return
    setIsSendingPermitEmail(true)
    const onSamePermit = beginPermitRouteWork()
    let defaults = { regionalEmailAddress: '', copyToEmailAddress: '' }
    try {
      defaults = await fetchPermitReviewRequestEmailDefaults(resolvedPermitNumber)
    } catch (error) {
      console.error(error)
    }
    if (!onSamePermit()) return
    setIsSendingPermitEmail(false)
    permitReviewRequestResultRef.current = null
    setPermitReviewRequestSendTo(defaults.regionalEmailAddress.trim())
    setPermitReviewRequestCopyTo(defaults.copyToEmailAddress.trim())
    setShowPermitReviewRequestCopyToError(false)
    setPermitReviewRequestOpen(true)
  }, [beginPermitRouteWork, detail?.permitNumber, isSendingPermitEmail, permitNumber])

  // INTENTIONAL_LEGACY_DIVERGENCE(PERMIT_REVIEW_REQUEST_PROMPT): the save that makes the permit's
  // scale fill its packages offers the review request, instead of the permit save.
  useEffect(() => {
    if (!permitReviewCheck || isPermitTablesLoading || isPermitBusy) return
    // eslint-disable-next-line @eslint-react/set-state-in-effect
    setPermitReviewCheck(null)
    if (
      permitReviewReady &&
      !permitReviewRequestSent &&
      !permitReviewCheck.scaleFilledBeforeSave &&
      !!tabsData &&
      permitScaleFillsPackages(tabsData, !!detail?.blanketOic)
    ) {
      void onOpenPermitReviewRequest()
    }
  }, [
    detail?.blanketOic,
    isPermitBusy,
    isPermitTablesLoading,
    onOpenPermitReviewRequest,
    permitReviewCheck,
    permitReviewReady,
    permitReviewRequestSent,
    tabsData,
  ])

  // The outcome shows on the page once the dialog closes. An invalid copy recipient keeps the
  // dialog open with the error on its field.
  const onSendPermitReviewRequest = useCallback(async (): Promise<boolean> => {
    const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
    const copyTo = normalizeTrimmedText(permitReviewRequestCopyTo)
    if (copyTo && !isValidEmail(copyTo)) {
      setShowPermitReviewRequestCopyToError(true)
      requestAnimationFrame(() => document.getElementById('permit-review-request-copy-to')?.focus())
      return false
    }
    setIsSendingPermitEmail(true)
    const onSamePermit = beginPermitRouteWork()
    let sent = false
    try {
      const result = await sendPermitReviewRequestEmail(resolvedPermitNumber, copyTo)
      if (!onSamePermit()) return false
      sent = result.success
      // The server returns a date only when this request records the first Blanket OIC request.
      // It sets both the Submit date and the received (request) date to that day.
      if (sent && result.permitRequestDate) {
        setDetail((current) =>
          current
            ? {
                ...current,
                applicationDate: result.permitRequestDate,
                receivedDate: result.permitRequestDate,
              }
            : current,
        )
        setPermitForm((current) =>
          current
            ? {
                ...current,
                permitSubmitDate: result.permitRequestDate,
                permitRequestDate: result.permitRequestDate,
              }
            : current,
        )
      }
    } catch (error) {
      console.error(error)
      if (!onSamePermit()) return false
    } finally {
      if (onSamePermit()) setIsSendingPermitEmail(false)
    }
    if (sent) setPermitReviewRequestSent(true)
    permitReviewRequestResultRef.current = sent
      ? REVIEW_REQUEST_SENT_RESULT
      : REVIEW_REQUEST_FAILED_RESULT
    return true
  }, [beginPermitRouteWork, detail?.permitNumber, permitNumber, permitReviewRequestCopyTo])

  const onRemoveDocument = useCallback(
    async (row: PermitDocumentRow) => {
      const resolvedPermitNumber = String(detail?.permitNumber ?? permitNumber ?? '').trim()
      if (!resolvedPermitNumber) {
        throw new Error('Permit number is unavailable.')
      }

      const invoiceDocument = isInvoiceDocumentRow(row)
      if (
        row.deletable === false ||
        !canDeletePermitDocuments ||
        (invoiceDocument && !canDeleteInvoiceDocuments)
      ) {
        throw new Error('This document cannot be deleted from the current permit.')
      }

      const isLatestRequest = beginDocumentRefreshRequest()
      setActionResult(null)
      setIsRemovingDocumentId(row.id)
      try {
        const removeResult = invoiceDocument
          ? await removePermitInvoiceDocument(row.id, resolvedPermitNumber)
          : isApplicationDocumentRow(row)
            ? await removePermitApplicationDocument(row.id, resolvedPermitNumber)
            : await removePermitDocument(row.id, resolvedPermitNumber)

        if (!isLatestRequest()) {
          return
        }
        if (!removeResult.success) {
          throw new Error('Document removal failed. Refresh and try again.')
        }

        try {
          await refreshPermitDocuments()
          if (isLatestRequest()) {
            setActionResult({ ...DOCUMENT_DELETED_RESULT, source: 'documents' })
          }
        } catch (refreshError) {
          if (isLatestRequest()) {
            console.error(refreshError)
            setDocumentsErrorMessage(
              'The document was deleted, but permit documents could not be refreshed. Reload the page.',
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
        throw error instanceof Error ? error : new Error('Unable to remove selected document.')
      } finally {
        if (isLatestRequest()) {
          setIsRemovingDocumentId(null)
        }
      }
    },
    [
      beginDocumentRefreshRequest,
      canDeleteInvoiceDocuments,
      canDeletePermitDocuments,
      detail?.permitNumber,
      permitNumber,
      refreshPermitDocuments,
    ],
  )

  const renderPermitTextInput = (
    field: PermitDetailFormField,
    labelText: string,
    isDisabled: boolean,
    maxLength?: number,
    required = false,
    helperText?: string,
  ) => (
    <TextInput
      id={`permit-${field}`}
      labelText={requiredLabel(labelText, required)}
      aria-required={required || undefined}
      helperText={helperText}
      value={permitForm?.[field] ?? ''}
      invalid={!!permitFieldError(field)}
      invalidText={permitFieldError(field)}
      onChange={(event) => setPermitFormField(field, event.target.value)}
      onBlur={field === 'permitReceiptNo' ? fillIssueDateFromReceipt : undefined}
      disabled={isDisabled}
      maxLength={maxLength}
    />
  )

  const renderPermitDateInput = (
    field: PermitDetailFormField,
    labelText: string,
    isDisabled: boolean,
    required = false,
  ) => (
    <IsoDatePicker
      id={`permit-${field}`}
      labelText={requiredLabel(labelText, required)}
      required={required}
      value={permitForm?.[field] ?? ''}
      invalid={!!permitFieldError(field)}
      invalidText={permitFieldError(field)}
      disabled={isDisabled}
      onFocus={field === 'permitExpiryDate' ? fillBlankPermitExpiryDate : undefined}
      onChange={(value) =>
        field === 'permitIssueDate' ? setPermitIssueDate(value) : setPermitFormField(field, value)
      }
    />
  )

  const renderPermitClientEditor = (kind: PermitClientKind, isDisabled: boolean) => {
    const isOwner = kind === 'owner'
    const { clientNumber: clientNumberField, location: locationField } = permitClientFields(kind)
    const clientNumber = permitForm?.[clientNumberField] ?? ''
    const locationCode = permitForm?.[locationField] ?? ''
    const locations = isOwner ? ownerClientLocations : agentClientLocations
    const clientData = isOwner ? ownerEditClientData : agentEditClientData
    const isLoading = isOwner ? isOwnerClientLookupLoading : isAgentClientLookupLoading
    const errorMessage = isOwner ? ownerClientLookupError : agentClientLookupError
    const labels = permitClientLabels(kind)
    const clientReadOnly = usesReviewedPermitFlow && (isOwner || !addingPermitAgent)

    return (
      <>
        <RecordFieldGrid editing>
          <ClientDetailsRows
            client={{
              label: labels.client,
              value: isLoading ? 'Loading…' : clientDisplayName(clientData, clientNumber),
              edit: clientReadOnly
                ? undefined
                : () => (
                    <ForestClientComboBox
                      id={`permit-${clientNumberField}`}
                      labelText={requiredLabel(labels.client)}
                      helperText="Enter name, acronym, or client number (min. 3 characters)"
                      value={clientNumber}
                      selectedClientName={clientDisplayName(clientData, '')}
                      counterpartyClientNumber={
                        isOwner
                          ? (permitForm?.agentClientNumber ?? '')
                          : (permitForm?.ownerClientNumber ?? '')
                      }
                      required
                      invalid={!!permitFieldError(clientNumberField)}
                      invalidText={permitFieldError(clientNumberField)}
                      disabled={isDisabled}
                      onChange={(selectedClientNumber) => {
                        setPermitClientNumber(kind, selectedClientNumber)
                        if (selectedClientNumber) {
                          void loadPermitClientLocations(
                            kind,
                            selectedClientNumber,
                            '',
                            permitClientLookupContext(
                              kind,
                              detail?.permitNumber ?? permitNumber,
                              permitForm?.ownerClientNumber,
                              permitForm?.agentClientNumber,
                            ),
                          )
                        }
                      }}
                    />
                  ),
            }}
            location={{
              label: labels.location,
              edit: () => (
                <Select
                  id={`permit-${locationField}`}
                  labelText={requiredLabel(labels.location)}
                  aria-required="true"
                  helperText={
                    clientNumber.trim() ? undefined : 'Available once a client is selected.'
                  }
                  value={locationCode}
                  invalid={!!permitFieldError(locationField)}
                  invalidText={permitFieldError(locationField)}
                  disabled={
                    isDisabled ||
                    isLoading ||
                    !clientNumber.trim() ||
                    !locations.some(isSelectableClientLocation)
                  }
                  onChange={(event) => setPermitClientLocation(kind, event.target.value)}
                >
                  <SelectItem value="" text={isLoading ? 'Loading locations' : 'Select location'} />
                  {locations.filter(isSelectableClientLocation).map((clientLocation) => (
                    <SelectItem
                      key={clientLocation.locationCode}
                      value={clientLocation.locationCode}
                      text={clientLocationLabel(
                        clientLocation.locationCode,
                        clientLocation.locationName,
                      )}
                    />
                  ))}
                </Select>
              ),
            }}
            clientData={clientData}
            isLoading={isLoading}
            showDetails={!!locationCode}
          />
        </RecordFieldGrid>
        {errorMessage && (
          <InlineNotification
            className="detail-context-notification"
            kind="warning"
            lowContrast
            hideCloseButton
            title="Client details unavailable"
            subtitle={errorMessage}
          />
        )}
      </>
    )
  }

  const renderPermitTextArea = (
    field: PermitDetailFormField,
    labelText: string,
    isDisabled: boolean,
    maxCount?: number,
  ) => (
    <TextArea
      id={`permit-${field}`}
      labelText={labelText}
      value={permitForm?.[field] ?? ''}
      invalid={!!permitFieldError(field)}
      invalidText={permitFieldError(field)}
      onChange={(event) => setPermitFormField(field, event.target.value)}
      disabled={isDisabled}
      rows={3}
      enableCounter={field === 'permitRemarks'}
      maxCount={maxCount}
      maxLength={maxCount}
    />
  )

  const detailMatchesRoute =
    !!detail && !!permitNumber && String(detail.permitNumber) === permitNumber
  const isRefreshingDetail = loading && detailMatchesRoute
  const isLoadingPermitExemptionContext =
    detailMatchesRoute && isPermitTablesLoading && !permitExemptionContextReady
  const permitDisplayNumber = formatPermitNumber(
    detailMatchesRoute ? detail?.permitNumber : permitNumber,
    detailMatchesRoute ? (detail?.permitStatusCode ?? detail?.permitStatusDescription) : null,
  )
  // Pages opened from this one name it by its title in their back link or breadcrumb. "(Pending)"
  // comes from the loaded status, so the title waits for this permit instead of changing once it
  // loads. A permit that fails to load is still named by its number.
  const permitPageTitle =
    detailMatchesRoute || errorMessage ? `Permit ${permitDisplayNumber}`.trim() : ''
  // Header links follow the target page's route permissions; other records show as text.
  const canOpenExemptions = canPerform('/exemptionSearch') && canPerform('/exemptionDetails')
  const relatedRecordReturnState = withDetailReturnTo(
    location.state,
    { label: permitPageTitle, to: locationPath(location) },
    detailReturnTo,
  )
  // A Blanket OIC permit's application is a hidden placeholder. On other permits, the
  // permit's own application stands in until its associated applications load.
  const relatedApplicationNumbers = blanketOicPermit
    ? []
    : associatedPermitApplications.length > 0
      ? associatedPermitApplications
      : detail?.applicationNumber
        ? [String(detail.applicationNumber)]
        : []
  const isReviewedPermitEdit = usesReviewedPermitFlow && isEditingPermit && !!permitForm

  const renderPermitClientEditActions = () => (
    <div className="legacy-search-actions permit-client-editor__actions">
      <Button
        kind="tertiary"
        size="md"
        disabled={isSavingPermitDetails}
        onClick={permitEditSections.cancelEditing}
      >
        Cancel
      </Button>
      <Button
        kind="primary"
        size="md"
        disabled={isSavingPermitDetails || isRefreshingPermitForEdit}
        renderIcon={isSavingPermitDetails ? PendingIcon : undefined}
        onClick={() => void saveThenCheckReview(onSavePermit)}
      >
        {isSavingPermitDetails
          ? 'Saving…'
          : usesReviewedPermitFlow
            ? 'Save changes'
            : 'Save permit'}
      </Button>
    </div>
  )

  const renderPermitEditActions = () =>
    detail && canSavePermit && isEditingPermit && !editingNewPermit ? (
      <div className="legacy-search-actions">
        <Button
          kind="tertiary"
          size="md"
          disabled={isSavingPermitDetails}
          onClick={permitEditSections.cancelEditing}
        >
          Cancel
        </Button>
        <Button
          kind="primary"
          size="md"
          disabled={isSavingPermitDetails || isRefreshingPermitForEdit}
          renderIcon={isSavingPermitDetails ? PendingIcon : undefined}
          onClick={() => void saveThenCheckReview(onSavePermit)}
        >
          {isSavingPermitDetails
            ? 'Saving…'
            : usesReviewedPermitFlow
              ? 'Save changes'
              : 'Save permit'}
        </Button>
      </div>
    ) : null

  // INTENTIONAL_LEGACY_DIVERGENCE(BOIC_PERMIT_FEDERAL_NOTICE): shown on every permit type.
  // The link is interactive content, which Carbon's plain InlineNotification rejects, so the notice
  // uses the app notification's rich-content form with the same look.
  const renderFederalPermitNotice = () => (
    <AppNotification
      className="detail-federal-permit-notice"
      kind="info"
      lowContrast
      revealKey="federal-permit-notice"
    >
      <span>
        If this provincial permit also requires a federal permit, apply through{' '}
        <a
          className="cds--link"
          href="https://www.nexcol-nceel.canada.ca/en/Home-Accueil"
          target="_blank"
          rel="noopener noreferrer"
        >
          Export Controls Online System (EXCOL)
        </a>
        .
      </span>
    </AppNotification>
  )

  // The Application number(s) table: read-only in view mode, and with an Include in permit tick
  // for each row while the permit's applications can change in edit mode.
  const renderMinisterialPermitApplications = () => {
    const selectable = isMinisterialPermitEdit && canRemovePermitApplications
    const applicationLink = (applicationNumber: string) => (
      <Link
        to={`/provincial/application/${encodeURIComponent(applicationNumber)}`}
        state={relatedRecordReturnState}
      >
        {applicationNumber}
      </Link>
    )
    const content = () => {
      if (isPermitTablesLoading || (selectable && isLoadingAvailableApplications)) {
        return <InlineLoading description="Loading permit applications…" />
      }
      if (permitTablesErrorMessage) {
        return (
          <EmptyState
            title="Applications unavailable"
            description={permitTablesErrorMessage}
            headingLevel={3}
            role="alert"
          />
        )
      }
      if (selectable && canAddPermitApplications && availablePermitApplicationsError) {
        return (
          <EmptyState
            title="Applications unavailable"
            description={availablePermitApplicationsError}
            headingLevel={3}
            role="alert"
            action={
              <Button
                kind="tertiary"
                size="md"
                onClick={() => void reloadAvailablePermitApplications()}
              >
                Retry
              </Button>
            }
          />
        )
      }
      if (ministerialApplicationRows.length === 0) {
        return selectable ? (
          <EmptyState
            title="No applications available"
            description="No applications are available to include in this permit."
            headingLevel={3}
          />
        ) : (
          <p className="detail-field-value">
            <EmptyValue />
          </p>
        )
      }
      return (
        <TableFrame
          ariaLabel="Application number(s)"
          className="ministerial-permit-details__application-table"
        >
          <Table size="md" useZebraStyles>
            <TableHead>
              <TableRow>
                {selectable && <TableHeader>Include in permit</TableHeader>}
                <TableHeader>Application number</TableHeader>
                <TableHeader>Pieces</TableHeader>
                <TableHeader>Volume (m³)</TableHeader>
              </TableRow>
            </TableHead>
            <TableBody>
              {ministerialApplicationRows.map((row) => (
                <TableRow
                  key={row.applicationNumber}
                  className={
                    selectable && row.disabled
                      ? 'ministerial-permit-details__application-row--disabled'
                      : undefined
                  }
                >
                  {selectable && (
                    <TableCell>
                      <DisabledButtonTooltip
                        disabled={row.disabled}
                        description={row.disabledReason || undefined}
                      >
                        <Checkbox
                          id={`permit-application-${row.applicationNumber}`}
                          hideLabel
                          labelText={`Include application ${row.applicationNumber} in permit`}
                          checked={row.checked}
                          disabled={row.disabled || isPermitBusy}
                          onChange={(_, { checked }) =>
                            setMinisterialApplicationDraft((current) => {
                              const next = { ...current }
                              if (checked === row.included) delete next[row.applicationNumber]
                              else next[row.applicationNumber] = checked
                              return next
                            })
                          }
                        />
                      </DisabledButtonTooltip>
                    </TableCell>
                  )}
                  <TableCell>{applicationLink(row.applicationNumber)}</TableCell>
                  <TableCell>{displayValue(row.pieces?.toLocaleString())}</TableCell>
                  <TableCell>{displayVolume(row.volume)}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableFrame>
      )
    }
    return (
      <div className="ministerial-permit-details__applications">
        <p className="detail-field-label">Application number(s)</p>
        {content()}
      </div>
    )
  }

  // Provincial Submitters see the status as text unless they can change it (Payment pending).
  const renderPermitStatusField = () =>
    detail && (
      <RecordField
        label="Status"
        value={displayValue(
          formatPermitStatus(detail.permitStatusCode, detail.permitStatusDescription),
        )}
        edit={
          permitStatusSelectShown
            ? () => (
                <Select
                  id="permit-permitStatus"
                  labelText={requiredLabel('Status')}
                  aria-required="true"
                  value={permitForm?.permitStatus ?? ''}
                  invalid={!!permitFieldError('permitStatus')}
                  invalidText={permitFieldError('permitStatus')}
                  onChange={(event) => setPermitFormField('permitStatus', event.target.value)}
                  disabled={
                    !canEditPermitStatus ||
                    isPermitOptionsLoading ||
                    permitStatusOptions.length === 0
                  }
                >
                  <SelectItem value="" text="Select a permit status" />
                  {editablePermitStatusOptions.map((option) => (
                    <SelectItem key={option.value} value={option.value} text={option.label} />
                  ))}
                </Select>
              )
            : undefined
        }
      />
    )

  // Provincial Submitters never edit the permit dates, so they stay text in edit mode.
  const renderPermitDateFields = () =>
    detail && (
      <>
        <RecordField
          label="Submit date"
          value={detail.applicationDate}
          edit={
            provincialSubmitter
              ? undefined
              : () =>
                  renderPermitDateInput(
                    'permitSubmitDate',
                    'Submit date',
                    !canCorrectPermitSubmitDate,
                    requiresCompletionSubmitDate && canCorrectPermitSubmitDate,
                  )
          }
        />
        <RecordField
          label="Issued date"
          value={detail.issueDate}
          edit={
            provincialSubmitter
              ? undefined
              : () =>
                  renderPermitDateInput(
                    'permitIssueDate',
                    'Issued date',
                    !canReviewPermits || invoiceMaterialLocked,
                    requiresPermitCompletionDates && canReviewPermits && !invoiceMaterialLocked,
                  )
          }
        />
        <RecordField
          label="Expiry date"
          value={detail.expiryDate}
          edit={
            provincialSubmitter
              ? undefined
              : () =>
                  renderPermitDateInput(
                    'permitExpiryDate',
                    'Expiry date',
                    !canReviewPermits || invoiceMaterialLocked,
                    requiresPermitCompletionDates && canReviewPermits && !invoiceMaterialLocked,
                  )
          }
        />
      </>
    )

  // Blanket OIC uses its full name in both record modes.
  const permitExemptionType = detail?.blanketOic ? 'Blanket OIC' : detail?.exemptionTypeDescription

  const permitExemptionLink = detail?.exemptionNumber ? (
    <Link
      to={`/provincial/exemption/${encodeURIComponent(detail.exemptionNumber)}`}
      state={relatedRecordReturnState}
    >
      {detail.exemptionNumber}
    </Link>
  ) : null

  // The applications table sits between the field rows and Remarks, outside the field grid.
  const renderReviewedPermitFields = () => {
    if (!detail) return null
    return (
      <>
        <RecordFieldGrid editing={isReviewedPermitEdit}>
          <RecordFieldRow>{renderPermitStatusField()}</RecordFieldRow>
          <RecordFieldRow>
            <RecordField label="Exemption number" value={permitExemptionLink} />
            <RecordField label="Exemption type" value={permitExemptionType} />
            <RecordField
              label="Region"
              span="wide"
              value={detail.region ?? detail.orgUnitNumber}
              edit={
                detail.blanketOic
                  ? () => (
                      <Select
                        id="permit-orgUnitNumber"
                        labelText={requiredLabel('Region')}
                        aria-required="true"
                        value={permitForm?.orgUnitNumber ?? ''}
                        invalid={!!permitFieldError('orgUnitNumber')}
                        invalidText={permitFieldError('orgUnitNumber')}
                        helperText={
                          blanketOicRegionBoundToApplication
                            ? 'Region cannot be changed after the first package is created.'
                            : undefined
                        }
                        onChange={(event) =>
                          setPermitFormField('orgUnitNumber', event.target.value)
                        }
                        disabled={
                          invoiceMaterialLocked ||
                          blanketOicRegionBoundToApplication ||
                          isSavingBoicPackage ||
                          isPermitOptionsLoading ||
                          blanketOicRegionOptionsLoading ||
                          !!blanketOicRegionError ||
                          editablePermitRegionOptions.length === 0
                        }
                      >
                        <SelectItem value="" text="Select a region" />
                        {editablePermitRegionOptions.map((option) => (
                          <SelectItem key={option.value} value={option.value} text={option.label} />
                        ))}
                      </Select>
                    )
                  : undefined
              }
            />
          </RecordFieldRow>
          <RecordFieldRow>{renderPermitDateFields()}</RecordFieldRow>
          <RecordFieldRow>
            <RecordField
              label="Total exemption volume (m³)"
              value={displayVolume(detail.approvedExemptionVolume)}
            />
            <RecordField
              label="Total volume remaining (m³)"
              value={displayVolume(detail.exemptionVolumeRemaining)}
            />
            <RecordField
              label="Current permit pieces"
              value={ministerialDraftPermitTotals?.pieces ?? detail.numberOfPieces}
            />
            <RecordField
              label="Current permit volume (m³)"
              value={displayVolume(ministerialDraftPermitTotals?.volume ?? detail.permitVolume)}
            />
          </RecordFieldRow>
          <RecordFieldRow hidden={!detail.blanketOic}>
            <RecordField
              label="Permit request pieces"
              value={detail.oicRequestPieces}
              edit={() =>
                renderPermitTextInput(
                  'oicPermitTotalPieces',
                  'Permit request pieces',
                  false,
                  undefined,
                  requiresOicRequestPieces,
                )
              }
            />
            <RecordField
              label="Permit request volume (m³)"
              value={displayVolume(detail.oicRequestVolume)}
              edit={() =>
                renderPermitTextInput(
                  'oicPermitTotalVolume',
                  'Permit request volume (m³)',
                  false,
                  undefined,
                  requiresOicRequestVolume,
                )
              }
            />
          </RecordFieldRow>
        </RecordFieldGrid>
        {ministerialPermit && renderMinisterialPermitApplications()}
        <RecordFieldGrid editing={isReviewedPermitEdit}>
          <RecordFieldRow>
            <RecordField
              label="Remarks"
              span="full"
              value={detail.remarks}
              edit={() =>
                renderPermitTextArea('permitRemarks', 'Remarks', false, MAX_PERMIT_REMARKS_LENGTH)
              }
            />
          </RecordFieldRow>
        </RecordFieldGrid>
      </>
    )
  }

  // Permit types outside the reviewed BOIC and Ministerial flows: summary and volume cards.
  const renderPermitSummaryFields = () => {
    if (!detail) return null
    return (
      <RecordFieldGrid editing={isEditingPermit && !!permitForm}>
        <RecordFieldRow>{renderPermitStatusField()}</RecordFieldRow>
        <RecordFieldRow>
          <RecordField
            label="Permit number"
            value={formatPermitNumber(
              detail.permitNumber,
              detail.permitStatusCode ?? detail.permitStatusDescription,
            )}
          />
          <RecordField label="Application number(s)" value={permitApplicationNumberSummary} />
        </RecordFieldRow>
        <RecordFieldRow>
          <RecordField label="Exemption number" value={permitExemptionLink} />
          <RecordField label="Exemption type" value={permitExemptionType} />
          <RecordField label="Region" span="wide" value={detail.region ?? detail.orgUnitNumber} />
        </RecordFieldRow>
        <RecordFieldRow>{renderPermitDateFields()}</RecordFieldRow>
      </RecordFieldGrid>
    )
  }

  const renderPermitVolumeFields = () => {
    if (!detail) return null
    return (
      <RecordFieldGrid editing={isEditingPermit && !!permitForm}>
        <RecordFieldRow>
          <RecordField
            label="Total exemption volume (m³)"
            value={displayVolume(detail.approvedExemptionVolume)}
          />
          <RecordField
            label="Total volume remaining (m³)"
            value={displayVolume(detail.exemptionVolumeRemaining)}
          />
          <RecordField label="Current permit pieces" value={detail.numberOfPieces} />
          <RecordField
            label="Current permit volume (m³)"
            value={displayVolume(detail.permitVolume)}
          />
        </RecordFieldRow>
        <RecordFieldRow>
          <RecordField
            label="Remarks"
            span="full"
            value={detail.remarks}
            edit={() =>
              renderPermitTextArea('permitRemarks', 'Remarks', false, MAX_PERMIT_REMARKS_LENGTH)
            }
          />
        </RecordFieldRow>
      </RecordFieldGrid>
    )
  }

  const renderShippingFields = () => {
    if (!detail) return null
    const editing = isEditingShipping && !!permitForm
    const otherPortSelected = editing
      ? permitForm?.portOfExport.trim().toUpperCase() === 'OT'
      : detail.portOfExportCode?.trim().toUpperCase() === 'OT'
    // A locked other port name can't be filled in, so Other stays an option only as the saved port.
    const otherPortSaved = detail.portOfExportCode?.trim().toUpperCase() === 'OT'
    const portOptions = (shippingReferences?.ports ?? []).filter(
      (option) =>
        !otherPortOfExportLocked || otherPortSaved || option.code.trim().toUpperCase() !== 'OT',
    )
    return (
      <RecordFieldGrid editing={editing}>
        <RecordFieldRow>
          <RecordField
            label="Purchaser"
            span="wide"
            value={detail.destinationCompanyName}
            edit={() =>
              renderPermitTextInput(
                'destinationCompanyName',
                'Purchaser',
                false,
                52,
                true,
                'Company name',
              )
            }
          />
        </RecordFieldRow>
        <RecordFieldRow>
          <RecordField
            label="Final destination country"
            span="wide"
            value={shippingReferenceLabel(
              shippingReferences?.countries,
              detail.destinationCountryCode,
            )}
            edit={() => (
              <>
                {usesReviewedPermitFlow ? (
                  <PermitCountrySelect
                    id="permit-destinationCountry"
                    labelText={requiredLabel('Final destination country')}
                    required
                    value={permitForm?.destinationCountry ?? ''}
                    options={(shippingReferences?.countries ?? []).map((option) => ({
                      value: option.code,
                      label: formatShippingReferenceOption(option),
                    }))}
                    placeholder="Search and select a final destination country"
                    invalid={!!permitFieldError('destinationCountry')}
                    invalidText={permitFieldError('destinationCountry')}
                    onChange={(value) => setPermitFormField('destinationCountry', value)}
                    disabled={isShippingReferencesLoading || !shippingReferences}
                  />
                ) : (
                  <Select
                    id="permit-destinationCountry"
                    labelText={requiredLabel('Final destination country')}
                    aria-required="true"
                    value={permitForm?.destinationCountry ?? ''}
                    invalid={!!permitFieldError('destinationCountry')}
                    invalidText={permitFieldError('destinationCountry')}
                    onChange={(event) =>
                      setPermitFormField('destinationCountry', event.target.value)
                    }
                    disabled={isShippingReferencesLoading || !shippingReferences}
                  >
                    <SelectItem value="" text="Select a final destination country" />
                    {(shippingReferences?.countries ?? []).map((option) => (
                      <SelectItem
                        key={option.code}
                        value={option.code}
                        text={formatShippingReferenceOption(option)}
                      />
                    ))}
                  </Select>
                )}
              </>
            )}
          />
        </RecordFieldRow>
        <RecordFieldRow>
          <RecordField
            label="Transport type"
            value={shippingReferenceLabel(
              shippingReferences?.transportTypes,
              detail.transportTypeCode,
            )}
            edit={() => (
              <Select
                id="permit-transportType"
                labelText={requiredLabel('Transport type')}
                aria-required="true"
                value={permitForm?.transportType ?? ''}
                invalid={!!permitFieldError('transportType')}
                invalidText={permitFieldError('transportType')}
                onChange={(event) => setPermitFormField('transportType', event.target.value)}
                disabled={isShippingReferencesLoading || !shippingReferences}
              >
                <SelectItem value="" text="Select a transport type" />
                {(shippingReferences?.transportTypes ?? []).map((option) => (
                  <SelectItem
                    key={option.code}
                    value={option.code}
                    text={formatShippingReferenceOption(option)}
                  />
                ))}
              </Select>
            )}
          />
          <RecordField
            label="Transport name"
            value={detail.transportName}
            edit={() => renderPermitTextInput('transportName', 'Transport name', false, 26, true)}
          />
        </RecordFieldRow>
        <RecordFieldRow>
          <RecordField
            label="Estimated shipping date"
            value={detail.estimatedShippingDate}
            edit={() => (
              <IsoDatePicker
                id="permit-estimatedShippingDate"
                labelText={requiredLabel('Estimated shipping date')}
                required
                value={permitForm?.estimatedShippingDate ?? ''}
                invalid={!!permitFieldError('estimatedShippingDate')}
                invalidText={permitFieldError('estimatedShippingDate')}
                onChange={(value) => setPermitFormField('estimatedShippingDate', value)}
              />
            )}
          />
        </RecordFieldRow>
        <RecordFieldRow>
          <RecordField
            label="Customs port of export"
            value={shippingReferenceLabel(shippingReferences?.ports, detail.portOfExportCode)}
            edit={() => (
              <Select
                id="permit-portOfExport"
                labelText={requiredLabel('Customs port of export')}
                aria-required="true"
                value={permitForm?.portOfExport ?? ''}
                invalid={!!permitFieldError('portOfExport')}
                invalidText={permitFieldError('portOfExport')}
                onChange={(event) => {
                  const portCode = event.target.value
                  setPermitForm((current) =>
                    current
                      ? {
                          ...current,
                          portOfExport: portCode,
                          otherPortOfExport:
                            portCode.toUpperCase() !== 'OT'
                              ? ''
                              : otherPortOfExportLocked
                                ? detailValue(detail.otherPortOfExport)
                                : current.otherPortOfExport,
                        }
                      : current,
                  )
                }}
                disabled={portOfExportLocked || isShippingReferencesLoading || !shippingReferences}
              >
                <SelectItem value="" text="Select a customs port of export" />
                {portOptions.map((option) => (
                  <SelectItem
                    key={option.code}
                    value={option.code}
                    text={formatShippingReferenceOption(option)}
                  />
                ))}
              </Select>
            )}
          />
          <RecordField
            label="Other port of export name"
            hidden={!otherPortSelected}
            value={detail.otherPortOfExport}
            edit={() =>
              renderPermitTextInput(
                'otherPortOfExport',
                'Other port of export name',
                otherPortOfExportLocked,
                34,
                true,
              )
            }
          />
        </RecordFieldRow>
      </RecordFieldGrid>
    )
  }

  const renderFeeOverrideFields = () => {
    if (!feeOverrideContext || !feeOverrideForm) return null
    const editing = isEditingFeeOverride
    const fields = editing ? feeOverrideForm : feeOverrideContext
    return (
      <RecordFieldGrid
        ref={permitEditSections.sectionRef('feeOverride')}
        editing={editing || !usesReviewedPermitFlow}
      >
        <RecordFieldRow>
          <RecordField
            label="Override fees?"
            value={fields.overrideEnabled ? 'Yes' : 'No'}
            edit={() => (
              <RadioButtonGroup
                legendText="Override fees?"
                name={editing ? 'permit-override-enabled' : 'permit-override-enabled-view'}
                valueSelected={fields.overrideEnabled ? 'true' : 'false'}
                disabled={!editing || isSavingFeeOverride}
                onChange={(value) => {
                  setFeeOverrideFieldErrors({})
                  setFeeOverrideForm((current) =>
                    current ? { ...current, overrideEnabled: value === 'true' } : current,
                  )
                }}
              >
                <RadioButton
                  id={editing ? 'permitOverrideEnabledNo' : 'permitOverrideEnabledViewNo'}
                  labelText="No"
                  value="false"
                />
                <RadioButton
                  id={editing ? 'permitOverrideEnabledYes' : 'permitOverrideEnabledViewYes'}
                  labelText="Yes"
                  value="true"
                />
              </RadioButtonGroup>
            )}
          />
        </RecordFieldRow>
        <RecordFieldRow hidden={!fields.overrideEnabled}>
          <RecordField
            label="Override fee (CAD)"
            value={
              fields.overrideFee.trim() ? `$${formatAmount(Number(fields.overrideFee))}` : null
            }
            edit={() => (
              <TextInput
                id={editing ? 'permitOverrideFee' : 'permitOverrideFeeDisplay'}
                labelText={requiredLabel('Override fee (CAD)', editing)}
                aria-required={editing ? 'true' : undefined}
                value={fields.overrideFee}
                invalid={!!feeOverrideFieldErrors.overrideFee}
                invalidText={feeOverrideFieldErrors.overrideFee}
                disabled={!editing || isSavingFeeOverride}
                onChange={(event) => {
                  setFeeOverrideFieldErrors((current) => ({
                    ...current,
                    overrideFee: undefined,
                  }))
                  setFeeOverrideForm((current) =>
                    current ? { ...current, overrideFee: event.target.value } : current,
                  )
                }}
              />
            )}
          />
        </RecordFieldRow>
        <RecordFieldRow hidden={!fields.overrideEnabled}>
          <RecordField
            label="Override comment"
            span="full"
            value={fields.overrideComment}
            edit={() => (
              <TextArea
                id={editing ? 'permitOverrideComment' : 'permitOverrideCommentDisplay'}
                labelText="Override comment"
                enableCounter
                maxCount={250}
                maxLength={250}
                value={fields.overrideComment}
                invalid={!!feeOverrideFieldErrors.overrideComment}
                invalidText={feeOverrideFieldErrors.overrideComment}
                disabled={!editing || isSavingFeeOverride}
                onChange={(event) => {
                  setFeeOverrideFieldErrors((current) => ({
                    ...current,
                    overrideComment: undefined,
                  }))
                  setFeeOverrideForm((current) =>
                    current ? { ...current, overrideComment: event.target.value } : current,
                  )
                }}
              />
            )}
          />
        </RecordFieldRow>
      </RecordFieldGrid>
    )
  }

  const renderPermitFeeSummary = () => {
    if (!detail) return null
    const showReviewedPermitFeeSummary = usesReviewedPermitFlow && !isEditingPermit
    const totalVolumeValue = feeSummaryStatus ?? (formatVolume(totalFeeVolume) || 'Unavailable')
    // An override replaces the calculated fee.
    const totalFeesValue =
      feeSummaryStatus ??
      (!feeOverrideContext
        ? editContextLoadFailed
          ? 'Unavailable'
          : 'Loading…'
        : feeOverrideContext.overrideEnabled
          ? `$${formatAmount(Number(feeOverrideContext.overrideFee))}`
          : permitFeesMasked
            ? ''
            : `$${formatAmount(calculatedPermitFee)}`)
    return (
      <fieldset ref={permitEditSections.sectionRef('permit')} className="legacy-form-fieldset">
        <legend className={showReviewedPermitFeeSummary ? 'cds--visually-hidden' : undefined}>
          Permit fee summary
        </legend>
        {isEditingFeeOverride && feeOverrideForm?.overrideEnabled && <RequiredFieldsLegend />}
        {showReviewedPermitFeeSummary ? (
          <RecordFieldGrid>
            <RecordFieldRow>
              <RecordField
                label="Receipt number"
                value={detail.receiptNumber}
                hidden={!showReceiptNumber}
              />
              {[
                ['Total volume (m³)', totalVolumeValue],
                ['Total fees (CAD)', totalFeesValue],
              ].map(([label, value]) => (
                <RecordField key={label} label={label} value={value} />
              ))}
            </RecordFieldRow>
          </RecordFieldGrid>
        ) : (
          <RecordFieldGrid>
            <RecordFieldRow>
              {showReceiptNumber && (
                <RecordFieldCell>
                  {isEditingPermit && permitForm ? (
                    renderPermitTextInput(
                      'permitReceiptNo',
                      'Receipt number',
                      receiptNumberLocked ||
                        !canReviewPermits ||
                        // Entering a receipt can issue the permit, so wait for its applications.
                        (!permitTablesAvailable && !permitTablesErrorMessage),
                      50,
                    )
                  ) : (
                    <TextInput
                      id="permitFeeReceiptNumber"
                      labelText="Receipt number"
                      value={displayValueText(detail.receiptNumber)}
                      disabled
                    />
                  )}
                </RecordFieldCell>
              )}
              <RecordFieldCell>
                <TextInput
                  id="permitFeeTotalVolume"
                  labelText="Total volume (m³)"
                  value={totalVolumeValue}
                  disabled
                />
              </RecordFieldCell>
              <RecordFieldCell>
                <TextInput
                  id="permitTotalFees"
                  labelText="Total fees (CAD)"
                  value={displayValueText(totalFeesValue)}
                  disabled
                />
              </RecordFieldCell>
            </RecordFieldRow>
          </RecordFieldGrid>
        )}
        {showReviewedPermitFeeSummary || editingNewPermit
          ? null
          : (isEditingPermit || canEditReceiptNumber) && (
              <div className="legacy-search-actions">
                {isEditingPermit ? (
                  <>
                    <Button
                      kind="tertiary"
                      size="md"
                      disabled={isSavingPermit}
                      onClick={permitEditSections.cancelEditing}
                    >
                      Cancel
                    </Button>
                    <Button
                      kind="primary"
                      size="md"
                      disabled={isSavingPermit || isRefreshingPermitForEdit}
                      renderIcon={isSavingPermit ? PendingIcon : undefined}
                      onClick={() => void saveThenCheckReview(onSavePermit)}
                    >
                      {isSavingPermit
                        ? 'Saving…'
                        : usesReviewedPermitFlow
                          ? 'Save changes'
                          : 'Save permit'}
                    </Button>
                  </>
                ) : (
                  <Button
                    kind="tertiary"
                    size="md"
                    ref={permitEditSections.editButtonRef('permit', 'newPermit')}
                    onClick={startPermitEdit}
                  >
                    Edit permit
                  </Button>
                )}
              </div>
            )}

        {!feeOverrideContext || !feeOverrideForm ? (
          <p>
            {editContextLoadFailed
              ? 'Fee override details are unavailable. No override changes can be saved.'
              : 'Loading fee override details…'}
          </p>
        ) : isEditingFeeOverride ? (
          <>
            {renderFeeOverrideFields()}
            <div className="legacy-search-actions">
              <Button
                kind="tertiary"
                size="md"
                disabled={isSavingFeeOverride}
                onClick={permitEditSections.cancelEditing}
              >
                Cancel
              </Button>
              <Button
                kind="primary"
                size="md"
                disabled={isSavingFeeOverride || isRefreshingPermitForEdit}
                renderIcon={isSavingFeeOverride ? PendingIcon : undefined}
                onClick={() => void onSaveFeeOverride()}
              >
                {isSavingFeeOverride
                  ? 'Saving…'
                  : usesReviewedPermitFlow
                    ? 'Save changes'
                    : 'Save fee override'}
              </Button>
            </div>
          </>
        ) : (
          <>
            {renderFeeOverrideFields()}
            {!usesReviewedPermitFlow && canEditFeeOverride && (
              <div className="legacy-search-actions">
                <Button
                  kind="tertiary"
                  size="md"
                  disabled={isSavingFeeOverride}
                  ref={permitEditSections.editButtonRef('feeOverride')}
                  onClick={startFeeOverrideEdit}
                >
                  Edit fee override
                </Button>
              </div>
            )}
          </>
        )}
      </fieldset>
    )
  }

  // A Summary of scale result moves to the top of the tab while the summary itself is hidden.
  const scaleSummaryShown =
    !permitScaleEmpty &&
    !blanketOicPackageCreationRequired &&
    !isPermitTablesLoading &&
    !permitTablesErrorMessage &&
    (!detail?.blanketOic || !!selectedBlanketOicPackage)
  const scaleSummaryActionResult =
    actionResult?.source === 'scale-summary' && scaleSummaryShown ? actionResult : null
  const scaleTabActionResult =
    actionResult?.source === 'scale' ||
    (actionResult?.source === 'scale-summary' && !scaleSummaryShown)
      ? actionResult
      : null
  const renderSectionSaveResult = (source: PermitActionResultSource) =>
    actionResult?.source === source ? (
      <ActionResultNotification
        result={actionResult}
        onClose={() => setActionResult(null)}
        focusOnReveal={actionResult.focusOnReveal}
      />
    ) : null

  const renderScaleSummary = () => {
    if (!detail) return null
    return (
      <section
        ref={permitEditSections.sectionRef('scaleSelection')}
        className="permit-scale-summary"
        aria-labelledby="permit-scale-summary-title"
        hidden={
          blanketOicPackageCreationRequired ||
          permitScaleEmpty ||
          (ministerialPermit && isPermitTablesLoading) ||
          tabsData === null
        }
      >
        <div className="permit-scale-summary__header">
          <h3 id="permit-scale-summary-title" className="detail-section-subtitle">
            Summary of scale
          </h3>
          {ministerialPermit &&
            canEditNormalPermitScaleRows &&
            ministerialScaleSelectionDraft === null &&
            packageScopedItems.length > 0 && (
              <Button
                kind="tertiary"
                size="md"
                renderIcon={Edit}
                ref={permitEditSections.editButtonRef('scaleSelection')}
                onClick={startScaleSelectionEdit}
              >
                Edit scale selection
              </Button>
            )}
          {canEditBlanketOicScaleRows && selectedBlanketOicPackage && (
            <Button
              id="add-boic-scale"
              kind="tertiary"
              size="md"
              renderIcon={Add}
              disabled={blanketOicScaleActionsDisabled || isAddingBoicScale}
              onClick={(event) => startBlanketOicScale(event.currentTarget)}
            >
              Add scale
            </Button>
          )}
        </div>
        {scaleSummaryActionResult && (
          <ActionResultNotification
            result={scaleSummaryActionResult}
            onClose={() => setActionResult(null)}
            focusOnReveal={
              scaleSummaryActionResult.focusOnReveal ||
              (ministerialPermit && packageScopedItems.length === 0)
            }
          />
        )}
        {detail.blanketOic && selectedBlanketOicPackage && (
          <RecordFieldGrid>
            <RecordFieldRow>
              <RecordField
                label="Current package volume (m³)"
                value={
                  <>
                    {formatVolume(selectedBlanketOicPackage.currentPackageVolume) ||
                      formatVolume(
                        selectedPermitScaleTotalsByPackage.get(
                          selectedBlanketOicPackage.packageNumber,
                        )?.volume ?? 0,
                      )}
                  </>
                }
              />
              <RecordField
                label="Current package pieces"
                value={
                  <>
                    {(
                      selectedPermitScaleTotalsByPackage.get(
                        selectedBlanketOicPackage.packageNumber,
                      )?.pieces ?? 0
                    ).toLocaleString()}
                  </>
                }
              />
            </RecordFieldRow>
          </RecordFieldGrid>
        )}
        {!detail.blanketOic &&
          !ministerialPermit &&
          !isPermitTablesLoading &&
          !permitTablesErrorMessage &&
          selectedNormalPermitPackage && (
            <RecordFieldGrid>
              <RecordFieldRow>
                <RecordField
                  label="Current package volume (m³)"
                  value={formatVolume(
                    selectedPermitScaleTotalsByPackage.get(
                      selectedNormalPermitPackage.packageNumber,
                    )?.volume ?? 0,
                  )}
                />
                <RecordField
                  label="Current package pieces"
                  value={(
                    selectedPermitScaleTotalsByPackage.get(
                      selectedNormalPermitPackage.packageNumber,
                    )?.pieces ?? 0
                  ).toLocaleString()}
                />
              </RecordFieldRow>
            </RecordFieldGrid>
          )}
        {!permitTablesErrorMessage &&
          !permitScaleEmpty &&
          (packageScopedItems.length > 0 ? (
            <TableFrame ariaLabel={usesReviewedPermitFlow ? 'Scale rows' : 'Permit item rows'}>
              <Table size="md" useZebraStyles>
                <TableHead>
                  <TableRow>
                    {canDisplayNormalPermitScaleMembership && (
                      <TableHeader>Include in permit</TableHeader>
                    )}
                    <TableHeader>Timber mark</TableHeader>
                    <TableHeader>Scale type</TableHeader>
                    {canDisplayNormalPermitScaleMembership && <TableHeader>Permit</TableHeader>}
                    {canDisplayNormalPermitScaleMembership && !ministerialPermit && (
                      <TableHeader>Package</TableHeader>
                    )}
                    <TableHeader>Pieces</TableHeader>
                    <TableHeader>Species</TableHeader>
                    <TableHeader>Grade</TableHeader>
                    <TableHeader>Volume (m³)</TableHeader>
                    {canEditBlanketOicScaleRows && <TableHeader>Actions</TableHeader>}
                  </TableRow>
                </TableHead>
                <TableBody>
                  {packageScopedItems.map((row) => (
                    <TableRow key={row.id}>
                      {canDisplayNormalPermitScaleMembership && (
                        <TableCell>
                          <Checkbox
                            id={`permit-scale-${row.id}`}
                            labelText={`Include scale ${row.id} in permit`}
                            hideLabel
                            checked={
                              ministerialScaleSelectionDraft?.[row.id] ?? row.includedInPermit
                            }
                            disabled={
                              !canEditNormalPermitScaleRows ||
                              isUpdatingScaleId !== null ||
                              isSavingScaleSelection ||
                              (ministerialPermit && ministerialScaleSelectionDraft === null)
                            }
                            onChange={(_, { checked }) => {
                              if (ministerialPermit) {
                                setMinisterialScaleSelectionDraft((current) =>
                                  current === null
                                    ? null
                                    : {
                                        ...current,
                                        [row.id]: Boolean(checked),
                                      },
                                )
                              } else {
                                void onToggleScaleAttachment(row.id, Boolean(checked))
                              }
                            }}
                          />
                        </TableCell>
                      )}
                      <TableCell>{displayTableValue(row.timberMark)}</TableCell>
                      <TableCell>{displayTableValue(row.scaleType)}</TableCell>
                      {canDisplayNormalPermitScaleMembership && (
                        <TableCell>{displayTableValue(row.permitNumber)}</TableCell>
                      )}
                      {canDisplayNormalPermitScaleMembership && !ministerialPermit && (
                        <TableCell>{displayTableValue(row.packageNumber)}</TableCell>
                      )}
                      <TableCell>{row.pieces.toLocaleString()}</TableCell>
                      <TableCell>{displayTableValue(row.species)}</TableCell>
                      <TableCell>{displayTableValue(row.grade)}</TableCell>
                      <TableCell>{formatVolume(row.volume)}</TableCell>
                      {canEditBlanketOicScaleRows && (
                        <TableCell>
                          {row.includedInPermit ? (
                            <Button
                              kind="danger--ghost"
                              size="md"
                              disabled={blanketOicScaleActionsDisabled}
                              renderIcon={TrashCan}
                              aria-label={scaleDeleteLabel(
                                isDeletingBoicScaleId === row.id ? 'Deleting' : 'Delete',
                                row,
                              )}
                              onClick={() => {
                                clearActionNotifications()
                                setBoicScalePendingRemoval(row)
                              }}
                            >
                              {isDeletingBoicScaleId === row.id ? 'Deleting…' : 'Delete'}
                            </Button>
                          ) : (
                            displayTableValue('')
                          )}
                        </TableCell>
                      )}
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableFrame>
          ) : (
            <p className="permit-scale-summary__empty">No scales yet.</p>
          ))}
        {ministerialPermit && ministerialScaleSelectionDraft !== null && (
          <div className="legacy-search-actions permit-scale-summary__actions">
            <Button
              kind="tertiary"
              size="md"
              disabled={isSavingScaleSelection}
              onClick={permitEditSections.cancelEditing}
            >
              Cancel
            </Button>
            <Button
              kind="primary"
              size="md"
              disabled={isSavingScaleSelection || !canEditNormalPermitScaleRows}
              renderIcon={isSavingScaleSelection ? PendingIcon : undefined}
              onClick={() => void saveThenCheckReview(onSaveScaleSelection)}
            >
              {isSavingScaleSelection ? 'Saving…' : 'Save changes'}
            </Button>
          </div>
        )}
      </section>
    )
  }

  const renderPackageFees = () => {
    if (!detail) return null
    const selectedPackageNumber = detail.blanketOic
      ? selectedBlanketOicPackageNumber
      : selectedNormalPermitPackageNumber
    const packageOptions = detail.blanketOic ? blanketOicPackageOptions : normalPermitPackageOptions
    const selectedPackage = detail.blanketOic
      ? selectedBlanketOicPackage
      : selectedNormalPermitPackage
    const displayedFeeRows = selectedPackageNumber
      ? permitFeeRows.filter((row) => row.packageNumber === selectedPackageNumber)
      : permitFeeRows
    const showDisplayedMinistryFeeColumn = ministerialPermit
      ? displayedFeeRows.some((row) => row.ministryUser)
      : showMinistryFeeColumn
    const selectedPackageFeeSummary = detail.blanketOic
      ? selectedBlanketOicPackageFeeSummary
      : selectedNormalPermitPackageFeeSummary
    // A Blanket OIC fee override replaces the calculated fee, so its rates are left blank too.
    const feeOverrideHidesRates = (row: { amountDisplay: string }): boolean =>
      detail.blanketOic && feeOverrideContext?.overrideEnabled === true && !row.amountDisplay.trim()
    return (
      <>
        {feeSummaryStatus === null && packageOptions.length > 0 && selectedPackage && (
          <>
            <div className="permit-package-toolbar">
              <PermitPackageSelector
                id={
                  detail.blanketOic
                    ? 'boicFeesPackageNumber'
                    : ministerialPermit
                      ? 'ministerialFeesPackageNumber'
                      : 'oicFeesPackageNumber'
                }
                options={packageOptions}
                value={selectedPackageNumber}
                showSinglePackage
                disabled={
                  detail.blanketOic
                    ? blanketOicPackageActionsDisabled
                    : normalPermitPackageSelectionBusy
                }
                onChange={
                  detail.blanketOic
                    ? setSelectedBlanketOicPackageNumberState
                    : setSelectedNormalPermitPackageNumberState
                }
              />
            </div>
            <RecordFieldGrid className="permit-package-fee-fields">
              <RecordFieldRow>
                <RecordField
                  label="Age class"
                  value={
                    <>
                      {' '}
                      {ministerialPermit || detail.blanketOic
                        ? displayValue(selectedPackage.ageClass)
                        : displayTableValue(selectedPackageFeeSummary?.growthType)}{' '}
                    </>
                  }
                />
                <RecordField
                  label="Exemption number"
                  value={
                    <>
                      {' '}
                      {detail.exemptionNumber ? (
                        <Link
                          to={`/provincial/exemption/${encodeURIComponent(detail.exemptionNumber)}`}
                          state={relatedRecordReturnState}
                        >
                          {detail.exemptionNumber}
                        </Link>
                      ) : (
                        displayValue('')
                      )}{' '}
                    </>
                  }
                />
                <RecordField
                  label="Override rate"
                  value="Yes"
                  hidden={!detail.blanketOic || !tabsData?.exemptionRateOverride}
                />
                <RecordField
                  label="Package fee (CAD)"
                  value={
                    selectedPackageFeeSummary
                      ? selectedPackageFeeSummary.totalFeeForPackage
                      : 'Unavailable'
                  }
                />
              </RecordFieldRow>
            </RecordFieldGrid>
          </>
        )}
        {usesReviewedPermitFlow && !permitFeeShellEmpty && (
          <h3 className="detail-section-subtitle">Fee details</h3>
        )}
        {permitFeesErrorMessage ? (
          <EmptyState
            title="Fee details unavailable"
            description={permitFeesErrorMessage}
            headingLevel={3}
            role="alert"
          />
        ) : deferredPermitTabLoading.fees ? (
          <InlineLoading description="Loading permit fee details…" />
        ) : permitTablesErrorMessage ? (
          <EmptyState
            title="Fee calculation unavailable"
            description={permitTablesErrorMessage}
            headingLevel={3}
            role="alert"
          />
        ) : displayedFeeRows.length > 0 ? (
          <TableFrame ariaLabel="Permit fee rows">
            <Table size="md" useZebraStyles>
              <TableHead>
                <TableRow>
                  {!ministerialPermit && !detail.blanketOic && <TableHeader>Package</TableHeader>}
                  <TableHeader>Timber mark</TableHeader>
                  <TableHeader>Species</TableHeader>
                  <TableHeader>Grade</TableHeader>
                  <TableHeader>
                    {usesReviewedPermitFlow ? 'AMV ($/m³)' : 'AMV ($/m³ CAD)'}
                  </TableHeader>
                  <TableHeader>Volume (m³)</TableHeader>
                  {showDisplayedMinistryFeeColumn && (
                    <TableHeader>{usesReviewedPermitFlow ? 'EWB' : 'EWB$'}</TableHeader>
                  )}
                  <TableHeader>Fee in lieu %</TableHeader>
                  <TableHeader>Multiplication factor</TableHeader>
                  <TableHeader>Fee (CAD)</TableHeader>
                </TableRow>
              </TableHead>
              <TableBody>
                {displayedFeeRows.map((row) => (
                  <TableRow key={row.id}>
                    {!ministerialPermit && !detail.blanketOic && (
                      <TableCell>
                        {row.packageNumber
                          ? formatPackageNumberLabel(row.packageNumber)
                          : displayTableValue('')}
                      </TableCell>
                    )}
                    <TableCell>{displayTableValue(row.timberMark)}</TableCell>
                    <TableCell>{displayTableValue(row.species)}</TableCell>
                    <TableCell>{displayTableValue(row.grade)}</TableCell>
                    <TableCell>{displayTableValue(row.amv)}</TableCell>
                    <TableCell>{formatVolume(row.volume)}</TableCell>
                    {showDisplayedMinistryFeeColumn && (
                      <TableCell>{displayTableValue(row.ewb)}</TableCell>
                    )}
                    <TableCell>
                      {displayTableValue(feeOverrideHidesRates(row) ? '' : row.filPercent)}
                    </TableCell>
                    <TableCell>
                      {displayTableValue(feeOverrideHidesRates(row) ? '' : row.mfPercent)}
                    </TableCell>
                    <TableCell>
                      {row.amountDisplay.trim()
                        ? `$${formatAmount(row.amount)}`
                        : displayTableValue('')}
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableFrame>
        ) : (
          <EmptyState
            title="No fee details available"
            description={
              selectedPackageNumber
                ? 'No fee rows are available for the selected package.'
                : 'No fee rows are available for this permit.'
            }
            headingLevel={3}
          />
        )}
      </>
    )
  }

  const emptyPermitDocuments =
    deferredPermitTabLoaded.documents &&
    !deferredPermitTabLoading.documents &&
    !documentsErrorMessage &&
    documentRows.length === 0
  const emptyPermitScale = permitScaleEmpty || blanketOicPackageCreationRequired
  const ScaleContainer = ministerialPermit && !permitScaleEmpty ? Tile : 'section'
  // Only a Ministerial permit's package details need a group label; the other permits show their
  // package in a card of its own.
  const PackageDetailsContainer = ministerialPermit ? 'fieldset' : 'div'
  // The selected package's card holds its Summary of scale.
  const scaleSummaryInPackageCard = detail?.blanketOic
    ? !!selectedBlanketOicPackage
    : !ministerialPermit && !!selectedNormalPermitPackage
  const createBlanketOicPackageButton = canEditBlanketOicPackages ? (
    <Button
      id="create-boic-package"
      kind="tertiary"
      size="md"
      renderIcon={Add}
      disabled={blanketOicPackageActionsDisabled}
      onClick={(event) => {
        packagePanelLauncherRef.current = event.currentTarget
        startBlanketOicPackageCreate()
      }}
    >
      Create package
    </Button>
  ) : null

  return (
    <Grid
      id="permit-detail-content"
      fullWidth
      className={`default-grid detail-page-grid content-loading-region${
        isRefreshingDetail ? ' is-loading' : ''
      }`}
      inert={isRefreshingDetail ? true : undefined}
      aria-busy={isRefreshingDetail}
    >
      <ContentLoadingOverlay
        loading={isRefreshingDetail}
        loadingDescription="Refreshing provincial permit detail…"
      />
      <Column sm={4} md={8} lg={16}>
        <DetailBreadcrumb label="Permit search" to="/provincial/permit" returnTo={detailReturnTo} />
      </Column>
      <Column sm={4} md={8} lg={16} className="detail-page-header">
        <PageHeader
          title={permitPageTitle}
          focusTitle={focusCreatedPermitTitle || 'whenFocusLost'}
          subtitle={
            detailMatchesRoute ? (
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
                    label: 'Application number',
                    pluralLabel: 'Application numbers',
                    records: relatedApplicationNumbers.map((applicationNumber) => ({
                      recordNumber: applicationNumber,
                      to: canPerform('/applicationDetails')
                        ? `/provincial/application/${encodeURIComponent(applicationNumber)}`
                        : undefined,
                      state: relatedRecordReturnState,
                      status: tabsData?.applicationStatuses[applicationNumber],
                    })),
                  },
                ]}
                author={displayValueText(detail.author)}
              />
            ) : undefined
          }
          status={
            detail && detailMatchesRoute ? (
              <StatusTag
                status={formatPermitStatus(detail.permitStatusCode, detail.permitStatusDescription)}
                fallbackLabel="Not provided"
              />
            ) : undefined
          }
          actions={
            detailMatchesRoute && editingNewPermit && canSavePermit ? (
              <>
                <Button
                  kind="tertiary"
                  size="md"
                  disabled={isPermitBusy}
                  onClick={permitEditSections.cancelEditing}
                >
                  Cancel
                </Button>
                <Button
                  kind="primary"
                  size="md"
                  disabled={isPermitBusy || isRefreshingPermitForEdit}
                  renderIcon={isPermitBusy ? PendingIcon : Save}
                  onClick={() => void saveThenCheckReview(onSavePermit)}
                >
                  {isPermitBusy ? 'Saving…' : 'Save permit'}
                </Button>
              </>
            ) : detailMatchesRoute && canOpenPermitReport ? (
              <Button
                kind="primary"
                size="md"
                disabled={isOpeningPermitReport}
                renderIcon={isOpeningPermitReport ? PendingIcon : undefined}
                onClick={() => void onOpenPermitReport()}
              >
                {isOpeningPermitReport ? 'Downloading…' : 'Download PDF'}
              </Button>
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
          <Loading description="Loading provincial permit detail…" withOverlay={false} />
        </Column>
      )}

      {isLoadingPermitExemptionContext && (
        <Column
          sm={4}
          md={8}
          lg={16}
          className="detail-page-loading"
          role="status"
          aria-live="polite"
        >
          <Loading description="Loading permit details…" withOverlay={false} />
        </Column>
      )}

      {!loading && !!errorMessage && <DetailLoadError message={errorMessage} />}

      {detail && detailMatchesRoute && !isLoadingPermitExemptionContext && (
        <>
          {!!permitEditLockMessage && (
            <Column sm={4} md={8} lg={16} className="detail-page-error">
              <InlineNotification
                className="detail-context-notification"
                kind="warning"
                title="Editing unavailable"
                subtitle={permitEditLockMessage}
                lowContrast
                hideCloseButton
              />
            </Column>
          )}
          {!!permitEditContextUnavailableMessage && (
            <Column sm={4} md={8} lg={16} className="detail-page-error">
              <InlineNotification
                className="detail-context-notification"
                kind="warning"
                title="Editing unavailable"
                subtitle={permitEditContextUnavailableMessage}
                lowContrast
                hideCloseButton
              />
            </Column>
          )}
          {!!permitOptionsErrorMessage && (
            <Column sm={4} md={8} lg={16} className="detail-page-error">
              <InlineNotification
                className="detail-context-notification"
                kind="warning"
                title="Permit options unavailable"
                subtitle={permitOptionsErrorMessage}
                lowContrast
                hideCloseButton
              />
            </Column>
          )}
          {canMutatePermit && !!blanketOicRegionError && (
            <Column sm={4} md={8} lg={16} className="detail-page-error">
              <InlineNotification
                className="detail-context-notification"
                kind="warning"
                title="Blanket OIC region options unavailable"
                subtitle={blanketOicRegionError}
                lowContrast
                hideCloseButton
              />
            </Column>
          )}
          {canMutatePermit && requiredPermitOptionsMissing && (
            <Column sm={4} md={8} lg={16} className="detail-page-error">
              <InlineNotification
                className="detail-context-notification"
                kind="warning"
                title="Required permit options not configured"
                subtitle="A required permit status or Blanket OIC region list is empty. Permit saves are disabled."
                lowContrast
                hideCloseButton
              />
            </Column>
          )}
          {!!pageActionResult && (
            <Column sm={4} md={8} lg={16} className="detail-page-error">
              <div ref={emailResultRef} tabIndex={-1} className="permit-page-result">
                <ActionResultNotification
                  result={pageActionResult}
                  onClose={() => setActionResult(null)}
                  focusOnReveal={pageActionResult.focusOnReveal}
                />
              </div>
            </Column>
          )}
          {reviewRequestOutcome?.kind === 'success' ? (
            <Column sm={4} md={8} lg={16} className="detail-page-error">
              <div ref={reviewRequestOutcomeRef} tabIndex={-1} className="permit-page-result">
                <ActionResultNotification
                  result={reviewRequestOutcome}
                  onClose={() => setReviewRequestOutcome(null)}
                />
              </div>
            </Column>
          ) : (
            permitReviewReady &&
            !permitReviewRequestSent && (
              <Column sm={4} md={8} lg={16} className="detail-page-error">
                <div ref={reviewRequestOutcomeRef} tabIndex={-1} className="permit-page-result">
                  <AppNotification
                    actionButtonLabel="Send review request"
                    kind={reviewRequestOutcome ? 'error' : 'info'}
                    title={reviewRequestOutcome?.title ?? 'Review request'}
                    subtitle={
                      reviewRequestOutcome?.message ??
                      'When your permit request is complete, send it to the regional office for review. You only need to send it once.'
                    }
                    onActionButtonClick={() => void onOpenPermitReviewRequest()}
                  />
                </div>
              </Column>
            )
          )}

          {!!boicPackageErrorMessage && !blanketOicPackageEditorOpen && (
            <Column sm={4} md={8} lg={16} className="detail-page-error">
              <InlineNotification
                kind="error"
                title="Package needs attention"
                subtitle={boicPackageErrorMessage}
                lowContrast
                onCloseButtonClick={() => setBoicPackageErrorMessage('')}
              />
            </Column>
          )}

          <Column sm={4} md={8} lg={16} className="application-detail-tabs-column">
            <Tabs
              selectedIndex={selectedPermitTabIndex}
              onChange={({ selectedIndex }) => {
                const selectedTab = permitDetailTabs[selectedIndex]
                if (selectedTab) changePermitTab(selectedTab.id)
              }}
            >
              <TabList
                aria-label="Permit detail sections"
                contained
                className="application-tabs__list application-detail-tab-list"
              >
                {permitDetailTabs.map(({ id, label, icon }) => {
                  // A new permit's tabs count the required fields its first save still needs.
                  const outstanding =
                    editingNewPermit && showPermitValidationErrors
                      ? (permitTabErrorCounts[id] ?? 0)
                      : 0
                  return (
                    <Tab
                      key={id}
                      renderIcon={outstanding ? undefined : icon}
                      aria-label={
                        outstanding
                          ? `${label}, ${outstanding} required ${outstanding === 1 ? 'field' : 'fields'} outstanding`
                          : undefined
                      }
                    >
                      {label}
                      {outstanding > 0 && (
                        <Tag
                          className="permit-tab-error-count"
                          type="red"
                          size="sm"
                          aria-hidden="true"
                        >
                          {outstanding}
                        </Tag>
                      )}
                    </Tab>
                  )
                })}
              </TabList>
              <ContiguousTabPanels order={permitDetailTabs.map(({ id }) => id)}>
                <TabPanel key="permit" className="application-detail-tab-panel">
                  <Grid
                    fullWidth
                    ref={permitEditSections.sectionRef('permit', 'newPermit')}
                    className="application-detail-tab-grid"
                  >
                    <Column sm={4} md={8} lg={16}>
                      {renderSectionSaveResult('permit')}
                      {isReviewedPermitEdit ? (
                        <Tile className="ministerial-permit-details">
                          <DetailCardTitle icon={Certificate}>Permit details</DetailCardTitle>
                          {(permitStatusSelectShown || detail.blanketOic) && (
                            <RequiredFieldsLegend />
                          )}
                          {renderReviewedPermitFields()}
                          {renderFederalPermitNotice()}
                          {renderPermitEditActions()}
                        </Tile>
                      ) : isEditingPermit && permitForm ? (
                        <Tile
                          className={detail.blanketOic ? 'boic-permit-details-edit' : undefined}
                        >
                          <DetailCardTitle icon={Certificate}>
                            {usesReviewedPermitFlow ? 'Permit details' : 'Permit summary'}
                          </DetailCardTitle>
                          {permitStatusSelectShown && <RequiredFieldsLegend />}
                          {renderPermitSummaryFields()}
                        </Tile>
                      ) : ministerialPermit ? (
                        <Tile className="ministerial-permit-details">
                          <div className="detail-section-card__header">
                            <DetailCardTitle icon={Certificate}>Permit details</DetailCardTitle>
                            {canSavePermit && (
                              <Button
                                kind="tertiary"
                                size="md"
                                renderIcon={Edit}
                                ref={permitEditSections.editButtonRef('permit', 'newPermit')}
                                onClick={startPermitEdit}
                              >
                                Edit permit details
                              </Button>
                            )}
                          </div>
                          {renderReviewedPermitFields()}
                        </Tile>
                      ) : detail.blanketOic ? (
                        <Tile className="boic-permit-details">
                          <div className="detail-section-card__header">
                            <DetailCardTitle icon={Certificate}>Permit details</DetailCardTitle>
                            {canSavePermit && (
                              <Button
                                kind="tertiary"
                                size="md"
                                renderIcon={Edit}
                                ref={permitEditSections.editButtonRef('permit', 'newPermit')}
                                onClick={startPermitEdit}
                              >
                                Edit permit details
                              </Button>
                            )}
                          </div>
                          {renderReviewedPermitFields()}
                        </Tile>
                      ) : (
                        <DetailFieldTile
                          title={usesReviewedPermitFlow ? 'Permit details' : 'Permit summary'}
                          icon={<Certificate size={24} aria-hidden="true" />}
                          headerAction={
                            canSavePermit ? (
                              <Button
                                kind="tertiary"
                                size="md"
                                ref={permitEditSections.editButtonRef('permit', 'newPermit')}
                                onClick={startPermitEdit}
                              >
                                Edit permit
                              </Button>
                            ) : undefined
                          }
                          fields={[]}
                        >
                          {renderPermitSummaryFields()}
                        </DetailFieldTile>
                      )}
                    </Column>

                    {!ministerialPermit &&
                      !detail.blanketOic &&
                      !(usesReviewedPermitFlow && isEditingPermit && permitForm) && (
                        <Column sm={4} md={8} lg={16}>
                          {isEditingPermit && permitForm ? (
                            <Tile>
                              <DetailCardTitle icon={Certificate}>
                                {usesReviewedPermitFlow
                                  ? 'Volume and remarks'
                                  : 'Financial and volume'}
                              </DetailCardTitle>
                              {renderPermitVolumeFields()}
                              {renderPermitEditActions()}
                            </Tile>
                          ) : (
                            <DetailFieldTile
                              title={
                                usesReviewedPermitFlow
                                  ? 'Volume and remarks'
                                  : 'Financial and volume'
                              }
                              icon={<Certificate size={24} aria-hidden="true" />}
                              fields={[]}
                            >
                              {renderPermitVolumeFields()}
                            </DetailFieldTile>
                          )}
                        </Column>
                      )}
                    {!ministerialPermit && !detail.blanketOic && (
                      <Column sm={4} md={8} lg={16}>
                        {renderSectionSaveResult('applications')}
                        <Tile>
                          <DetailCardTitle icon={Certificate}>
                            Associated applications
                          </DetailCardTitle>
                          {isPermitTablesLoading ? (
                            <InlineLoading description="Loading associated permit applications…" />
                          ) : permitTablesErrorMessage ? (
                            <EmptyState
                              title="Associated applications unavailable"
                              description={permitTablesErrorMessage}
                              headingLevel={3}
                              role="alert"
                            />
                          ) : associatedPermitApplications.length > 0 ? (
                            <TableFrame ariaLabel="Associated permit applications">
                              <Table size="md" useZebraStyles>
                                <TableHead>
                                  <TableRow>
                                    <TableHeader>Application number</TableHeader>
                                    {canRemovePermitApplications && (
                                      <TableHeader>Actions</TableHeader>
                                    )}
                                  </TableRow>
                                </TableHead>
                                <TableBody>
                                  {associatedPermitApplications.map((applicationNumber) => (
                                    <TableRow key={applicationNumber}>
                                      <TableCell>
                                        <Link
                                          to={`/provincial/application/${encodeURIComponent(applicationNumber)}`}
                                          state={relatedRecordReturnState}
                                        >
                                          {applicationNumber}
                                        </Link>
                                      </TableCell>
                                      {canRemovePermitApplications && (
                                        <TableCell>
                                          <Button
                                            kind="ghost"
                                            size="md"
                                            disabled={
                                              isRemovingPermitApplication === applicationNumber
                                            }
                                            renderIcon={TrashCan}
                                            aria-label={`${
                                              isRemovingPermitApplication === applicationNumber
                                                ? 'Removing'
                                                : 'Remove'
                                            } application ${applicationNumber}`}
                                            onClick={() => {
                                              clearActionNotifications()
                                              setPermitApplicationPendingRemoval(applicationNumber)
                                            }}
                                          >
                                            {isRemovingPermitApplication === applicationNumber
                                              ? 'Removing…'
                                              : 'Remove'}
                                          </Button>
                                        </TableCell>
                                      )}
                                    </TableRow>
                                  ))}
                                </TableBody>
                              </Table>
                            </TableFrame>
                          ) : (
                            <EmptyState
                              title="No associated applications"
                              description="No applications are associated with this permit."
                              headingLevel={3}
                            />
                          )}
                          {canAddPermitApplications && (
                            <>
                              <RecordFieldGrid editing>
                                <RecordFieldRow>
                                  <RecordFieldCell>
                                    <SearchableSelect
                                      id="permitApplicationToAdd"
                                      labelText={requiredLabel('Available application')}
                                      required
                                      value={selectedPermitApplicationToAdd}
                                      options={availablePermitApplicationOptions}
                                      placeholder={
                                        isLoadingAvailableApplications
                                          ? 'Loading applications'
                                          : hasLoadedAvailablePermitApplications
                                            ? availablePermitApplicationOptions.length > 0
                                              ? 'Select application'
                                              : 'No applications available'
                                            : 'Select to load applications'
                                      }
                                      disabled={
                                        isSavingPermitApplication || isLoadingAvailableApplications
                                      }
                                      onFocus={loadAvailablePermitApplicationsOnFocus}
                                      onChange={setPermitApplicationToAdd}
                                    />
                                  </RecordFieldCell>
                                </RecordFieldRow>
                              </RecordFieldGrid>
                              <div className="legacy-search-actions">
                                <Button
                                  kind="primary"
                                  size="md"
                                  disabled={
                                    isSavingPermitApplication ||
                                    isLoadingAvailableApplications ||
                                    !selectedPermitApplicationToAdd
                                  }
                                  renderIcon={isSavingPermitApplication ? PendingIcon : undefined}
                                  onClick={() => void saveThenCheckReview(onAddPermitApplication)}
                                >
                                  {isSavingPermitApplication ? 'Adding…' : 'Add application'}
                                </Button>
                              </div>
                            </>
                          )}
                        </Tile>
                      </Column>
                    )}
                    {!isReviewedPermitEdit && (
                      <Column sm={4} md={8} lg={16}>
                        {renderFederalPermitNotice()}
                      </Column>
                    )}
                  </Grid>
                </TabPanel>
                <TabPanel key="owner" className="application-detail-tab-panel">
                  <Grid
                    fullWidth
                    ref={permitEditSections.sectionRef('applicant', 'newPermit')}
                    className="application-detail-tab-grid"
                  >
                    {!ownerEditMode && (
                      <Column sm={4} md={8} lg={16}>
                        {renderSectionSaveResult('applicant')}
                        {usesReviewedPermitFlow ? (
                          <Tile className="detail-section-card permit-applicant-card">
                            <div className="detail-section-card__header">
                              <DetailCardTitle icon={Enterprise}>Applicant details</DetailCardTitle>
                              {canEditPermitApplicant && (
                                <Button
                                  kind="tertiary"
                                  size="md"
                                  renderIcon={Edit}
                                  ref={permitEditSections.editButtonRef('applicant', 'newPermit')}
                                  onClick={startPermitClientEdit}
                                >
                                  Edit applicant details
                                </Button>
                              )}
                            </div>
                            <PermitClientTile
                              title="Owner"
                              kind="owner"
                              clientNumber={detail.ownerClientNumber}
                              locationCode={detail.ownerClientLocationCode}
                              locationName={
                                ownerClientLocations.find(
                                  (location) =>
                                    location.locationCode === detail.ownerClientLocationCode,
                                )?.locationName
                              }
                              clientData={ownerClientData}
                              isLoading={isClientDataLoading}
                              errorMessage={
                                activePermitTabId === 'owner' ? clientDataErrorMessage : ''
                              }
                              reviewedLayout
                            />
                            <hr className="permit-client-editor__agent-divider" />
                            <Checkbox
                              id="permit-agent-used"
                              labelText="I'm an agent"
                              checked={hasPermitAgent}
                              disabled
                            />
                            {hasPermitAgent && (
                              <>
                                <PermitClientTile
                                  title="Agent"
                                  kind="agent"
                                  clientNumber={detail.applicantClientNumber}
                                  locationCode={detail.agentClientLocationCode}
                                  locationName={
                                    agentClientLocations.find(
                                      (location) =>
                                        location.locationCode === detail.agentClientLocationCode,
                                    )?.locationName
                                  }
                                  clientData={agentClientData}
                                  isLoading={isClientDataLoading}
                                  errorMessage=""
                                  reviewedLayout
                                />
                              </>
                            )}
                          </Tile>
                        ) : (
                          <>
                            <PermitClientTile
                              title="Applicant details"
                              kind="owner"
                              icon={<Enterprise size={24} aria-hidden="true" />}
                              headerAction={
                                canEditPermitClients && !isEditingPermit ? (
                                  <Button kind="tertiary" size="md" onClick={startPermitClientEdit}>
                                    Edit applicant
                                  </Button>
                                ) : undefined
                              }
                              clientNumber={detail.ownerClientNumber}
                              locationCode={detail.ownerClientLocationCode}
                              clientData={ownerClientData}
                              isLoading={isClientDataLoading}
                              errorMessage={
                                activePermitTabId === 'owner' ? clientDataErrorMessage : ''
                              }
                            />
                            <Checkbox
                              id="permit-agent-used"
                              labelText="I'm an agent"
                              checked={agentUsed}
                              disabled
                            />
                          </>
                        )}
                      </Column>
                    )}
                    {!ownerEditMode && !usesReviewedPermitFlow && hasPermitAgent && (
                      <Column sm={4} md={8} lg={16}>
                        <PermitClientTile
                          title="Agent"
                          kind="agent"
                          clientNumber={detail.applicantClientNumber}
                          locationCode={detail.agentClientLocationCode}
                          clientData={agentClientData}
                          isLoading={isClientDataLoading}
                          errorMessage=""
                        />
                      </Column>
                    )}
                    {ownerEditMode && permitForm && (
                      <Column sm={4} md={8} lg={16}>
                        {renderSectionSaveResult('applicant')}
                        {/* Editing the applicant, focus waits for the owner's locations, so it
                        lands on the owner's fields rather than the fields after them. */}
                        <Tile
                          data-edit-focus-pending={
                            permitEditSection === 'applicant' && isOwnerClientLookupLoading
                              ? 'true'
                              : undefined
                          }
                        >
                          <DetailCardTitle icon={Enterprise}>Applicant details</DetailCardTitle>
                          <RequiredFieldsLegend className="permit-client-editor__required-hint" />
                          {usesReviewedPermitFlow && (
                            <h3 className="permit-client-subheading">Owner</h3>
                          )}
                          {renderPermitClientEditor('owner', invoiceMaterialLocked)}
                          {usesReviewedPermitFlow && (
                            <hr className="permit-client-editor__agent-divider" />
                          )}
                          <Checkbox
                            id="permit-agent-used"
                            labelText="I'm an agent"
                            checked={usesReviewedPermitFlow ? hasPermitAgent : agentUsed}
                            disabled={
                              usesReviewedPermitFlow ? !canChangePermitAgent : invoiceMaterialLocked
                            }
                            onChange={
                              usesReviewedPermitFlow && !canChangePermitAgent
                                ? undefined
                                : (_, { checked }) => setPermitAgentUsed(Boolean(checked))
                            }
                          />
                          {usesReviewedPermitFlow && agentUsed && (
                            <>
                              <h3 className="permit-client-subheading">Agent</h3>
                              {renderPermitClientEditor(
                                'agent',
                                invoiceMaterialLocked && !addingPermitAgent,
                              )}
                            </>
                          )}
                          {!editingNewPermit && renderPermitClientEditActions()}
                        </Tile>
                      </Column>
                    )}
                  </Grid>
                </TabPanel>
                <TabPanel key="shipping" className="application-detail-tab-panel">
                  <Grid
                    fullWidth
                    ref={permitEditSections.sectionRef('shipping', 'newPermit')}
                    className="application-detail-tab-grid"
                  >
                    <Column sm={4} md={8} lg={16}>
                      {isEditingShipping && permitForm ? (
                        <>
                          {renderSectionSaveResult('shipping')}
                          <Tile>
                            <DetailCardTitle icon={EarthFilled}>
                              {usesReviewedPermitFlow ? 'Shipping details' : 'Shipping'}
                            </DetailCardTitle>
                            <RequiredFieldsLegend />
                            {shippingReferencesErrorMessage && (
                              <InlineNotification
                                className="detail-context-notification"
                                kind="warning"
                                lowContrast
                                hideCloseButton
                                title="Shipping options unavailable"
                                subtitle={shippingReferencesErrorMessage}
                              />
                            )}
                            {renderShippingFields()}
                            {canEditShipping && !editingNewPermit && (
                              <div className="legacy-search-actions">
                                <Button
                                  kind="tertiary"
                                  size="md"
                                  disabled={isSavingShipping}
                                  onClick={permitEditSections.cancelEditing}
                                >
                                  Cancel
                                </Button>
                                <Button
                                  kind="primary"
                                  size="md"
                                  disabled={isSavingShipping || isRefreshingPermitForEdit}
                                  renderIcon={isSavingShipping ? PendingIcon : undefined}
                                  onClick={() => void saveThenCheckReview(onSaveShipping)}
                                >
                                  {isSavingShipping
                                    ? 'Saving…'
                                    : usesReviewedPermitFlow
                                      ? 'Save changes'
                                      : 'Save shipping'}
                                </Button>
                              </div>
                            )}
                          </Tile>
                        </>
                      ) : (
                        <>
                          {shippingReferencesErrorMessage && (
                            <InlineNotification
                              className="detail-context-notification"
                              kind="warning"
                              lowContrast
                              hideCloseButton
                              title="Shipping options unavailable"
                              subtitle={shippingReferencesErrorMessage}
                            />
                          )}
                          {renderSectionSaveResult('shipping')}
                          <DetailFieldTile
                            title={usesReviewedPermitFlow ? 'Shipping details' : 'Shipping'}
                            icon={<EarthFilled size={24} aria-hidden="true" />}
                            headerAction={
                              canEditShipping ? (
                                <Button
                                  kind="tertiary"
                                  size="md"
                                  renderIcon={usesReviewedPermitFlow ? Edit : undefined}
                                  disabled={isShippingReferencesLoading || !shippingReferences}
                                  ref={permitEditSections.editButtonRef('shipping', 'newPermit')}
                                  onClick={startShippingEdit}
                                >
                                  {usesReviewedPermitFlow
                                    ? 'Edit shipping details'
                                    : 'Edit shipping'}
                                </Button>
                              ) : undefined
                            }
                            fields={[]}
                          >
                            {renderShippingFields()}
                          </DetailFieldTile>
                        </>
                      )}
                    </Column>
                  </Grid>
                </TabPanel>
                <TabPanel
                  key="items"
                  className={`application-detail-tab-panel${emptyPermitScale ? ' application-detail-tab-panel--empty' : ''}`}
                >
                  <Grid fullWidth className="application-detail-tab-grid">
                    <Column sm={4} md={8} lg={16}>
                      <ScaleContainer
                        className={emptyPermitScale ? 'permit-detail-empty-section' : undefined}
                      >
                        {scaleTabActionResult && (
                          <ActionResultNotification
                            result={scaleTabActionResult}
                            onClose={() => setActionResult(null)}
                            focusOnReveal={
                              scaleTabActionResult.focusOnReveal ||
                              scaleTabActionResult.source === 'scale-summary'
                            }
                          />
                        )}
                        {!emptyPermitScale && !detail.blanketOic && (
                          <DetailCardTitle icon={Box}>Scale</DetailCardTitle>
                        )}
                        {permitScaleEmpty && (
                          <EmptyState
                            className="permit-empty-state--sentences"
                            title="No scale yet"
                            description={
                              <>
                                <span className="permit-empty-state__sentence">
                                  Scale comes from the applications selected for this permit.
                                </span>{' '}
                                <span className="permit-empty-state__sentence">
                                  Select an application on the{' '}
                                  <button
                                    type="button"
                                    className="cds--link"
                                    onClick={showPermitTabFromLink}
                                  >
                                    Permit tab
                                  </button>
                                  .
                                </span>
                              </>
                            }
                            icon={<Cardboard width={48} height={48} />}
                            headingLevel={3}
                            variant="tab"
                          />
                        )}
                        {blanketOicPackageCreationRequired && (
                          <EmptyState
                            title="No packages for this permit"
                            description={
                              permitCancelled
                                ? "This permit is cancelled, so packages can't be added."
                                : canEditBlanketOicPackages
                                  ? 'Scale is recorded by package. Create a package, then add Summary of scale.'
                                  : 'No package has been created for this Blanket OIC permit.'
                            }
                            icon={<Cardboard width={48} height={48} />}
                            action={createBlanketOicPackageButton}
                            headingLevel={3}
                            variant="tab"
                          />
                        )}
                        {!emptyPermitScale && (
                          <PackageDetailsContainer
                            className={
                              detail.blanketOic
                                ? 'boic-package-scale'
                                : ministerialPermit
                                  ? 'legacy-form-fieldset'
                                  : undefined
                            }
                          >
                            {ministerialPermit && <legend>Package details</legend>}
                            {detail.blanketOic &&
                              (blanketOicPackageOptions.length > 1 ||
                                createBlanketOicPackageButton) && (
                                <div className="permit-package-toolbar">
                                  <PermitPackageSelector
                                    id="boicScalePackageNumber"
                                    options={blanketOicPackageOptions}
                                    value={selectedBlanketOicPackageNumber}
                                    disabled={blanketOicPackageActionsDisabled}
                                    onChange={selectBlanketOicPackage}
                                  />
                                  {createBlanketOicPackageButton}
                                </div>
                              )}
                            {!detail.blanketOic && normalPermitPackageOptions.length > 0 && (
                              <div className="permit-package-toolbar">
                                <PermitPackageSelector
                                  id={
                                    ministerialPermit
                                      ? 'ministerialScalePackageNumber'
                                      : 'oicScalePackageNumber'
                                  }
                                  options={normalPermitPackageOptions}
                                  value={selectedNormalPermitPackageNumber}
                                  disabled={normalPermitPackageSelectionBusy}
                                  showSinglePackage={ministerialPermit}
                                  onChange={setSelectedNormalPermitPackageNumberState}
                                />
                              </div>
                            )}
                            {isPermitTablesLoading ? (
                              <InlineLoading description="Loading permit items…" />
                            ) : permitTablesErrorMessage ? (
                              <EmptyState
                                title="Scale unavailable"
                                description={permitTablesErrorMessage}
                                headingLevel={3}
                                role="alert"
                              />
                            ) : detail.blanketOic && selectedBlanketOicPackage ? (
                              <DetailFieldTile
                                title={`Package ${formatPackageNumberLabel(selectedBlanketOicPackage.packageNumber)}`}
                                icon={<Box size={24} aria-hidden="true" />}
                                headerAction={
                                  canEditBlanketOicPackages ? (
                                    <div className="boic-package-summary__actions">
                                      {/* A package with scales can't be deleted, so Delete package
                                          is hidden until its last scale is deleted. */}
                                      {!selectedBlanketOicPackageHasScaleRows && (
                                        <Button
                                          type="button"
                                          kind="danger--ghost"
                                          size="md"
                                          renderIcon={TrashCan}
                                          disabled={blanketOicPackageActionsDisabled}
                                          onClick={() =>
                                            confirmPanelDiscard(() => {
                                              discardBlanketOicScale()
                                              resetBlanketOicPackageForm()
                                              clearActionNotifications()
                                              setBoicPackageNumberPendingDeletion(
                                                selectedBlanketOicPackage.packageNumber,
                                              )
                                            })
                                          }
                                        >
                                          {isDeletingBoicPackageNumber ===
                                          selectedBlanketOicPackage.packageNumber
                                            ? 'Deleting…'
                                            : 'Delete package'}
                                        </Button>
                                      )}
                                      <Button
                                        id="boic-edit-package"
                                        type="button"
                                        kind="tertiary"
                                        size="md"
                                        renderIcon={Edit}
                                        disabled={blanketOicPackageActionsDisabled}
                                        onClick={(event) => {
                                          packagePanelLauncherRef.current = event.currentTarget
                                          void onEditBlanketOicPackage(
                                            selectedBlanketOicPackage.packageNumber,
                                          )
                                        }}
                                      >
                                        Edit package
                                      </Button>
                                    </div>
                                  ) : undefined
                                }
                                fields={[]}
                              >
                                <RecordFieldGrid>
                                  <RecordFieldRow>
                                    <RecordField
                                      label="Species list"
                                      value={displayValue(
                                        selectedBlanketOicPackage.speciesCodes?.join(', '),
                                      )}
                                    />
                                    <RecordField
                                      label="End use"
                                      value={displayValue(
                                        (selectedBlanketOicPackage.endUseDescriptions?.length
                                          ? selectedBlanketOicPackage.endUseDescriptions
                                          : selectedBlanketOicPackage.endUseCodes
                                        )?.join(', '),
                                      )}
                                    />
                                  </RecordFieldRow>
                                  <RecordFieldRow>
                                    <RecordField
                                      label="Age class"
                                      value={displayValue(selectedBlanketOicPackage.ageClass)}
                                    />
                                    <RecordField
                                      label="Product type"
                                      value={displayValue(
                                        blanketOicProductTypeLabel(
                                          selectedBlanketOicPackage.productTypeCode,
                                        ) || selectedBlanketOicPackage.productType,
                                      )}
                                    />
                                  </RecordFieldRow>
                                  <RecordFieldRow>
                                    <RecordField
                                      label="Package volume (m³)"
                                      value={displayVolume(selectedBlanketOicPackage.packageVolume)}
                                    />
                                    <RecordField
                                      label="Average length (m)"
                                      value={displayValue(selectedBlanketOicPackage.averageLength)}
                                    />
                                    <RecordField
                                      label="Average top diameter (rads)"
                                      value={displayValue(
                                        selectedBlanketOicPackage.averageTopDiameter,
                                      )}
                                    />
                                  </RecordFieldRow>
                                  <RecordFieldRow>
                                    <RecordField
                                      label="Comments"
                                      span="full"
                                      value={selectedBlanketOicPackage.comments}
                                    />
                                  </RecordFieldRow>
                                </RecordFieldGrid>
                                {renderScaleSummary()}
                              </DetailFieldTile>
                            ) : ministerialPermit && selectedNormalPermitPackage ? (
                              <RecordFieldGrid>
                                <RecordFieldRow>
                                  <RecordField
                                    label="Region"
                                    span="wide"
                                    value={selectedNormalPermitPackage.region}
                                  />
                                  <RecordField
                                    label="Species and end use sort"
                                    value={selectedNormalPermitPackage.speciesEndUseSort}
                                  />
                                </RecordFieldRow>
                                <RecordFieldRow>
                                  <RecordField
                                    label="Age class"
                                    value={selectedNormalPermitPackage.ageClass}
                                  />
                                  <RecordField
                                    label="Product type"
                                    value={selectedNormalPermitPackage.productType}
                                  />
                                </RecordFieldRow>
                                <RecordFieldRow>
                                  <RecordField
                                    label="Package volume (m³)"
                                    value={formatVolume(
                                      selectedPermitScaleTotalsByPackage.get(
                                        selectedNormalPermitPackage.packageNumber,
                                      )?.volume ?? 0,
                                    )}
                                  />
                                  <RecordField
                                    label="Package pieces"
                                    value={(
                                      selectedPermitScaleTotalsByPackage.get(
                                        selectedNormalPermitPackage.packageNumber,
                                      )?.pieces ?? 0
                                    ).toLocaleString()}
                                  />
                                  <RecordField
                                    label="Average length (m)"
                                    value={selectedNormalPermitPackage.averageLength}
                                  />
                                  <RecordField
                                    label="Average top diameter (rads)"
                                    value={selectedNormalPermitPackage.averageTopDiameter}
                                  />
                                </RecordFieldRow>
                                <RecordFieldRow>
                                  <RecordField
                                    label="Comments"
                                    span="full"
                                    value={selectedNormalPermitPackage.comments}
                                  />
                                </RecordFieldRow>
                              </RecordFieldGrid>
                            ) : selectedNormalPermitPackage ? (
                              <DetailFieldTile
                                title={`Package ${formatPackageNumberLabel(selectedNormalPermitPackage.packageNumber)}`}
                                icon={<Box size={24} aria-hidden="true" />}
                                fields={[
                                  [
                                    {
                                      label: 'Region',
                                      value: displayValue(selectedNormalPermitPackage.region),
                                      span: 'wide',
                                    },
                                    {
                                      label: 'Species and end use sort',
                                      value: displayValue(
                                        selectedNormalPermitPackage.speciesEndUseSort,
                                      ),
                                    },
                                  ],
                                  [
                                    {
                                      label: 'Age class',
                                      value: displayValue(selectedNormalPermitPackage.ageClass),
                                    },
                                    {
                                      label: 'Product type',
                                      value: displayValue(selectedNormalPermitPackage.productType),
                                    },
                                  ],
                                  [
                                    {
                                      label: 'Package volume (m³)',
                                      value: displayVolume(
                                        selectedNormalPermitPackage.packageVolume,
                                      ),
                                    },
                                    {
                                      label: 'Average length (m)',
                                      value: displayValue(
                                        selectedNormalPermitPackage.averageLength,
                                      ),
                                    },
                                    {
                                      label: 'Average top diameter (rads)',
                                      value: displayValue(
                                        selectedNormalPermitPackage.averageTopDiameter,
                                      ),
                                    },
                                  ],
                                  [
                                    {
                                      label: 'Comments',
                                      span: 'full',
                                      value: displayValue(selectedNormalPermitPackage.comments),
                                    },
                                  ],
                                ]}
                              >
                                {renderScaleSummary()}
                              </DetailFieldTile>
                            ) : detail.blanketOic ? (
                              <EmptyState
                                title="No packages yet"
                                description={
                                  canEditBlanketOicPackages
                                    ? 'Scale is recorded by package. Create a package, then add its scales.'
                                    : 'No package has been created for this Blanket OIC permit.'
                                }
                                icon={<Cardboard width={48} height={48} />}
                                headingLevel={3}
                                variant="tab"
                              />
                            ) : permitScaleEmpty ? null : (
                              <EmptyState
                                title="No package details"
                                description="No package detail rows are available for this permit."
                                headingLevel={3}
                              />
                            )}
                          </PackageDetailsContainer>
                        )}
                        {!emptyPermitScale && !scaleSummaryInPackageCard && renderScaleSummary()}
                      </ScaleContainer>
                    </Column>
                  </Grid>
                </TabPanel>
                <TabPanel
                  key="fees"
                  className={`application-detail-tab-panel${permitFeeShellEmpty ? ' application-detail-tab-panel--empty' : ''}`}
                >
                  <Grid fullWidth className="application-detail-tab-grid">
                    {permitFeeShellEmpty ? (
                      <Column sm={4} md={8} lg={16}>
                        <EmptyState
                          className="permit-empty-state--sentences"
                          variant="tab"
                          icon={<Invoice width={48} height={48} />}
                          title="No fees yet"
                          description={
                            <>
                              <span className="permit-empty-state__sentence">
                                Fees are calculated from the permit&apos;s Summary of scale.
                              </span>{' '}
                              <span className="permit-empty-state__sentence">
                                They appear once an application is selected on the{' '}
                                <button
                                  type="button"
                                  className="cds--link"
                                  onClick={showPermitTabFromLink}
                                >
                                  Permit tab
                                </button>
                                .
                              </span>
                            </>
                          }
                        />
                      </Column>
                    ) : usesReviewedPermitFlow ? (
                      <>
                        <Column sm={4} md={8} lg={16}>
                          {renderSectionSaveResult('fees')}
                          <Tile>
                            <div className="detail-section-card__header">
                              <DetailCardTitle icon={Currency}>Permit fees</DetailCardTitle>
                              {!isEditingPermit &&
                                !isEditingFeeOverride &&
                                (canEditReceiptNumber || canEditFeeOverride) && (
                                  <div className="permit-fee-card__actions">
                                    {/* Best-case assumption until the design places it: receipt
                                        editing (legacy Fee Receipt Number) sits on the Permit fees
                                        card, where the field shows. */}
                                    {canEditReceiptNumber && (
                                      <Button
                                        kind="tertiary"
                                        size="md"
                                        renderIcon={Edit}
                                        ref={permitEditSections.editButtonRef(
                                          'permit',
                                          'newPermit',
                                        )}
                                        onClick={startPermitEdit}
                                      >
                                        Edit receipt number
                                      </Button>
                                    )}
                                    {canEditFeeOverride && (
                                      <Button
                                        kind="tertiary"
                                        size="md"
                                        renderIcon={Edit}
                                        ref={permitEditSections.editButtonRef('feeOverride')}
                                        onClick={startFeeOverrideEdit}
                                      >
                                        Edit fee override
                                      </Button>
                                    )}
                                  </div>
                                )}
                            </div>
                            {renderPermitFeeSummary()}
                          </Tile>
                        </Column>
                        <Column sm={4} md={8} lg={16}>
                          <Tile>
                            <DetailCardTitle icon={Currency}>Package fees</DetailCardTitle>
                            {renderPackageFees()}
                          </Tile>
                        </Column>
                      </>
                    ) : (
                      <Column sm={4} md={8} lg={16}>
                        {renderSectionSaveResult('fees')}
                        <Tile>
                          <DetailCardTitle icon={Currency}>Fee calculation details</DetailCardTitle>
                          {renderPermitFeeSummary()}
                          {renderPackageFees()}
                        </Tile>
                      </Column>
                    )}
                  </Grid>
                </TabPanel>
                {hasGbmsHistory && (
                  <TabPanel key="gbms" className="application-detail-tab-panel">
                    <Grid fullWidth className="application-detail-tab-grid">
                      <Column sm={4} md={8} lg={16}>
                        <Tile>
                          <DetailCardTitle icon={Receipt}>GBMS invoice history</DetailCardTitle>
                          {gbmsErrorMessage ? (
                            <EmptyState
                              title="GBMS history unavailable"
                              description={gbmsErrorMessage}
                              headingLevel={3}
                              role="alert"
                            />
                          ) : (
                            <TableFrame ariaLabel="GBMS invoice history">
                              <Table size="md" useZebraStyles className="gbms-invoice-table">
                                <TableHead>
                                  <TableRow>
                                    <TableHeader>GBMS invoice number</TableHeader>
                                    <TableHeader>Cancelled by invoice</TableHeader>
                                    <TableHeader>Replaced by invoice</TableHeader>
                                    <TableHeader>Invoice amount</TableHeader>
                                    <TableHeader>Printed date</TableHeader>
                                    <TableHeader>Entry date</TableHeader>
                                    <TableHeader>Update date</TableHeader>
                                  </TableRow>
                                </TableHead>
                                <TableBody>
                                  {gbmsHistory.map((row) => (
                                    <TableRow key={row.id}>
                                      <TableCell>
                                        {displayTableValue(row.gbmsInvoiceNumber)}
                                      </TableCell>
                                      <TableCell>
                                        {displayTableValue(row.cancelledByInvoice)}
                                      </TableCell>
                                      <TableCell>
                                        {displayTableValue(row.replacedByInvoice)}
                                      </TableCell>
                                      <TableCell>
                                        {gbmsInvoiceAmountLabel(row.invoiceAmount)}
                                      </TableCell>
                                      <TableCell>{displayTableValue(row.printedDate)}</TableCell>
                                      <TableCell>{displayTableValue(row.entryDate)}</TableCell>
                                      <TableCell>{displayTableValue(row.updateDate)}</TableCell>
                                    </TableRow>
                                  ))}
                                </TableBody>
                              </Table>
                            </TableFrame>
                          )}
                        </Tile>
                      </Column>
                    </Grid>
                  </TabPanel>
                )}
                <TabPanel
                  key="documents"
                  className={`application-detail-tab-panel detail-documents-tab-panel${emptyPermitDocuments ? ' application-detail-tab-panel--empty' : ''}`}
                >
                  <Grid fullWidth className="application-detail-tab-grid">
                    <Column sm={4} md={8} lg={16}>
                      <RecordDocumentsSection
                        id="permit-documents"
                        recordType="permit"
                        rows={documentRows}
                        loading={deferredPermitTabLoading.documents}
                        errorMessage={documentsErrorMessage}
                        result={documentActionResult}
                        onDismissResult={() => setActionResult(null)}
                        upload={{
                          enabled: canUploadPermitDocuments,
                          open: isEditingPermitDocuments,
                          resetKey: permitDocumentUploadResetKey,
                          targetNumber: String(detail.permitNumber ?? permitNumber ?? ''),
                          inputId: 'permitDocumentUpload',
                          contentSelector: '#permit-detail-content',
                          busy: permitDocumentUploadBusy,
                          onOpen: () => {
                            setPermitDocumentUploadResetKey((current) => current + 1)
                            setIsEditingPermitDocuments(true)
                          },
                          onClose: onCancelPermitDocumentEditing,
                          onDirtyChange: setPermitDocumentUploadDirty,
                          onBusyChange: setPermitDocumentUploadBusy,
                          onUploadComplete: () =>
                            onUploadPermitVisit() ? refreshPermitDocuments() : undefined,
                          onSaved: (savedCount) => {
                            if (!onUploadPermitVisit()) return
                            setActionResult({
                              ...documentsSavedResult(savedCount),
                              source: 'documents',
                            })
                          },
                        }}
                        openDisabled={!canPerform('/permitDetails')}
                        onOpen={(row, preview) => void onOpenDocument(row, preview)}
                        canDelete={canDeletePermitDocuments}
                        canDeleteRow={(row) =>
                          !isInvoiceDocumentRow(row) || canDeleteInvoiceDocuments
                        }
                        deleteConsequence={(row) =>
                          isInvoiceDocumentRow(row)
                            ? 'This also deletes the associated invoice record, including its value, conversion rate, and fee.'
                            : undefined
                        }
                        removingId={isRemovingDocumentId}
                        onDeleteStart={clearActionNotifications}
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
      {permitApprovalEmailOpen && (
        <ConfirmationModal
          open
          title={`Email permit ${detail?.permitNumber ?? permitNumber ?? ''} approval?`}
          description="Permit saved. Confirm the applicant email address for this notification."
          confirmLabel="Send approval"
          pendingLabel="Sending…"
          onClose={() => {
            setPermitApprovalEmailOpen(false)
            setPermitApprovalEmailErrorMessage('')
          }}
          errorTitle="Approval email not sent."
          errorMessage={permitApprovalEmailErrorMessage}
          onError={() => undefined}
          onConfirm={async () => {
            if (!isValidEmail(normalizeTrimmedText(permitApprovalEmailAddress))) {
              setShowPermitApprovalEmailError(true)
              requestAnimationFrame(() =>
                document.getElementById('permit-approval-email-address')?.focus(),
              )
              throw new Error('Enter one valid email address.')
            }
            const sent = await onSendPermitApprovalEmail(permitApprovalEmailAddress)
            if (!sent) {
              throw new Error('Permit approval email was not sent.')
            }
          }}
        >
          <TextInput
            id="permit-approval-email-address"
            type="email"
            labelText={requiredLabel('Applicant email address')}
            aria-required="true"
            value={permitApprovalEmailAddress}
            invalid={showPermitApprovalEmailError && !isValidEmail(permitApprovalEmailAddress)}
            invalidText="Enter one valid email address."
            onChange={(event) => {
              setShowPermitApprovalEmailError(true)
              setPermitApprovalEmailAddress(event.target.value)
            }}
          />
        </ConfirmationModal>
      )}
      {permitReceiptWarningOpen && (
        <ConfirmationModal
          open
          title="Save as Payment pending?"
          description="To complete the permit, add the Receipt number on the Fees tab. Without a Receipt number, the permit is saved as Payment pending."
          confirmLabel="Save as Payment pending"
          pendingLabel="Saving…"
          onClose={() => {
            setPermitReceiptWarningOpen(false)
            // Closing without saving drops the change to Complete, so a later save can't apply it.
            if (!paymentPendingSaveSucceededRef.current && permitBaselineForm) {
              setPermitForm((current) =>
                current ? { ...current, permitStatus: permitBaselineForm.permitStatus } : current,
              )
            }
            paymentPendingSaveSucceededRef.current = false
          }}
          onConfirm={async () => {
            paymentPendingSaveSucceededRef.current = await (permitEditSection === 'shipping'
              ? onSaveShipping(true)
              : onSavePermit(true))
          }}
        />
      )}
      {cancelPermitConfirmationOpen && (
        <ConfirmationModal
          open
          danger
          className="lexis-confirmation-modal--form"
          title={`Cancel permit ${detail?.permitNumber ?? permitNumber ?? ''}?`}
          description="Cancelled permits cannot be reopened."
          cancelLabel="Keep permit"
          confirmLabel="Cancel permit"
          pendingLabel="Saving…"
          onClose={() => {
            setCancelPermitConfirmationOpen(false)
            // Dismissing without confirming puts Status back to the saved status.
            if (!cancelPermitConfirmedRef.current && permitBaselineForm) {
              setPermitForm((current) =>
                current ? { ...current, permitStatus: permitBaselineForm.permitStatus } : current,
              )
            }
          }}
          onConfirm={async () => {
            cancelPermitConfirmedRef.current = true
            await onSavePermit(false, true)
          }}
        >
          {invoiceMaterialLocked && savedPermitHasGbmsInvoice && (
            <AppNotification
              kind="warning"
              title="Remove the cancelling invoice in GBMS"
              subtitle="Cancelling this permit creates a cancelling invoice in GBMS. FIL payments are non-refundable, so the cancelling invoice must be removed in GBMS."
            />
          )}
        </ConfirmationModal>
      )}
      {permitApplicationPendingRemoval && (
        <ConfirmationModal
          open
          danger
          title="Remove associated application?"
          description={
            <>
              <strong>{permitApplicationPendingRemoval}</strong> will be removed from permit{' '}
              {detail?.permitNumber ?? permitNumber ?? ''}.
            </>
          }
          confirmLabel="Remove"
          pendingLabel="Removing…"
          errorTitle="Failed to remove application"
          onClose={() => setPermitApplicationPendingRemoval(null)}
          onConfirm={() => onRemovePermitApplication(permitApplicationPendingRemoval)}
        />
      )}
      {permitReviewRequestOpen && (
        <ConfirmationModal
          open
          title={`Send review request for permit ${detail?.permitNumber ?? permitNumber ?? ''}?`}
          description="The regional office will get an email saying this permit is ready for review. If your permit request isn't complete yet, choose Don't send. You can send it later from the top of this page."
          confirmLabel="Send request"
          cancelLabel="Don't send"
          pendingLabel="Sending…"
          restoreFocusAfterAction={false}
          onClose={() => {
            setPermitReviewRequestOpen(false)
            const result = permitReviewRequestResultRef.current
            if (result) setReviewRequestOutcome(result)
            permitReviewRequestResultRef.current = null
          }}
          onConfirm={onSendPermitReviewRequest}
        >
          <TextInput
            id="permit-review-request-send-to"
            labelText="Send to"
            value={permitReviewRequestSendTo || 'Regional office'}
            readOnly
          />
          <TextInput
            id="permit-review-request-copy-to"
            type="email"
            labelText="Copy to"
            value={permitReviewRequestCopyTo}
            invalid={
              showPermitReviewRequestCopyToError &&
              !!normalizeTrimmedText(permitReviewRequestCopyTo) &&
              !isValidEmail(normalizeTrimmedText(permitReviewRequestCopyTo))
            }
            invalidText={fieldErrorText('Enter a valid email address.')}
            onChange={(event) => {
              setShowPermitReviewRequestCopyToError(false)
              setPermitReviewRequestCopyTo(event.target.value)
            }}
          />
        </ConfirmationModal>
      )}
      {boicScalePendingRemoval && (
        <ConfirmationModal
          open
          danger
          title="Are you sure you want to delete this scale?"
          description={
            <>
              <strong>{scaleDeletionLabel(boicScalePendingRemoval)}</strong> will be deleted. This
              action cannot be undone.
            </>
          }
          confirmLabel="Delete"
          pendingLabel="Deleting…"
          errorTitle="Failed to delete Blanket OIC scale"
          onClose={() => setBoicScalePendingRemoval(null)}
          onConfirm={() => onDeleteBlanketOicScale(boicScalePendingRemoval)}
        />
      )}
      {boicPackageNumberPendingDeletion !== null && (
        <ConfirmationModal
          open
          danger
          title="Are you sure you want to delete this package?"
          description={
            <>
              <strong>Package {formatPackageNumberLabel(boicPackageNumberPendingDeletion)}</strong>{' '}
              will be deleted. This action cannot be undone.
            </>
          }
          confirmLabel="Delete"
          pendingLabel="Deleting…"
          onClose={() => setBoicPackageNumberPendingDeletion(null)}
          onConfirm={() => onDeleteBlanketOicPackage(boicPackageNumberPendingDeletion)}
        />
      )}
      {detail?.blanketOic && (
        <DetailSidePanel
          open={isAddingBoicScale}
          title="Add scale"
          className="permit-scale-panel application-detail-edit-section"
          contentSelector="#permit-detail-content"
          initialFocusSelector="#boicScaleTimberMark"
          launcherRef={scalePanelLauncherRef}
          fallbackFocusSelector="#add-boic-scale"
          busy={isSavingBoicScale}
          onClose={closeBlanketOicScale}
          actions={[
            {
              label: 'Cancel',
              kind: 'tertiary',
              disabled: isSavingBoicScale,
              onClick: closeBlanketOicScale,
            },
            {
              label: isSavingBoicScale ? 'Saving scale' : 'Save scale',
              kind: 'primary',
              // Save validates on click, so it is only disabled while busy.
              disabled: blanketOicScaleActionsDisabled || !canEditBlanketOicScaleRows,
              renderIcon: isSavingBoicScale ? PendingIcon : undefined,
              onClick: async () => {
                if (await saveThenCheckReview(onAddBlanketOicScale)) return
                focusFirstPanelError('.permit-scale-panel', '[data-scale-error]')
              },
            },
          ]}
        >
          <div className="permit-panel-form">
            <RequiredFieldsLegend className="application-detail-required" />
            {/* Field errors show on their fields; this notification is only for errors that don't
                belong to a field. */}
            {!!boicScaleErrorMessage && (
              <div tabIndex={-1} data-scale-error>
                <InlineNotification
                  kind="error"
                  title="Scale needs attention"
                  subtitle={boicScaleErrorMessage}
                  lowContrast
                  hideCloseButton
                />
              </div>
            )}
            {boicScaleCodeOptionsStatus === 'unavailable' && (
              <InlineNotification
                kind="warning"
                title="Scale options unavailable"
                subtitle="Species and grade options could not be loaded. Reload the page to try again."
                lowContrast
                hideCloseButton
              />
            )}
            {boicScaleCodeOptionsStatus === 'loading' && (
              <InlineLoading description="Loading scale options…" />
            )}
            <div className="legacy-search-grid permit-panel-form__pair">
              <TextInput
                id="boicScaleTimberMark"
                labelText={requiredLabel('Timber mark')}
                aria-required="true"
                value={boicScaleForm.timberMark}
                invalid={!!boicScaleFieldErrors.timberMark}
                invalidText={boicScaleFieldErrors.timberMark}
                onChange={(event) =>
                  setBlanketOicScaleFormField('timberMark', event.target.value.toUpperCase())
                }
                disabled={blanketOicScaleActionsDisabled}
              />
              <TextInput
                id="boicScalePieces"
                labelText={requiredLabel('Pieces')}
                aria-required="true"
                value={boicScaleForm.scalePieces}
                invalid={!!boicScaleFieldErrors.scalePieces}
                invalidText={boicScaleFieldErrors.scalePieces}
                onChange={(event) => setBlanketOicScaleFormField('scalePieces', event.target.value)}
                disabled={blanketOicScaleActionsDisabled}
              />
            </div>
            <BlanketOicScaleCodeFields
              region={String(detail.orgUnitNumber ?? '')}
              value={boicScaleForm}
              onChange={setBlanketOicScaleFormField}
              disabled={blanketOicScaleActionsDisabled}
              onAvailabilityChange={setBoicScaleCodeOptionsStatus}
              fieldErrors={boicScaleFieldErrors}
            />
            <div className="legacy-search-grid">
              <TextInput
                id="boicScaleVolume"
                labelText={requiredLabel('Volume (m³)')}
                aria-required="true"
                helperText={
                  boicScaleRemainingVolume === null
                    ? undefined
                    : blanketOicScaleVolumeLimitText(boicScaleRemainingVolume)
                }
                value={boicScaleForm.scaleVolume}
                invalid={!!boicScaleFieldErrors.scaleVolume}
                invalidText={boicScaleFieldErrors.scaleVolume}
                onChange={(event) => setBlanketOicScaleFormField('scaleVolume', event.target.value)}
                disabled={blanketOicScaleActionsDisabled}
              />
            </div>
          </div>
        </DetailSidePanel>
      )}
      {panelDiscardModal}
      {permitEditSections.discardModal}
      {detail?.blanketOic && (
        <DetailSidePanel
          open={canEditBlanketOicPackages && blanketOicPackageEditorOpen}
          title={editingBoicPackageNumber ? 'Edit package' : 'Create package'}
          className="permit-package-panel application-detail-edit-section"
          contentSelector="#permit-detail-content"
          initialFocusSelector="#boicPackageNumber"
          launcherRef={packagePanelLauncherRef}
          fallbackFocusSelector={
            boicPackageJustCreated ? '#boic-edit-package:not(:disabled)' : '#create-boic-package'
          }
          loading={isLoadingBoicPackage}
          busy={isSavingBoicPackage}
          onClose={closeBlanketOicPackage}
          actions={[
            {
              label: 'Cancel',
              kind: 'tertiary',
              disabled: isSavingBoicPackage,
              onClick: closeBlanketOicPackage,
            },
            {
              label: isSavingBoicPackage ? 'Saving…' : 'Save package',
              kind: 'primary',
              // Save validates on click, so it is only disabled while busy.
              disabled: isLoadingBoicPackage || isSavingBoicPackage,
              renderIcon: isSavingBoicPackage ? PendingIcon : undefined,
              onClick: async () => {
                if (await saveThenCheckReview(onSaveBlanketOicPackage)) return
                focusFirstPanelError('.permit-package-panel', '[data-package-error]')
              },
            },
          ]}
        >
          <div className="permit-panel-form">
            <RequiredFieldsLegend className="application-detail-required" />
            {/* Field errors show on their fields; this notification is only for errors that don't
                belong to a field. */}
            {!!boicPackageErrorMessage && !Object.values(boicPackageFieldErrors).some(Boolean) && (
              <div tabIndex={-1} data-package-error>
                <InlineNotification
                  kind="error"
                  title="Package needs attention"
                  subtitle={boicPackageErrorMessage}
                  lowContrast
                  hideCloseButton
                />
              </div>
            )}
            {boicCodeOptionsStatus === 'unavailable' && (
              <InlineNotification
                kind="warning"
                title="Package options unavailable"
                subtitle="Package options could not be loaded. Reload the page to try again."
                lowContrast
                hideCloseButton
              />
            )}
            {isLoadingBoicPackage && <InlineLoading description="Loading package…" />}
            {!isLoadingBoicPackage && boicCodeOptionsStatus === 'loading' && (
              <InlineLoading description="Loading package options…" />
            )}
            <div className="legacy-search-grid">
              <TextInput
                id="boicPackageNumber"
                labelText={requiredLabel('Package number')}
                aria-required="true"
                maxLength={20}
                value={boicPackageForm.packageNumber}
                invalid={!!boicPackageFieldErrors.packageNumber}
                invalidText={boicPackageFieldErrors.packageNumber}
                disabled={isLoadingBoicPackage || isSavingBoicPackage}
                onChange={(event) =>
                  setBlanketOicPackageFormField('packageNumber', event.target.value.toUpperCase())
                }
              />
            </div>
            <BlanketOicPackageCodeFields
              region={String(detail.orgUnitNumber ?? '')}
              value={boicPackageForm}
              onChange={setBlanketOicPackageFormField}
              disabled={isLoadingBoicPackage || isSavingBoicPackage}
              onAvailabilityChange={setBoicCodeOptionsStatus}
              fieldErrors={boicPackageFieldErrors}
            />
            <div className="legacy-search-grid">
              <TextInput
                id="boicPackageVolume"
                helperText="Must be less than or equal to permit request volume. Must be greater than 0"
                labelText={requiredLabel('Volume (m³)')}
                aria-required="true"
                value={boicPackageForm.volume}
                invalid={!!boicPackageFieldErrors.volume}
                invalidText={boicPackageFieldErrors.volume}
                disabled={isLoadingBoicPackage || isSavingBoicPackage}
                onChange={(event) => setBlanketOicPackageFormField('volume', event.target.value)}
              />
              <TextInput
                id="boicPackageAverageLength"
                helperText="Must be greater than 0"
                labelText={requiredLabel('Average length (m)')}
                aria-required="true"
                value={boicPackageForm.averageLength}
                invalid={!!boicPackageFieldErrors.averageLength}
                invalidText={boicPackageFieldErrors.averageLength}
                disabled={isLoadingBoicPackage || isSavingBoicPackage}
                onChange={(event) =>
                  setBlanketOicPackageFormField('averageLength', event.target.value)
                }
              />
              <TextInput
                id="boicPackageAverageDiameter"
                helperText="Must be greater than 0"
                labelText={requiredLabel('Average top diameter (rads)')}
                aria-required="true"
                value={boicPackageForm.averageDiameter}
                invalid={!!boicPackageFieldErrors.averageDiameter}
                invalidText={boicPackageFieldErrors.averageDiameter}
                disabled={isLoadingBoicPackage || isSavingBoicPackage}
                onChange={(event) =>
                  setBlanketOicPackageFormField('averageDiameter', event.target.value)
                }
              />
            </div>
            <TextArea
              id="boicPackageComments"
              labelText="Comments"
              enableCounter
              maxCount={PACKAGE_COMMENTS_MAX_LENGTH}
              maxLength={PACKAGE_COMMENTS_MAX_LENGTH}
              value={boicPackageForm.comments}
              invalid={!!boicPackageFieldErrors.comments}
              invalidText={boicPackageFieldErrors.comments}
              disabled={isLoadingBoicPackage || isSavingBoicPackage}
              onChange={(event) => setBlanketOicPackageFormField('comments', event.target.value)}
            />
          </div>
        </DetailSidePanel>
      )}
      <UnsavedChangesGuard
        isDirty={isPermitDirty}
        isBusy={isPermitBusy}
        onDiscard={onDiscardPermitChanges}
        subject="this permit"
      />
    </Grid>
  )
}

export default ProvincialPermitDetailsPage
