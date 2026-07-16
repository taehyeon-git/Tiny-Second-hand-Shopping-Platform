import { expect, test } from '@playwright/test'
import { login } from './helpers'

test('object and administrator access controls reject unauthorized users', async ({ browser }) => {
  const buyerContext = await browser.newContext()
  const buyer = await buyerContext.newPage()
  await login(buyer, 'buyer')

  const authorization = await buyer.evaluate(async () => {
    const csrf = await fetch('/api/auth/csrf').then((response) => response.json())
    const productPage = await fetch('/api/products?size=1').then((response) => response.json())
    const product = await fetch(`/api/products/${productPage.content[0].id}`).then((response) => response.json())
    const modify = await fetch(`/api/products/${product.id}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrf.token },
      body: JSON.stringify({
        categoryId: product.categoryId,
        title: `${product.title} 무단수정`,
        description: product.description,
        price: product.price,
        condition: product.condition,
        region: product.region,
        latitude: product.latitude,
        longitude: product.longitude,
        tradeMethod: product.tradeMethod,
        shippingFeeIncluded: product.shippingFeeIncluded,
      }),
    })
    const rooms = await fetch('/api/chat/rooms').then((response) => response.json())
    return { modifyStatus: modify.status, roomId: rooms[0]?.id as number | undefined }
  })
  expect(authorization.modifyStatus).toBe(403)

  await buyer.goto('/admin')
  await expect(buyer).toHaveURL(/\/403$/)
  await expect(buyer.getByRole('heading', { name: '이 페이지에 접근할 수 없어요.' })).toBeVisible()

  if (authorization.roomId) {
    const adminContext = await browser.newContext()
    const admin = await adminContext.newPage()
    await login(admin, 'admin')
    const chatStatus = await admin.evaluate(async (roomId) => {
      const response = await fetch(`/api/chat/rooms/${roomId}/messages`)
      return response.status
    }, authorization.roomId)
    expect(chatStatus).toBe(403)
    await adminContext.close()
  }

  await buyerContext.close()
})
