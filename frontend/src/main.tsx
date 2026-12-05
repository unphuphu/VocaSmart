import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'

import '@fontsource/outfit/600.css'
import '@fontsource/outfit/700.css'
import '@fontsource/inter/400.css'
import '@fontsource/inter/500.css'
import '@fontsource/inter/600.css'
import '@fontsource/jetbrains-mono/500.css'
import 'material-symbols/outlined.css'
import './styles/tokens.css'

import { AppProviders } from '@/app/providers'
import { AppRouter } from '@/app/router'

const root = document.getElementById('root')
if (!root) {
  throw new Error('Không tìm thấy phần tử #root')
}

createRoot(root).render(
  <StrictMode>
    <AppProviders>
      <AppRouter />
    </AppProviders>
  </StrictMode>,
)
