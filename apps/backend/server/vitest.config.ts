/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { defineConfig } from 'vitest/config'

export default defineConfig({
    test: {
        environment: 'node',
        include: ['tests/**/*.test.ts'],
    },
})
