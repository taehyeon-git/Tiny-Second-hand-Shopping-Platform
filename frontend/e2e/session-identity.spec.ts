import { expect, test } from '@playwright/test'
import { login } from './helpers'

test('shared browser session cannot perform an action as the stale screen user', async ({ browser }) => {
  const context = await browser.newContext()
  const sellerPage = await context.newPage()
  await login(sellerPage, 'seller')
  await sellerPage.goto('/chat/1')
  await expect(sellerPage.getByRole('textbox', { name: '메시지', exact: true })).toBeVisible()

  const csrfResponse = await context.request.get('/api/auth/csrf')
  const csrf = await csrfResponse.json() as { headerName: string; token: string }
  const buyerLogin = await context.request.post('/api/auth/login', {
    headers: { [csrf.headerName]: csrf.token },
    data: { loginIdOrEmail: 'buyer', password: 'Buyer1234!' },
  })
  expect(buyerLogin.ok()).toBe(true)

  await sellerPage.getByRole('textbox', { name: '메시지', exact: true }).fill('차단되어야 하는 세션 충돌 메시지')
  await sellerPage.getByRole('button', { name: '전송' }).click()

  await expect(sellerPage.getByRole('alert')).toContainText('로그인 계정이 변경')
  await expect(sellerPage.getByText('차단되어야 하는 세션 충돌 메시지')).not.toBeVisible()
  await context.close()
})
