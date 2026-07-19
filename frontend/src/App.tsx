import { Route, Routes } from 'react-router-dom'
import { Layout } from './components/Layout'
import { RequireAdmin, RequireAuth } from './components/RequireAuth'
import { AdminPage } from './pages/AdminPage'
import { AnnouncementsPage } from './pages/AnnouncementsPage'
import { AuthPage } from './pages/AuthPage'
import { ChatPage } from './pages/ChatPage'
import { DashboardPage } from './pages/DashboardPage'
import { ErrorPage, NotFoundPage, StaticPage } from './pages/InfoPages'
import { HomePage } from './pages/HomePage'
import { ProductDetailPage } from './pages/ProductDetailPage'
import { ProductFormPage } from './pages/ProductFormPage'
import { ProductsPage } from './pages/ProductsPage'
import { PublicChatPage } from './pages/PublicChatPage'
import { TransactionPage } from './pages/TransactionPage'
import { TossPaymentFailPage, TossPaymentSuccessPage } from './pages/TossPaymentResultPage'
import { UserProfilePage } from './pages/UserProfilePage'

const guard = (node: React.ReactNode) => <RequireAuth>{node}</RequireAuth>

export function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<HomePage />} />
        <Route path="products" element={<ProductsPage />} />
        <Route path="products/:productId" element={<ProductDetailPage />} />
        <Route path="products/new" element={guard(<ProductFormPage />)} />
        <Route path="products/:productId/edit" element={guard(<ProductFormPage />)} />
        <Route path="users/:userId" element={<UserProfilePage />} />
        <Route path="login" element={<AuthPage mode="login" />} />
        <Route path="signup" element={<AuthPage mode="signup" />} />
        <Route path="forgot-password" element={<AuthPage mode="forgot" />} />
        <Route path="reset-password" element={<AuthPage mode="reset" />} />
        <Route path="announcements" element={<AnnouncementsPage />} />
        <Route path="terms" element={<StaticPage type="terms" />} />
        <Route path="privacy" element={<StaticPage type="privacy" />} />

        <Route path="mypage" element={guard(<DashboardPage section="overview" />)} />
        <Route path="favorites" element={guard(<DashboardPage section="favorites" />)} />
        <Route path="recommendations" element={guard(<DashboardPage section="recommendations" />)} />
        <Route path="recent" element={guard(<DashboardPage section="recent" />)} />
        <Route path="transactions" element={guard(<DashboardPage section="transactions" transactionRole="all" />)} />
        <Route path="purchases" element={guard(<DashboardPage section="transactions" transactionRole="buyer" />)} />
        <Route path="sales" element={guard(<DashboardPage section="transactions" transactionRole="seller" />)} />
        <Route path="notifications" element={guard(<DashboardPage section="notifications" />)} />
        <Route path="reports" element={guard(<DashboardPage section="reports" />)} />
        <Route path="blocks" element={guard(<DashboardPage section="blocks" />)} />
        <Route path="settings/notifications" element={guard(<DashboardPage section="settings" />)} />
        <Route path="chat" element={guard(<ChatPage />)} />
        <Route path="chat/:roomId" element={guard(<ChatPage />)} />
        <Route path="public-chat" element={guard(<PublicChatPage />)} />
        <Route path="public-chat/:channelId" element={guard(<PublicChatPage />)} />
        <Route path="transactions/:transactionId" element={guard(<TransactionPage />)} />
        <Route path="payment/toss/success" element={guard(<TossPaymentSuccessPage />)} />
        <Route path="payment/toss/fail" element={guard(<TossPaymentFailPage />)} />

        <Route
          path="admin/*"
          element={<RequireAdmin><AdminPage /></RequireAdmin>}
        />
        <Route path="403" element={<ErrorPage code="403" />} />
        <Route path="500" element={<ErrorPage code="500" />} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}
