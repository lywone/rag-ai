/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import path from 'node:path'

import tailwindcss from '@tailwindcss/vite'
import vue from '@vitejs/plugin-vue'
import { defineConfig, loadEnv } from 'vite'

export default defineConfig(({ mode }) => {
    const env = loadEnv(mode, process.cwd(), '')

    return {
        plugins: [vue(), tailwindcss()],
        resolve: {
            alias: {
                '@': path.resolve(import.meta.dirname, 'src'),
            },
        },
        server: {
            proxy: {
                '/api': env.VITE_API_PROXY_TARGET || 'http://localhost:3000',
            },
        },
    }
})
