import { expect, Page } from '@playwright/test'

export async function login(page: Page, account: 'seller' | 'buyer' | 'admin') {
  const passwords = {
    seller: 'Seller1234!',
    buyer: 'Buyer1234!',
    admin: 'Admin1234!',
  }
  await page.goto('/login')
  await page.getByLabel('아이디 또는 이메일').fill(account)
  await page.locator('input[name="password"]').fill(passwords[account])
  await page.getByRole('button', { name: '로그인', exact: true }).click()
  await expect(page).toHaveURL(/\/$/)
}
