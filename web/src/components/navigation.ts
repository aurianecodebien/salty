export type NavItem = { to: string; label: string; requiresAuth?: boolean }

// Pages built on AppLayout register their navigation entry here.
export const APP_NAV: NavItem[] = [{ to: '/account', label: 'Mon espace', requiresAuth: true }]
