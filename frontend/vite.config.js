import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  // While developing, the page runs on port 5173 and asks Spring Boot on 8080 for data
  server: { proxy: { '/api': 'http://localhost:8080' } },
})
