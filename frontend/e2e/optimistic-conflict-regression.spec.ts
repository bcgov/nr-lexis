import { expect, test, type Page } from '@playwright/test'
import { gotoSyntheticRoute, installSyntheticOidcSession } from './utils'

// Real Carbon dialogs and API interception exercise browser stacking/focus and refresh recovery.
// These synthetic responses do not verify Oracle concurrency or deployed TEST persistence.
type ConflictSaveDetails = {
  /** When the page opened the record, as the server's clock reports it. */
  openedAt: string
  /** The user and server time of the newest save the conflict reports. */
  updatedBy: string
  savedAt: string
}

const installConflictFixture = async (
  page: Page,
  code: string,
  saveDetails?: ConflictSaveDetails,
) => {
  await installSyntheticOidcSession(page, { username: 'CONFLICT.TESTER', orgUnitNo: '1903' })
  let writes = 0
  let reads = 0
  let recordVersionReads = 0
  const statusVersions: Array<string | undefined> = []
  const application = {
    applicationNumber: 321,
    applicationStatusCode: 'APP',
    statusDescription: 'Approved',
    ownerClientNumber: null,
    agentClientNumber: null,
    orgUnitNumber: 1903,
    orgUnitName: 'Coast',
    productTypeCode: 'H',
    applicationDate: '2026-09-09',
    receivedDate: '2026-09-09',
    listingDate: '2999-12-31',
    termDays: 30,
    applicationVolume: 0,
    averageLogVolume: 0,
    canCreateOffers: false,
    industryUser: false,
    readOnly: false,
    canEditApplicationDetails: true,
    locked: false,
    packages: [],
    remarks: [] as Array<{
      remarkId: number
      title: string
      remark: string
      user: string
      date: string
    }>,
    offers: [],
  }

  await page.route('**/api/**', async (route) => {
    const request = route.request()
    const path = new URL(request.url()).pathname
    const isStatusUpdate =
      request.method() === 'POST' && path === '/api/lexis/application-reviews/321/status'
    if (
      (request.method() === 'POST' && path === '/api/lexis/rpc/application-details/remark') ||
      (request.method() === 'DELETE' && path === '/api/lexis/rpc/application-details/document') ||
      isStatusUpdate
    ) {
      writes += 1
      if (isStatusUpdate) statusVersions.push(request.headers()['x-lexis-record-version'])
      await route.fulfill({
        status: code === 'STALE_RECORD' ? 409 : 428,
        contentType: 'application/problem+json',
        body: JSON.stringify({
          code,
          detail: 'Refresh application 321 before saving.',
          ...(saveDetails && { updatedBy: saveDetails.updatedBy, savedAt: saveDetails.savedAt }),
        }),
      })
      return
    }

    let body: unknown = []
    switch (path) {
      case '/api/lexis/session/capabilities':
        body = {
          authenticated: true,
          principal: 'CONFLICT.TESTER',
          roles: ['ADMIN'],
          welcomeTarget: '/provincial/application',
          orgUnitNo: '1903',
          grantedActions: [
            '/applicationSearch',
            '/applicationDetails',
            '/applicationRemarks',
            'createApplication',
          ],
        }
        break
      case '/api/lexis/session/preferences':
        body = { defaultRegion: '1903' }
        break
      case '/api/lexis/applications/321':
        reads += 1
        body = application
        break
      case '/api/lexis/rpc/application-details/application-summary':
        body = { ...application, applicationNumber: '321', jurisdictionCode: 'P' }
        break
      case '/api/lexis/rpc/application-details/document-details':
        body = [{ id: '625', name: 'synthetic-conflict.txt', uploadDate: '2026-09-09' }]
        break
      case '/api/lexis/record-versions/application':
        recordVersionReads += 1
        break
      case '/api/lexis/application-reviews/search/options':
        body = {
          productTypes: [],
          regions: [],
          reviewStatuses: [
            { code: 'REJ', name: 'Rejected' },
            { code: 'WDN', name: 'Withdrawn' },
          ],
        }
        break
      case '/api/lexis/applications/search/options':
        body = {
          exemptionTypes: [],
          exemptionReasons: [],
          applicationStatuses: [],
          productTypes: [],
          growthTypes: [],
          regions: [],
          currentSchedules: [],
        }
        break
    }
    await route.fulfill({
      status: 200,
      headers: {
        'X-Lexis-Record-Version': writes ? 'v2' : 'v1',
        ...(saveDetails && { Date: new Date(saveDetails.openedAt).toUTCString() }),
      },
      contentType: 'application/json',
      body: JSON.stringify(body),
    })
  })
  return {
    writes: () => writes,
    reads: () => reads,
    recordVersionReads: () => recordVersionReads,
    statusVersions,
    application,
  }
}

// Refresh reloads the deployed frontend; recover a reload TEST is slow to serve like a navigation.
const expectRefreshToReloadApplication = async (
  page: Page,
  applicationReads: () => number,
  startRefresh: () => Promise<void>,
) => {
  const readsBeforeRefresh = applicationReads()
  const applicationUrl = page.url()
  const reload = page.waitForRequest(
    (request) => request.isNavigationRequest() && request.frame() === page.mainFrame(),
    { timeout: 5_000 },
  )
  await startRefresh()
  expect((await reload).url()).toBe(applicationUrl)
  try {
    await expect.poll(applicationReads, { timeout: 15_000 }).toBeGreaterThan(readsBeforeRefresh)
  } catch {
    await gotoSyntheticRoute(page, applicationUrl, {
      ready: page.getByRole('heading', { level: 1, name: 'Application 321', exact: true }),
    })
    // The fallback must not hide a page that never reads the record.
    await expect.poll(applicationReads).toBeGreaterThan(readsBeforeRefresh)
  }
}

for (const mode of ['add', 'edit'] as const) {
  for (const closeAction of ['cancel', 'escape', 'save'] as const) {
    test(`remark ${mode} restores launcher focus after ${closeAction}`, async ({ page }) => {
      const fixture = await installConflictFixture(page, 'STALE_RECORD')
      if (mode === 'edit') {
        fixture.application.remarks = [
          {
            remarkId: 88,
            title: 'Existing remark',
            remark: 'Existing remark',
            user: 'FOCUS.TESTER',
            date: '2026-09-10',
          },
        ]
      }
      let saved = 0
      let releaseRefresh!: () => void
      const refreshGate = new Promise<void>((resolve) => {
        releaseRefresh = resolve
      })
      let reportRefreshStarted!: () => void
      const refreshStarted = new Promise<void>((resolve) => {
        reportRefreshStarted = resolve
      })
      await page.route(
        '**/api/lexis/rpc/application-details/application-summary?*',
        async (route) => {
          if (saved > 0) {
            // Hold the secondary lookup after the primary application refresh has settled.
            reportRefreshStarted()
            await refreshGate
          }
          await route.fulfill({
            status: 200,
            contentType: 'application/json',
            body: JSON.stringify({
              ...fixture.application,
              applicationNumber: '321',
              jurisdictionCode: 'P',
            }),
          })
        },
      )
      await page.route('**/api/lexis/rpc/application-details/remark', async (route) => {
        saved += 1
        const body = Object.fromEntries(new URLSearchParams(route.request().postData() ?? ''))
        const remark = {
          remarkId: 88,
          title: body.remarkBody,
          remark: body.remarkBody,
          user: 'FOCUS.TESTER',
          date: '2026-09-10',
        }
        fixture.application.remarks = [remark]
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({ status: 'ok', ...remark }),
        })
      })
      await gotoSyntheticRoute(page, '/provincial/application/321', {
        ready: page.getByRole('heading', { level: 1, name: 'Application 321', exact: true }),
      })
      await page.getByRole('tab', { name: 'Remarks', exact: true }).click()
      const launcher =
        mode === 'add'
          ? page.getByRole('button', { name: 'Add remark', exact: true })
          : page
              .getByRole('region', { name: 'Application remarks' })
              .getByRole('button', { name: /^Edit remark / })
      await launcher.focus()
      await page.keyboard.press('Enter')
      const panel = page.getByRole('complementary', {
        name: mode === 'add' ? 'Add remark' : 'Edit remark',
        includeHidden: true,
      })
      const field = panel.getByRole('textbox', { includeHidden: true })
      await expect(field).toBeFocused()
      await field.fill('Updated synthetic remark')
      const activateAction = async () => {
        if (closeAction === 'escape') await page.keyboard.press('Escape')
        else {
          const action = panel.getByRole('button', {
            name:
              closeAction === 'cancel'
                ? 'Cancel'
                : mode === 'add'
                  ? 'Save remark'
                  : 'Update remark',
            exact: true,
          })
          for (
            let i = 0;
            i < 5 && !(await action.evaluate((el) => el === document.activeElement));
            i++
          ) {
            await page.keyboard.press('Tab')
          }
          await expect(action).toBeFocused()
          await page.keyboard.press('Enter')
        }
      }
      await activateAction()
      if (closeAction !== 'save') {
        const confirmation = page.getByRole('dialog', { name: 'Discard changes?', exact: true })
        await expect(confirmation).toBeVisible()
        await expect(confirmation).toHaveAccessibleDescription('Your changes will be lost.')
        const keepEditing = confirmation.getByRole('button', { name: 'Keep editing', exact: true })
        await expect(keepEditing).toBeFocused()
        await expect(field).toHaveValue('Updated synthetic remark')
        expect(saved).toBe(0)
        await page.keyboard.press('Enter')
        await expect(confirmation).not.toBeVisible()
        // Keep editing returns focus to where the user was: Cancel, or the field for Escape.
        await expect(
          closeAction === 'cancel'
            ? panel.getByRole('button', { name: 'Cancel', exact: true })
            : field,
        ).toBeFocused()
        await expect(field).toHaveValue('Updated synthetic remark')

        await activateAction()
        await expect(keepEditing).toBeFocused()
        await page.keyboard.press('Tab')
        await expect(
          confirmation.getByRole('button', { name: 'Discard changes', exact: true }),
        ).toBeFocused()
        await page.keyboard.press('Enter')
      }
      if (closeAction === 'save') {
        await refreshStarted
        try {
          await expect(panel).toBeVisible()
          await expect(field).toHaveAccessibleName(/Remark/)
          await expect(field).toHaveValue('Updated synthetic remark')
          await expect(field).toBeDisabled()
          await expect(
            panel.getByRole('button', { name: 'Saving remark', exact: true }),
          ).toBeDisabled()
        } finally {
          releaseRefresh()
        }
      }
      await expect(panel).not.toBeVisible()
      await expect(launcher).toBeFocused()
      expect(saved).toBe(closeAction === 'save' ? 1 : 0)
      if (closeAction === 'save') {
        await expect(
          page.getByRole('cell', { name: 'Updated synthetic remark', exact: true }),
        ).toBeVisible()
      }
    })
  }
}

test('conflict recovery also releases a pending document deletion without retrying it', async ({
  page,
}) => {
  const fixture = await installConflictFixture(page, 'STALE_RECORD')
  await gotoSyntheticRoute(page, '/provincial/application/321', {
    ready: page.getByRole('heading', { level: 1, name: 'Application 321', exact: true }),
  })
  await page.getByRole('tab', { name: 'Documents', exact: true }).click()
  await page.getByRole('button', { name: 'Delete synthetic-conflict.txt', exact: true }).click()
  const deletion = page.getByRole('dialog', {
    name: 'Are you sure you want to delete this document?',
    exact: true,
    includeHidden: true,
  })
  await deletion.getByRole('button', { name: 'Delete', exact: true }).click()

  const conflict = page.getByRole('dialog', { name: 'This application was updated' })
  const refresh = conflict.getByRole('button', { name: 'Refresh', exact: true })
  await expect(refresh).toBeFocused()
  await expect(conflict).toContainText(
    'after you opened this application. Your changes were not saved.',
  )
  await expect(deletion.locator('button').filter({ hasText: 'Deleting' })).toBeDisabled()
  await expect(page.locator('.app-shell')).toHaveJSProperty('inert', true)
  await expectRefreshToReloadApplication(page, fixture.reads, () =>
    refresh.click({ noWaitAfter: true }),
  )

  await expect(conflict).not.toBeVisible()
  await expect(deletion).not.toBeVisible()
  await expect(page.locator('.app-shell')).toHaveJSProperty('inert', false)
  expect(fixture.writes()).toBe(1)
  await page.getByRole('tab', { name: 'Documents', exact: true }).click()
  await expect(
    page.getByRole('cell', { name: 'synthetic-conflict.txt', exact: true }),
  ).toBeVisible()
  await expect(
    page.getByRole('button', { name: 'Delete synthetic-conflict.txt', exact: true }),
  ).toBeEnabled()
})

for (const { code, heading, recovery } of [
  { code: 'STALE_RECORD', heading: 'This application was updated', recovery: 'click' },
  { code: 'STALE_RECORD', heading: 'This application was updated', recovery: 'keyboard' },
  {
    code: 'RECORD_VERSION_REQUIRED',
    heading: 'Refresh required before saving',
    recovery: 'escape',
  },
]) {
  test(`conflict recovery stays above a saving remark: ${code}, ${recovery}`, async ({ page }) => {
    const fixture = await installConflictFixture(page, code)
    await gotoSyntheticRoute(page, '/provincial/application/321', {
      ready: page.getByRole('heading', { level: 1, name: 'Application 321', exact: true }),
    })
    await expect(page.getByRole('heading', { level: 1, name: 'Application 321' })).toBeVisible()
    await page.getByRole('tab', { name: 'Remarks', exact: true }).click()
    await page.getByRole('button', { name: 'Add remark', exact: true }).click()
    const form = page.getByRole('complementary', { name: 'Add remark', includeHidden: true })
    await form.getByRole('textbox', { name: /Remark/ }).fill('Unsaved synthetic remark')
    await form.getByRole('button', { name: 'Save remark', exact: true }).click()

    const conflict = page.getByRole('dialog', { name: heading })
    const refresh = conflict.getByRole('button', { name: 'Refresh', exact: true })
    await expect(conflict).toBeVisible()
    if (code === 'STALE_RECORD') {
      await expect(conflict).toContainText('Your remark was not saved.')
    }
    await expect(page.locator('.app-shell')).toHaveJSProperty('inert', true)
    await expect(refresh).toBeFocused()
    await expect(form.locator('button').filter({ hasText: 'Saving' })).toBeDisabled()
    await expect(refresh).toBeInViewport()
    expect(
      await refresh.evaluate((button) => {
        const box = button.getBoundingClientRect()
        return button.contains(
          document.elementFromPoint(box.x + box.width / 2, box.y + box.height / 2),
        )
      }),
    ).toBe(true)

    // A lower dialog's close button must not steal focus back from recovery.
    await form
      .getByRole('button', { name: 'Close', exact: true, includeHidden: true })
      .evaluate((button: HTMLElement) => button.focus())
    await expect(refresh).toBeFocused()
    await page.keyboard.press('Shift+Tab')
    await expect(conflict.getByRole('button', { name: 'Close', exact: true })).toBeFocused()
    await page.keyboard.press('Tab')
    await expect(refresh).toBeFocused()

    await expectRefreshToReloadApplication(page, fixture.reads, () =>
      recovery === 'click'
        ? refresh.click({ noWaitAfter: true })
        : page.keyboard.press(recovery === 'escape' ? 'Escape' : 'Enter'),
    )

    await expect(page.getByRole('heading', { level: 1, name: 'Application 321' })).toBeVisible()
    await expect(conflict).not.toBeVisible()
    await expect(form).not.toBeVisible()
    await expect(page.locator('.app-shell')).toHaveJSProperty('inert', false)
    expect(fixture.writes()).toBe(1)
    await page.getByRole('tab', { name: 'Remarks', exact: true }).click()
    await expect(page.getByRole('button', { name: 'Add remark', exact: true })).toBeEnabled()
    await expect(page.getByText('Unsaved synthetic remark', { exact: true })).toHaveCount(0)
  })
}

for (const { description, savedAt, namesUser } of [
  {
    description: 'leaves out a save from before the application was opened',
    savedAt: '2026-09-10T17:00:00Z',
    namesUser: false,
  },
  {
    description: 'names who saved after the application was opened',
    savedAt: '2026-09-10T19:00:00Z',
    namesUser: true,
  },
]) {
  test(`conflict message ${description}`, async ({ page }) => {
    await installConflictFixture(page, 'STALE_RECORD', {
      openedAt: '2026-09-10T18:00:00Z',
      updatedBy: 'SYNTHETIC.EDITOR',
      savedAt,
    })
    await gotoSyntheticRoute(page, '/provincial/application/321', {
      ready: page.getByRole('heading', { level: 1, name: 'Application 321', exact: true }),
    })
    await page.getByRole('tab', { name: 'Remarks', exact: true }).click()
    await page.getByRole('button', { name: 'Add remark', exact: true }).click()
    const form = page.getByRole('complementary', { name: 'Add remark', includeHidden: true })
    await form.getByRole('textbox', { name: /Remark/ }).fill('Unsaved synthetic remark')
    await form.getByRole('button', { name: 'Save remark', exact: true }).click()

    const conflict = page.getByRole('dialog', { name: 'This application was updated' })
    await expect(conflict).toBeVisible()
    if (namesUser) {
      await expect(conflict).toContainText('SYNTHETIC.EDITOR saved changes on ')
      await expect(conflict).toContainText(
        'after you opened this application. Your remark was not saved.',
      )
    } else {
      await expect(conflict).toContainText(
        'Changes were saved after you opened this application. Your remark was not saved.',
      )
      await expect(conflict).not.toContainText('SYNTHETIC.EDITOR')
    }
  })
}

test('explains a remark that is too long once saved without sending it', async ({ page }) => {
  const fixture = await installConflictFixture(page, 'STALE_RECORD')
  await gotoSyntheticRoute(page, '/provincial/application/321', {
    ready: page.getByRole('heading', { level: 1, name: 'Application 321', exact: true }),
  })
  await page.getByRole('tab', { name: 'Remarks', exact: true }).click()
  await page.getByRole('button', { name: 'Add remark', exact: true }).click()
  const form = page.getByRole('complementary', { name: 'Add remark', includeHidden: true })
  const field = form.getByRole('textbox', { name: /Remark/ })

  // 100 typed characters become 300 once each & is saved as five.
  await field.fill('A&'.repeat(50))
  await form.getByRole('button', { name: 'Save remark', exact: true }).click()

  await expect(
    form.getByText(
      'Remark must not exceed 250 characters once saved. Each & counts as 5 characters, and each < or > as 4.',
      { exact: true },
    ),
  ).toBeVisible()
  await expect(field).toBeFocused()
  await expect(form).toBeVisible()
  expect(fixture.writes()).toBe(0)
})

test('opens the disapproval dialog from Update status and checks the version the page loaded', async ({
  page,
}) => {
  const fixture = await installConflictFixture(page, 'STALE_RECORD')
  await gotoSyntheticRoute(page, '/provincial/application/321', {
    ready: page.getByRole('heading', { level: 1, name: 'Application 321', exact: true }),
  })
  await page.getByRole('tab', { name: 'Review', exact: true }).click()
  const review = page.getByRole('region', { name: 'Application review', exact: true })
  const updateStatus = review.getByRole('button', { name: 'Update status', exact: true })
  await updateStatus.click()
  await page.locator('label[for="applicationDetailReviewStatus-REJ"]').click()
  await review.getByLabel('Remarks', { exact: true }).fill('Synthetic rejection remark')
  await updateStatus.click()

  // Rejecting continues in the dialog, which carries the chosen status and remark.
  const dialog = page.getByRole('dialog', { name: 'Disapprove application 321', exact: true })
  const sendEmail = dialog.getByRole('checkbox', { name: 'Send disapproval email', exact: true })
  await expect(
    dialog.getByRole('combobox', { name: 'Application status', exact: true }),
  ).toHaveValue('Rejected')
  await expect(dialog.getByLabel('Remark', { exact: true })).toHaveValue(
    'Synthetic rejection remark',
  )
  await expect(sendEmail).toBeChecked()

  await dialog.getByRole('button', { name: 'Cancel', exact: true }).click()
  await expect(dialog).toHaveCount(0)
  await expect(review.getByRole('radio', { name: 'Rejected', exact: true })).toBeChecked()
  await expect(review.getByLabel('Remarks', { exact: true })).toHaveValue(
    'Synthetic rejection remark',
  )
  expect(fixture.writes()).toBe(0)

  await updateStatus.click()
  await dialog.getByText('Send disapproval email', { exact: true }).click()
  await expect(sendEmail).not.toBeChecked()
  await dialog.getByRole('button', { name: 'Disapprove application', exact: true }).click()

  // The save carries the version the page loaded, so a record changed since ends in the conflict.
  const conflict = page.getByRole('dialog', { name: 'This application was updated' })
  await expect(conflict).toContainText('Your changes were not saved.')
  expect(fixture.statusVersions).toEqual(['v1'])
  expect(fixture.recordVersionReads()).toBe(0)
  expect(fixture.writes()).toBe(1)

  await expectRefreshToReloadApplication(page, fixture.reads, () =>
    conflict.getByRole('button', { name: 'Refresh', exact: true }).click({ noWaitAfter: true }),
  )
  await expect(conflict).not.toBeVisible()
  await expect(dialog).not.toBeVisible()
})

test('keeps application editing off until the saved summary loads', async ({ page }) => {
  const fixture = await installConflictFixture(page, 'STALE_RECORD')
  await page.route('**/api/lexis/rpc/application-details/application-summary?*', (route) =>
    route.fulfill({ status: 500, body: '' }),
  )
  await gotoSyntheticRoute(page, '/provincial/application/321', {
    ready: page.getByRole('heading', { level: 1, name: 'Application 321', exact: true }),
  })
  await expect(
    page.getByText(
      "Unable to retrieve complete application summary fields. Application details can't be edited until they load.",
      { exact: true },
    ),
  ).toBeVisible()
  await expect(page.getByText('Application data unavailable', { exact: true })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Edit applicant details' })).toHaveCount(0)
  await page.getByRole('tab', { name: 'Application', exact: true }).click()
  await expect(page.locator('#application-summary')).toBeVisible()
  await expect(page.getByRole('button', { name: 'Edit application details' })).toHaveCount(0)

  // Remarks do not depend on the summary, so they can still be added.
  await page.getByRole('tab', { name: 'Remarks', exact: true }).click()
  await expect(page.getByRole('button', { name: 'Add remark', exact: true })).toBeEnabled()
  expect(fixture.writes()).toBe(0)
})
