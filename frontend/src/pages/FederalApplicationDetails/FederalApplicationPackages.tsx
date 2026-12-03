import { useState } from 'react'
import {
  Dropdown,
  InlineNotification,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@carbon/react'
import { Box } from '@carbon/icons-react'
import { Cardboard } from '@carbon/pictograms-react'
import EmptyState from '@/components/EmptyState'
import TableFrame from '@/components/TableFrame'
import { displayScaleType } from '@/pages/shared/application-form-utils'
import { parseNonNegativeDecimalFieldValue } from '@/pages/shared/create-form-utils'
import { RecordField, RecordFieldGrid, RecordFieldRow } from '@/pages/shared/RecordFieldGrid'
import type {
  ApplicationPackageDetails,
  ApplicationPackageScaleRow,
} from '@/service/provincial-application-items-service'
import { formatPackageNumberLabel } from '@/utils/text'
import { formatVolume } from '@/utils/volume'
import '@/pages/ProvincialApplicationDetails/ApplicationItemsPanel.scss'

export type FederalApplicationPackage = {
  packageNumber: string
  details: ApplicationPackageDetails
  scales: ApplicationPackageScaleRow[]
}

type FederalApplicationPackagesProps = {
  packages: FederalApplicationPackage[]
  errorMessage: string
}

const scaleVolumeTotal = (scales: ApplicationPackageScaleRow[]): number =>
  scales.reduce((total, row) => total + (parseNonNegativeDecimalFieldValue(row.volume) ?? 0), 0)

/** The application's packages, read-only: each package's fields and Summary of scale. */
function FederalApplicationPackages({ packages, errorMessage }: FederalApplicationPackagesProps) {
  const [selectedPackageNumber, setSelectedPackageNumber] = useState('')
  const selectedPackage =
    packages.find((item) => item.packageNumber === selectedPackageNumber) ?? packages[0]

  return (
    <div id="application-items" className="application-detail-section application-items-panel">
      <div className="application-items-grid">
        {errorMessage ? (
          <InlineNotification
            className="detail-context-notification"
            kind="error"
            title="Package details unavailable"
            subtitle={errorMessage}
            lowContrast
            hideCloseButton
          />
        ) : !selectedPackage ? (
          <section className="application-items-card application-items-section application-items-empty-package">
            <div className="application-items-section-header">
              <h3 className="application-items-section-title--icon">
                <Box size={20} aria-hidden="true" />
                <span>Package details</span>
              </h3>
            </div>
            <EmptyState
              title="No packages for this application"
              description="No package has been created for this application."
              icon={<Cardboard width={48} height={48} />}
              headingLevel={4}
            />
          </section>
        ) : (
          <>
            {/* INTENTIONAL_LEGACY_DIVERGENCE(APPLICATION_PACKAGE_SELECTION) */}
            {packages.length > 1 && (
              <div className="application-items-package-toolbar">
                <div className="application-items-package-select">
                  <Dropdown<string | null>
                    id="federalApplicationPackageSelect"
                    titleText="Selected package"
                    label="Select package"
                    items={packages.map((item) => item.packageNumber)}
                    itemToString={(packageNumber) =>
                      packageNumber ? formatPackageNumberLabel(packageNumber) : ''
                    }
                    selectedItem={selectedPackage.packageNumber}
                    onChange={({ selectedItem }) => {
                      if (selectedItem) setSelectedPackageNumber(selectedItem)
                    }}
                  />
                </div>
              </div>
            )}
            <section
              className="application-items-card application-items-section application-items-section--package-details"
              aria-labelledby="federal-application-package-title"
            >
              <div className="application-items-section-header">
                <h3
                  id="federal-application-package-title"
                  className="application-items-section-title--icon"
                >
                  <Box size={20} aria-hidden="true" />
                  <span>Package {selectedPackage.packageNumber}</span>
                </h3>
              </div>
              <RecordFieldGrid>
                <RecordFieldRow>
                  <RecordField
                    label="Volume (m³)"
                    value={formatVolume(selectedPackage.details.volume)}
                  />
                  <RecordField label="Average length (m)" value={selectedPackage.details.length} />
                  <RecordField
                    label="Average top diameter (rads)"
                    value={selectedPackage.details.diameter}
                  />
                </RecordFieldRow>
                <RecordFieldRow>
                  <RecordField
                    label="Comments"
                    span="full"
                    value={selectedPackage.details.comments}
                  />
                </RecordFieldRow>
              </RecordFieldGrid>
              <section
                className="application-items-scale-summary"
                aria-labelledby="federal-application-scales-title"
              >
                <div className="application-items-scale-summary__header">
                  <h4 id="federal-application-scales-title" className="detail-section-subtitle">
                    Summary of scale
                  </h4>
                </div>
                <RecordFieldGrid>
                  <RecordFieldRow>
                    <RecordField
                      label="Total pieces"
                      value={selectedPackage.scales
                        .reduce((total, row) => total + row.pieces, 0)
                        .toLocaleString()}
                    />
                    <RecordField
                      label="Total scale volume (m³)"
                      value={formatVolume(scaleVolumeTotal(selectedPackage.scales))}
                    />
                  </RecordFieldRow>
                </RecordFieldGrid>
                {selectedPackage.scales.length === 0 ? (
                  <p className="application-items-scale-summary__empty">No scales yet.</p>
                ) : (
                  <TableFrame
                    ariaLabel={`Summary of scale for package ${selectedPackage.packageNumber}`}
                    className="application-items-table-scroll application-items-table-scroll--scales"
                  >
                    <Table size="md" useZebraStyles>
                      <TableHead>
                        <TableRow>
                          <TableHeader>Timber mark</TableHeader>
                          <TableHeader>Scale type</TableHeader>
                          <TableHeader>Pieces</TableHeader>
                          <TableHeader>Species</TableHeader>
                          <TableHeader>Grade</TableHeader>
                          <TableHeader>Volume (m³)</TableHeader>
                        </TableRow>
                      </TableHead>
                      <TableBody>
                        {selectedPackage.scales.map((row) => (
                          <TableRow key={row.id}>
                            <TableCell>{row.timberMark}</TableCell>
                            <TableCell>{displayScaleType(row.cascadeSplitCode)}</TableCell>
                            <TableCell>{row.pieces.toLocaleString()}</TableCell>
                            <TableCell>{row.species}</TableCell>
                            <TableCell>{row.grade}</TableCell>
                            <TableCell>{formatVolume(row.volume)}</TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  </TableFrame>
                )}
              </section>
            </section>
          </>
        )}
      </div>
    </div>
  )
}

export default FederalApplicationPackages
