import { expect, test } from '@playwright/test'
import { login } from './helpers'

test('both parties propose, accept, and complete a direct trade', async ({ browser }) => {
  const productTitle = `E2E 직거래 검증 상품 ${Date.now()}`
  const location = '서울 마포구 합정역 8번 출구 앞'
  const sellerContext = await browser.newContext()
  const seller = await sellerContext.newPage()
  await login(seller, 'seller')
  await seller.goto('/products/new')
  await seller.getByLabel('상품명').fill(productTitle)
  await seller.getByLabel('카테고리').selectOption({ index: 1 })
  await seller.locator('input[name="price"]').fill('78000')
  await seller.getByLabel('상품 설명').fill('양측 직거래 일정 제안과 수락 흐름을 검증하는 정상 상품입니다.')
  await seller.getByLabel('거래 지역').fill('서울 마포구')
  await seller.locator('.trade-cards label').filter({ hasText: '직거래' }).click()
  await seller.getByRole('button', { name: '상품 등록' }).click()
  await expect(seller.getByRole('heading', { name: productTitle })).toBeVisible()

  const buyerContext = await browser.newContext()
  const buyer = await buyerContext.newPage()
  await login(buyer, 'buyer')
  await buyer.goto(`/products?keyword=${encodeURIComponent(productTitle)}`)
  await buyer.getByRole('link', { name: new RegExp(`${productTitle} 상세 보기`) }).click()
  buyer.once('dialog', (dialog) => dialog.accept())
  await buyer.getByRole('button', { name: '구매 요청', exact: true }).click()
  await expect(buyer).toHaveURL(/\/transactions\/\d+$/)
  const transactionUrl = buyer.url()

  await seller.goto(transactionUrl)
  await seller.getByRole('button', { name: '구매 요청 수락' }).click()
  await expect(seller.getByText('결제 대기', { exact: true }).first()).toBeVisible()

  await buyer.goto(transactionUrl)
  buyer.once('dialog', (dialog) => dialog.accept())
  await buyer.getByRole('button', { name: '안전 결제' }).click()
  await expect(buyer.getByText('결제 완료', { exact: true }).first()).toBeVisible()
  await buyer.getByRole('button', { name: '직거래 일정 제안' }).click()
  await buyer.getByLabel('만날 장소').fill(location)
  const tomorrow = new Date(Date.now() + 24 * 60 * 60 * 1000).toISOString().slice(0, 16)
  await buyer.getByLabel('약속 시간').fill(tomorrow)
  await buyer.getByRole('button', { name: '확인하고 진행' }).click()
  await expect(buyer.getByText(location)).toBeVisible()

  await seller.goto(transactionUrl)
  await expect(seller.getByText(location)).toBeVisible()
  await seller.getByRole('button', { name: '일정 수락' }).click()
  await expect(seller.getByText('직거래 예정', { exact: true }).first()).toBeVisible()

  await buyer.goto(transactionUrl)
  buyer.once('dialog', (dialog) => dialog.accept())
  await buyer.getByRole('button', { name: '구매 확정' }).click()
  await expect(buyer.getByText('거래 완료', { exact: true }).first()).toBeVisible()
  await expect(buyer.getByText('거래 완료로 장소가 숨겨졌습니다.')).toBeVisible()
  await expect(buyer.getByText(location)).toHaveCount(0)

  await seller.goto(transactionUrl)
  await expect(seller.getByText('거래 완료로 장소가 숨겨졌습니다.')).toBeVisible()
  await expect(seller.getByText(location)).toHaveCount(0)

  await buyerContext.close()
  await sellerContext.close()
})
