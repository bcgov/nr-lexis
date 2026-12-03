import {
  RecordField,
  RecordFieldCell,
  RecordFieldGrid,
  RecordFieldRow,
} from '@/pages/shared/RecordFieldGrid'
import { useCallback, useEffect, useRef, useState } from 'react'
import {
  Button,
  Column,
  Grid,
  HStack,
  InlineNotification,
  Loading,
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
  Tile,
} from '@carbon/react'
import { Box, Chat, Enterprise, Result, Tree } from '@carbon/icons-react'
import { useLocation, useParams } from 'react-router-dom'
import ContentLoadingOverlay from '@/components/ContentLoadingOverlay'
import DetailCardTitle from '@/components/DetailCardTitle'
import EmptyState from '@/components/EmptyState'
import DetailBreadcrumb from '@/components/DetailBreadcrumb'
import DetailLoadError from '@/components/DetailLoadError'
import PageHeader from '@/components/PageHeader'
import PendingIcon from '@/components/PendingIcon'
import StatusTag from '@/components/StatusTag'
import TableFrame from '@/components/TableFrame'
import UnsavedChangesGuard from '@/components/UnsavedChangesGuard'
import { useAuth } from '@/context/auth/useAuth'
import { ActionResultNotification } from '../../components/ActionResultNotification'
import type { FederalApplicationDetail } from '@/interfaces/LexisDetails'
import { displayValue } from '@/pages/shared/detail-page-utils'
import { clientDisplayName, clientLocationLabel } from '@/pages/shared/application-form-utils'
import { readDetailReturnTo } from '@/pages/shared/detail-navigation'
import { RemarkTextArea } from '@/pages/shared/RemarkTextArea'
import { storedRemarkLengthError } from '@/pages/shared/remark-storage'
import { useEditSections } from '@/pages/shared/useEditSections'
import { hasFieldErrors, useFieldErrors, type FieldErrors } from '@/pages/shared/useFieldErrors'
import { useLatestRequestGuard } from '@/pages/shared/useLatestRequestGuard'
import { useReloadPreservedTab } from '@/pages/shared/useReloadPreservedTab'
import {
  fetchFederalApplicationDetail,
  releaseApplicationEditLock,
} from '@/service/lexis-detail-service'
import { withoutActionError, type ActionResult } from '@/utils/action-result'
import { updateFederalApplicationStatus } from '@/service/federal-application-mutation-service'
import {
  fetchFederalApplicationRemarks,
  saveFederalApplicationRemark,
  type FederalApplicationRemark,
} from '@/service/federal-application-remarks-service'
import {
  fetchApplicationPackageDetails,
  fetchApplicationPackageScales,
} from '@/service/provincial-application-items-service'
import { formatBusinessDateTimeLabel, formatBusinessIsoDate } from '@/utils/date'
import { fieldErrorText } from '@/utils/field-error'
import { focusFirstInvalidFieldAfterRender } from '@/utils/focus'
import { displayAuditIdentity, formatPhoneNumber } from '@/utils/text'
import { requiredLabel } from '@/utils/required-label'
import { requiredFieldError } from '@/pages/shared/create-form-utils'
import { allowedFederalStatusTransitions, type FederalStatusTransition } from './status-transitions'
import RequiredFieldsLegend from '@/components/RequiredFieldsLegend'
import { displayVolume } from '@/utils/volume'
import { saveFailureMessage } from '@/utils/http-error'
import FederalApplicationPackages, {
  type FederalApplicationPackage,
} from './FederalApplicationPackages'

type FederalApplicationDetailTabKey = 'owner' | 'application' | 'items' | 'remarks'

// INTENTIONAL_LEGACY_DIVERGENCE(FEDERAL_RECORD_TABS): Federal records have no Agent, Offers,
// Documents or Shipping details tab. A saved tab that is not listed here opens the first tab.
const FEDERAL_APPLICATION_DETAIL_TAB_SLOTS: readonly FederalApplicationDetailTabKey[] = [
  'owner',
  'application',
  'items',
  'remarks',
]

// Withdraw and Reject each open the status form with their status fixed.
type FederalStatusSection = `status-${FederalStatusTransition['code']}`

type FederalEditSection = FederalStatusSection | 'new-remark' | `remark-${number}`

type FederalStatusField = 'statusRemark'

// The server refuses remark text outside plain ASCII with this message.
const UNSUPPORTED_REMARK_CHARACTERS_MESSAGE =
  'Application remarks contain unsupported special characters. Remove them and try again.'

const isRemarkSection = (section: FederalEditSection | null): boolean =>
  section === 'new-remark' || !!section?.startsWith('remark-')

const statusSectionFor = (transition: FederalStatusTransition): FederalStatusSection =>
  `status-${transition.code}`

const isStatusSection = (section: FederalEditSection | null): section is FederalStatusSection =>
  section === 'status-WDN' || section === 'status-REJ'

const federalStatusServerField = (message: string): FederalStatusField | undefined =>
  message === 'A remark is required when rejecting or withdrawing a federal application.' ||
  message === 'Remark is too long to save. Shorten it and try again.' ||
  message === UNSUPPORTED_REMARK_CHARACTERS_MESSAGE
    ? 'statusRemark'
    : undefined

const federalRemarkServerField = (message: string): 'remark' | undefined =>
  message === 'Remark is required.' ||
  message === 'Remark must not exceed 250 characters.' ||
  message === UNSUPPORTED_REMARK_CHARACTERS_MESSAGE
    ? 'remark'
    : undefined

/** Splits server errors into the ones that belong to a field and the rest. */
const splitServerErrors = <F extends string>(
  errors: string[],
  fieldFor: (message: string) => F | undefined,
): { fieldErrors: FieldErrors<F>; otherErrors: string[] } => {
  const fieldErrors: FieldErrors<F> = {}
  const otherErrors: string[] = []
  for (const message of errors) {
    const field = fieldFor(message)
    if (!field) otherErrors.push(message)
    else fieldErrors[field] ??= message
  }
  return { fieldErrors, otherErrors }
}

type FederalClientFieldsProps = {
  clientLabel: string
  locationLabel: string
  contactName: string | null | undefined
  companyName: string | null | undefined
  clientNumber: string | null | undefined
  clientLocationCode: string | null | undefined
  context: FederalApplicationDetail['ownerClientContext']
}

/** An owner's or agent's contact, client and address rows. */
const FederalClientFields = ({
  clientLabel,
  locationLabel,
  contactName,
  companyName,
  clientNumber,
  clientLocationCode,
  context,
}: FederalClientFieldsProps) => (
  <RecordFieldGrid>
    <RecordFieldRow>
      <RecordField label="Contact name" value={contactName} />
    </RecordFieldRow>
    <RecordFieldRow>
      <RecordField
        label={clientLabel}
        span="wide"
        value={clientDisplayName(
          { companyName: companyName ?? '', clientAcronym: context?.clientAcronym ?? '' },
          clientNumber ?? '',
        )}
      />
      <RecordField
        label={locationLabel}
        span="wide"
        value={clientLocationLabel(clientLocationCode ?? '', context?.locationName ?? '')}
      />
    </RecordFieldRow>
    <RecordFieldRow>
      <RecordField label="Address" span="wide" value={context?.address} />
      <RecordField label="City" value={context?.city} />
      <RecordField label="Province" value={context?.province} />
    </RecordFieldRow>
    <RecordFieldRow>
      <RecordField label="Country" value={context?.country} />
      <RecordField label="Postal code" value={context?.postalCode} />
    </RecordFieldRow>
    <RecordFieldRow>
      <RecordField label="Phone number" value={formatPhoneNumber(context?.phone)} />
      <RecordField label="Fax number" value={formatPhoneNumber(context?.fax)} />
      <RecordField label="Email address" value={context?.email} />
    </RecordFieldRow>
  </RecordFieldGrid>
)

const FederalApplicationDetailsPage = () => {
  const { canPerform, defaultRoute } = useAuth()
  const location = useLocation()
  const { applicationNumber } = useParams()
  const fallbackReturnTo = canPerform('/federalApplicationSearch')
    ? { label: 'Federal application search', to: '/federal' }
    : { label: 'Your landing page', to: defaultRoute }
  const detailReturnTo = readDetailReturnTo(location.state) ?? fallbackReturnTo
  const [detail, setDetail] = useState<FederalApplicationDetail | null>(null)
  const detailRef = useRef<FederalApplicationDetail | null>(null)
  const [remarkRows, setRemarkRows] = useState<FederalApplicationRemark[]>([])
  const [packageRows, setPackageRows] = useState<FederalApplicationPackage[]>([])
  const [packagesErrorMessage, setPackagesErrorMessage] = useState('')
  const [loading, setLoading] = useState(true)
  const [errorMessage, setErrorMessage] = useState('')
  const [remarksErrorMessage, setRemarksErrorMessage] = useState('')
  const [actionResult, setActionResult] = useState<ActionResult | null>(null)
  const [statusRemark, setStatusRemark] = useState('')
  const [remarkDraft, setRemarkDraft] = useState('')
  const [editingRemarkId, setEditingRemarkId] = useState<number | null>(null)
  const [remarkValidationMessage, setRemarkValidationMessage] = useState('')
  const [editingSection, setEditingSection] = useState<FederalEditSection | null>(null)
  const isEditingFederalStatus = isStatusSection(editingSection)
  const isEditingFederalRemarks = isRemarkSection(editingSection)
  const {
    clearFieldError: clearStatusFieldError,
    resetFieldErrors: resetStatusFieldErrors,
    showFieldErrors: showStatusFieldErrors,
    invalidProps: statusInvalidProps,
  } = useFieldErrors<FederalStatusField>()
  const statusFormRef = useRef<HTMLDivElement>(null)
  const remarkFormRef = useRef<HTMLDivElement>(null)
  const [isSavingStatus, setIsSavingStatus] = useState(false)
  const [isSavingRemark, setIsSavingRemark] = useState(false)
  const [selectedFederalApplicationTab, selectFederalApplicationTab] = useReloadPreservedTab({
    tabs: FEDERAL_APPLICATION_DETAIL_TAB_SLOTS,
    defaultTab: 'owner',
  })
  const beginDetailRequest = useLatestRequestGuard()
  const currentDetail =
    detail && String(detail.applicationNumber) === applicationNumber ? detail : null
  const federalApplicationDisplayNumber =
    currentDetail?.federalApplicationNumber?.trim() ||
    String(currentDetail?.applicationNumber ?? applicationNumber ?? '').trim()
  const isRefreshingDetail = loading && !!currentDetail

  const federalApplicationLocked = currentDetail?.locked === true
  const canViewFederalRemarks =
    canPerform('/federalApplicationDetails') &&
    canPerform('viewFederalApplication') &&
    canPerform('/applicationRemarks')
  // Writes also need the application's region when the user's grant is regional.
  const applicationOrgUnit = currentDetail?.orgUnitNumber ?? null
  const canManageFederalApplication = canPerform('manageFederalApplication', applicationOrgUnit)
  const canMutateFederalApplication =
    canManageFederalApplication &&
    !!currentDetail &&
    !currentDetail.readOnly &&
    !federalApplicationLocked
  // Remarks can be added and edited at any status.
  const canManageFederalRemarks =
    canManageFederalApplication && !!currentDetail && !federalApplicationLocked
  const applicationStatusCode = currentDetail?.statusCode?.trim().toUpperCase() ?? ''
  const businessToday = formatBusinessIsoDate()
  const statusTransitions = allowedFederalStatusTransitions(
    applicationStatusCode,
    currentDetail?.listingDate,
    businessToday,
  )
  const editingStatusTransition =
    statusTransitions.find((transition) => statusSectionFor(transition) === editingSection) ?? null
  const statusCode = editingStatusTransition?.code ?? ''
  const statusDraftDirty =
    canMutateFederalApplication && !!editingStatusTransition && statusRemark.length > 0
  const remarkBaseline =
    editingRemarkId === null
      ? ''
      : (remarkRows.find((remark) => remark.remarkId === editingRemarkId)?.remark ?? '')
  const remarkDraftDirty =
    canManageFederalRemarks && isEditingFederalRemarks && remarkDraft !== remarkBaseline
  const ownerApplicantTypeCode = currentDetail?.ownerApplicantType?.trim().toUpperCase() ?? ''
  const hasAgent = ownerApplicantTypeCode === 'A'
  const ownerSectionTitle = ownerApplicantTypeCode === 'M' ? 'Ministerial' : 'Owner'
  const applicationTotalPieces = packageRows.reduce(
    (total, item) => total + item.scales.reduce((sum, row) => sum + row.pieces, 0),
    0,
  )
  const federalApplicationDetailTabs: FederalApplicationDetailTabKey[] = [
    'owner',
    'application',
    'items',
    ...(canViewFederalRemarks ? (['remarks'] as const) : []),
  ]
  const activeFederalApplicationTab = federalApplicationDetailTabs.includes(
    selectedFederalApplicationTab,
  )
    ? selectedFederalApplicationTab
    : 'owner'
  const selectedFederalApplicationTabIndex = Math.max(
    0,
    FEDERAL_APPLICATION_DETAIL_TAB_SLOTS.indexOf(activeFederalApplicationTab),
  )

  useEffect(() => {
    detailRef.current = detail
  }, [detail])

  useEffect(() => {
    const load = async () => {
      const isLatestRequest = beginDetailRequest()
      if (!applicationNumber) {
        setErrorMessage('Application number is missing from the route.')
        setDetail(null)
        setRemarkRows([])
        setPackageRows([])
        setPackagesErrorMessage('')
        setRemarksErrorMessage('')
        setActionResult(null)
        setLoading(false)
        return
      }

      const isRefreshingCurrentApplication =
        detailRef.current !== null &&
        String(detailRef.current.applicationNumber) === applicationNumber
      setLoading(true)
      setErrorMessage('')
      setRemarksErrorMessage('')
      if (!isRefreshingCurrentApplication) {
        setRemarkRows([])
        setPackageRows([])
      }
      setPackagesErrorMessage('')
      setActionResult(null)
      try {
        const response = await fetchFederalApplicationDetail(applicationNumber)
        if (!isLatestRequest()) {
          return
        }
        setDetail(response)
        setStatusRemark('')
        setEditingSection(null)
        if (!response) {
          setErrorMessage(`No federal application found for ${applicationNumber}.`)
          setRemarkRows([])
          setPackageRows([])
          setPackagesErrorMessage('')
          setRemarksErrorMessage('')
          return
        }

        const loadPackageRows = async () => {
          try {
            const packages = await Promise.all(
              response.packages.map(async (packageNumber) => {
                const [details, scales] = await Promise.all([
                  fetchApplicationPackageDetails(packageNumber),
                  fetchApplicationPackageScales(packageNumber),
                ])
                return { packageNumber, details, scales }
              }),
            )
            if (isLatestRequest()) {
              setPackageRows(packages)
              setPackagesErrorMessage('')
            }
          } catch (error) {
            if (isLatestRequest()) {
              console.error(error)
              setPackageRows([])
              setPackagesErrorMessage('Unable to retrieve federal application package details.')
            }
          }
        }

        const loadRemarks = async () => {
          if (!canViewFederalRemarks) {
            if (isLatestRequest()) {
              setRemarkRows([])
              setRemarksErrorMessage('')
            }
            return
          }

          try {
            const remarks = await fetchFederalApplicationRemarks(applicationNumber)
            if (isLatestRequest()) {
              setRemarkRows(remarks)
              setRemarksErrorMessage('')
            }
          } catch (error) {
            if (isLatestRequest()) {
              console.error(error)
              setRemarkRows([])
              setRemarksErrorMessage('Unable to retrieve federal application remarks.')
            }
          }
        }

        await Promise.all([loadPackageRows(), loadRemarks()])
      } catch (error) {
        if (isLatestRequest()) {
          console.error(error)
          setErrorMessage('Unable to retrieve federal application detail.')
        }
      } finally {
        if (isLatestRequest()) {
          setLoading(false)
        }
      }
    }

    void load()
  }, [applicationNumber, beginDetailRequest, canViewFederalRemarks])

  useEffect(() => {
    return () => {
      if (applicationNumber && canManageFederalApplication) {
        void releaseApplicationEditLock(applicationNumber)
      }
    }
  }, [applicationNumber, canManageFederalApplication])

  const refreshDetail = useCallback(async () => {
    if (!applicationNumber) return
    const refreshed = await fetchFederalApplicationDetail(applicationNumber)
    setDetail(refreshed)
    setStatusRemark('')
    setEditingSection((current) => (isStatusSection(current) ? null : current))
    if (canViewFederalRemarks) {
      try {
        setRemarkRows(await fetchFederalApplicationRemarks(applicationNumber))
        setRemarksErrorMessage('')
      } catch (error) {
        console.error(error)
        setRemarkRows([])
        setRemarksErrorMessage('Unable to refresh federal application remarks.')
      }
    }
  }, [applicationNumber, canViewFederalRemarks])

  const onSaveStatus = useCallback(async (): Promise<boolean> => {
    if (
      !applicationNumber ||
      !canMutateFederalApplication ||
      !statusTransitions.some((transition) => transition.code === statusCode)
    )
      return false
    const statusRemarkError = requiredFieldError(statusRemark, 'Remark')
    if (!showStatusFieldErrors({ statusRemark: statusRemarkError }, () => statusFormRef.current)) {
      return false
    }
    setActionResult(null)
    setIsSavingStatus(true)
    try {
      const result = await updateFederalApplicationStatus(
        applicationNumber,
        statusCode,
        statusRemark,
      )
      if (!result.success) {
        const { fieldErrors, otherErrors } = splitServerErrors(
          result.errors,
          federalStatusServerField,
        )
        showStatusFieldErrors(fieldErrors, () => statusFormRef.current)
        if (otherErrors.length > 0 || !hasFieldErrors(fieldErrors)) {
          setActionResult({
            kind: 'error',
            message: otherErrors[0] || 'Unable to update federal application status.',
          })
        }
        return false
      }
      try {
        await refreshDetail()
        setActionResult({
          kind: 'success',
          message: result.message || 'Federal application status updated.',
        })
      } catch {
        setActionResult({
          kind: 'warning',
          message:
            'Federal application status updated, but details could not be refreshed. Reload before making more changes.',
        })
      }
      setEditingSection((current) => (isStatusSection(current) ? null : current))
      return true
    } catch (error) {
      console.error(error)
      setActionResult({
        kind: 'error',
        message: saveFailureMessage(error, 'Unable to update federal application status.'),
      })
      return false
    } finally {
      setIsSavingStatus(false)
    }
  }, [
    applicationNumber,
    canMutateFederalApplication,
    refreshDetail,
    showStatusFieldErrors,
    statusCode,
    statusRemark,
    statusTransitions,
  ])

  const onSaveRemark = useCallback(async (): Promise<boolean> => {
    if (!applicationNumber || !canManageFederalRemarks || isSavingRemark) return false

    if (editingRemarkId !== null && !remarkDraftDirty) {
      setRemarkValidationMessage('')
      setActionResult(null)
      setEditingSection(null)
      setRemarkDraft('')
      setEditingRemarkId(null)
      return true
    }

    const normalizedRemark = remarkDraft.trim()
    // INTENTIONAL_LEGACY_DIVERGENCE(FEDERAL_REMARK_REQUIRED)
    const remarkError = !normalizedRemark
      ? 'Remark is required.'
      : normalizedRemark.length > 250
        ? 'Remark must not exceed 250 characters.'
        : (storedRemarkLengthError(normalizedRemark) ?? '')
    if (remarkError) {
      setRemarkValidationMessage(remarkError)
      focusFirstInvalidFieldAfterRender(() => remarkFormRef.current)
      return false
    }

    setRemarkValidationMessage('')
    setActionResult(null)
    setIsSavingRemark(true)
    try {
      const result = await saveFederalApplicationRemark(
        applicationNumber,
        normalizedRemark,
        editingRemarkId ?? undefined,
      )
      if (!result.success) {
        const { fieldErrors, otherErrors } = splitServerErrors(
          result.errors,
          federalRemarkServerField,
        )
        if (fieldErrors.remark) {
          setRemarkValidationMessage(fieldErrors.remark)
          focusFirstInvalidFieldAfterRender(() => remarkFormRef.current)
        }
        if (otherErrors.length > 0 || !fieldErrors.remark) {
          setActionResult({
            kind: 'error',
            message: otherErrors[0] || 'Unable to save federal application remark.',
          })
        }
        return false
      }
      try {
        setRemarkRows(await fetchFederalApplicationRemarks(applicationNumber))
        setRemarksErrorMessage('')
        setActionResult({
          kind: 'success',
          message: result.message || 'Federal application remark saved.',
        })
      } catch {
        setActionResult({
          kind: 'warning',
          message:
            'Federal application remark saved, but remarks could not be refreshed. Reload before making more changes.',
        })
      }
      setEditingRemarkId(null)
      setRemarkDraft('')
      setRemarkValidationMessage('')
      setEditingSection((current) => (isRemarkSection(current) ? null : current))
      return true
    } catch (error) {
      console.error(error)
      setActionResult({
        kind: 'error',
        message: saveFailureMessage(error, 'Unable to save federal application remark.'),
      })
      return false
    } finally {
      setIsSavingRemark(false)
    }
  }, [
    applicationNumber,
    canManageFederalRemarks,
    editingRemarkId,
    isSavingRemark,
    remarkDraft,
    remarkDraftDirty,
  ])

  const onDiscardFederalSection = useCallback(
    (section: FederalEditSection) => {
      if (isStatusSection(section)) {
        setStatusRemark('')
        resetStatusFieldErrors()
      } else {
        setRemarkDraft('')
        setEditingRemarkId(null)
        setRemarkValidationMessage('')
      }
      setActionResult(withoutActionError)
    },
    [resetStatusFieldErrors],
  )

  const isFederalApplicationDirty = statusDraftDirty || remarkDraftDirty
  const isFederalApplicationBusy = isSavingStatus || isSavingRemark
  const onDiscardFederalApplicationChanges = useCallback(() => {
    setStatusRemark('')
    setRemarkDraft('')
    setEditingRemarkId(null)
    setRemarkValidationMessage('')
    resetStatusFieldErrors()
    setEditingSection(null)
    setActionResult(withoutActionError)
  }, [resetStatusFieldErrors])

  const sections = useEditSections<FederalEditSection>({
    isDirty: isFederalApplicationDirty,
    onDiscard: onDiscardFederalSection,
    state: [editingSection, setEditingSection],
    // Every draft belongs to a section; the guard holds tab switches and new edits during a save.
    leaveGuard: {
      isDirty: isFederalApplicationDirty,
      isBusy: isFederalApplicationBusy,
      onDiscard: () => undefined,
    },
  })
  const editingRemarkSection = isRemarkSection(editingSection) ? editingSection : null

  const addFederalRemarkButton =
    canManageFederalRemarks && !isEditingFederalRemarks ? (
      <Button
        ref={sections.editButtonRef('new-remark')}
        kind="tertiary"
        size="md"
        onClick={() =>
          sections.startEditing('new-remark', () => {
            setRemarkDraft('')
            setEditingRemarkId(null)
            setRemarkValidationMessage('')
          })
        }
      >
        Add remark
      </Button>
    ) : undefined
  // A tab with nothing in it shows its empty state on the tab background, without a card.
  const federalRemarksEmpty =
    !remarksErrorMessage && remarkRows.length === 0 && !isEditingFederalRemarks

  return (
    <Grid fullWidth className="default-grid detail-page-grid application-record-detail">
      <Column sm={4} md={8} lg={16}>
        <DetailBreadcrumb
          label={fallbackReturnTo.label}
          to={fallbackReturnTo.to}
          returnTo={detailReturnTo}
        />
      </Column>
      <Column sm={4} md={8} lg={16} className="detail-page-header">
        <PageHeader
          title={`Federal application ${federalApplicationDisplayNumber}`.trim()}
          focusTitle="whenFocusLost"
          subtitle={
            currentDetail ? `Author: ${displayAuditIdentity(currentDetail.author)}` : undefined
          }
          status={
            currentDetail ? (
              <StatusTag
                status={currentDetail.statusDescription ?? currentDetail.statusCode ?? ''}
                fallbackLabel="Not provided"
              />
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
          <Loading description="Loading federal application detail…" withOverlay={false} />
        </Column>
      )}

      {!loading && !!errorMessage && <DetailLoadError message={errorMessage} />}

      {detail && currentDetail && (
        <>
          {!!actionResult && (
            <Column
              sm={4}
              md={8}
              lg={16}
              className={actionResult.kind === 'error' ? 'detail-page-error' : undefined}
            >
              <ActionResultNotification
                result={actionResult}
                onClose={() => setActionResult(null)}
              />
            </Column>
          )}
          {federalApplicationLocked && (
            <Column sm={4} md={8} lg={16} className="detail-page-error">
              <InlineNotification
                className="detail-context-notification"
                kind="warning"
                title="Application locked"
                subtitle={
                  currentDetail.lockMessage ||
                  'This application is currently locked for editing by another user.'
                }
                lowContrast
                hideCloseButton
              />
            </Column>
          )}

          <Column
            sm={4}
            md={8}
            lg={16}
            className={`application-detail-tabs-column content-loading-region${
              isRefreshingDetail ? ' is-loading' : ''
            }`}
            inert={isRefreshingDetail ? true : undefined}
            aria-busy={isRefreshingDetail}
          >
            <ContentLoadingOverlay
              loading={isRefreshingDetail}
              loadingDescription="Refreshing federal application detail…"
            />
            <Tabs
              selectedIndex={selectedFederalApplicationTabIndex}
              onChange={({ selectedIndex }) => {
                sections.confirmLeave(() =>
                  selectFederalApplicationTab(
                    FEDERAL_APPLICATION_DETAIL_TAB_SLOTS[selectedIndex] ?? 'owner',
                  ),
                )
              }}
            >
              <TabList
                aria-label="Federal application detail sections"
                contained
                className="application-tabs__list application-detail-tab-list"
              >
                <Tab renderIcon={Enterprise}>Applicant</Tab>
                <Tab renderIcon={Result}>Application</Tab>
                <Tab renderIcon={Box}>Package and scale</Tab>
                {canViewFederalRemarks && <Tab renderIcon={Chat}>Remarks</Tab>}
              </TabList>
              <TabPanels>
                <TabPanel className="application-detail-tab-panel">
                  <Grid fullWidth className="application-detail-tab-grid">
                    <Column sm={4} md={8} lg={16}>
                      <Tile className="application-detail-section application-detail-clients">
                        <div className="detail-section-card__header">
                          <DetailCardTitle icon={Enterprise}>Applicant details</DetailCardTitle>
                        </div>
                        <section aria-label={ownerSectionTitle}>
                          <h3 className="detail-section-subtitle">{ownerSectionTitle}</h3>
                          <FederalClientFields
                            clientLabel="Client"
                            locationLabel="Client location"
                            contactName={detail.ownerContactName}
                            companyName={detail.ownerCompanyName}
                            clientNumber={detail.ownerClientNumber}
                            clientLocationCode={detail.ownerClientLocationCode}
                            context={detail.ownerClientContext}
                          />
                        </section>
                        {hasAgent && (
                          <>
                            <hr className="application-applicant-divider" />
                            <section aria-label="Agent information">
                              <h3 className="detail-section-subtitle">Agent information</h3>
                              <FederalClientFields
                                clientLabel="Agent client"
                                locationLabel="Agent location"
                                contactName={detail.agentContactName}
                                companyName={detail.agentCompanyName}
                                clientNumber={detail.agentClientNumber}
                                clientLocationCode={detail.agentClientLocationCode}
                                context={detail.agentClientContext}
                              />
                            </section>
                          </>
                        )}
                      </Tile>
                    </Column>
                  </Grid>
                </TabPanel>

                <TabPanel className="application-detail-tab-panel">
                  <Grid fullWidth className="application-detail-tab-grid">
                    <Column sm={4} md={8} lg={16}>
                      <Tile className="application-detail-section application-detail-summary">
                        <div className="detail-section-card__header">
                          <DetailCardTitle icon={Result}>Application details</DetailCardTitle>
                          {canMutateFederalApplication &&
                            statusTransitions.length > 0 &&
                            !isEditingFederalStatus && (
                              <HStack gap={4}>
                                {statusTransitions.map((transition) => (
                                  <Button
                                    key={transition.code}
                                    ref={sections.editButtonRef(statusSectionFor(transition))}
                                    kind="tertiary"
                                    size="md"
                                    onClick={() =>
                                      sections.startEditing(statusSectionFor(transition), () => {
                                        setStatusRemark('')
                                        resetStatusFieldErrors()
                                        setActionResult(withoutActionError)
                                      })
                                    }
                                  >
                                    {transition.actionLabel}
                                  </Button>
                                ))}
                              </HStack>
                            )}
                        </div>
                        <RecordFieldGrid>
                          <RecordFieldRow>
                            <RecordField label="Region" span="wide" value={detail.region} />
                            <RecordField label="Product type" value={detail.productType} />
                          </RecordFieldRow>
                          <RecordFieldRow>
                            <RecordField label="Application date" value={detail.applicationDate} />
                            <RecordField label="Received date" value={detail.receivedDate} />
                            <RecordField label="List date" value={detail.listingDate} />
                          </RecordFieldRow>
                          <RecordFieldRow>
                            <RecordField
                              label="Federal application number"
                              value={detail.federalApplicationNumber}
                            />
                            <RecordField
                              label="Status"
                              value={
                                <StatusTag
                                  status={detail.statusDescription ?? detail.statusCode ?? ''}
                                  fallbackLabel="Not provided"
                                />
                              }
                            />
                            <RecordField
                              label="Author"
                              value={displayAuditIdentity(detail.author)}
                            />
                          </RecordFieldRow>
                        </RecordFieldGrid>
                      </Tile>
                      {canMutateFederalApplication && editingStatusTransition && (
                        <Tile ref={sections.sectionRef(statusSectionFor(editingStatusTransition))}>
                          <DetailCardTitle icon={Result}>Update federal status</DetailCardTitle>
                          <RequiredFieldsLegend />
                          <RecordFieldGrid editing ref={statusFormRef}>
                            <RecordFieldRow>
                              <RecordField label="Status" value={editingStatusTransition.label} />
                            </RecordFieldRow>
                            <RecordFieldRow>
                              <RecordFieldCell span="full">
                                <TextArea
                                  id="federalApplicationStatusRemark"
                                  labelText={requiredLabel('Remark')}
                                  aria-required="true"
                                  enableCounter
                                  maxCount={250}
                                  value={statusRemark}
                                  {...statusInvalidProps('statusRemark')}
                                  onChange={(event) => {
                                    setStatusRemark(event.target.value)
                                    clearStatusFieldError('statusRemark')
                                  }}
                                />
                              </RecordFieldCell>
                            </RecordFieldRow>
                          </RecordFieldGrid>
                          <div className="legacy-search-actions">
                            <Button
                              kind="ghost"
                              size="md"
                              disabled={isSavingStatus}
                              onClick={sections.cancelEditing}
                            >
                              Cancel
                            </Button>
                            <Button
                              kind="primary"
                              size="md"
                              disabled={isSavingStatus}
                              renderIcon={isSavingStatus ? PendingIcon : undefined}
                              onClick={() => void onSaveStatus()}
                            >
                              {isSavingStatus ? 'Saving…' : 'Update status'}
                            </Button>
                          </div>
                        </Tile>
                      )}
                    </Column>
                  </Grid>
                </TabPanel>

                <TabPanel className="application-detail-tab-panel">
                  <Grid fullWidth className="application-detail-tab-grid">
                    <Column sm={4} md={8} lg={16}>
                      <Tile className="application-detail-section application-detail-summary">
                        <div className="detail-section-card__header">
                          <DetailCardTitle icon={Tree}>Advertising details</DetailCardTitle>
                        </div>
                        <RecordFieldGrid>
                          <RecordFieldRow>
                            <RecordField label="Location of logs" value={detail.logLocation} />
                          </RecordFieldRow>
                          <RecordFieldRow>
                            <RecordField label="Age class" value={detail.ageClass} />
                          </RecordFieldRow>
                          <RecordFieldRow>
                            <RecordField
                              label="Average log volume (m³)"
                              value={displayVolume(detail.averageLogVolume)}
                            />
                            <RecordField
                              label="Application volume (m³)"
                              value={displayVolume(detail.applicationVolume)}
                            />
                          </RecordFieldRow>
                          <RecordFieldRow>
                            <RecordField label="Species and end use sort" value={detail.endUse} />
                          </RecordFieldRow>
                          <RecordFieldRow>
                            <RecordField
                              label="Total pieces"
                              value={
                                packagesErrorMessage
                                  ? 'Not available'
                                  : applicationTotalPieces.toLocaleString()
                              }
                            />
                          </RecordFieldRow>
                        </RecordFieldGrid>
                      </Tile>
                    </Column>
                    <Column sm={4} md={8} lg={16}>
                      <FederalApplicationPackages
                        key={applicationNumber}
                        packages={packageRows}
                        errorMessage={packagesErrorMessage}
                      />
                    </Column>
                  </Grid>
                </TabPanel>

                {canViewFederalRemarks && (
                  <TabPanel
                    className={`application-detail-tab-panel${
                      federalRemarksEmpty ? ' application-detail-tab-panel--empty' : ''
                    }`}
                  >
                    <Grid fullWidth className="application-detail-tab-grid">
                      <Column sm={4} md={8} lg={16}>
                        {federalRemarksEmpty ? (
                          <EmptyState
                            title="No remarks found"
                            description="No remarks have been added to this federal application."
                            action={addFederalRemarkButton}
                            headingLevel={2}
                            variant="tab"
                          />
                        ) : (
                          <Tile
                            ref={
                              editingRemarkSection
                                ? sections.sectionRef(editingRemarkSection)
                                : undefined
                            }
                            className="application-detail-section application-detail-remarks"
                          >
                            <div className="detail-section-card__header">
                              <DetailCardTitle icon={Chat}>Remarks</DetailCardTitle>
                              {addFederalRemarkButton}
                            </div>
                            {canManageFederalRemarks && isEditingFederalRemarks && (
                              <div ref={remarkFormRef} className="legacy-search-actions">
                                <RemarkTextArea
                                  id="federalApplicationRemark"
                                  labelText={requiredLabel(
                                    editingRemarkId
                                      ? `Edit remark ${editingRemarkId}`
                                      : 'New remark',
                                  )}
                                  aria-required="true"
                                  value={remarkDraft}
                                  invalid={!!remarkValidationMessage}
                                  invalidText={fieldErrorText(remarkValidationMessage)}
                                  onChange={(event) => {
                                    setRemarkDraft(event.target.value)
                                    if (remarkValidationMessage) {
                                      setRemarkValidationMessage('')
                                    }
                                  }}
                                />
                                <Button
                                  kind="ghost"
                                  size="md"
                                  disabled={isSavingRemark}
                                  onClick={sections.cancelEditing}
                                >
                                  Cancel
                                </Button>
                                <Button
                                  kind="primary"
                                  size="md"
                                  disabled={isSavingRemark}
                                  renderIcon={isSavingRemark ? PendingIcon : undefined}
                                  onClick={() => void onSaveRemark()}
                                >
                                  {isSavingRemark
                                    ? 'Saving…'
                                    : editingRemarkId
                                      ? 'Update remark'
                                      : 'Save remark'}
                                </Button>
                              </div>
                            )}
                            {remarksErrorMessage ? (
                              <EmptyState
                                title="Remarks unavailable"
                                description={remarksErrorMessage}
                                headingLevel={3}
                                role="alert"
                              />
                            ) : remarkRows.length > 0 ? (
                              <TableFrame ariaLabel="Federal application remarks">
                                <Table size="md" useZebraStyles className="federal-remarks-table">
                                  <TableHead>
                                    <TableRow>
                                      <TableHeader>Date and time</TableHeader>
                                      <TableHeader>User</TableHeader>
                                      <TableHeader>Remark</TableHeader>
                                      {canManageFederalRemarks && (
                                        <TableHeader>Actions</TableHeader>
                                      )}
                                    </TableRow>
                                  </TableHead>
                                  <TableBody>
                                    {remarkRows.map((item) => (
                                      <TableRow key={item.remarkId}>
                                        <TableCell>
                                          {formatBusinessDateTimeLabel(item.date)}
                                        </TableCell>
                                        <TableCell>{displayValue(item.user)}</TableCell>
                                        <TableCell>{item.remark}</TableCell>
                                        {canManageFederalRemarks && (
                                          <TableCell>
                                            <Button
                                              ref={sections.editButtonRef(
                                                `remark-${item.remarkId}`,
                                              )}
                                              kind="ghost"
                                              size="md"
                                              aria-label={`Edit remark ${item.remarkId}`}
                                              onClick={() =>
                                                sections.startEditing(
                                                  `remark-${item.remarkId}`,
                                                  () => {
                                                    setEditingRemarkId(item.remarkId)
                                                    setRemarkDraft(item.remark)
                                                    setRemarkValidationMessage('')
                                                  },
                                                )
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
                            ) : (
                              <EmptyState
                                title="No remarks found"
                                description="No remarks have been added to this federal application."
                                headingLevel={3}
                              />
                            )}
                          </Tile>
                        )}
                      </Column>
                    </Grid>
                  </TabPanel>
                )}
              </TabPanels>
            </Tabs>
          </Column>
        </>
      )}
      <UnsavedChangesGuard
        isDirty={isFederalApplicationDirty}
        isBusy={isFederalApplicationBusy}
        onDiscard={onDiscardFederalApplicationChanges}
        subject="this federal application"
      />
      {sections.discardModal}
    </Grid>
  )
}

export default FederalApplicationDetailsPage
