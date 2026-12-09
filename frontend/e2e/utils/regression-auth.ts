import { expect, type APIResponse, type Locator, type Page } from '@playwright/test'
import { E2E_BASE_URL } from './index'
import { FRONTEND_RECOVERY_TIMEOUT_MS, gotoWithRecovery } from './navigation'
import { freshTotp } from './totp'

type SessionCapabilities = {
  authenticated?: boolean
  principal?: unknown
  roles?: unknown
  grantedActions?: unknown
}

type ValidationResponse = {
  valid?: boolean
  success?: boolean
  applicationNumber?: unknown
  errors?: unknown
}

type MultipartFile = {
  name: string
  mimeType: string
  buffer: Buffer
}

type PostWithCsrfOptions = {
  data?: Record<string, unknown>
  form?: Record<string, string>
  multipart?: Record<string, string | number | boolean | MultipartFile>
  params?: Record<string, string>
  headers?: Record<string, string>
}

type GetWithAuthOptions = {
  params?: Record<string, string>
  failOnStatusCode?: boolean
  headers?: Record<string, string>
}

type RealCredentials = {
  username: string
  password: string
}

type LoginConfig = {
  buttonName: RegExp
  label: string
  testId: string
  usernameEnv: string
  passwordEnv: string
}

type AuthTokenSnapshot = {
  accessToken?: string
  cookieCandidateCount: number
  storageCandidateCount: number
}

type AccessTokenDiagnostics = {
  expiresInSeconds?: number
}

const baseOrigin = new URL(E2E_BASE_URL).origin
// Leaves room to wait out one 30-second code when a sign-in follows another closely.
const LOGIN_SESSION_TIMEOUT_MS = 90_000
// A dropped TEST connection can stall a sign-in hop; start over once from the app root.
const LOGIN_ATTEMPTS = 2
// The sign-in loop handles late pages, so a stalled one is never awaited past this.
const LOGIN_PAGE_LOAD_TIMEOUT_MS = 30_000
const LOGIN_PROMPT_CLICK_TIMEOUT_MS = 5_000
const LOGIN_BUTTON_VISIBLE_TIMEOUT_MS = 10_000
const LOGIN_BUTTON_CLICK_TIMEOUT_MS = 15_000
const LOGIN_SHELL_RENDER_ATTEMPTS = 3
const APP_ROOT_NAVIGATION_TIMEOUT_MS = 10_000
const AUTHENTICATED_GET_ATTEMPTS = 4
const AUTHENTICATED_GET_RETRY_DELAY_MS = 3_000
const ACCESS_TOKEN_REFRESH_WINDOW_SECONDS = 5
const ACCESS_TOKEN_ACTIVITY_REFRESH_TIMEOUT_MS = (ACCESS_TOKEN_REFRESH_WINDOW_SECONDS + 1) * 1_000
const ACCESS_TOKEN_RELOAD_REFRESH_TIMEOUT_MS = 30_000
const JWT_PATTERN = /^eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/
const TRANSIENT_REQUEST_ERROR =
  /\b(?:EAI_AGAIN|ECONNREFUSED|ECONNRESET|EHOSTUNREACH|ENETUNREACH|ENOTFOUND|ETIMEDOUT)\b|socket hang up|network socket disconnected|apiRequestContext\.(?:get|post): (?:Timeout \d+ms exceeded|aborted\b)/i
const CONNECTION_NOT_ESTABLISHED =
  /^apiRequestContext\.(?:post|put|delete): connect ECONNREFUSED\b/i
const LOGIN_ERROR_TEXT =
  /username or password.*incorrect|user id or password.*incorrect|user id and password.*don't match|invalid username|invalid password|authentication failed|expected verification code|code you entered is incorrect|account or password is incorrect/i
const SENSITIVE_URL_PARAM_PATTERN =
  /^(password|token|access_token|refresh_token|id_token|code|state|session_state|id_token_hint|email|user|username)$/i

const idirLoginConfig: LoginConfig = {
  buttonName: /log in with idir/i,
  label: 'IDIR',
  testId: 'landing-button__idir',
  usernameEnv: 'E2E_IDIR_USER',
  passwordEnv: 'E2E_IDIR_PASSWORD',
}

const authSessionRefreshes = new WeakMap<Page, Promise<void>>()

const hasCredentials = ({ usernameEnv, passwordEnv }: LoginConfig): boolean =>
  Boolean(process.env[usernameEnv]?.trim() && process.env[passwordEnv]?.trim())

export const isSafeCredentialedRegressionBaseUrl = (rawUrl: string): boolean => {
  try {
    const hostname = new URL(rawUrl).hostname.toLowerCase()
    return (
      hostname === 'localhost' ||
      hostname === '127.0.0.1' ||
      hostname === '[::1]' ||
      hostname === 'nr-lexis-dev.apps.gold.devops.gov.bc.ca' ||
      hostname === 'nr-lexis-test.apps.gold.devops.gov.bc.ca' ||
      /^nr-lexis-\d+\.apps\.gold\.devops\.gov\.bc\.ca$/.test(hostname)
    )
  } catch {
    return false
  }
}

export const hasIdirCredentials = (): boolean => hasCredentials(idirLoginConfig)

const credentials = ({ usernameEnv, passwordEnv }: LoginConfig): RealCredentials => {
  return {
    username: process.env[usernameEnv]?.trim() ?? '',
    password: process.env[passwordEnv] ?? '',
  }
}

const safeDecode = (value: string): string => {
  try {
    return decodeURIComponent(value)
  } catch {
    return value
  }
}

const findAccessTokenValue = (name: string, value: string): string | undefined => {
  const normalizedName = name.toLowerCase()
  const decodedValue = safeDecode(value).replace(/^"|"$/g, '')

  if (
    (normalizedName.includes('accesstoken') || normalizedName.includes('access_token')) &&
    JWT_PATTERN.test(decodedValue)
  ) {
    return decodedValue
  }

  if (!decodedValue.includes('accessToken') && !decodedValue.includes('access_token')) {
    return undefined
  }

  try {
    const parsed = JSON.parse(decodedValue) as unknown
    if (!parsed || typeof parsed !== 'object') {
      return undefined
    }

    const stack: unknown[] = [parsed]
    while (stack.length > 0) {
      const item = stack.pop()
      if (!item || typeof item !== 'object') {
        continue
      }

      for (const [key, nestedValue] of Object.entries(item)) {
        if (typeof nestedValue === 'string') {
          const token = findAccessTokenValue(key, nestedValue)
          if (token) {
            return token
          }
        } else if (nestedValue && typeof nestedValue === 'object') {
          stack.push(nestedValue)
        }
      }
    }
  } catch {
    return undefined
  }

  return undefined
}

const browserAuthSnapshot = async (page: Page): Promise<AuthTokenSnapshot> => {
  return page
    .evaluate(() => {
      const jwtPattern = /^eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/
      const decode = (value: string): string => {
        try {
          return decodeURIComponent(value)
        } catch {
          return value
        }
      }
      const findToken = (name: string, value: string): string | undefined => {
        const normalizedName = name.toLowerCase()
        const decodedValue = decode(value).replace(/^"|"$/g, '')

        if (
          (normalizedName.includes('accesstoken') || normalizedName.includes('access_token')) &&
          jwtPattern.test(decodedValue)
        ) {
          return decodedValue
        }

        if (!decodedValue.includes('accessToken') && !decodedValue.includes('access_token')) {
          return undefined
        }

        try {
          const parsed = JSON.parse(decodedValue) as unknown
          if (!parsed || typeof parsed !== 'object') {
            return undefined
          }

          const stack: unknown[] = [parsed]
          while (stack.length > 0) {
            const item = stack.pop()
            if (!item || typeof item !== 'object') {
              continue
            }

            for (const [key, nestedValue] of Object.entries(item)) {
              if (typeof nestedValue === 'string') {
                const token = findToken(key, nestedValue)
                if (token) {
                  return token
                }
              } else if (nestedValue && typeof nestedValue === 'object') {
                stack.push(nestedValue)
              }
            }
          }
        } catch {
          return undefined
        }

        return undefined
      }

      const cookieEntries = document.cookie
        .split(';')
        .map((cookie) => cookie.trim())
        .filter(Boolean)
        .map((cookie) => {
          const separatorIndex = cookie.indexOf('=')
          return separatorIndex >= 0
            ? [cookie.slice(0, separatorIndex), cookie.slice(separatorIndex + 1)]
            : [cookie, '']
        })
      const storageEntries = [
        ...Array.from({ length: sessionStorage.length }, (_, index) => {
          const key = sessionStorage.key(index) ?? ''
          return [key, sessionStorage.getItem(key) ?? '']
        }),
        ...Array.from({ length: localStorage.length }, (_, index) => {
          const key = localStorage.key(index) ?? ''
          return [key, localStorage.getItem(key) ?? '']
        }),
      ]

      let accessToken: string | undefined
      let cookieCandidateCount = 0
      let storageCandidateCount = 0

      for (const [name, value] of storageEntries) {
        if (
          name.startsWith('oidc.user:') ||
          name.toLowerCase().includes('token') ||
          value.includes('accessToken') ||
          value.includes('access_token')
        ) {
          storageCandidateCount += 1
        }
        accessToken = accessToken ?? findToken(name, value)
      }

      for (const [name, value] of cookieEntries) {
        if (name.toLowerCase().includes('token')) {
          cookieCandidateCount += 1
        }
        accessToken = accessToken ?? findToken(name, value)
      }

      return {
        accessToken,
        cookieCandidateCount,
        storageCandidateCount,
      }
    })
    .catch(() => ({
      cookieCandidateCount: 0,
      storageCandidateCount: 0,
    }))
}

const contextAuthSnapshot = async (page: Page): Promise<AuthTokenSnapshot> => {
  const cookies = await page.context().cookies()
  let accessToken: string | undefined
  let cookieCandidateCount = 0

  for (const cookie of cookies) {
    if (cookie.name.toLowerCase().includes('token')) {
      cookieCandidateCount += 1
    }
    accessToken = accessToken ?? findAccessTokenValue(cookie.name, cookie.value)
  }

  return {
    accessToken,
    cookieCandidateCount,
    storageCandidateCount: 0,
  }
}

const currentAccessToken = async (page: Page): Promise<string | undefined> => {
  const browserSnapshot = await browserAuthSnapshot(page)
  const contextSnapshot = browserSnapshot.accessToken ? null : await contextAuthSnapshot(page)
  return browserSnapshot.accessToken ?? contextSnapshot?.accessToken
}

const base64UrlDecode = (value: string): string => {
  const padded = `${value}${'='.repeat((4 - (value.length % 4)) % 4)}`
  return Buffer.from(padded.replace(/-/g, '+').replace(/_/g, '/'), 'base64').toString('utf8')
}

const accessTokenDiagnostics = (accessToken?: string): AccessTokenDiagnostics | null => {
  if (!accessToken) {
    return null
  }

  try {
    const [, payloadSegment] = accessToken.split('.')
    const payload = JSON.parse(base64UrlDecode(payloadSegment)) as Record<string, unknown>
    const exp = typeof payload.exp === 'number' ? payload.exp : undefined

    return {
      expiresInSeconds: typeof exp === 'number' ? exp - Math.floor(Date.now() / 1000) : undefined,
    }
  } catch {
    return null
  }
}

const accessTokenNeedsRefresh = (accessToken?: string): boolean => {
  const expiresInSeconds = accessTokenDiagnostics(accessToken)?.expiresInSeconds
  return (
    typeof expiresInSeconds === 'number' && expiresInSeconds <= ACCESS_TOKEN_REFRESH_WINDOW_SECONDS
  )
}

const waitForReplacementAccessToken = async (
  page: Page,
  previousAccessToken: string,
  timeoutMs: number,
): Promise<boolean> => {
  const deadline = Date.now() + timeoutMs
  while (Date.now() < deadline) {
    const accessToken = await currentAccessToken(page)
    if (
      accessToken &&
      accessToken !== previousAccessToken &&
      !accessTokenNeedsRefresh(accessToken)
    ) {
      return true
    }
    await page.waitForTimeout(100)
  }
  return false
}

const refreshExpiringRegressionAuthSession = async (page: Page): Promise<void> => {
  const accessToken = await currentAccessToken(page)
  if (!accessToken || !accessTokenNeedsRefresh(accessToken)) {
    return
  }

  await page
    .evaluate(() => window.dispatchEvent(new MouseEvent('mousemove')))
    .catch(() => undefined)
  if (
    await waitForReplacementAccessToken(page, accessToken, ACCESS_TOKEN_ACTIVITY_REFRESH_TIMEOUT_MS)
  ) {
    return
  }

  await page.reload({ waitUntil: 'domcontentloaded', timeout: APP_ROOT_NAVIGATION_TIMEOUT_MS })
  if (
    await waitForReplacementAccessToken(page, accessToken, ACCESS_TOKEN_RELOAD_REFRESH_TIMEOUT_MS)
  ) {
    return
  }

  throw new Error('Unable to refresh the expiring OIDC access token for regression API calls.')
}

// APIRequestContext bypasses the app's OIDC request path, so rotate its browser token here.
const ensureFreshRegressionAuthSession = async (page: Page): Promise<void> => {
  const activeRefresh = authSessionRefreshes.get(page)
  if (activeRefresh) {
    return activeRefresh
  }

  const refresh = refreshExpiringRegressionAuthSession(page)
  authSessionRefreshes.set(page, refresh)
  try {
    await refresh
  } finally {
    if (authSessionRefreshes.get(page) === refresh) {
      authSessionRefreshes.delete(page)
    }
  }
}

const csrfHeaders = async (page: Page): Promise<Record<string, string>> => {
  const cookies = await page.context().cookies()
  const xsrfCookie = cookies.find((cookie) => cookie.name === 'XSRF-TOKEN')
  return xsrfCookie ? { 'X-XSRF-TOKEN': decodeURIComponent(xsrfCookie.value) } : {}
}

const bearerHeaders = async (page: Page): Promise<Record<string, string>> => {
  const accessToken = await currentAccessToken(page)
  return accessToken ? { Authorization: `Bearer ${accessToken}` } : {}
}

const authHeaders = async (page: Page): Promise<Record<string, string>> => {
  await ensureFreshRegressionAuthSession(page)
  return {
    ...(await bearerHeaders(page)),
    ...(await csrfHeaders(page)),
  }
}

const requestWithAuthRefresh = async (
  page: Page,
  request: (headers: Record<string, string>) => Promise<APIResponse>,
): Promise<APIResponse> => {
  const headers = await authHeaders(page)
  const rejectedAccessToken = headers.Authorization?.replace(/^Bearer\s+/i, '')
  const response = await request(headers)
  if (response.status() !== 401) {
    return response
  }

  const currentToken = await currentAccessToken(page)
  const tokenRotated = Boolean(
    currentToken && rejectedAccessToken && currentToken !== rejectedAccessToken,
  )
  if (!tokenRotated && !accessTokenNeedsRefresh(rejectedAccessToken)) {
    return response
  }

  // Authentication rejects the request before mutation; retry once only across token rotation.
  await ensureFreshRegressionAuthSession(page)
  await response.dispose()
  return request(await authHeaders(page))
}

export const getWithAuth = async (
  page: Page,
  path: string,
  options: GetWithAuthOptions = {},
): Promise<APIResponse> => {
  let lastError: unknown

  for (let attempt = 1; attempt <= AUTHENTICATED_GET_ATTEMPTS; attempt += 1) {
    try {
      return await requestWithAuthRefresh(page, (headers) =>
        page.request.get(path, {
          ...options,
          failOnStatusCode: options.failOnStatusCode ?? false,
          headers: {
            ...options.headers,
            ...headers,
          },
          // API reads must stay on the requested endpoint. Redirects forward custom headers
          // (including CSRF) and can hide an auth redirect behind a successful final response.
          maxRedirects: 0,
          maxRetries: 0,
        }),
      )
    } catch (error) {
      lastError = error
      if (!TRANSIENT_REQUEST_ERROR.test(String(error))) {
        throw error
      }
      if (attempt < AUTHENTICATED_GET_ATTEMPTS) {
        await page.waitForTimeout(AUTHENTICATED_GET_RETRY_DELAY_MS)
      }
    }
  }

  throw lastError
}
export const redactedTextSnippet = (text: string, maxLength = 500): string => {
  let redacted = text
  for (const credential of [
    process.env.E2E_IDIR_USER,
    process.env.E2E_IDIR_PASSWORD,
    process.env.E2E_IDIR_TOTP_SECRET,
  ]) {
    if (credential) {
      redacted = redacted.split(credential).join('[credential-redacted]')
    }
  }

  const normalized = redacted
    .replace(/Bearer\s+eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+/gi, 'Bearer [redacted]')
    .replace(/eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+/g, '[jwt-redacted]')
    .replace(
      /("(?:accessToken|access_token|clientEmail|clientEmailAddress|email|idToken|id_token|password|principal|refreshToken|refresh_token|token|user|username)"\s*:\s*")[^"]*"/gi,
      '$1[redacted]"',
    )
    .replace(
      /([?&](?:password|token|access_token|refresh_token|id_token|code|state|session_state|id_token_hint|email|user|username)=)[^&\s"']+/gi,
      '$1[redacted]',
    )
    .replace(/\s+/g, ' ')
    .trim()

  return normalized.slice(0, maxLength)
}

const responseBodySnippet = async (response: APIResponse | null): Promise<string | null> => {
  if (!response) {
    return null
  }

  const text = await response.text().catch(() => '')
  const normalized = redactedTextSnippet(text)
  return normalized ? normalized.slice(0, 500) : null
}

const redactedUrlForLog = (rawUrl: string): string => {
  try {
    const url = new URL(rawUrl)
    for (const key of Array.from(url.searchParams.keys())) {
      if (SENSITIVE_URL_PARAM_PATTERN.test(key)) {
        url.searchParams.set(key, '[redacted]')
      }
    }
    return url.toString()
  } catch {
    return redactedTextSnippet(rawUrl, 1_000)
  }
}

const authDiagnostics = async (page: Page): Promise<string> => {
  const [browserSnapshot, contextSnapshot] = await Promise.all([
    browserAuthSnapshot(page),
    contextAuthSnapshot(page),
  ])
  const accessToken = browserSnapshot.accessToken ?? contextSnapshot.accessToken
  const tokenDiagnostics = accessTokenDiagnostics(accessToken)
  const sessionResponse = await getWithAuth(page, '/api/lexis/session/capabilities').catch(
    () => null,
  )
  const sessionBody = await responseBodySnippet(sessionResponse)

  return [
    `browserCookieTokenCandidates=${browserSnapshot.cookieCandidateCount}`,
    `browserStorageTokenCandidates=${browserSnapshot.storageCandidateCount}`,
    `contextCookieTokenCandidates=${contextSnapshot.cookieCandidateCount}`,
    `bearerTokenFound=${Boolean(accessToken)}`,
    typeof tokenDiagnostics?.expiresInSeconds === 'number'
      ? `tokenExpiresInSeconds=${tokenDiagnostics.expiresInSeconds}`
      : null,
    `sessionStatus=${sessionResponse?.status() ?? 'request-failed'}`,
    sessionBody ? `sessionBody=${JSON.stringify(sessionBody)}` : null,
  ]
    .filter(Boolean)
    .join(', ')
}

const isSessionAuthenticated = async (page: Page): Promise<boolean> => {
  const response = await getWithAuth(page, '/api/lexis/session/capabilities').catch(() => null)

  if (!response?.ok()) {
    return false
  }

  const payload = (await response.json().catch(() => null)) as SessionCapabilities | null
  return Boolean(payload?.authenticated)
}

export const fetchSessionCapabilities = async (page: Page): Promise<SessionCapabilities> => {
  const response = await getWithAuth(page, '/api/lexis/session/capabilities')
  expect(response.status()).toBe(200)
  return (await response.json()) as SessionCapabilities
}

const firstVisible = async (page: Page, selector: string) => {
  const locator = page.locator(selector).filter({ visible: true }).first()
  const visible = await locator.isVisible().catch(() => false)
  return visible ? locator : null
}

const isShown = (locator: Locator): Promise<boolean> =>
  locator
    .first()
    .isVisible()
    .catch(() => false)

/** Playwright's own fill error carries the typed value in its call log. */
const fillWithoutLoggingValue = (input: Locator, value: string, fieldName: string): Promise<void> =>
  input.fill(value).catch(() => {
    throw new Error(`IDIR login could not fill the ${fieldName} field.`)
  })

const currentHeading = async (page: Page): Promise<string> => {
  const [heading = ''] = await page
    .getByRole('heading')
    .allTextContents()
    .catch(() => [])
  return redactedTextSnippet(heading.trim(), 80)
}

const currentPageSummary = async (page: Page): Promise<string> => {
  const rawUrl = page.url()
  const safeUrl = (() => {
    try {
      const url = new URL(rawUrl)
      return `${url.origin}${url.pathname}`
    } catch {
      return rawUrl
    }
  })()

  // Browser titles can contain an entire identity-provider URL, including OAuth state.
  return safeUrl
}

const visibleLoginError = async (page: Page): Promise<string | null> => {
  const error = page.getByText(LOGIN_ERROR_TEXT).first()
  if (!(await error.isVisible({ timeout: 500 }).catch(() => false))) {
    return null
  }
  const text = await error.textContent().catch(() => null)
  return text?.trim() || 'Login form reported an authentication error.'
}

const gotoAppRoot = async (page: Page): Promise<void> => {
  await gotoWithRecovery(page, new URL('/', E2E_BASE_URL).toString(), {
    ready: page
      .getByTestId(idirLoginConfig.testId)
      .or(page.getByRole('button', { name: idirLoginConfig.buttonName }))
      .or(page.locator('#side-navigation'))
      .first(),
  })
}

const pageTextSnippet = async (page: Page): Promise<string> => {
  const text = await page
    .locator('body')
    .innerText({ timeout: 1_000 })
    .catch(() => '')
  return redactedTextSnippet(text, 1_000)
}

const visibleLoginButton = async (page: Page, config: LoginConfig) => {
  const testIdButton = page.getByTestId(config.testId)
  if (
    await testIdButton.isVisible({ timeout: LOGIN_BUTTON_VISIBLE_TIMEOUT_MS }).catch(() => false)
  ) {
    return testIdButton
  }

  const roleButton = page.getByRole('button', { name: config.buttonName }).first()
  if (await roleButton.isVisible({ timeout: LOGIN_BUTTON_VISIBLE_TIMEOUT_MS }).catch(() => false)) {
    return roleButton
  }

  return null
}

const clickLoginButton = async (page: Page, config: LoginConfig): Promise<void> => {
  for (let attempt = 1; attempt <= LOGIN_SHELL_RENDER_ATTEMPTS; attempt += 1) {
    const button = await visibleLoginButton(page, config)
    if (button) {
      try {
        // The session checks below own the federated navigation wait. A successful click
        // must not fail just because the identity provider takes longer to start loading.
        await button.click({ timeout: LOGIN_BUTTON_CLICK_TIMEOUT_MS, noWaitAfter: true })
        return
      } catch (error) {
        throw new Error(
          `Unable to click ${config.label} login button from ${await currentPageSummary(page)}. Page text: ${await pageTextSnippet(page)}. ${String(error)}`,
        )
      }
    }

    if (attempt < LOGIN_SHELL_RENDER_ATTEMPTS) {
      await page
        .reload({ waitUntil: 'domcontentloaded', timeout: APP_ROOT_NAVIGATION_TIMEOUT_MS })
        .catch(() => gotoAppRoot(page))
    }
  }

  throw new Error(
    `Unable to find ${config.label} login button after ${LOGIN_SHELL_RENDER_ATTEMPTS} attempts. Last page: ${await currentPageSummary(page)}. Page text: ${await pageTextSnippet(page)}.`,
  )
}

const fillCredentialScreen = async (
  page: Page,
  username: string,
  password: string,
  submittedScreens: Set<string>,
): Promise<boolean> => {
  const [usernameInput, passwordInput] = await Promise.all([
    firstVisible(
      page,
      'input[name="user"], input[name*="user" i], input[id*="user" i], input[type="email"], input[type="text"]',
    ),
    firstVisible(page, 'input[name="password"], input[type="password"]'),
  ])

  if (!usernameInput && !passwordInput) {
    return false
  }

  // A slow response can leave the submitted form visible. Wait for its outcome instead
  // of posting credentials again. A username-only/password-only step is a new screen, and so
  // is a new heading: Microsoft keeps both fields on one address for both steps.
  const screenKey = JSON.stringify([
    page.url(),
    Boolean(usernameInput),
    Boolean(passwordInput),
    await currentHeading(page),
  ])
  if (submittedScreens.has(screenKey) || submittedScreens.size >= 4) return false
  submittedScreens.add(screenKey)

  if (usernameInput) {
    await fillWithoutLoggingValue(usernameInput, username, 'user name')
  }
  if (passwordInput) {
    await fillWithoutLoggingValue(passwordInput, password, 'password')
  }

  const submitButton = page
    .locator('input[type="submit"], button[type="submit"]')
    .or(page.getByRole('button', { name: /log in|login|sign in|continue|submit/i }))
    .filter({ visible: true })
    .first()
  if (await isShown(submitButton)) await submitButton.click()
  else await (passwordInput ?? usernameInput)?.press('Enter')

  await page
    .waitForLoadState('domcontentloaded', { timeout: LOGIN_PAGE_LOAD_TIMEOUT_MS })
    .catch(() => undefined)
  return true
}

/** Enters an authenticator code on the Microsoft second-factor screen. True once submitted. */
const submitSecondFactorCode = async (page: Page): Promise<boolean> => {
  // Microsoft has two layouts for this screen; the newer one is found by its title.
  const titledCodeInput = page
    .locator('body')
    .filter({ has: page.getByText(/^Enter (the )?code$/) })
    .getByRole('textbox')
    .filter({ visible: true })
    .last()
  const codeInput =
    (await firstVisible(page, 'input[name="otc"], #idTxtBx_SAOTCC_OTC')) ??
    ((await isShown(titledCodeInput)) ? titledCodeInput : null)
  if (!codeInput) {
    // The account's default method may be an app notification; switch to a code.
    const codeMethod =
      (await firstVisible(page, '[data-value="PhoneAppOTP"]')) ??
      (await firstVisible(page, '#signInAnotherWay'))
    await codeMethod?.click({ timeout: LOGIN_PROMPT_CLICK_TIMEOUT_MS }).catch(() => undefined)
    return false
  }

  const totpSecret = process.env.E2E_IDIR_TOTP_SECRET?.trim()
  if (!totpSecret) {
    throw new Error('IDIR login asked for an authenticator code. Set E2E_IDIR_TOTP_SECRET.')
  }
  await fillWithoutLoggingValue(codeInput, await freshTotp(totpSecret), 'authenticator code')
  await codeInput.press('Enter')
  return true
}

/** Clears "Pick an account" and "Stay signed in?", which Microsoft can show after the code. */
const dismissPostSignInPrompt = async (page: Page, username: string): Promise<void> => {
  let choice: Locator | undefined
  if (await isShown(page.getByRole('heading', { name: /pick an account/i }))) {
    const signInName = username.split('\\').pop()?.split('@')[0] ?? ''
    choice = page.getByText(`${signInName}@`)
  } else if (await isShown(page.getByText('Stay signed in?'))) {
    choice = page.locator('#idBtn_Back').or(page.getByRole('button', { name: 'No', exact: true }))
  }
  await choice
    ?.first()
    .click({ timeout: LOGIN_PROMPT_CLICK_TIMEOUT_MS })
    .catch(() => undefined)
}

const loginWithConfig = async (page: Page, config: LoginConfig): Promise<void> => {
  const { label } = config
  const { username, password } = credentials(config)

  if (page.url().startsWith(baseOrigin) && (await isSessionAuthenticated(page))) {
    return
  }

  for (let attempt = 1; attempt <= LOGIN_ATTEMPTS; attempt += 1) {
    await gotoAppRoot(page)

    if (await isSessionAuthenticated(page)) {
      return
    }

    await clickLoginButton(page, config)
    const deadline = Date.now() + LOGIN_SESSION_TIMEOUT_MS
    await page
      .waitForLoadState('domcontentloaded', { timeout: LOGIN_PAGE_LOAD_TIMEOUT_MS })
      .catch(() => undefined)

    const submittedScreens = new Set<string>()
    let secondFactorCodeSubmitted = false
    while (Date.now() < deadline) {
      if (await isSessionAuthenticated(page)) {
        return
      }

      const loginError = await visibleLoginError(page)
      if (loginError) {
        throw new Error(
          `${label} login was rejected by the identity provider: ${loginError}. Last page: ${await currentPageSummary(page)}.`,
        )
      }

      // isVisible does not wait for a form to render. Keep handling late federation screens
      // throughout the session budget, including when navigation has not left the app yet.
      // The identity provider refuses a code it has already seen, so one is entered once.
      secondFactorCodeSubmitted ||= await submitSecondFactorCode(page)
      // Credentials come before the code, never after it.
      if (!secondFactorCodeSubmitted) {
        await fillCredentialScreen(page, username, password, submittedScreens)
      }
      await dismissPostSignInPrompt(page, username)
      await page.waitForTimeout(Math.max(0, Math.min(1000, deadline - Date.now())))

      const submittedLoginError = await visibleLoginError(page)
      if (submittedLoginError) {
        throw new Error(
          `${label} login was rejected by the identity provider: ${submittedLoginError}. Last page: ${await currentPageSummary(page)}.`,
        )
      }
    }

    if (await isSessionAuthenticated(page)) return
    if (attempt < LOGIN_ATTEMPTS) {
      console.warn(
        `[LEXIS login] ${new Date().toISOString()} attempt ${attempt}: no session; restarting sign-in`,
      )
    }
  }
  throw new Error(
    `${label} login did not establish a LEXIS session. Last page: ${await currentPageSummary(page)}, heading "${await currentHeading(page)}". ${await authDiagnostics(page)}.`,
  )
}

export const loginWithIdir = async (page: Page): Promise<void> => {
  await loginWithConfig(page, idirLoginConfig)
}

export const collectApiServerErrors = (page: Page): string[] => {
  const errors: string[] = []
  page.on('response', (response) => {
    const url = response.url()
    const status = response.status()
    if (url.includes('/api/lexis/') && status >= 500) {
      errors.push(`${status} ${redactedUrlForLog(url)}`)
    }
  })
  return errors
}

export const expectAccessiblePage = async (
  page: Page,
  path: string,
  heading: RegExp | string,
): Promise<void> => {
  await gotoWithRecovery(page, new URL(path, E2E_BASE_URL).toString(), {
    ready: page.getByRole('heading', { name: heading }).first(),
  })
  await expect(page.getByRole('heading', { name: heading }).first()).toBeVisible({
    timeout: 30_000,
  })
  await expect(page.getByRole('heading', { name: 'Unauthorized' })).toHaveCount(0)
  await expect(page.getByRole('heading', { name: 'Page not found' })).toHaveCount(0)
}

const requestWithConnectionRecovery = async (
  page: Page,
  request: (timeout: number) => Promise<APIResponse>,
  replayableFailure: RegExp = CONNECTION_NOT_ESTABLISHED,
): Promise<APIResponse> => {
  const deadline = Date.now() + FRONTEND_RECOVERY_TIMEOUT_MS
  let attempt = 0
  while (Date.now() < deadline) {
    attempt += 1
    let failure: string
    try {
      return await request(Math.max(1, Math.min(30_000, deadline - Date.now())))
    } catch (error) {
      const firstLine = (error instanceof Error ? error.message : String(error)).split('\n')[0]
      if (!replayableFailure.test(firstLine)) throw error
      failure = CONNECTION_NOT_ESTABLISHED.test(firstLine)
        ? 'connection refused before send'
        : 'transport failure'
    }
    const delay = Math.min(
      attempt === 1 ? 5_000 : attempt === 2 ? 10_000 : 20_000,
      deadline - Date.now(),
    )
    if (delay > 0) {
      console.warn(
        `[LEXIS request] ${new Date().toISOString()} attempt ${attempt}: ${failure}; retry in ${delay}ms`,
      )
      await page.waitForTimeout(delay)
    }
  }
  throw new Error(
    `Regression API connection did not recover within ${FRONTEND_RECOVERY_TIMEOUT_MS / 1_000}s.`,
  )
}

const postWithRecovery = (
  page: Page,
  path: string,
  options: PostWithCsrfOptions,
  replayableFailure: RegExp,
): Promise<APIResponse> =>
  requestWithConnectionRecovery(
    page,
    (timeout) =>
      requestWithAuthRefresh(page, (headers) =>
        page.request.post(path, {
          ...options,
          headers: {
            ...options.headers,
            ...headers,
          },
          failOnStatusCode: false,
          maxRedirects: 0,
          maxRetries: 0,
          timeout,
        }),
      ),
    replayableFailure,
  )

// A refused TCP connection sent no HTTP request. Never replay an ambiguous timeout,
// reset, HTTP error, save, or email whose request may already have reached the server.
export const postWithCsrf = async (
  page: Page,
  path: string,
  options: PostWithCsrfOptions = {},
): Promise<APIResponse> => postWithRecovery(page, path, options, CONNECTION_NOT_ESTABLISHED)

// Report generation only reads, so a timed-out or dropped report request is safe to send again.
export const postReadOnlyReportWithCsrf = async (
  page: Page,
  path: string,
  options: PostWithCsrfOptions = {},
): Promise<APIResponse> => postWithRecovery(page, path, options, TRANSIENT_REQUEST_ERROR)

export const putWithCsrf = async (
  page: Page,
  path: string,
  options: PostWithCsrfOptions = {},
): Promise<APIResponse> => {
  return requestWithConnectionRecovery(page, (timeout) =>
    requestWithAuthRefresh(page, (headers) =>
      page.request.put(path, {
        ...options,
        headers: {
          ...options.headers,
          ...headers,
        },
        failOnStatusCode: false,
        maxRedirects: 0,
        maxRetries: 0,
        timeout,
      }),
    ),
  )
}

export const deleteWithCsrf = async (
  page: Page,
  path: string,
  options: {
    params?: Record<string, string>
    headers?: Record<string, string>
  } = {},
): Promise<APIResponse> => {
  return requestWithConnectionRecovery(page, (timeout) =>
    requestWithAuthRefresh(page, (headers) =>
      page.request.delete(path, {
        ...options,
        headers: {
          ...options.headers,
          ...headers,
        },
        failOnStatusCode: false,
        maxRedirects: 0,
        maxRetries: 0,
        timeout,
      }),
    ),
  )
}

export const expectInvalidApplicationCreateValidation = async (
  response: APIResponse,
): Promise<void> => {
  const responseText = await response.text()
  expect(response.status(), redactedTextSnippet(responseText)).toBe(200)

  const payload = JSON.parse(responseText) as ValidationResponse
  const errors = Array.isArray(payload.errors) ? payload.errors.map(String) : []
  const normalizedErrors = errors.join(' ').toLowerCase()

  expect(payload.valid ?? payload.success).toBe(false)
  expect(payload.applicationNumber ?? null).toBeNull()
  // The server dates every new application itself, so a blank Application date is not an error.
  expect(normalizedErrors).not.toContain('application date')
  expect(normalizedErrors).toContain('application owner number')
}
