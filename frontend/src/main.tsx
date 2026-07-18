import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import { QueryClientProvider } from '@tanstack/react-query'
import { App } from './App'
import { Bootstrap } from './Bootstrap'
import { queryClient } from './lib/queryClient'
import './styles.css'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <Bootstrap><App /></Bootstrap>
      </BrowserRouter>
    </QueryClientProvider>
  </StrictMode>,
)
