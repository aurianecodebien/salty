import { Route, Routes } from 'react-router'
import { RequireAuth } from './auth/RequireAuth.tsx'
import { AppLayout } from './components/AppLayout.tsx'
import { AccountPage } from './pages/AccountPage.tsx'
import { AuthCallbackPage } from './pages/AuthCallbackPage.tsx'
import { AuthPage } from './pages/AuthPage.tsx'
import { LandingPage } from './pages/LandingPage.tsx'
import { NotFoundPage } from './pages/NotFoundPage.tsx'

function App() {
  return (
    <Routes>
      <Route path="/" element={<LandingPage />} />
      <Route path="/login" element={<AuthPage kind="login" />} />
      <Route path="/register" element={<AuthPage kind="register" />} />
      <Route path="/auth/callback" element={<AuthCallbackPage />} />

      {/* Application pages share the header, navigation and footer of AppLayout. */}
      <Route element={<AppLayout />}>
        <Route element={<RequireAuth />}>
          <Route path="/account" element={<AccountPage />} />
        </Route>
      </Route>

      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  )
}

export default App
