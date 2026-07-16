import { expect, test } from '@playwright/test'
import { login } from './helpers'

test('user reports a unique product and admin hides it with a reason', async ({ browser }) => {
  const productTitle = `E2E 신고 검증 상품 ${Date.now()}`
  const reason = `E2E 신고 상세 사유 ${Date.now()} 상품 설명이 사실과 다릅니다.`
  const sellerContext = await browser.newContext()
  const seller = await sellerContext.newPage()
  await login(seller, 'seller')
  await seller.goto('/products/new')
  await seller.getByLabel('상품명').fill(productTitle)
  await seller.getByLabel('카테고리').selectOption({ index: 1 })
  await seller.locator('input[name="price"]').fill('55000')
  await seller.getByLabel('상품 설명').fill('신고 처리 E2E를 위한 고유한 테스트 상품 설명입니다.')
  await seller.getByLabel('거래 지역').fill('서울 마포구')
  await seller.getByRole('button', { name: '상품 등록' }).click()
  await expect(seller.getByRole('heading', { name: productTitle })).toBeVisible()

  const userContext = await browser.newContext()
  const user = await userContext.newPage()
  await login(user, 'buyer')
  await user.goto(`/products?keyword=${encodeURIComponent(productTitle)}`)
  await user.getByRole('link', { name: new RegExp(`${productTitle} 상세 보기`) }).click()
  await user.getByRole('button', { name: '이 상품 신고하기' }).click()
  await user.getByLabel('상세 사유').fill(reason)
  await user.getByRole('button', { name: '신고 접수' }).click()
  await expect(user.getByText(/신고가 접수되었습니다/)).toBeVisible()

  const adminContext = await browser.newContext()
  const admin = await adminContext.newPage()
  await login(admin, 'admin')
  await admin.goto('/admin?tab=reports')
  await expect(admin.getByRole('heading', { name: '신고 관리' })).toBeVisible()
  const report = admin.locator('.moderation-queue article').filter({ hasText: reason })
  await expect(report).toBeVisible()
  let promptIndex = 0
  admin.on('dialog', async (dialog) => {
    promptIndex += 1
    await dialog.accept(promptIndex === 1 ? 'E2E 증거 검토 후 상품 임시 숨김' : 'HIDE')
  })
  await report.getByRole('button', { name: '승인 및 조치' }).click()
  await expect.poll(async () => report.count()).toBe(0)

  await user.goto('/reports')
  const result = user.locator('.report-list article').filter({ hasText: reason })
  await expect(result).toContainText('APPROVED')
  await expect(result).toContainText('E2E 증거 검토 후 상품 임시 숨김')

  await sellerContext.close()
  await userContext.close()
  await adminContext.close()
})
